package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ChartMode
import com.example.data.model.DepthLevel
import com.example.data.model.InrFormatter
import com.example.data.model.MarketSpeed
import com.example.data.model.OrderSide
import com.example.data.model.Timeframe
import com.example.ui.components.ChangeBadge
import com.example.ui.components.QuickPillButton
import com.example.ui.components.SimLiveBadge
import com.example.ui.components.TradingChartCard
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.TradeLabThemeTokens
import com.example.ui.viewmodel.TradingUiState

@Composable
fun TradeScreen(
    state: TradingUiState,
    onBack: () -> Unit,
    onSelectSymbol: (String) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onToggleChartMode: () -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onSpeedSelect: (MarketSpeed) -> Unit,
    onTriggerShock: (Int, String) -> Unit,
    onOpenOrder: (String, OrderSide) -> Unit,
    onClosePosition: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val tc = TradeLabThemeTokens.tradingColors
    val inst = state.activeInstrument ?: return
    val isWatched = inst.symbol in state.watchlistSymbols
    val holding = state.activeHolding
    var showStockPicker by remember { mutableStateOf(false) }

    val priceFlashColor by animateColorAsState(
        targetValue = when (inst.lastTickDirection) {
            1 -> tc.gain
            -1 -> tc.loss
            else -> MaterialTheme.colorScheme.onBackground
        },
        animationSpec = tween(260),
        label = "trade_price_flash"
    )

    Column(modifier = modifier.fillMaxSize()) {
        // Scrollable Workstation Content
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            // Top Bar with Stock Switcher
            item(key = "trade_topbar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("trade_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showStockPicker = true }
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                                    .testTag("stock_switcher_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = inst.symbol,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = "Switch stock",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${inst.exchange} • ${inst.sector}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showStockPicker,
                                onDismissRequest = { showStockPicker = false }
                            ) {
                                state.allStocks.forEach { item ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = item.symbol,
                                                    fontWeight = if (item.symbol == inst.symbol) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (item.symbol == inst.symbol) tc.accent else MaterialTheme.colorScheme.onSurface
                                                )
                                                Spacer(Modifier.width(18.dp))
                                                Text(
                                                    text = "₹${InrFormatter.formatPrice(item.currentPrice)}",
                                                    style = MonoPriceStyle.copy(fontSize = 12.sp)
                                                )
                                            }
                                        },
                                        onClick = {
                                            onSelectSymbol(item.symbol)
                                            showStockPicker = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SimLiveBadge(speed = state.speed)
                        IconButton(
                            onClick = { onToggleWatchlist(inst.symbol) },
                            modifier = Modifier.testTag("trade_watchlist_button")
                        ) {
                            Icon(
                                imageVector = if (isWatched) Icons.Default.Star else Icons.Outlined.StarOutline,
                                contentDescription = stringResource(R.string.cd_toggle_watchlist),
                                tint = if (isWatched) tc.simBadge else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Live Price Header
            item(key = "price_header") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = InrFormatter.formatAmount(inst.currentPrice),
                                style = MonoPriceStyle.copy(
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = priceFlashColor
                                ),
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = InrFormatter.formatAmount(inst.priceChange, showPlus = true),
                                    style = MonoPriceStyle.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (inst.isPositive) tc.gain else tc.loss
                                    )
                                )
                                ChangeBadge(percent = inst.priceChangePct)
                                Text(
                                    text = "Today",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Chart Mode Toggle Button
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
                        ) {
                            IconButton(
                                onClick = onToggleChartMode,
                                modifier = Modifier.testTag("chart_mode_toggle")
                            ) {
                                Icon(
                                    imageVector = if (state.chartMode == ChartMode.CANDLE) {
                                        Icons.AutoMirrored.Filled.ShowChart
                                    } else {
                                        Icons.Default.CandlestickChart
                                    },
                                    contentDescription = "Toggle candlestick or line chart",
                                    tint = tc.accent
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Timeframe Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Timeframe.entries.forEach { tf ->
                            QuickPillButton(
                                text = tf.label,
                                selected = state.selectedTimeframe == tf,
                                onClick = { onSelectTimeframe(tf) },
                                accentColor = tc.accent,
                                modifier = Modifier.weight(1f),
                                testTag = "tf_${tf.name.lowercase()}"
                            )
                        }
                    }
                }
            }

            // Interactive Chart
            item(key = "main_chart") {
                TradingChartCard(
                    candles = state.activeCandles,
                    currentPrice = inst.currentPrice,
                    chartMode = state.chartMode,
                    avgEntryPrice = holding?.entity?.avgPrice,
                    pendingLimits = state.activePendingLimitPrices,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(12.dp))
            }

            // Practice Simulation Controls Bar
            item(key = "sim_controls") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PRACTICE SIMULATOR CONTROLS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = tc.simBadge,
                                    letterSpacing = 0.6.sp
                                )
                            )
                            Text(
                                text = "Speed: ${state.speed.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Pause / Play
                            val isPaused = state.speed == MarketSpeed.PAUSED
                            SmallSimControlChip(
                                label = if (isPaused) "Play" else "Pause",
                                icon = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                color = tc.accent,
                                selected = isPaused,
                                onClick = {
                                    onSpeedSelect(if (isPaused) MarketSpeed.NORMAL else MarketSpeed.PAUSED)
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "sim_pause_play"
                            )
                            // Turbo 5x
                            val isTurbo = state.speed == MarketSpeed.TURBO
                            SmallSimControlChip(
                                label = "5x",
                                icon = Icons.Default.FastForward,
                                color = tc.simBadge,
                                selected = isTurbo,
                                onClick = {
                                    onSpeedSelect(if (isTurbo) MarketSpeed.NORMAL else MarketSpeed.TURBO)
                                },
                                modifier = Modifier.weight(0.9f),
                                testTag = "sim_turbo"
                            )
                            // Rally Shock
                            SmallSimControlChip(
                                label = "Rally",
                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                color = tc.gain,
                                selected = false,
                                onClick = { onTriggerShock(1, inst.symbol) },
                                modifier = Modifier.weight(1f),
                                testTag = "sim_rally_shock"
                            )
                            // Dip Shock
                            SmallSimControlChip(
                                label = "Dip",
                                icon = Icons.AutoMirrored.Filled.TrendingDown,
                                color = tc.loss,
                                selected = false,
                                onClick = { onTriggerShock(-1, inst.symbol) },
                                modifier = Modifier.weight(1f),
                                testTag = "sim_dip_shock"
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Open Position Card (if held)
            if (holding != null) {
                item(key = "active_position") {
                    val posPositive = holding.unrealizedPnl >= 0
                    val posColor = if (posPositive) tc.gain else tc.loss
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = if (posPositive) tc.gainContainer else tc.lossContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, posColor.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "YOUR POSITION • ${holding.entity.quantity} SHARES",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = posColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                OutlinedButton(
                                    onClick = { onClosePosition(inst.symbol) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, posColor),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("square_off_button")
                                ) {
                                    Text(
                                        text = "Square Off",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = posColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatMiniCol("Avg Price", InrFormatter.formatAmount(holding.entity.avgPrice))
                                StatMiniCol("Value", InrFormatter.formatAmount(holding.marketValue))
                                StatMiniCol(
                                    "Unrealized P&L",
                                    "${InrFormatter.formatAmount(holding.unrealizedPnl, showPlus = true)} (${InrFormatter.formatPercent(holding.unrealizedPnlPct)})",
                                    valueColor = posColor
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            // Day Stats Row
            item(key = "ohlc_stats") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMiniCol("Open", InrFormatter.formatPrice(inst.openPrice))
                        StatMiniCol("High", InrFormatter.formatPrice(inst.highPrice), tc.gain)
                        StatMiniCol("Low", InrFormatter.formatPrice(inst.lowPrice), tc.loss)
                        StatMiniCol("Prev Close", InrFormatter.formatPrice(inst.prevClose))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Simulated 3-level Market Depth (Bids vs Asks)
            item(key = "market_depth") {
                MarketDepthCard(
                    bids = state.bids,
                    asks = state.asks,
                    spread = inst.spread,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Sticky Bottom BUY / SELL Action Dock
        HorizontalDivider(color = tc.cardBorder)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { onOpenOrder(inst.symbol, OrderSide.BUY) },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("trade_buy_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tc.gain)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "BUY",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = Color(0xFF03211A),
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Ask ₹${InrFormatter.formatPrice(inst.ask)}",
                            style = MonoPriceStyle.copy(
                                fontSize = 10.sp,
                                color = Color(0xFF05382B)
                            )
                        )
                    }
                }

                Button(
                    onClick = { onOpenOrder(inst.symbol, OrderSide.SELL) },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("trade_sell_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tc.loss)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "SELL",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Bid ₹${InrFormatter.formatPrice(inst.bid)}",
                            style = MonoPriceStyle.copy(
                                fontSize = 10.sp,
                                color = Color(0xFFFFE4E9)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallSimControlChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val tc = TradeLabThemeTokens.tradingColors
    val bg = if (selected) color.copy(alpha = 0.22f) else tc.surfaceHigh
    val border = if (selected) color else tc.cardBorder
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) color else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun StatMiniCol(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp
            )
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MonoPriceStyle.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = valueColor
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun MarketDepthCard(
    bids: List<DepthLevel>,
    asks: List<DepthLevel>,
    spread: Double,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "MARKET DEPTH (SIMULATED)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.5.sp
                    )
                )
                Text(
                    text = "Spread ₹${InrFormatter.formatPrice(spread)}",
                    style = MonoPriceStyle.copy(
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Bids Column
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    bids.forEach { lvl ->
                        DepthBarRow(lvl = lvl, isBid = true)
                    }
                }
                // Asks Column
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    asks.forEach { lvl ->
                        DepthBarRow(lvl = lvl, isBid = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun DepthBarRow(lvl: DepthLevel, isBid: Boolean) {
    val tc = TradeLabThemeTokens.tradingColors
    val barColor = if (isBid) tc.gain else tc.loss
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(tc.surfaceHigh)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(lvl.ratio)
                .height(24.dp)
                .align(if (isBid) Alignment.CenterEnd else Alignment.CenterStart)
                .background(barColor.copy(alpha = 0.22f))
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isBid) lvl.quantity.toString() else InrFormatter.formatPrice(lvl.price),
                style = MonoPriceStyle.copy(
                    fontSize = 10.sp,
                    color = if (isBid) MaterialTheme.colorScheme.onSurface else barColor,
                    fontWeight = if (isBid) FontWeight.Normal else FontWeight.SemiBold
                )
            )
            Text(
                text = if (isBid) InrFormatter.formatPrice(lvl.price) else lvl.quantity.toString(),
                style = MonoPriceStyle.copy(
                    fontSize = 10.sp,
                    color = if (isBid) barColor else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (isBid) FontWeight.SemiBold else FontWeight.Normal
                )
            )
        }
    }
}
