package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.AccountEntity
import com.example.data.db.HoldingEntity
import com.example.data.db.OrderEntity
import com.example.data.model.Candle
import com.example.data.model.ChartMode
import com.example.data.model.DEFAULT_DEMO_BALANCE
import com.example.data.model.DepthLevel
import com.example.data.model.Instrument
import com.example.data.model.MarketRegime
import com.example.data.model.MarketSpeed
import com.example.data.model.OrderSide
import com.example.data.model.OrderStatus
import com.example.data.model.OrderType
import com.example.data.model.Timeframe
import com.example.data.repository.TradeFeedback
import com.example.data.repository.TradingRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab { MARKETS, TRADE, PORTFOLIO, ORDERS }

enum class MarketFilter(val label: String) {
    ALL("All"),
    WATCHLIST("Watchlist"),
    GAINERS("Gainers"),
    LOSERS("Losers"),
    BANKING("Banking"),
    IT("IT"),
    AUTO("Auto"),
    FMCG("FMCG")
}

@Immutable
data class HoldingDisplay(
    val entity: HoldingEntity,
    val instrument: Instrument,
    val marketValue: Double,
    val investedValue: Double,
    val unrealizedPnl: Double,
    val unrealizedPnlPct: Double
)

@Immutable
data class OrderSheetState(
    val isVisible: Boolean = false,
    val symbol: String = "RELIANCE",
    val side: OrderSide = OrderSide.BUY,
    val orderType: OrderType = OrderType.MARKET,
    val quantityText: String = "5",
    val limitPriceText: String = "",
    val errorMessage: String? = null
)

@Immutable
data class TradingUiState(
    val isDarkTheme: Boolean = true,
    val activeTab: AppTab = AppTab.MARKETS,
    val searchQuery: String = "",
    val marketFilter: MarketFilter = MarketFilter.ALL,
    val selectedSymbol: String = "RELIANCE",
    val selectedTimeframe: Timeframe = Timeframe.M5,
    val chartMode: ChartMode = ChartMode.CANDLE,
    val speed: MarketSpeed = MarketSpeed.NORMAL,
    val regime: MarketRegime = MarketRegime.BALANCED,
    val indices: List<Instrument> = emptyList(),
    val allStocks: List<Instrument> = emptyList(),
    val filteredStocks: List<Instrument> = emptyList(),
    val watchlistSymbols: Set<String> = emptySet(),
    val activeInstrument: Instrument? = null,
    val activeCandles: List<Candle> = emptyList(),
    val bids: List<DepthLevel> = emptyList(),
    val asks: List<DepthLevel> = emptyList(),
    val account: AccountEntity = AccountEntity(),
    val holdings: List<HoldingDisplay> = emptyList(),
    val pendingOrders: List<OrderEntity> = emptyList(),
    val historyOrders: List<OrderEntity> = emptyList(),
    val reservedBuyMargin: Double = 0.0,
    val investedValue: Double = 0.0,
    val currentHoldingsValue: Double = 0.0,
    val unrealizedPnl: Double = 0.0,
    val netWorth: Double = DEFAULT_DEMO_BALANCE,
    val totalPnl: Double = 0.0,
    val totalPnlPct: Double = 0.0,
    val availableCash: Double = DEFAULT_DEMO_BALANCE,
    val sellTradesCount: Int = 0,
    val winRatePct: Double = 0.0,
    val orderSheet: OrderSheetState = OrderSheetState(),
    val showResetDialog: Boolean = false
) {
    val activeHolding: HoldingDisplay?
        get() = holdings.firstOrNull { it.entity.symbol == selectedSymbol }

    val activePendingLimitPrices: List<Pair<OrderSide, Double>>
        get() = pendingOrders
            .filter { it.symbol == selectedSymbol }
            .map { OrderSide.valueOf(it.side) to it.price }
}

private data class LocalUiPrefs(
    val activeTab: AppTab = AppTab.MARKETS,
    val searchQuery: String = "",
    val marketFilter: MarketFilter = MarketFilter.ALL,
    val selectedSymbol: String = "RELIANCE",
    val selectedTimeframe: Timeframe = Timeframe.M5,
    val chartMode: ChartMode = ChartMode.CANDLE,
    val orderSheet: OrderSheetState = OrderSheetState(),
    val showResetDialog: Boolean = false
)

