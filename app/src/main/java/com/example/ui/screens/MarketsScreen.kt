package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.InrFormatter
import com.example.data.model.Instrument
import com.example.data.model.MarketRegime
import com.example.data.model.MarketSpeed
import com.example.ui.components.ChangeBadge
import com.example.ui.components.IndexTickerBar
import com.example.ui.components.SectorAvatar
import com.example.ui.components.SimLiveBadge
import com.example.ui.components.SparklineChart
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.TradeLabThemeTokens
import com.example.ui.viewmodel.MarketFilter
import com.example.ui.viewmodel.TradingUiState

@Composable
fun MarketsScreen(
    state: TradingUiState,
    onStockClick: (String) -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterSelect: (MarketFilter) -> Unit,
    onSpeedSelect: (MarketSpeed) -> Unit,
    onRegimeSelect: (MarketRegime) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenPortfolio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    var showSimMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Brand Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    SimLiveBadge(speed = state.speed)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        IconButton(
                            onClick = { showSimMenu = true },
                            modifier = Modifier.testTag("sim_speed_menu_button")
                        ) {
                            Icon(
                                imageVector = if (state.speed == MarketSpeed.PAUSED) Icons.Default.PlayArrow else Icons.Default.Bolt,
                                contentDescription = "Simulation speed and regime",
                                tint = if (state.speed == MarketSpeed.PAUSED) tc.simBadge else tc.gain
                            )
                        }
                        DropdownMenu(
                            expanded = showSimMenu,
                            onDismissRequest = { showSimMenu = false }
                        ) {
                            Text(
                                text = "TICK SPEED",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                            MarketSpeed.entries.forEach { spd ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = spd.label,
                                            fontWeight = if (state.speed == spd) FontWeight.Bold else FontWeight.Normal,
                                            color = if (state.speed == spd) tc.gain else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        onSpeedSelect(spd)
                                        showSimMenu = false
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (spd == MarketSpeed.PAUSED) Icons.Default.Pause else Icons.Default.Bolt,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = if (state.speed == spd) tc.gain else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                            }
                            Text(
                                text = "MARKET MODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                            MarketRegime.entries.forEach { reg ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = reg.label,
                                            fontWeight = if (state.regime == reg) FontWeight.Bold else FontWeight.Normal,
                                            color = if (state.regime == reg) tc.accent else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        onRegimeSelect(reg)
                                        showSimMenu = false
                                    }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (state.isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = stringResource(R.string.cd_toggle_theme),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Hero Demo Equity Card with Generated Banner Art
        item(key = "hero_card") {
            DemoEquityHeroCard(
                netWorth = state.netWorth,
                availableCash = state.availableCash,
                totalPnl = state.totalPnl,
                totalPnlPct = state.totalPnlPct,
                openPositionsCount = state.holdings.size,
                regime = state.regime,
                onClick = onOpenPortfolio,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(14.dp))
        }

        // Live Benchmark Indices Strip
        item(key = "indices_strip") {
            IndexTickerBar(indices = state.indices)
            Spacer(Modifier.height(14.dp))
        }

        // Search Input
        item(key = "search_bar") {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("market_search_input"),
                placeholder = {
                    Text(
                        text = "Search stocks, e.g. RELIANCE, TCS, IT…",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = tc.accent,
                    unfocusedBorderColor = tc.cardBorder
                )
            )
            Spacer(Modifier.height(10.dp))
        }

        // Filter Chips Row
        item(key = "filter_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(MarketFilter.entries, key = { it.name }) { filter ->
                    val selected = state.marketFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterSelect(filter) },
                        label = {
                            Text(
                                text = if (filter == MarketFilter.WATCHLIST) {
                                    "Watchlist (${state.watchlistSymbols.size})"
                                } else filter.label,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tc.accentContainer,
                            selectedLabelColor = tc.accent,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = tc.cardBorder,
                            selectedBorderColor = tc.accent
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("filter_${filter.name.lowercase()}")
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // Section Label
        item(key = "list_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.marketFilter.label} Stocks (${state.filteredStocks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Simulated Quotes",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = tc.simBadge
                    )
                )
            }
        }

        // Stock Rows
        if (state.filteredStocks.isEmpty()) {
            item(key = "empty_search") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No matching stocks",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Try clearing your search or switching to All stocks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.filteredStocks, key = { it.symbol }) { stock ->
                val isWatched = stock.symbol in state.watchlistSymbols
                val heldQty = state.holdings.firstOrNull { it.entity.symbol == stock.symbol }?.entity?.quantity ?: 0
                StockMarketRow(
                    instrument = stock,
                    isWatched = isWatched,
                    heldQty = heldQty,
                    onClick = { onStockClick(stock.symbol) },
                    onToggleWatchlist = { onToggleWatchlist(stock.symbol) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }

        // Honest simulation disclaimer footer
        item(key = "disclaimer") {
            Text(
                text = stringResource(R.string.sim_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = tc.textTertiary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            )
        }
    }
}

@Composable
private fun DemoEquityHeroCard(
    netWorth: Double,
    availableCash: Double,
    totalPnl: Double,
    totalPnlPct: Double,
    openPositionsCount: Int,
    regime: MarketRegime,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    val pnlPositive = totalPnl >= 0.0
    val pnlColor = if (pnlPositive) Color(0xFF00E5A3) else Color(0xFFFF5C77)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_simulator_hero)
    } else null

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .testTag("hero_equity_card")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0D131D),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF223047))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_simulator_hero,
                contentDescription = stringResource(R.string.cd_hero_banner),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
            )
            // Dark gradient scrim so foreground numbers are ultra-crisp
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xF00B0E14),
                                Color(0xCC0B0E14),
                                Color(0x550B0E14)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DEMO PORTFOLIO VALUE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFFA0AEC0),
                            letterSpacing = 0.8.sp
                        )
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0x333D8BFF)
                    ) {
                        Text(
                            text = regime.label.uppercase(),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFF7CB2FF),
                                fontSize = 9.sp
                            )
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = InrFormatter.formatAmount(netWorth),
                    style = MonoPriceStyle.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF8FAFC)
                    ),
                    maxLines = 1
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${InrFormatter.formatAmount(totalPnl, showPlus = true)} (${InrFormatter.formatPercent(totalPnlPct)})",
                        style = MonoPriceStyle.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pnlColor
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = "• All-time P&L",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF94A3B8))
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Column {
                        Text(
                            text = "Available Cash",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp
                            )
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = InrFormatter.formatAmount(availableCash),
                            style = MonoPriceStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFE2E8F0)
                            ),
                            maxLines = 1
                        )
                    }
                    Column {
                        Text(
                            text = "Open Positions",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp
                            )
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$openPositionsCount Active",
                            style = MonoPriceStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (openPositionsCount > 0) tc.gain else Color(0xFFE2E8F0)
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StockMarketRow(
    instrument: Instrument,
    isWatched: Boolean,
    heldQty: Int,
    onClick: () -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    val tickBg by animateColorAsState(
        targetValue = when (instrument.lastTickDirection) {
            1 -> tc.gain.copy(alpha = 0.08f)
            -1 -> tc.loss.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        animationSpec = tween(320),
        label = "stock_tick_flash"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .testTag("stock_row_${instrument.symbol}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .background(tickBg)
                .padding(start = 12.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectorAvatar(symbol = instrument.symbol, sector = instrument.sector)

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = instrument.symbol,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (heldQty > 0) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = tc.accentContainer
                        ) {
                            Text(
                                text = "$heldQty",
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                style = MonoPriceStyle.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = tc.accent
                                )
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = instrument.sector,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            SparklineChart(
                points = instrument.sparkline,
                isPositive = instrument.isPositive,
                modifier = Modifier
                    .width(56.dp)
                    .height(28.dp)
            )

            Spacer(Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "₹${InrFormatter.formatPrice(instrument.currentPrice)}",
                    style = MonoPriceStyle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1
                )
                Spacer(Modifier.height(3.dp))
                ChangeBadge(percent = instrument.priceChangePct)
            }

            IconButton(
                onClick = onToggleWatchlist,
                modifier = Modifier.testTag("star_${instrument.symbol}")
            ) {
                Icon(
                    imageVector = if (isWatched) Icons.Default.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(R.string.cd_toggle_watchlist),
                    tint = if (isWatched) tc.simBadge else tc.textTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
