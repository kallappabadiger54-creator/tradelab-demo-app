package com.example.data.engine

import com.example.data.model.Candle
import com.example.data.model.DepthLevel
import com.example.data.model.Instrument
import com.example.data.model.MarketRegime
import com.example.data.model.MarketSpeed
import com.example.data.model.Timeframe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.random.Random

class MarketSimulatorEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val random = Random(System.currentTimeMillis())

    private val _instruments = MutableStateFlow<List<Instrument>>(emptyList())
    val instruments: StateFlow<List<Instrument>> = _instruments.asStateFlow()

    private val _speed = MutableStateFlow(MarketSpeed.NORMAL)
    val speed: StateFlow<MarketSpeed> = _speed.asStateFlow()

    private val _regime = MutableStateFlow(MarketRegime.BALANCED)
    val regime: StateFlow<MarketRegime> = _regime.asStateFlow()

    private val _tickCount = MutableStateFlow(0L)
    val tickCount: StateFlow<Long> = _tickCount.asStateFlow()

    // Candle cache per symbol and timeframe
    private val candleMap = mutableMapOf<Pair<String, Timeframe>, MutableList<Candle>>()
    private val candleTickCounter = mutableMapOf<Pair<String, Timeframe>, Int>()

    private val _activeChartCandles = MutableStateFlow<Map<Pair<String, Timeframe>, List<Candle>>>(emptyMap())
    val activeChartCandles: StateFlow<Map<Pair<String, Timeframe>, List<Candle>>> = _activeChartCandles.asStateFlow()

    private var tickerJob: Job? = null
    private var onTickCallback: ((List<Instrument>) -> Unit)? = null

    private data class SeedSpec(
        val symbol: String,
        val name: String,
        val exchange: String,
        val sector: String,
        val isIndex: Boolean,
        val price: Double,
        val prevClose: Double,
        val volatility: Double,
        val baseVolume: Long
    )

    private val seeds = listOf(
        // Indices
        SeedSpec("NIFTY 50", "NSE Benchmark 50", "INDEX", "Index", true, 24_185.40, 24_042.10, 0.0014, 0L),
        SeedSpec("BANK NIFTY", "NSE Banking Index", "INDEX", "Index", true, 52_340.80, 52_110.25, 0.0019, 0L),
        SeedSpec("SENSEX", "BSE 30 Index", "INDEX", "Index", true, 79_612.55, 79_285.90, 0.0013, 0L),

        // Tradeable Equities
        SeedSpec("RELIANCE", "Reliance Industries", "NSE", "Energy", false, 2_945.50, 2_918.20, 0.0024, 4_820_000L),
        SeedSpec("TCS", "Tata Consultancy Services", "NSE", "IT", false, 4_128.00, 4_156.40, 0.0021, 2_190_000L),
        SeedSpec("HDFCBANK", "HDFC Bank Ltd", "NSE", "Banking", false, 1_682.40, 1_668.90, 0.0022, 8_640_000L),
        SeedSpec("INFY", "Infosys Ltd", "NSE", "IT", false, 1_896.25, 1_871.50, 0.0026, 6_310_000L),
        SeedSpec("ICICIBANK", "ICICI Bank Ltd", "NSE", "Banking", false, 1_274.80, 1_262.10, 0.0023, 7_450_000L),
        SeedSpec("TATAMOTORS", "Tata Motors Ltd", "NSE", "Auto", false, 918.60, 932.40, 0.0036, 9_840_000L),
        SeedSpec("SBIN", "State Bank of India", "NSE", "Banking", false, 836.45, 824.80, 0.0031, 11_250_000L),
        SeedSpec("BHARTIARTL", "Bharti Airtel Ltd", "NSE", "Telecom", false, 1_564.30, 1_549.60, 0.0025, 3_960_000L),
        SeedSpec("ITC", "ITC Limited", "NSE", "FMCG", false, 488.75, 485.10, 0.0018, 13_420_000L),
        SeedSpec("WIPRO", "Wipro Limited", "NSE", "IT", false, 542.90, 549.75, 0.0030, 5_680_000L),
        SeedSpec("ADANIENT", "Adani Enterprises", "NSE", "Conglomerate", false, 2_785.00, 2_742.30, 0.0044, 3_210_000L),
        SeedSpec("ZOMATO", "Zomato Limited", "NSE", "Tech", false, 268.40, 261.20, 0.0048, 28_450_000L),
        SeedSpec("SUNPHARMA", "Sun Pharma Ind.", "NSE", "Pharma", false, 1_842.10, 1_828.40, 0.0022, 1_940_000L),
        SeedSpec("BAJFINANCE", "Bajaj Finance Ltd", "NSE", "Finance", false, 7_185.00, 7_240.60, 0.0032, 1_480_000L)
    )

    init {
        initializeMarket()
    }

    private fun initializeMarket() {
        val now = System.currentTimeMillis()
        val initialInstruments = seeds.map { seed ->
            // Build historical candles for every timeframe
            var lastSparkline: List<Double> = emptyList()
            Timeframe.entries.forEach { tf ->
                val candles = generateInitialCandles(seed, tf, now)
                candleMap[seed.symbol to tf] = candles
                candleTickCounter[seed.symbol to tf] = 0
                if (tf == Timeframe.M5) {
                    lastSparkline = candles.takeLast(24).map { it.close }
                }
            }
            val activeCandle = candleMap[seed.symbol to Timeframe.M5]?.lastOrNull()
            val curPrice = activeCandle?.close ?: seed.price
            val dayHigh = candleMap[seed.symbol to Timeframe.M5]?.maxOfOrNull { it.high } ?: curPrice
            val dayLow = candleMap[seed.symbol to Timeframe.M5]?.minOfOrNull { it.low } ?: curPrice
            val spreadHalf = computeHalfSpread(curPrice, seed.isIndex)

            Instrument(
                symbol = seed.symbol,
                name = seed.name,
                exchange = seed.exchange,
                sector = seed.sector,
                isIndex = seed.isIndex,
                basePrice = seed.price,
                currentPrice = round2(curPrice),
                openPrice = round2(candleMap[seed.symbol to Timeframe.M5]?.firstOrNull()?.open ?: seed.prevClose),
                highPrice = round2(max(dayHigh, curPrice)),
                lowPrice = round2(min(dayLow, curPrice)),
                prevClose = seed.prevClose,
                volume = seed.baseVolume,
                volatility = seed.volatility,
                bid = round2(curPrice - spreadHalf),
                ask = round2(curPrice + spreadHalf),
                sparkline = if (lastSparkline.size >= 2) lastSparkline else listOf(seed.prevClose, curPrice),
                lastTickDirection = if (curPrice >= seed.prevClose) 1 else -1
            )
        }
        _instruments.value = initialInstruments
        publishCandleSnapshot()
    }

    private fun generateInitialCandles(seed: SeedSpec, tf: Timeframe, now: Long): MutableList<Candle> {
        val count = 42
        val list = ArrayList<Candle>(count)
        // Walk backwards then reverse so final candle ends right around seed.price
        val stepMs = tf.candleStepMs
        val vol = seed.volatility * tf.volatilityScale
        val closes = DoubleArray(count)
        closes[count - 1] = seed.price

        for (i in count - 2 downTo 0) {
            val delta = gaussian() * vol * closes[i + 1]
            closes[i] = (closes[i + 1] - delta).coerceAtLeast(seed.price * 0.65)
        }

        for (i in 0 until count) {
            val open = if (i == 0) closes[0] * (1.0 + gaussian() * vol * 0.4) else closes[i - 1]
            val close = closes[i]
            val bodyHigh = max(open, close)
            val bodyLow = min(open, close)
            val wickUp = abs(gaussian()) * vol * close * 0.75
            val wickDown = abs(gaussian()) * vol * close * 0.75
            val high = round2(bodyHigh + wickUp)
            val low = round2((bodyLow - wickDown).coerceAtLeast(0.05))
            val candleVol = if (seed.isIndex) 0L else (seed.baseVolume / 80.0 * (0.55 + random.nextDouble() * 1.1)).toLong()
            list.add(
                Candle(
                    timestamp = now - (count - 1 - i) * stepMs,
                    open = round2(open),
                    high = high,
                    low = low,
                    close = round2(close),
                    volume = candleVol
                )
            )
        }
        return list
    }

    fun start(onTick: (List<Instrument>) -> Unit) {
        onTickCallback = onTick
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (true) {
                val currentSpeed = _speed.value
                if (currentSpeed == MarketSpeed.PAUSED) {
                    delay(250L)
                    continue
                }
                delay(currentSpeed.intervalMs)
                stepMarket()
            }
        }
    }

    fun stop() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun setSpeed(newSpeed: MarketSpeed) {
        _speed.value = newSpeed
    }

    fun setRegime(newRegime: MarketRegime) {
        _regime.value = newRegime
    }

    /** Triggers a realistic sudden rally (+1) or flash dip (-1) across stocks for practice drills. */
    fun injectMarketShock(direction: Int, targetSymbol: String? = null) {
        val currentList = _instruments.value
        if (currentList.isEmpty()) return
        val shockPct = if (direction >= 0) 0.012 else -0.012
        val updated = currentList.map { inst ->
            val applyFull = targetSymbol == null || inst.symbol == targetSymbol || inst.isIndex
            val factor = when {
                targetSymbol != null && inst.symbol == targetSymbol -> shockPct * (1.2 + random.nextDouble() * 0.5)
                applyFull -> shockPct * (0.55 + random.nextDouble() * 0.9)
                else -> shockPct * (0.1 + random.nextDouble() * 0.2)
            }
            applyPriceUpdate(inst, inst.currentPrice * (1.0 + factor), extraVolMultiplier = 3.2)
        }
        _instruments.value = updated
        _tickCount.value = _tickCount.value + 1
        publishCandleSnapshot()
        onTickCallback?.invoke(updated)
    }

    private fun stepMarket() {
        val activeRegime = _regime.value
        val currentList = _instruments.value
        if (currentList.isEmpty()) return

        // Shared market beta pulse so indices and stocks correlate realistically
        val marketPulse = gaussian() * 0.0005 + activeRegime.driftBias

        val updated = currentList.map { inst ->
            val beta = if (inst.isIndex) 1.0 else (0.45 + random.nextDouble() * 0.65)
            val idiosyncratic = gaussian() * inst.volatility * 0.48 * activeRegime.volMultiplier
            // Mild mean reversion around basePrice so prices stay plausible indefinitely
            val reversion = (inst.basePrice - inst.currentPrice) / inst.basePrice * 0.006
            val pctMove = (marketPulse * beta) + idiosyncratic + reversion
            val nextPrice = (inst.currentPrice * (1.0 + pctMove)).coerceAtLeast(inst.basePrice * 0.5)
            applyPriceUpdate(inst, nextPrice, extraVolMultiplier = 1.0)
        }

        _instruments.value = updated
        _tickCount.value = _tickCount.value + 1
        publishCandleSnapshot()
        onTickCallback?.invoke(updated)
    }

    private fun applyPriceUpdate(inst: Instrument, rawNextPrice: Double, extraVolMultiplier: Double): Instrument {
        val nextPrice = round2(rawNextPrice)
        val tickDir = when {
            nextPrice > inst.currentPrice -> 1
            nextPrice < inst.currentPrice -> -1
            else -> 0
        }
        val spreadHalf = computeHalfSpread(nextPrice, inst.isIndex)
        val addVol = if (inst.isIndex) 0L else (random.nextInt(400, 3200) * extraVolMultiplier).toLong()
        val now = System.currentTimeMillis()

        // Update candle series for all timeframes
        Timeframe.entries.forEach { tf ->
            val key = inst.symbol to tf
            val list = candleMap[key] ?: return@forEach
            val last = list.last()
            val tickCounter = (candleTickCounter[key] ?: 0) + 1
            val ticksPerCandle = when (tf) {
                Timeframe.M1 -> 6
                Timeframe.M5 -> 14
                Timeframe.M15 -> 24
                Timeframe.H1 -> 40
                Timeframe.D1 -> 72
            }
            if (tickCounter >= ticksPerCandle) {
                candleTickCounter[key] = 0
                val newCandle = Candle(
                    timestamp = now,
                    open = last.close,
                    high = max(last.close, nextPrice),
                    low = min(last.close, nextPrice),
                    close = nextPrice,
                    volume = addVol
                )
                list.add(newCandle)
                if (list.size > 60) {
                    list.removeAt(0)
                }
            } else {
                candleTickCounter[key] = tickCounter
                list[list.lastIndex] = last.copy(
                    high = max(last.high, nextPrice),
                    low = min(last.low, nextPrice),
                    close = nextPrice,
                    volume = last.volume + addVol
                )
            }
        }

        val updatedSparkline = (inst.sparkline + nextPrice).takeLast(24)

        return inst.copy(
            currentPrice = nextPrice,
            highPrice = max(inst.highPrice, nextPrice),
            lowPrice = min(inst.lowPrice, nextPrice),
            volume = inst.volume + addVol,
            bid = round2(nextPrice - spreadHalf),
            ask = round2(nextPrice + spreadHalf),
            sparkline = updatedSparkline,
            lastTickDirection = tickDir
        )
    }

    private fun publishCandleSnapshot() {
        val snapshot = HashMap<Pair<String, Timeframe>, List<Candle>>(candleMap.size)
        candleMap.forEach { (k, v) -> snapshot[k] = v.toList() }
        _activeChartCandles.value = snapshot
    }

    fun getCandles(symbol: String, timeframe: Timeframe): List<Candle> {
        return candleMap[symbol to timeframe]?.toList().orEmpty()
    }

    fun getInstrument(symbol: String): Instrument? {
        return _instruments.value.firstOrNull { it.symbol == symbol }
    }

    /** Generates a realistic 3-level simulated order book around current bid/ask. */
    fun buildDepth(inst: Instrument): Pair<List<DepthLevel>, List<DepthLevel>> {
        val step = (inst.spread.coerceAtLeast(0.05) * 0.8).coerceAtLeast(0.05)
        val bidQtys = listOf(140, 320, 580).map { it + ((_tickCount.value * 17 + inst.symbol.hashCode()) % 120).toInt().let(::abs) }
        val askQtys = listOf(120, 290, 510).map { it + ((_tickCount.value * 13 + inst.symbol.hashCode()) % 110).toInt().let(::abs) }
        val maxQty = max(bidQtys.maxOrNull() ?: 1, askQtys.maxOrNull() ?: 1).toFloat()

        val bids = (0..2).map { i ->
            DepthLevel(
                price = round2((inst.bid - i * step).coerceAtLeast(0.05)),
                quantity = bidQtys[i],
                ratio = (bidQtys[i] / maxQty).coerceIn(0.15f, 1f)
            )
        }
        val asks = (0..2).map { i ->
            DepthLevel(
                price = round2(inst.ask + i * step),
                quantity = askQtys[i],
                ratio = (askQtys[i] / maxQty).coerceIn(0.15f, 1f)
            )
        }
        return bids to asks
    }

    private fun computeHalfSpread(price: Double, isIndex: Boolean): Double {
        if (isIndex) return 0.0
        return (price * 0.00025).coerceIn(0.05, 2.50)
    }

    private fun gaussian(): Double {
        // Simple Box-Muller approximation via Central Limit Theorem (fast & zero NaN risk)
        var sum = 0.0
        repeat(6) { sum += random.nextDouble(-1.0, 1.0) }
        return sum / 2.2
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