class TradingViewModel(private val repository: TradingRepository) : ViewModel() {

    private val prefs = MutableStateFlow(LocalUiPrefs())

    private val _events = MutableSharedFlow<TradeFeedback>(extraBufferCapacity = 16)
    val events: SharedFlow<TradeFeedback> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.feedback.collect { fb ->
                _events.emit(fb)
            }
        }
    }

    private val dbCombined = combine(
        repository.account,
        repository.holdings,
        repository.orders,
        repository.watchlist
    ) { account, holdings, orders, watchlist ->
        DbSnapshot(
            account = account ?: AccountEntity(),
            holdings = holdings,
            orders = orders,
            watchlist = watchlist.map { it.symbol }.toSet()
        )
    }

    private val marketCombined = combine(
        repository.engine.instruments,
        repository.engine.activeChartCandles,
        repository.engine.speed,
        repository.engine.regime
    ) { instruments, candles, speed, regime ->
        MarketSnapshot(
            instruments = instruments,
            candles = candles,
            speed = speed,
            regime = regime
        )
    }

    val uiState: StateFlow<TradingUiState> = combine(
        dbCombined,
        marketCombined,
        prefs
    ) { db, market, local ->
        val instMap = market.instruments.associateBy { it.symbol }
        val indices = market.instruments.filter { it.isIndex }
        val allStocks = market.instruments.filter { !it.isIndex }

        val query = local.searchQuery.trim().lowercase()
        val filtered = allStocks.filter { inst ->
            val matchesQuery = query.isEmpty() ||
                inst.symbol.lowercase().contains(query) ||
                inst.name.lowercase().contains(query) ||
                inst.sector.lowercase().contains(query)
            val matchesFilter = when (local.marketFilter) {
                MarketFilter.ALL -> true
                MarketFilter.WATCHLIST -> inst.symbol in db.watchlist
                MarketFilter.GAINERS -> inst.priceChangePct > 0
                MarketFilter.LOSERS -> inst.priceChangePct < 0
                MarketFilter.BANKING -> inst.sector.equals("Banking", true) || inst.sector.equals("Finance", true)
                MarketFilter.IT -> inst.sector.equals("IT", true) || inst.sector.equals("Tech", true)
                MarketFilter.AUTO -> inst.sector.equals("Auto", true)
                MarketFilter.FMCG -> inst.sector.equals("FMCG", true) || inst.sector.equals("Pharma", true)
            }
            matchesQuery && matchesFilter
        }.let { list ->
            when (local.marketFilter) {
                MarketFilter.GAINERS -> list.sortedByDescending { it.priceChangePct }
                MarketFilter.LOSERS -> list.sortedBy { it.priceChangePct }
                else -> list
            }
        }

        val holdingDisplays = db.holdings.mapNotNull { h ->
            val inst = instMap[h.symbol] ?: return@mapNotNull null
            val mktValue = inst.currentPrice * h.quantity
            val invValue = h.avgPrice * h.quantity
            val uPnl = mktValue - invValue
            val uPnlPct = if (invValue > 0) (uPnl / invValue) * 100.0 else 0.0
            HoldingDisplay(
                entity = h,
                instrument = inst,
                marketValue = mktValue,
                investedValue = invValue,
                unrealizedPnl = uPnl,
                unrealizedPnlPct = uPnlPct
            )
        }

        val pendingOrders = db.orders.filter { it.status == OrderStatus.PENDING.name }
        val historyOrders = db.orders.filter { it.status != OrderStatus.PENDING.name }

        val reservedMargin = pendingOrders
            .filter { it.side == OrderSide.BUY.name }
            .sumOf { it.price * it.quantity }

        val investedVal = holdingDisplays.sumOf { it.investedValue }
        val holdingsVal = holdingDisplays.sumOf { it.marketValue }
        val unrealizedPnl = holdingDisplays.sumOf { it.unrealizedPnl }
        val netWorth = db.account.demoBalance + holdingsVal
        val totalPnl = netWorth - db.account.startingCapital
        val totalPnlPct = if (db.account.startingCapital > 0) {
            (totalPnl / db.account.startingCapital) * 100.0
        } else 0.0
        val availableCash = (db.account.demoBalance - reservedMargin).coerceAtLeast(0.0)

        val closedSellTrades = historyOrders.count {
            it.side == OrderSide.SELL.name && it.status == OrderStatus.EXECUTED.name
        }
        val winRate = if (closedSellTrades > 0) {
            (db.account.winningTrades.toDouble() / closedSellTrades) * 100.0
        } else 0.0

        val activeInst = instMap[local.selectedSymbol] ?: allStocks.firstOrNull()
        val candles = activeInst?.let { market.candles[it.symbol to local.selectedTimeframe] }.orEmpty()
        val (bids, asks) = activeInst?.let { repository.engine.buildDepth(it) } ?: (emptyList<DepthLevel>() to emptyList())

        TradingUiState(
            isDarkTheme = db.account.isDarkTheme,
            activeTab = local.activeTab,
            searchQuery = local.searchQuery,
            marketFilter = local.marketFilter,
            selectedSymbol = activeInst?.symbol ?: local.selectedSymbol,
            selectedTimeframe = local.selectedTimeframe,
            chartMode = local.chartMode,
            speed = market.speed,
            regime = market.regime,
            indices = indices,
            allStocks = allStocks,
            filteredStocks = filtered,
            watchlistSymbols = db.watchlist,
            activeInstrument = activeInst,
            activeCandles = candles,
            bids = bids,
            asks = asks,
            account = db.account,
            holdings = holdingDisplays,
            pendingOrders = pendingOrders,
            historyOrders = historyOrders,
            reservedBuyMargin = reservedMargin,
            investedValue = investedVal,
            currentHoldingsValue = holdingsVal,
            unrealizedPnl = unrealizedPnl,
            netWorth = netWorth,
            totalPnl = totalPnl,
            totalPnlPct = totalPnlPct,
            availableCash = availableCash,
            sellTradesCount = closedSellTrades,
            winRatePct = winRate,
            orderSheet = local.orderSheet,
            showResetDialog = local.showResetDialog
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TradingUiState()
    )

    private data class DbSnapshot(
        val account: AccountEntity,
        val holdings: List<HoldingEntity>,
        val orders: List<OrderEntity>,
        val watchlist: Set<String>
    )

    private data class MarketSnapshot(
        val instruments: List<Instrument>,
        val candles: Map<Pair<String, Timeframe>, List<Candle>>,
        val speed: MarketSpeed,
        val regime: MarketRegime
    )

    fun selectTab(tab: AppTab) {
        prefs.value = prefs.value.copy(activeTab = tab)
    }

    fun openStockInTerminal(symbol: String) {
        prefs.value = prefs.value.copy(
            selectedSymbol = symbol,
            activeTab = AppTab.TRADE
        )
    }

    fun selectSymbol(symbol: String) {
        prefs.value = prefs.value.copy(selectedSymbol = symbol)
    }

    fun updateSearchQuery(query: String) {
        prefs.value = prefs.value.copy(searchQuery = query)
    }

    fun selectFilter(filter: MarketFilter) {
        prefs.value = prefs.value.copy(marketFilter = filter)
    }

    fun selectTimeframe(timeframe: Timeframe) {
        prefs.value = prefs.value.copy(selectedTimeframe = timeframe)
    }

    fun toggleChartMode() {
        val next = if (prefs.value.chartMode == ChartMode.CANDLE) ChartMode.LINE else ChartMode.CANDLE
        prefs.value = prefs.value.copy(chartMode = next)
    }

    fun setMarketSpeed(speed: MarketSpeed) {
        repository.engine.setSpeed(speed)
    }

    fun setMarketRegime(regime: MarketRegime) {
        repository.engine.setRegime(regime)
    }

    fun triggerShock(direction: Int, targetSymbol: String? = null) {
        repository.engine.injectMarketShock(direction, targetSymbol)
        val label = if (direction >= 0) "Bullish rally surge triggered!" else "Market dip pullback triggered!"
        _events.tryEmit(TradeFeedback.Success(label))
    }

    fun toggleWatchlist(symbol: String) {
        viewModelScope.launch { repository.toggleWatchlist(symbol) }
    }

    fun toggleTheme() {
        viewModelScope.launch { repository.toggleTheme() }
    }

    fun openOrderSheet(symbol: String, side: OrderSide) {
        val inst = repository.engine.getInstrument(symbol)
        val defaultPrice = inst?.let {
            String.format(java.util.Locale.ENGLISH, "%.2f", if (side == OrderSide.BUY) it.bid else it.ask)
        }.orEmpty()
        prefs.value = prefs.value.copy(
            selectedSymbol = symbol,
            orderSheet = OrderSheetState(
                isVisible = true,
                symbol = symbol,
                side = side,
                orderType = OrderType.MARKET,
                quantityText = if (side == OrderSide.SELL) {
                    val held = uiState.value.holdings.firstOrNull { it.entity.symbol == symbol }?.entity?.quantity ?: 1
                    held.coerceAtLeast(1).toString()
                } else {
                    "5"
                },
                limitPriceText = defaultPrice,
                errorMessage = null
            )
        )
    }

    fun dismissOrderSheet() {
        prefs.value = prefs.value.copy(orderSheet = prefs.value.orderSheet.copy(isVisible = false, errorMessage = null))
    }

    fun updateOrderSide(side: OrderSide) {
        val sheet = prefs.value.orderSheet
        val inst = repository.engine.getInstrument(sheet.symbol)
        val newLimit = inst?.let {
            String.format(java.util.Locale.ENGLISH, "%.2f", if (side == OrderSide.BUY) it.bid else it.ask)
        } ?: sheet.limitPriceText
        prefs.value = prefs.value.copy(
            orderSheet = sheet.copy(side = side, limitPriceText = newLimit, errorMessage = null)
        )
    }

    fun updateOrderType(type: OrderType) {
        prefs.value = prefs.value.copy(
            orderSheet = prefs.value.orderSheet.copy(orderType = type, errorMessage = null)
        )
    }

    fun updateOrderQuantity(qtyText: String) {
        val cleaned = qtyText.filter { it.isDigit() }.take(6)
        prefs.value = prefs.value.copy(
            orderSheet = prefs.value.orderSheet.copy(quantityText = cleaned, errorMessage = null)
        )
    }

    fun updateOrderLimitPrice(priceText: String) {
        val cleaned = priceText.filter { it.isDigit() || it == '.' }.take(10)
        prefs.value = prefs.value.copy(
            orderSheet = prefs.value.orderSheet.copy(limitPriceText = cleaned, errorMessage = null)
        )
    }

    fun submitOrder() {
        val sheet = prefs.value.orderSheet
        val qty = sheet.quantityText.toIntOrNull() ?: 0
        val limitPrice = if (sheet.orderType == OrderType.LIMIT) sheet.limitPriceText.toDoubleOrNull() else null
        viewModelScope.launch {
            val result = repository.placeOrder(
                symbol = sheet.symbol,
                side = sheet.side,
                orderType = sheet.orderType,
                quantity = qty,
                limitPrice = limitPrice
            )
            result.onSuccess {
                dismissOrderSheet()
            }.onFailure { err ->
                prefs.value = prefs.value.copy(
                    orderSheet = prefs.value.orderSheet.copy(
                        errorMessage = err.message ?: "Order could not be placed."
                    )
                )
            }
        }
    }

    fun closePosition(symbol: String) {
        viewModelScope.launch {
            repository.closePosition(symbol).onFailure { err ->
                _events.emit(TradeFeedback.Error(err.message ?: "Unable to square off."))
            }
        }
    }

    fun cancelOrder(orderId: Long) {
        viewModelScope.launch { repository.cancelOrder(orderId) }
    }

    fun setResetDialogVisible(visible: Boolean) {
        prefs.value = prefs.value.copy(showResetDialog = visible)
    }

    fun confirmResetAccount() {
        viewModelScope.launch {
            repository.resetDemoAccount()
            prefs.value = prefs.value.copy(showResetDialog = false)
        }
    }

    class Factory(private val repository: TradingRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TradingViewModel(repository) as T
        }
    }
}
