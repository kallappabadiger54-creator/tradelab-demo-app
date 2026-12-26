package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.InrFormatter
import com.example.data.model.Instrument
import com.example.data.model.OrderSide
import com.example.data.model.OrderType
import com.example.ui.theme.MonoPriceStyle
import com.example.ui.theme.TradeLabThemeTokens
import com.example.ui.viewmodel.OrderSheetState
import kotlin.math.floor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderBottomSheet(
    sheetState: OrderSheetState,
    instrument: Instrument?,
    availableCash: Double,
    heldQuantity: Int,
    pendingSellQty: Int,
    onDismiss: () -> Unit,
    onSideChange: (OrderSide) -> Unit,
    onTypeChange: (OrderType) -> Unit,
    onQuantityChange: (String) -> Unit,
    onLimitPriceChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    if (!sheetState.isVisible || instrument == null) return

    val tc = TradeLabThemeTokens.tradingColors
    val isBuy = sheetState.side == OrderSide.BUY
    val accentColor = if (isBuy) tc.gain else tc.loss
    val modalState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val liveExecPrice = if (isBuy) instrument.ask else instrument.bid
    val parsedLimit = sheetState.limitPriceText.toDoubleOrNull()
    val effectivePrice = if (sheetState.orderType == OrderType.LIMIT) {
        parsedLimit ?: liveExecPrice
    } else liveExecPrice
    val qty = sheetState.quantityText.toIntOrNull() ?: 0
    val orderValue = effectivePrice * qty
    val availableSellQty = (heldQuantity - pendingSellQty).coerceAtLeast(0)
    val maxBuyQty = if (effectivePrice > 0) floor(availableCash / effectivePrice).toInt().coerceAtLeast(0) else 0
    val postTradeCash = if (isBuy) availableCash - orderValue else availableCash + orderValue

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = modalState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = instrument.symbol,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = tc.surfaceHigh
                        ) {
                            Text(
                                text = instrument.exchange,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "LTP ${InrFormatter.formatAmount(instrument.currentPrice)}",
                            style = MonoPriceStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        ChangeBadge(percent = instrument.priceChangePct)
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("order_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close order ticket",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Buy / Sell Segmented Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(tc.surfaceHigh)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OrderSide.entries.forEach { side ->
                    val selected = sheetState.side == side
                    val segBg = when {
                        selected && side == OrderSide.BUY -> tc.gain
                        selected && side == OrderSide.SELL -> tc.loss
                        else -> Color.Transparent
                    }
                    val segFg = if (selected) {
                        if (side == OrderSide.BUY) Color(0xFF03211A) else Color.White
                    } else MaterialTheme.colorScheme.onSurfaceVariant

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(segBg)
                            .testTag(if (side == OrderSide.BUY) "order_side_buy" else "order_side_sell")
                            .clickable { onSideChange(side) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (side == OrderSide.BUY) "BUY" else "SELL",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = segFg,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Order Type Toggle (Market / Limit)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Order Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                OrderType.entries.forEach { type ->
                    QuickPillButton(
                        text = if (type == OrderType.MARKET) "Market" else "Limit",
                        selected = sheetState.orderType == type,
                        onClick = { onTypeChange(type) },
                        accentColor = accentColor,
                        testTag = "order_type_${type.name.lowercase()}"
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Quantity Row with - / + Steppers
            Text(
                text = "Quantity (Shares)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tc.surfaceHigh,
                    border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.size(52.dp)
                ) {
                    IconButton(
                        onClick = {
                            val next = (qty - 1).coerceAtLeast(1)
                            onQuantityChange(next.toString())
                        },
                        modifier = Modifier.testTag("qty_minus_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease quantity",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                OutlinedTextField(
                    value = sheetState.quantityText,
                    onValueChange = onQuantityChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("order_quantity_input"),
                    singleLine = true,
                    textStyle = MonoPriceStyle.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = tc.cardBorder
                    )
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tc.surfaceHigh,
                    border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder),
                    modifier = Modifier.size(52.dp)
                ) {
                    IconButton(
                        onClick = { onQuantityChange((qty + 1).toString()) },
                        modifier = Modifier.testTag("qty_plus_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase quantity",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Quick quantity chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val maxAllowed = if (isBuy) maxBuyQty else availableSellQty
                listOf("1" to 1, "5" to 5, "10" to 10, "25" to 25, "Max" to maxAllowed).forEach { (label, value) ->
                    QuickPillButton(
                        text = label,
                        selected = qty == value && value > 0,
                        onClick = {
                            if (value > 0) onQuantityChange(value.toString())
                        },
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_qty_${label.lowercase()}"
                    )
                }
            }

            // Limit Price input when LIMIT selected
            if (sheetState.orderType == OrderType.LIMIT) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Limit Price (₹) • Live ${if (isBuy) "Ask" else "Bid"} ${InrFormatter.formatPrice(liveExecPrice)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = sheetState.limitPriceText,
                    onValueChange = onLimitPriceChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_limit_price_input"),
                    singleLine = true,
                    prefix = { Text("₹ ", style = MonoPriceStyle) },
                    textStyle = MonoPriceStyle.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = tc.cardBorder
                    )
                )
            }

            Spacer(Modifier.height(14.dp))

            // Cost / Margin Summary Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = tc.surfaceHigh,
                border = androidx.compose.foundation.BorderStroke(1.dp, tc.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryRow(
                        label = if (sheetState.orderType == OrderType.MARKET) {
                            if (isBuy) "Est. Fill (Live Ask)" else "Est. Fill (Live Bid)"
                        } else "Limit Trigger Price",
                        value = InrFormatter.formatAmount(effectivePrice)
                    )
                    SummaryRow(
                        label = if (isBuy) "Estimated Cost" else "Estimated Proceeds",
                        value = InrFormatter.formatAmount(orderValue),
                        valueColor = accentColor,
                        bold = true
                    )
                    HorizontalDivider(color = tc.cardBorder)
                    if (isBuy) {
                        SummaryRow(
                            label = "Available Demo Cash",
                            value = InrFormatter.formatAmount(availableCash)
                        )
                        SummaryRow(
                            label = "Cash After Trade",
                            value = InrFormatter.formatAmount(postTradeCash),
                            valueColor = if (postTradeCash < 0) tc.loss else MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        SummaryRow(
                            label = "Shares Held (Available)",
                            value = "$heldQuantity ($availableSellQty)"
                        )
                        SummaryRow(
                            label = "Projected Cash",
                            value = InrFormatter.formatAmount(postTradeCash)
                        )
                    }
                }
            }

            if (sheetState.errorMessage != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tc.lossContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = sheetState.errorMessage,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = tc.loss,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Primary Submit CTA
            Button(
                onClick = onSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_order_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                val actionLabel = buildString {
                    append(if (sheetState.orderType == OrderType.MARKET) "CONFIRM " else "PLACE LIMIT ")
                    append(if (isBuy) "BUY" else "SELL")
                    if (qty > 0) append(" • $qty QTY")
                }
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (isBuy) Color(0xFF03211A) else Color.White,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MonoPriceStyle.copy(
                fontSize = if (bold) 14.sp else 12.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                color = valueColor
            ),
            maxLines = 1
        )
    }
}
