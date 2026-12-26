package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.DEFAULT_DEMO_BALANCE

@Entity(tableName = "account")
data class AccountEntity(
    @PrimaryKey val id: Int = 1,
    val demoBalance: Double = DEFAULT_DEMO_BALANCE,
    val startingCapital: Double = DEFAULT_DEMO_BALANCE,
    val realizedPnl: Double = 0.0,
    val totalTrades: Int = 0,
    val winningTrades: Int = 0,
    val bestTradePnl: Double = 0.0,
    val isDarkTheme: Boolean = true,
    val resetCount: Int = 0
)

@Entity(tableName = "holdings")
data class HoldingEntity(
    @PrimaryKey val symbol: String,
    val quantity: Int,
    val avgPrice: Double,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val side: String,       // "BUY" | "SELL"
    val orderType: String,  // "MARKET" | "LIMIT"
    val quantity: Int,
    val price: Double,      // Execution price or Limit price
    val status: String,     // "PENDING" | "EXECUTED" | "CANCELLED"
    val realizedPnl: Double = 0.0,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val symbol: String,
    val addedAt: Long = System.currentTimeMillis()
)
