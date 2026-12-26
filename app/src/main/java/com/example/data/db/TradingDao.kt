package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TradingDao {
    // Account
    @Query("SELECT * FROM account WHERE id = 1")
    fun observeAccount(): Flow<AccountEntity?>

    @Query("SELECT * FROM account WHERE id = 1")
    suspend fun getAccount(): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity)

    // Holdings
    @Query("SELECT * FROM holdings ORDER BY updatedAt DESC")
    fun observeHoldings(): Flow<List<HoldingEntity>>

    @Query("SELECT * FROM holdings")
    suspend fun getAllHoldings(): List<HoldingEntity>

    @Query("SELECT * FROM holdings WHERE symbol = :symbol")
    suspend fun getHolding(symbol: String): HoldingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHolding(holding: HoldingEntity)

    @Query("DELETE FROM holdings WHERE symbol = :symbol")
    suspend fun deleteHolding(symbol: String)

    @Query("DELETE FROM holdings")
    suspend fun clearHoldings()

    // Orders
    @Query("SELECT * FROM orders ORDER BY timestamp DESC")
    fun observeOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE status = 'PENDING' ORDER BY timestamp ASC")
    suspend fun getPendingOrders(): List<OrderEntity>

    @Query("SELECT * FROM orders WHERE id = :id")
    suspend fun getOrderById(id: Long): OrderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity): Long

    @Update
    suspend fun updateOrder(order: OrderEntity)

    @Query("DELETE FROM orders")
    suspend fun clearOrders()

    // Watchlist
    @Query("SELECT * FROM watchlist ORDER BY addedAt ASC")
    fun observeWatchlist(): Flow<List<WatchlistEntity>>

    @Query("SELECT * FROM watchlist WHERE symbol = :symbol")
    suspend fun getWatchlistItem(symbol: String): WatchlistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchlist(item: WatchlistEntity)

    @Query("DELETE FROM watchlist WHERE symbol = :symbol")
    suspend fun deleteWatchlist(symbol: String)

    @Transaction
    suspend fun resetAccountData(keepThemeDark: Boolean, newResetCount: Int, startingCapital: Double) {
        clearHoldings()
        clearOrders()
        upsertAccount(
            AccountEntity(
                id = 1,
                demoBalance = startingCapital,
                startingCapital = startingCapital,
                realizedPnl = 0.0,
                totalTrades = 0,
                winningTrades = 0,
                bestTradePnl = 0.0,
                isDarkTheme = keepThemeDark,
                resetCount = newResetCount
            )
        )
    }
}
