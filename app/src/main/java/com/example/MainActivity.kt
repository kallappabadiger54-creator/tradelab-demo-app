package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.db.TradingDatabase
import com.example.data.engine.MarketSimulatorEngine
import com.example.data.model.OrderSide
import com.example.data.repository.TradeFeedback
import com.example.data.repository.TradingRepository
import com.example.ui.components.OrderBottomSheet
import com.example.ui.screens.MarketsScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.PortfolioScreen
import com.example.ui.screens.TradeScreen
import com.example.ui.theme.TradeLabTheme
import com.example.ui.theme.TradeLabThemeTokens
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.TradingViewModel

object AppContainer {
    @Volatile
    private var repository: TradingRepository? = null

    fun getRepository(context: Context): TradingRepository {
        return repository ?: synchronized(this) {
            repository ?: run {
                val db = TradingDatabase.getInstance(context.applicationContext)
                val engine = MarketSimulatorEngine()
                TradingRepository(db.tradingDao(), engine).also { repository = it }
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = AppContainer.getRepository(applicationContext)

        setContent {
            val vm: TradingViewModel = viewModel(factory = TradingViewModel.Factory(repository))
            val state by vm.uiState.collectAsStateWithLifecycle()

            TradeLabTheme(darkTheme = state.isDarkTheme) {
                TradeLabApp(viewModel = vm)
            }
        }
    }
}

private data class NavItemSpec(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavItemSpec(
        tab = AppTab.MARKETS,
        labelRes = R.string.nav_markets,
        selectedIcon = Icons.Filled.ShowChart,
        unselectedIcon = Icons.Outlined.ShowChart,
        testTag = "nav_markets"
    ),
    NavItemSpec(
        tab = AppTab.TRADE,
        labelRes = R.string.nav_trade,
        selectedIcon = Icons.Filled.CandlestickChart,
        unselectedIcon = Icons.Outlined.CandlestickChart,
        testTag = "nav_trade"
    ),
    NavItemSpec(
        tab = AppTab.PORTFOLIO,
        labelRes = R.string.nav_portfolio,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_portfolio"
    ),
    NavItemSpec(
        tab = AppTab.ORDERS,
        labelRes = R.string.nav_orders,
        selectedIcon = Icons.AutoMirrored.Filled.ReceiptLong,
        unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
        testTag = "nav_orders"
    )
)

@Composable
fun TradeLabApp(viewModel: TradingViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tc = TradeLabThemeTokens.tradingColors
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                is TradeFeedback.Success -> event.message
                is TradeFeedback.LimitFilled -> "⚡ ${event.message}"
                is TradeFeedback.Error -> event.message
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = state.activeTab == item.tab
                            val label = stringResource(item.labelRes)
                            val showBadge = item.tab == AppTab.ORDERS && state.pendingOrders.isNotEmpty()
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (showBadge) {
                                                Badge(containerColor = tc.simBadge) {
                                                    Text(
                                                        text = state.pendingOrders.size.toString(),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = tc.gain,
                                    selectedTextColor = tc.gain,
                                    indicatorColor = tc.gainContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = state.activeTab == item.tab
                            val label = stringResource(item.labelRes)
                            val showBadge = item.tab == AppTab.ORDERS && state.pendingOrders.isNotEmpty()
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (showBadge) {
                                                Badge(containerColor = tc.simBadge) {
                                                    Text(state.pendingOrders.size.toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = { Text(label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = tc.gain,
                                    selectedTextColor = tc.gain,
                                    indicatorColor = tc.gainContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Crossfade(
                        targetState = state.activeTab,
                        animationSpec = tween(180),
                        label = "tab_crossfade",
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = if (useRail) 820.dp else 640.dp)
                    ) { tab ->
                        when (tab) {
                            AppTab.MARKETS -> MarketsScreen(
                                state = state,
                                onStockClick = viewModel::openStockInTerminal,
                                onToggleWatchlist = viewModel::toggleWatchlist,
                                onSearchChange = viewModel::updateSearchQuery,
                                onFilterSelect = viewModel::selectFilter,
                                onSpeedSelect = viewModel::setMarketSpeed,
                                onRegimeSelect = viewModel::setMarketRegime,
                                onToggleTheme = viewModel::toggleTheme,
                                onOpenPortfolio = { viewModel.selectTab(AppTab.PORTFOLIO) }
                            )

                            AppTab.TRADE -> TradeScreen(
                                state = state,
                                onBack = { viewModel.selectTab(AppTab.MARKETS) },
                                onSelectSymbol = viewModel::selectSymbol,
                                onSelectTimeframe = viewModel::selectTimeframe,
                                onToggleChartMode = viewModel::toggleChartMode,
                                onToggleWatchlist = viewModel::toggleWatchlist,
                                onSpeedSelect = viewModel::setMarketSpeed,
                                onTriggerShock = viewModel::triggerShock,
                                onOpenOrder = viewModel::openOrderSheet,
                                onClosePosition = viewModel::closePosition
                            )

                            AppTab.PORTFOLIO -> PortfolioScreen(
                                state = state,
                                onExploreMarkets = { viewModel.selectTab(AppTab.MARKETS) },
                                onOpenStock = viewModel::openStockInTerminal,
                                onBuyMore = { sym -> viewModel.openOrderSheet(sym, OrderSide.BUY) },
                                onSquareOff = viewModel::closePosition,
                                onRequestReset = { viewModel.setResetDialogVisible(true) },
                                onDismissReset = { viewModel.setResetDialogVisible(false) },
                                onConfirmReset = viewModel::confirmResetAccount
                            )

                            AppTab.ORDERS -> OrdersScreen(
                                state = state,
                                onCancelOrder = viewModel::cancelOrder,
                                onOpenStock = viewModel::openStockInTerminal,
                                onExploreMarkets = { viewModel.selectTab(AppTab.MARKETS) }
                            )
                        }
                    }
                }
            }
        }

        // Order Ticket Modal Sheet
        val orderInst = state.allStocks.firstOrNull { it.symbol == state.orderSheet.symbol }
        val heldQty = state.holdings.firstOrNull { it.entity.symbol == state.orderSheet.symbol }?.entity?.quantity ?: 0
        val pendingSellQty = state.pendingOrders
            .filter { it.symbol == state.orderSheet.symbol && it.side == OrderSide.SELL.name }
            .sumOf { it.quantity }

        OrderBottomSheet(
            sheetState = state.orderSheet,
            instrument = orderInst,
            availableCash = state.availableCash,
            heldQuantity = heldQty,
            pendingSellQty = pendingSellQty,
            onDismiss = viewModel::dismissOrderSheet,
            onSideChange = viewModel::updateOrderSide,
            onTypeChange = viewModel::updateOrderType,
            onQuantityChange = viewModel::updateOrderQuantity,
            onLimitPriceChange = viewModel::updateOrderLimitPrice,
            onSubmit = viewModel::submitOrder
        )
    }
}
