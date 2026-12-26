package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.InrFormatter
import com.example.data.model.Instrument
import com.example.data.model.MarketSpeed
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.TradeLabThemeTokens

@Composable
fun SimLiveBadge(
    speed: MarketSpeed,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    val isPaused = speed == MarketSpeed.PAUSED
    val badgeColor = if (isPaused) tc.simBadge else tc.gain
    val bgColor = if (isPaused) tc.simBadgeContainer else tc.gainContainer

    val pulse = if (!isPaused) {
        val transition = rememberInfiniteTransition(label = "sim_pulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "dot_alpha"
        ).value
    } else 1f

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .alpha(pulse)
                    .clip(CircleShape)
                    .background(badgeColor)
            )
            Text(
                text = if (isPaused) "DEMO • PAUSED" else "DEMO • ${speed.label}",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 0.6.sp
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
fun SectorAvatar(
    symbol: String,
    sector: String,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    val tint = when (sector) {
        "Banking", "Finance" -> Color(0xFF3D8BFF)
        "IT", "Tech" -> Color(0xFF8B7CFF)
        "Energy" -> Color(0xFFFF9F43)
        "Auto" -> Color(0xFF2CE5C6)
        "FMCG" -> Color(0xFF00D09C)
        "Pharma" -> Color(0xFFFF6B8B)
        "Telecom" -> Color(0xFFFFB020)
        else -> tc.accent
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = if (tc.isDark) 0.16f else 0.13f))
            .border(1.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol.take(2),
            style = MaterialTheme.typography.titleSmall.copy(
                color = tint,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
fun SparklineChart(
    points: List<Double>,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    val lineColor = if (isPositive) tc.gain else tc.loss

    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minVal = points.minOrNull() ?: 0.0
        val maxVal = points.maxOrNull() ?: 1.0
        val range = (maxVal - minVal).coerceAtLeast(minVal * 0.001 + 0.01)
        val stepX = size.width / (points.size - 1)
        val padY = size.height * 0.12f
        val drawH = size.height - padY * 2

        val linePath = Path()
        val fillPath = Path()

        points.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = ((value - minVal) / range).toFloat()
            val y = padY + drawH * (1f - normalized)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((points.size - 1) * stepX, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val lastNorm = ((points.last() - minVal) / range).toFloat()
        drawCircle(
            color = lineColor,
            radius = 2.4.dp.toPx(),
            center = Offset((points.size - 1) * stepX, padY + drawH * (1f - lastNorm))
        )
    }
}

@Composable
fun IndexTickerBar(
    indices: List<Instrument>,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(indices, key = { it.symbol }) { idx ->
            val color = if (idx.isPositive) tc.gain else tc.loss
            val flashTint by animateColorAsState(
                targetValue = when (idx.lastTickDirection) {
                    1 -> tc.gain.copy(alpha = 0.14f)
                    -1 -> tc.loss.copy(alpha = 0.14f)
                    else -> Color.Transparent
                },
                animationSpec = tween(350),
                label = "index_flash"
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .background(flashTint)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column {
                        Text(
                            text = idx.symbol,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = InrFormatter.formatPrice(idx.currentPrice),
                            style = MonoPriceStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            maxLines = 1
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (idx.isPositive) tc.gainContainer else tc.lossContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = if (idx.isPositive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                contentDescription = null,
                                tint = color,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = InrFormatter.formatPercent(idx.priceChangePct),
                                style = MonoPriceStyle.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = color
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChangeBadge(
    percent: Double,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    val positive = percent >= 0.0
    val color = if (positive) tc.gain else tc.loss
    val bg = if (positive) tc.gainContainer else tc.lossContainer

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg
    ) {
        Text(
            text = InrFormatter.formatPercent(percent),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            style = MonoPriceStyle.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = color
            ),
            maxLines = 1
        )
    }
}

@Composable
fun EmptyPortfolioIllustration(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onCtaClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_portfolio)
    } else null

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AsyncImage(
                model = R.drawable.img_empty_portfolio,
                contentDescription = stringResource(R.string.cd_empty_portfolio),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onCtaClick,
                colors = ButtonDefaults.buttonColors(containerColor = tc.gain),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_cta_button")
            ) {
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = Color(0xFF03211A),
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

@Composable
fun QuickPillButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = TradeLabThemeTokens.tradingColors.accent,
    testTag: String? = null
) {
    val tc = TradeLabThemeTokens.tradingColors
    val bg = if (selected) accentColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface
    val border = if (selected) accentColor else tc.cardBorder
    val fg = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .height(48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .border(1.dp, border, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = fg,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}
