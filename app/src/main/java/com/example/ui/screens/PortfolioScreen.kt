package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.model.InrFormatter
import com.example.data.model.OrderSide
import com.example.ui.components.EmptyPortfolioIllustration
import com.example.ui.components.SectorAvatar
import com.example.ui.components.SimLiveBadge
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.TradeLabThemeTokens
import com.example.ui.viewmodel.HoldingDisplay
import com.example.ui.viewmodel.TradingUiState

@Composable
fun PortfolioScreen(
    state: TradingUiState,
    onExploreMarkets: () -> Unit,
    onOpenStock: (String) -> Unit,
    onBuyMore: (String) -> Unit,
    onSquareOff: (String) -> Unit,
    onRequestReset: () -> Unit,
    onDismissReset: () -> Unit,
    onConfirmReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors

    if (state.showResetDialog) {
        AlertDialog(
            onDismissRequest = onDismissReset,
            title = {
                Text(
                    text = "Reset Demo Account?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "This clears all open positions and order history and restores your virtual balance back to ₹1,00,000.00. Your watchlist will be kept.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmReset,
                    colors = ButtonDefaults.buttonColors(containerColor = tc.simBadge),
                    modifier = Modifier.testTag("confirm_reset_button")
                ) {
                    Text(
                        text = "Reset to ₹1,00,000",
                        color = Color(0xFF281900),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissReset) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item(key = "portfolio_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Portfolio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    SimLiveBadge(speed = state.speed)
                }
                IconButton(
                    onClick = onRequestReset,
                    modifier = Modifier.testTag("reset_account_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.cd_reset_account),
                        tint = tc.simBadge
                    )
                }
            }
        }

        // Net Worth & P&L Breakdown Card
        item(key = "equity_summary") {
            val totalPositive = state.totalPnl >= 0.0
            val totalColor = if (totalPositive) tc.gain else tc.loss
            val cashRatio = if (state.netWorth > 0) {
                (state.account.demoBalance / state.netWorth).toFloat().coerceIn(0f, 1f)
            } else 1f

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "TOTAL EQUITY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.7.sp
                        )
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = InrFormatter.formatAmount(state.netWorth),
                        style = MonoPriceStyle.copy(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${InrFormatter.formatAmount(state.totalPnl, showPlus = true)} (${InrFormatter.formatPercent(state.totalPnlPct)})",
                            style = MonoPriceStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = totalColor
                            )
                        )
                        Text(
                            text = "vs ₹1,00,000 start",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // Cash vs Invested Allocation Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(tc.surfaceHigh)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight((1f - cashRatio).coerceAtLeast(0.001f))
                                .fillMaxHeight()
                                .background(tc.accent)
                        )
                        Box(
                            modifier = Modifier
                                .weight(cashRatio.coerceAtLeast(0.001f))
                                .fillMaxHeight()
                                .background(tc.gain)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Invested ${InrFormatter.formatCompact(state.currentHoldingsValue)} (${((1f - cashRatio) * 100).toInt()}%)",
                            style = MonoPriceStyle.copy(fontSize = 10.sp, color = tc.accent)
                        )
                        Text(
                            text = "Cash ${InrFormatter.formatCompact(state.account.demoBalance)} (${(cashRatio * 100).toInt()}%)",
                            style = MonoPriceStyle.copy(fontSize = 10.sp, color = tc.gain)
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = tc.cardBorder)
                    Spacer(Modifier.height(14.dp))

                    // 2x2 Metrics Grid
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PortfolioMetricCell(
                            label = "Available Cash",
                            value = InrFormatter.formatAmount(state.availableCash),
                            modifier = Modifier.weight(1f)
                        )
                        PortfolioMetricCell(
                            label = "Reserved Margin",
                            value = InrFormatter.formatAmount(state.reservedBuyMargin),
                            valueColor = if (state.reservedBuyMargin > 0) tc.simBadge else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PortfolioMetricCell(
                            label = "Unrealized P&L",
                            value = InrFormatter.formatAmount(state.unrealizedPnl, showPlus = true),
                            valueColor = if (state.unrealizedPnl >= 0) tc.gain else tc.loss,
                            modifier = Modifier.weight(1f)
                        )
                        PortfolioMetricCell(
                            label = "Realized P&L",
                            value = InrFormatter.formatAmount(state.account.realizedPnl, showPlus = true),
                            valueColor = if (state.account.realizedPnl >= 0) tc.gain else tc.loss,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Performance Stats Strip
        item(key = "perf_stats") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PerformanceTile(
                    label = "Win Rate",
                    value = if (state.sellTradesCount > 0) "${String.format(java.util.Locale.ENGLISH, "%.0f", state.winRatePct)}%" else "—",
                    sub = "${state.account.winningTrades}/${state.sellTradesCount} exits",
                    accent = tc.gain,
                    modifier = Modifier.weight(1f)
                )
                PerformanceTile(
                    label = "Total Trades",
                    value = state.account.totalTrades.toString(),
                    sub = "Resets: ${state.account.resetCount}",
                    accent = tc.accent,
                    modifier = Modifier.weight(1f)
                )
                PerformanceTile(
                    label = "Best Exit",
                    value = if (state.account.bestTradePnl > 0) InrFormatter.formatCompact(state.account.bestTradePnl) else "—",
                    sub = "Peak gain",
                    accent = tc.simBadge,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Holdings Header
        item(key = "holdings_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Open Positions (${state.holdings.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(
                    onClick = onRequestReset,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = "Reset ₹1L",
                        color = tc.simBadge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (state.holdings.isEmpty()) {
            item(key = "empty_holdings") {
                EmptyPortfolioIllustration(
                    title = "Your demo desk is ready",
                    subtitle = "You have ₹1,00,000 in virtual capital. Place your first practice trade to track live P&L and win rate.",
                    ctaLabel = "Explore Live Markets",
                    onCtaClick = onExploreMarkets
                )
            }
        } else {
            items(state.holdings, key = { it.entity.symbol }) { h ->
                HoldingCard(
                    holding = h,
                    onClick = { onOpenStock(h.entity.symbol) },
                    onBuyMore = { onBuyMore(h.entity.symbol) },
                    onSquareOff = { onSquareOff(h.entity.symbol) }
                )
            }
        }

        item(key = "bottom_pad") { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun PortfolioMetricCell(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MonoPriceStyle.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = valueColor
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun PerformanceTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp
                ),
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MonoPriceStyle.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                ),
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = tc.textTertiary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HoldingCard(
    holding: HoldingDisplay,
    onClick: () -> Unit,
    onBuyMore: () -> Unit,
    onSquareOff: () -> Unit
) {
    val tc = TradeLabThemeTokens.tradingColors
    val positive = holding.unrealizedPnl >= 0.0
    val pnlColor = if (positive) tc.gain else tc.loss

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .testTag("holding_card_${holding.entity.symbol}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectorAvatar(
                    symbol = holding.entity.symbol,
                    sector = holding.instrument.sector
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = holding.entity.symbol,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${holding.entity.quantity} Qty • Avg ${InrFormatter.formatAmount(holding.entity.avgPrice)}",
                        style = MonoPriceStyle.copy(
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = InrFormatter.formatAmount(holding.unrealizedPnl, showPlus = true),
                        style = MonoPriceStyle.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = pnlColor
                        )
                    )
                    Text(
                        text = InrFormatter.formatPercent(holding.unrealizedPnlPct),
                        style = MonoPriceStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pnlColor
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = tc.cardBorder)
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Invested ${InrFormatter.formatAmount(holding.investedValue)}",
                        style = MonoPriceStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    Text(
                        text = "LTP ₹${InrFormatter.formatPrice(holding.instrument.currentPrice)} • Value ${InrFormatter.formatAmount(holding.marketValue)}",
                        style = MonoPriceStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onBuyMore,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, tc.gain),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("holding_add_${holding.entity.symbol}")
                ) {
                    Text(
                        text = "Add More",
                        color = tc.gain,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onSquareOff,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, tc.loss),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("holding_exit_${holding.entity.symbol}")
                ) {
                    Text(
                        text = "Exit Position",
                        color = tc.loss,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
