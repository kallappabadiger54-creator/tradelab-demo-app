package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.OrderEntity
import com.example.data.model.InrFormatter
import com.example.data.model.OrderSide
import com.example.data.model.OrderStatus
import com.example.ui.components.EmptyPortfolioIllustration
import com.example.ui.components.SimLiveBadge
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.TradeLabThemeTokens
import com.example.ui.viewmodel.TradingUiState
import kotlin.math.abs

@Composable
fun OrdersScreen(
    state: TradingUiState,
    onCancelOrder: (Long) -> Unit,
    onOpenStock: (String) -> Unit,
    onExploreMarkets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Pending, 1 = History
    val instMap = remember(state.allStocks) { state.allStocks.associateBy { it.symbol } }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Orders",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            SimLiveBadge(speed = state.speed)
        }

        // Segmented Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tc.surfaceHigh)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OrderSegmentTab(
                label = "Pending (${state.pendingOrders.size})",
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                modifier = Modifier.weight(1f),
                testTag = "orders_tab_pending"
            )
            OrderSegmentTab(
                label = "History (${state.historyOrders.size})",
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                modifier = Modifier.weight(1f),
                testTag = "orders_tab_history"
            )
        }

        Spacer(Modifier.height(12.dp))

        val list = if (selectedSubTab == 0) state.pendingOrders else state.historyOrders

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (list.isEmpty()) {
                item(key = "orders_empty") {
                    EmptyPortfolioIllustration(
                        title = if (selectedSubTab == 0) "No pending limit orders" else "No executed trades yet",
                        subtitle = if (selectedSubTab == 0) {
                            "Place a Limit Buy or Limit Sell in the Trade terminal and it will trigger automatically when the live price hits."
                        } else {
                            "All filled and cancelled practice trades with realized P&L appear here."
                        },
                        ctaLabel = "Open Markets",
                        onCtaClick = onExploreMarkets
                    )
                }
            } else {
                items(list, key = { it.id }) { order ->
                    val currentLtp = instMap[order.symbol]?.currentPrice
                    OrderCard(
                        order = order,
                        liveLtp = currentLtp,
                        onOpenStock = { onOpenStock(order.symbol) },
                        onCancel = { onCancelOrder(order.id) }
                    )
                }
            }
            item(key = "orders_pad") { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun OrderSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val bg = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .testTag(testTag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = fg,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        )
    }
}

@Composable
private fun OrderCard(
    order: OrderEntity,
    liveLtp: Double?,
    onOpenStock: () -> Unit,
    onCancel: () -> Unit
) {
    val tc = TradeLabThemeTokens.tradingColors
    val isBuy = order.side == OrderSide.BUY.name
    val sideColor = if (isBuy) tc.gain else tc.loss
    val sideBg = if (isBuy) tc.gainContainer else tc.lossContainer
    val isPending = order.status == OrderStatus.PENDING.name
    val isCancelled = order.status == OrderStatus.CANCELLED.name

    val statusColor = when (order.status) {
        OrderStatus.EXECUTED.name -> tc.gain
        OrderStatus.PENDING.name -> tc.simBadge
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenStock)
            .testTag("order_card_${order.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = sideBg
                    ) {
                        Text(
                            text = order.side,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            style = MonoPriceStyle.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = sideColor
                            )
                        )
                    }
                    Text(
                        text = order.symbol,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = order.orderType,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = order.status,
                    style = MonoPriceStyle.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Qty × Price",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${order.quantity} × ${InrFormatter.formatAmount(order.price)}",
                        style = MonoPriceStyle.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (!isBuy && !isPending && !isCancelled) "Realized P&L" else "Order Value",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    if (!isBuy && !isPending && !isCancelled) {
                        Text(
                            text = InrFormatter.formatAmount(order.realizedPnl, showPlus = true),
                            style = MonoPriceStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (order.realizedPnl >= 0) tc.gain else tc.loss
                            )
                        )
                    } else {
                        Text(
                            text = InrFormatter.formatAmount(order.quantity * order.price),
                            style = MonoPriceStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = tc.cardBorder)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = InrFormatter.formatTimestamp(order.timestamp),
                        style = MonoPriceStyle.copy(
                            fontSize = 10.sp,
                            color = tc.textTertiary
                        )
                    )
                    if (isPending && liveLtp != null) {
                        val diffPct = if (liveLtp > 0) ((order.price - liveLtp) / liveLtp) * 100.0 else 0.0
                        Text(
                            text = "LTP ₹${InrFormatter.formatPrice(liveLtp)} (${InrFormatter.formatPercent(abs(diffPct), showPlus = false)} away)",
                            style = MonoPriceStyle.copy(
                                fontSize = 10.sp,
                                color = tc.accent
                            )
                        )
                    } else if (order.note.isNotBlank()) {
                        Text(
                            text = order.note,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isPending) {
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, tc.loss),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("cancel_order_${order.id}")
                    ) {
                        Text(
                            text = "Cancel",
                            color = tc.loss,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
