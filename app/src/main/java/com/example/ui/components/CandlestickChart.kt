package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Candle
import com.example.data.model.ChartMode
import com.example.data.model.InrFormatter
import com.example.data.model.OrderSide
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.TradeLabThemeTokens
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun TradingChartCard(
    candles: List<Candle>,
    currentPrice: Double,
    chartMode: ChartMode,
    avgEntryPrice: Double?,
    pendingLimits: List<Pair<OrderSide, Double>>,
    modifier: Modifier = Modifier
) {
    val tc = TradeLabThemeTokens.tradingColors
    val textMeasurer = rememberTextMeasurer()
    var scrubbedIndex by remember(candles.size) { mutableStateOf<Int?>(null) }

    val inspectedCandle = scrubbedIndex?.let { idx -> candles.getOrNull(idx) } ?: candles.lastOrNull()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(top = 10.dp, bottom = 8.dp)
    ) {
        // Live OHLC Readout Header
        if (inspectedCandle != null) {
            val isBull = inspectedCandle.isBullish
            val cColor = if (isBull) tc.gain else tc.loss
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OhlcChip("O", inspectedCandle.open, MaterialTheme.colorScheme.onSurfaceVariant)
                    OhlcChip("H", inspectedCandle.high, tc.gain)
                    OhlcChip("L", inspectedCandle.low, tc.loss)
                    OhlcChip("C", inspectedCandle.close, cColor)
                }
                Text(
                    text = if (scrubbedIndex != null) {
                        InrFormatter.formatTimeShort(inspectedCandle.timestamp)
                    } else {
                        "V ${InrFormatter.formatVolume(inspectedCandle.volume)}"
                    },
                    style = MonoPriceStyle.copy(
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Main Interactive Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .pointerInput(candles.size) {
                    detectTapGestures(
                        onPress = { offset ->
                            if (candles.isNotEmpty()) {
                                val chartW = (size.width - 66.dp.toPx()).coerceAtLeast(1f)
                                val frac = (offset.x / chartW).coerceIn(0f, 1f)
                                scrubbedIndex = (frac * (candles.size - 1)).roundToInt()
                                tryAwaitRelease()
                                scrubbedIndex = null
                            }
                        }
                    )
                }
                .pointerInput(candles.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (candles.isNotEmpty()) {
                                val chartW = (size.width - 66.dp.toPx()).coerceAtLeast(1f)
                                val frac = (offset.x / chartW).coerceIn(0f, 1f)
                                scrubbedIndex = (frac * (candles.size - 1)).roundToInt()
                            }
                        },
                        onDragEnd = { scrubbedIndex = null },
                        onDragCancel = { scrubbedIndex = null },
                        onHorizontalDrag = { change, _ ->
                            if (candles.isNotEmpty()) {
                                val chartW = (size.width - 66.dp.toPx()).coerceAtLeast(1f)
                                val frac = (change.position.x / chartW).coerceIn(0f, 1f)
                                scrubbedIndex = (frac * (candles.size - 1)).roundToInt()
                            }
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (candles.isEmpty()) return@Canvas

                val rightAxisWidth = 66.dp.toPx()
                val leftPad = 12.dp.toPx()
                val topPad = 14.dp.toPx()
                val bottomPad = 18.dp.toPx()
                val chartW = (size.width - rightAxisWidth - leftPad).coerceAtLeast(10f)
                val fullH = (size.height - topPad - bottomPad).coerceAtLeast(10f)
                val priceH = fullH * 0.80f
                val volTop = topPad + fullH * 0.84f
                val volH = fullH * 0.16f

                var minPrice = candles.minOf { it.low }
                var maxPrice = candles.maxOf { it.high }
                minPrice = minOf(minPrice, currentPrice)
                maxPrice = maxOf(maxPrice, currentPrice)
                avgEntryPrice?.let {
                    if (it in (minPrice * 0.88)..(maxPrice * 1.12)) {
                        minPrice = minOf(minPrice, it)
                        maxPrice = maxOf(maxPrice, it)
                    }
                }
                pendingLimits.forEach { (_, p) ->
                    if (p in (minPrice * 0.88)..(maxPrice * 1.12)) {
                        minPrice = minOf(minPrice, p)
                        maxPrice = maxOf(maxPrice, p)
                    }
                }

                val padRange = (maxPrice - minPrice).coerceAtLeast(currentPrice * 0.004 + 0.5) * 0.12
                minPrice -= padRange
                maxPrice += padRange
                val priceRange = (maxPrice - minPrice).coerceAtLeast(0.01)

                fun yForPrice(price: Double): Float {
                    val norm = ((price - minPrice) / priceRange).toFloat().coerceIn(0f, 1f)
                    return topPad + priceH * (1f - norm)
                }

                val labelStyle = TextStyle(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = tc.textTertiary
                )

                // Horizontal gridlines & right axis labels
                val gridLines = 4
                for (i in 0..gridLines) {
                    val frac = i.toFloat() / gridLines
                    val y = topPad + priceH * frac
                    val priceAtLine = maxPrice - priceRange * frac
                    drawLine(
                        color = tc.chartGrid,
                        start = Offset(leftPad, y),
                        end = Offset(leftPad + chartW, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    val measured = textMeasurer.measure(
                        text = InrFormatter.formatPrice(priceAtLine),
                        style = labelStyle
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(leftPad + chartW + 6.dp.toPx(), y - measured.size.height / 2f)
                    )
                }

                val slotW = chartW / candles.size
                val bodyW = (slotW * 0.64f).coerceIn(2.5.dp.toPx(), 10.dp.toPx())
                val maxVol = max(candles.maxOf { it.volume }, 1L).toFloat()

                // Volume histogram along bottom
                candles.forEachIndexed { idx, c ->
                    val cx = leftPad + idx * slotW + slotW / 2f
                    val vFrac = (c.volume / maxVol).coerceIn(0.05f, 1f)
                    val barH = volH * vFrac
                    val barColor = if (c.isBullish) tc.gain.copy(alpha = 0.25f) else tc.loss.copy(alpha = 0.25f)
                    drawRect(
                        color = barColor,
                        topLeft = Offset(cx - bodyW / 2f, volTop + volH - barH),
                        size = Size(bodyW, barH)
                    )
                }

                // Candles or Line Area
                if (chartMode == ChartMode.CANDLE) {
                    candles.forEachIndexed { idx, c ->
                        val cx = leftPad + idx * slotW + slotW / 2f
                        val isBull = c.isBullish
                        val color = if (isBull) tc.gain else tc.loss

                        val wickTop = yForPrice(c.high)
                        val wickBottom = yForPrice(c.low)
                        drawLine(
                            color = color,
                            start = Offset(cx, wickTop),
                            end = Offset(cx, wickBottom),
                            strokeWidth = 1.25.dp.toPx()
                        )

                        val openY = yForPrice(c.open)
                        val closeY = yForPrice(c.close)
                        val bodyTop = minOf(openY, closeY)
                        val bodyHeight = abs(closeY - openY).coerceAtLeast(1.8.dp.toPx())
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(cx - bodyW / 2f, bodyTop),
                            size = Size(bodyW, bodyHeight),
                            cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())
                        )
                    }
                } else {
                    val trendPositive = candles.last().close >= candles.first().open
                    val lineColor = if (trendPositive) tc.gain else tc.loss
                    val linePath = Path()
                    val fillPath = Path()
                    candles.forEachIndexed { idx, c ->
                        val cx = leftPad + idx * slotW + slotW / 2f
                        val cy = yForPrice(c.close)
                        if (idx == 0) {
                            linePath.moveTo(cx, cy)
                            fillPath.moveTo(cx, topPad + priceH)
                            fillPath.lineTo(cx, cy)
                        } else {
                            linePath.lineTo(cx, cy)
                            fillPath.lineTo(cx, cy)
                        }
                    }
                    val lastX = leftPad + (candles.size - 1) * slotW + slotW / 2f
                    fillPath.lineTo(lastX, topPad + priceH)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                            startY = topPad,
                            endY = topPad + priceH
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    val lastY = yForPrice(candles.last().close)
                    drawCircle(
                        color = lineColor.copy(alpha = 0.28f),
                        radius = 7.dp.toPx(),
                        center = Offset(lastX, lastY)
                    )
                    drawCircle(
                        color = lineColor,
                        radius = 3.5.dp.toPx(),
                        center = Offset(lastX, lastY)
                    )
                }

                // Avg entry line (if position open)
                avgEntryPrice?.let { entry ->
                    val entryY = yForPrice(entry)
                    drawLine(
                        color = tc.accent,
                        start = Offset(leftPad, entryY),
                        end = Offset(leftPad + chartW, entryY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                    val tag = textMeasurer.measure(
                        "AVG",
                        TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                    val tagW = tag.size.width + 8.dp.toPx()
                    val tagH = tag.size.height + 4.dp.toPx()
                    drawRoundRect(
                        color = tc.accent,
                        topLeft = Offset(leftPad + 2.dp.toPx(), entryY - tagH / 2f),
                        size = Size(tagW, tagH),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                    drawText(
                        textLayoutResult = tag,
                        topLeft = Offset(leftPad + 6.dp.toPx(), entryY - tag.size.height / 2f)
                    )
                }

                // Pending Limit Order lines
                pendingLimits.forEach { (side, limitPrice) ->
                    val ly = yForPrice(limitPrice)
                    val lColor = if (side == OrderSide.BUY) tc.gain else tc.loss
                    drawLine(
                        color = lColor.copy(alpha = 0.85f),
                        start = Offset(leftPad, ly),
                        end = Offset(leftPad + chartW, ly),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                }

                // Live Current Price dashed line + Axis Tag Pill
                val liveY = yForPrice(currentPrice)
                val lastBull = candles.last().isBullish
                val liveColor = if (lastBull) tc.gain else tc.loss
                drawLine(
                    color = liveColor.copy(alpha = 0.7f),
                    start = Offset(leftPad, liveY),
                    end = Offset(leftPad + chartW, liveY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                )
                val liveLabel = textMeasurer.measure(
                    text = InrFormatter.formatPrice(currentPrice),
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF041A14)
                    )
                )
                val pillW = (liveLabel.size.width + 8.dp.toPx()).coerceAtMost(rightAxisWidth - 4.dp.toPx())
                val pillH = liveLabel.size.height + 5.dp.toPx()
                drawRoundRect(
                    color = liveColor,
                    topLeft = Offset(leftPad + chartW + 3.dp.toPx(), liveY - pillH / 2f),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )
                drawText(
                    textLayoutResult = liveLabel,
                    topLeft = Offset(leftPad + chartW + 7.dp.toPx(), liveY - liveLabel.size.height / 2f)
                )

                // Interactive Scrub Crosshair
                scrubbedIndex?.let { idx ->
                    val c = candles.getOrNull(idx) ?: return@let
                    val cx = leftPad + idx * slotW + slotW / 2f
                    val cy = yForPrice(c.close)
                    drawLine(
                        color = Color.White.copy(alpha = 0.4f),
                        start = Offset(cx, topPad),
                        end = Offset(cx, topPad + fullH),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.4f),
                        start = Offset(leftPad, cy),
                        end = Offset(leftPad + chartW, cy),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 4.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
            }
        }
    }
}

@Composable
private fun OhlcChip(label: String, value: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$label ",
            style = MonoPriceStyle.copy(
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
        Text(
            text = InrFormatter.formatPrice(value),
            style = MonoPriceStyle.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = color
            ),
            maxLines = 1
        )
    }
}
