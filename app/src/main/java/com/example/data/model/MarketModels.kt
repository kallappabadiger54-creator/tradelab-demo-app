package com.example.data.model

import androidx.compose.runtime.Immutable
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class OrderSide { BUY, SELL }

enum class OrderType { MARKET, LIMIT }

enum class OrderStatus { PENDING, EXECUTED, CANCELLED }

enum class Timeframe(val label: String, val candleStepMs: Long, val volatilityScale: Double) {
    M1("1m", 60_000L, 0.35),
    M5("5m", 300_000L, 0.65),
    M15("15m", 900_000L, 1.0),
    H1("1H", 3_600_000L, 1.6),
    D1("1D", 86_400_000L, 2.5)
}

enum class ChartMode { CANDLE, LINE }

enum class MarketSpeed(val label: String, val intervalMs: Long) {
    PAUSED("Paused", 0L),
    NORMAL("1x", 1_400L),
    FAST("2.5x", 650L),
    TURBO("5x", 320L)
}

enum class MarketRegime(val label: String, val driftBias: Double, val volMultiplier: Double) {
    BALANCED("Balanced", 0.0, 1.0),
    BULL_RALLY("Bullish", 0.00055, 1.25),
    BEAR_DIP("Bearish", -0.00055, 1.3),
    HIGH_VOL("Volatile", 0.0, 2.2)
}

@Immutable
data class Candle(
    val timestamp: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long
) {
    val isBullish: Boolean get() = close >= open
}

@Immutable
data class DepthLevel(
    val price: Double,
    val quantity: Int,
    val ratio: Float
)

@Immutable
data class Instrument(
    val symbol: String,
    val name: String,
    val exchange: String,
    val sector: String,
    val isIndex: Boolean,
    val basePrice: Double,
    val currentPrice: Double,
    val openPrice: Double,
    val highPrice: Double,
    val lowPrice: Double,
    val prevClose: Double,
    val volume: Long,
    val volatility: Double,
    val bid: Double,
    val ask: Double,
    val sparkline: List<Double>,
    val lastTickDirection: Int = 0 // 1 up, -1 down, 0 flat
) {
    val priceChange: Double get() = currentPrice - prevClose
    val priceChangePct: Double get() = if (prevClose > 0) (priceChange / prevClose) * 100.0 else 0.0
    val isPositive: Boolean get() = priceChange >= 0.0
    val spread: Double get() = (ask - bid).coerceAtLeast(0.0)
}

object InrFormatter {
    private val indianSymbols = DecimalFormatSymbols(Locale.ENGLISH)

    /** Formats a number using the Indian numbering system: 1,00,000.00 */
    fun formatAmount(amount: Double, showDecimals: Boolean = true, showPlus: Boolean = false): String {
        val sign = when {
            amount < -0.004 -> "-"
            showPlus && amount > 0.004 -> "+"
            else -> ""
        }
        val absValue = abs(amount)
        val whole = absValue.toLong()
        val fracPart = ((absValue - whole) * 100.0 + 0.5).toInt().coerceIn(0, 99)
        val groupedWhole = groupIndianDigits(whole)
        return if (showDecimals) {
            val decStr = fracPart.toString().padStart(2, '0')
            "$sign₹$groupedWhole.$decStr"
        } else {
            "$sign₹$groupedWhole"
        }
    }

    fun formatCompact(amount: Double): String {
        val sign = if (amount < 0) "-" else ""
        val absValue = abs(amount)
        return when {
            absValue >= 10_000_000 -> "$sign₹${trim2(absValue / 10_000_000)}Cr"
            absValue >= 100_000 -> "$sign₹${trim2(absValue / 100_000)}L"
            absValue >= 1_000 -> "$sign₹${trim2(absValue / 1_000)}K"
            else -> "$sign₹${trim2(absValue)}"
        }
    }

    fun formatPrice(price: Double): String {
        return "${groupIndianDigits(price.toLong())}.${(((abs(price - price.toLong())) * 100.0) + 0.5).toInt().coerceIn(0, 99).toString().padStart(2, '0')}"
    }

    fun formatPercent(pct: Double, showPlus: Boolean = true): String {
        val sign = when {
            pct < -0.001 -> "-"
            showPlus -> "+"
            else -> ""
        }
        return "$sign${DecimalFormat("0.00", indianSymbols).format(abs(pct))}%"
    }

    fun formatVolume(vol: Long): String {
        return when {
            vol >= 10_000_000 -> "${trim2(vol / 10_000_000.0)}Cr"
            vol >= 100_000 -> "${trim2(vol / 100_000.0)}L"
            vol >= 1_000 -> "${trim1(vol / 1_000.0)}K"
            else -> vol.toString()
        }
    }

    fun formatTimestamp(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM • HH:mm:ss", Locale.ENGLISH)
        return sdf.format(Date(timestamp))
    }

    fun formatTimeShort(timestamp: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.ENGLISH)
        return sdf.format(Date(timestamp))
    }

    private fun groupIndianDigits(value: Long): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val remaining = str.dropLast(3)
        val groups = mutableListOf<String>()
        var i = remaining.length
        while (i > 0) {
            val start = (i - 2).coerceAtLeast(0)
            groups.add(remaining.substring(start, i))
            i = start
        }
        return groups.reversed().joinToString(",") + "," + lastThree
    }

    private fun trim2(v: Double): String = DecimalFormat("0.00", indianSymbols).format(v)
    private fun trim1(v: Double): String = DecimalFormat("0.0", indianSymbols).format(v)
}

const val DEFAULT_DEMO_BALANCE = 100_000.0
