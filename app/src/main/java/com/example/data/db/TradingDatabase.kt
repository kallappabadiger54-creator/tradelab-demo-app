package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        AccountEntity::class,
        HoldingEntity::class,
        OrderEntity::class,
        WatchlistEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TradingDatabase : RoomDatabase() {
    abstract fun tradingDao(): TradingDao

    companion object {
        @Volatile
        private var INSTANCE: TradingDatabase? = null

        private val seedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val DEFAULT_WATCHLIST = listOf(
            "RELIANCE", "TCS", "HDFCBANK", "TATAMOTORS", "INFY"
        )

        fun getInstance(context: Context): TradingDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TradingDatabase::class.java,
                    "tradelab_db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedScope.launch {
                                val dao = getInstance(context).tradingDao()
                                seedDefaultsIfNeeded(dao)
                            }
                        }
                    })
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        suspend fun seedDefaultsIfNeeded(dao: TradingDao) {
            if (dao.getAccount() == null) {
                dao.upsertAccount(AccountEntity())
                DEFAULT_WATCHLIST.forEach { symbol ->
                    dao.insertWatchlist(WatchlistEntity(symbol = symbol))
                }
            }
        }
    }
}
