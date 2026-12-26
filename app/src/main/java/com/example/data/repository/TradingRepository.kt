package com.example.data.repository

import com.example.data.db.AccountEntity
import com.example.data.db.HoldingEntity
import com.example.data.db.OrderEntity
import com.example.data.db.TradingDao
import com.example.data.db.TradingDatabase
import com.example.data.db.WatchlistEntity
import com.example.data.engine.MarketSimulatorEngine
import com.example.data.model.DEFAULT_DEMO_BALANCE
import com.example.data.model.InrFormatter
import com.example.data.model.Instrument
import com.example.data.model.OrderSide
import com.example.data.model.OrderStatus
import com.example.data.model.OrderType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.max

sealed interface TradeFeedback {
    data class Success(val message: String) : TradeFeedback
    data class Error(val message: String) : TradeFeedback
    data class LimitFilled(val message: String) : TradeFeedback
}

class TradingRepository(
    private val dao: TradingDao,
    val engine: MarketSimulatorEngine
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val orderMutex = Mutex()

    val account: Flow<AccountEntity?> = dao.observeAccount()
    val holdings: Flow<List<HoldingEntity>> = dao.observeHoldings()
    val orders: Flow<List<OrderEntity>> = dao.observeOrders()
    val watchlist: Flow<List<WatchlistEntity>> = dao.observeWatchlist()

    private val _feedback = MutableSharedFlow<TradeFeedback>(extraBufferCapacity = 12)
    val feedback: SharedFlow<TradeFeedback> = _feedback.asSharedFlow()

    init {
        repoScope.launch {
            TradingDatabase.seedDefaultsIfNeeded(dao)
        }
        engine.start { updatedInstruments ->
            repoScope.launch {
                evaluatePendingLimitOrders(updatedInstruments)
            }
        }
    }

    fun shutdown() {
        engine.stop()
    }

    suspend fun placeOrder(
        symbol: String,
        side: OrderSide,
        orderType: OrderType,
        quantity: Int,
        limitPrice: Double?
    ): Result<String> = orderMutex.withLock {
        if (quantity <= 0) {
            return Result.failure(IllegalArgumentException("Enter a quantity of at least 1 share."))
        }
        val inst = engine.getInstrument(symbol)
            ?: return Result.failure(IllegalStateException("Instrument not found."))
        if (inst.isIndex) {
            return Result.failure(IllegalArgumentException("Indices are benchmarks only. Select a stock to trade."))
        }

        val account = dao.getAccount() ?: AccountEntity().also { dao.upsertAccount(it) }
        val pendingOrders = dao.getPendingOrders()

        val executionPrice = when (orderType) {
            OrderType.MARKET -> if (side == OrderSide.BUY) inst.ask else inst.bid
            OrderType.LIMIT -> {
                if (limitPrice == null || limitPrice <= 0.0) {
                    return Result.failure(IllegalArgumentException("Enter a valid limit price."))
                }
                limitPrice
            }
        }

        // Compute already reserved funds & shares from pending limit orders
        val reservedBuyCash = pendingOrders
            .filter { it.side == OrderSide.BUY.name }
            .sumOf { it.price * it.quantity }
        val reservedSellQty = pendingOrders
            .filter { it.side == OrderSide.SELL.name && it.symbol == symbol }
            .sumOf { it.quantity }

        if (side == OrderSide.BUY) {
            val requiredCash = executionPrice * quantity
            val availableCash = account.demoBalance - reservedBuyCash
            if (requiredCash > availableCash + 0.001) {
                return Result.failure(
                    IllegalArgumentException(
                        "Insufficient demo cash. Available: ${InrFormatter.formatAmount(availableCash.coerceAtLeast(0.0))}"
                    )
                )
            }
        } else {
            val holding = dao.getHolding(symbol)
            val availableQty = (holding?.quantity ?: 0) - reservedSellQty
            if (quantity > availableQty) {
                return Result.failure(
                    IllegalArgumentException(
                        "Insufficient shares. Available to sell: ${availableQty.coerceAtLeast(0)}"
                    )
                )
            }
        }

        // Execute immediately if MARKET or if LIMIT is immediately marketable
        val isLimitMarketable = orderType == OrderType.LIMIT && (
            (side == OrderSide.BUY && inst.ask <= executionPrice) ||
                (side == OrderSide.SELL && inst.bid >= executionPrice)
            )

        if (orderType == OrderType.MARKET || isLimitMarketable) {
            val fillPrice = if (side == OrderSide.BUY) inst.ask else inst.bid
            val msg = executeFillLocked(
                account = account,
                symbol = symbol,
                side = side,
                orderType = orderType,
                quantity = quantity,
                fillPrice = fillPrice,
                note = if (isLimitMarketable) "Limit filled instantly at market" else "Market order filled"
            )
            _feedback.tryEmit(TradeFeedback.Success(msg))
            Result.success(msg)
        } else {
            dao.insertOrder(
                OrderEntity(
                    symbol = symbol,
                    side = side.name,
                    orderType = OrderType.LIMIT.name,
                    quantity = quantity,
                    price = executionPrice,
                    status = OrderStatus.PENDING.name,
                    note = "Waiting for trigger"
                )
            )
            val msg = "Limit ${side.name} placed: $quantity $symbol @ ${InrFormatter.formatAmount(executionPrice)}"
            _feedback.tryEmit(TradeFeedback.Success(msg))
            Result.success(msg)
        }
    }

    suspend fun closePosition(symbol: String): Result<String> {
        val holding = dao.getHolding(symbol)
            ?: return Result.failure(IllegalStateException("No open position for $symbol."))
        return placeOrder(
            symbol = symbol,
            side = OrderSide.SELL,
            orderType = OrderType.MARKET,
            quantity = holding.quantity,
            limitPrice = null
        )
    }

    suspend fun cancelOrder(orderId: Long) = orderMutex.withLock {
        val existing = dao.getOrderById(orderId) ?: return@withLock
        if (existing.status == OrderStatus.PENDING.name) {
            dao.updateOrder(existing.copy(status = OrderStatus.CANCELLED.name, note = "Cancelled by user"))
            _feedback.tryEmit(TradeFeedback.Success("Cancelled limit order for ${existing.symbol}"))
        }
    }

    suspend fun toggleWatchlist(symbol: String) {
        val existing = dao.getWatchlistItem(symbol)
        if (existing != null) {
            dao.deleteWatchlist(symbol)
        } else {
            dao.insertWatchlist(WatchlistEntity(symbol = symbol))
        }
    }

    suspend fun toggleTheme() {
        val acc = dao.getAccount() ?: AccountEntity()
        dao.upsertAccount(acc.copy(isDarkTheme = !acc.isDarkTheme))
    }

    suspend fun resetDemoAccount() = orderMutex.withLock {
        val current = dao.getAccount() ?: AccountEntity()
        dao.resetAccountData(
            keepThemeDark = current.isDarkTheme,
            newResetCount = current.resetCount + 1,
            startingCapital = DEFAULT_DEMO_BALANCE
        )
        _feedback.tryEmit(TradeFeedback.Success("Demo account reset to ₹1,00,000.00"))
    }

    private suspend fun evaluatePendingLimitOrders(instruments: List<Instrument>) = orderMutex.withLock {
        val pending = dao.getPendingOrders()
        if (pending.isEmpty()) return@withLock
        val map = instruments.associateBy { it.symbol }

        pending.forEach { order ->
            val inst = map[order.symbol] ?: return@forEach
            val side = OrderSide.valueOf(order.side)
            val shouldFill = when (side) {
                OrderSide.BUY -> inst.ask <= order.price
                OrderSide.SELL -> inst.bid >= order.price
            }
            if (!shouldFill) return@forEach

            val account = dao.getAccount() ?: return@forEach
            val fillPrice = if (side == OrderSide.BUY) inst.ask else inst.bid

            if (side == OrderSide.BUY) {
                val cost = fillPrice * order.quantity
                if (account.demoBalance < cost) {
                    dao.updateOrder(order.copy(status = OrderStatus.CANCELLED.name, note = "Insufficient balance"))
                    return@forEach
                }
                val existing = dao.getHolding(order.symbol)
                val newQty = (existing?.quantity ?: 0) + order.quantity
                val totalCost = (existing?.let { it.quantity * it.avgPrice } ?: 0.0) + cost
                dao.upsertHolding(
                    HoldingEntity(
                        symbol = order.symbol,
                        quantity = newQty,
                        avgPrice = totalCost / newQty,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                dao.upsertAccount(
                    account.copy(
                        demoBalance = (account.demoBalance - cost).coerceAtLeast(0.0),
                        totalTrades = account.totalTrades + 1
                    )
                )
                dao.updateOrder(
                    order.copy(
                        price = fillPrice,
                        status = OrderStatus.EXECUTED.name,
                        note = "Limit triggered",
                        timestamp = System.currentTimeMillis()
                    )
                )
            } else {
                val existing = dao.getHolding(order.symbol)
                if (existing == null || existing.quantity < order.quantity) {
                    dao.updateOrder(order.copy(status = OrderStatus.CANCELLED.name, note = "Shares unavailable"))
                    return@forEach
                }
                val proceeds = fillPrice * order.quantity
                val pnl = (fillPrice - existing.avgPrice) * order.quantity
                val remainingQty = existing.quantity - order.quantity
                if (remainingQty == 0) {
                    dao.deleteHolding(order.symbol)
                } else {
                    dao.upsertHolding(existing.copy(quantity = remainingQty, updatedAt = System.currentTimeMillis()))
                }
                dao.upsertAccount(
                    account.copy(
                        demoBalance = account.demoBalance + proceeds,
                        realizedPnl = account.realizedPnl + pnl,
                        totalTrades = account.totalTrades + 1,
                        winningTrades = account.winningTrades + if (pnl > 0) 1 else 0,
                        bestTradePnl = max(account.bestTradePnl, pnl)
                    )
                )
                dao.updateOrder(
                    order.copy(
                        price = fillPrice,
                        status = OrderStatus.EXECUTED.name,
                        realizedPnl = pnl,
                        note = "Limit triggered",
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
            _feedback.tryEmit(
                TradeFeedback.LimitFilled(
                    "Limit ${order.side} filled: ${order.quantity} ${order.symbol} @ ${InrFormatter.formatAmount(fillPrice)}"
                )
            )
        }
    }

    private suspend fun executeFillLocked(
        account: AccountEntity,
        symbol: String,
        side: OrderSide,
        orderType: OrderType,
        quantity: Int,
        fillPrice: Double,
        note: String
    ): String {
        return if (side == OrderSide.BUY) {
            val cost = fillPrice * quantity
            val existing = dao.getHolding(symbol)
            val newQty = (existing?.quantity ?: 0) + quantity
            val newTotalCost = (existing?.let { it.quantity * it.avgPrice } ?: 0.0) + cost
            dao.upsertHolding(
                HoldingEntity(
                    symbol = symbol,
                    quantity = newQty,
                    avgPrice = newTotalCost / newQty,
                    updatedAt = System.currentTimeMillis()
                )
            )
            dao.upsertAccount(
                account.copy(
                    demoBalance = (account.demoBalance - cost).coerceAtLeast(0.0),
                    totalTrades = account.totalTrades + 1
                )
            )
            dao.insertOrder(
                OrderEntity(
                    symbol = symbol,
                    side = OrderSide.BUY.name,
                    orderType = orderType.name,
                    quantity = quantity,
                    price = fillPrice,
                    status = OrderStatus.EXECUTED.name,
                    realizedPnl = 0.0,
                    note = note
                )
            )
            "Bought $quantity $symbol @ ${InrFormatter.formatAmount(fillPrice)}"
        } else {
            val existing = dao.getHolding(symbol)!!
            val proceeds = fillPrice * quantity
            val pnl = (fillPrice - existing.avgPrice) * quantity
            val remaining = existing.quantity - quantity
            if (remaining == 0) {
                dao.deleteHolding(symbol)
            } else {
                dao.upsertHolding(existing.copy(quantity = remaining, updatedAt = System.currentTimeMillis()))
            }
            dao.upsertAccount(
                account.copy(
                    demoBalance = account.demoBalance + proceeds,
                    realizedPnl = account.realizedPnl + pnl,
                    totalTrades = account.totalTrades + 1,
                    winningTrades = account.winningTrades + if (pnl > 0) 1 else 0,
                    bestTradePnl = max(account.bestTradePnl, pnl)
                )
            )
            dao.insertOrder(
                OrderEntity(
                    symbol = symbol,
                    side = OrderSide.SELL.name,
                    orderType = orderType.name,
                    quantity = quantity,
                    price = fillPrice,
                    status = OrderStatus.EXECUTED.name,
                    realizedPnl = pnl,
                    note = note
                )
            )
            val pnlTag = InrFormatter.formatAmount(pnl, showPlus = true)
            "Sold $quantity $symbol @ ${InrFormatter.formatAmount(fillPrice)} (P&L $pnlTag)"
        }
    }
}
