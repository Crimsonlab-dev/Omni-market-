package com.example.omnimarket.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WatchlistEntity::class,
        CachedAssetEntity::class,
        RecentlyViewedEntity::class,
        CachedNewsEntity::class,
        ConversionHistoryEntity::class,
        RecentSearchEntity::class,
        PaperAccountEntity::class,
        PaperPositionEntity::class,
        PaperOrderEntity::class,
        PaperTradeEntity::class,
        PaperLessonProgressEntity::class,
        PaperPracticeProgressEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class OmniMarketDatabase : RoomDatabase() {
    abstract fun watchlistDao(): WatchlistDao
    abstract fun marketCacheDao(): MarketCacheDao
    abstract fun newsCacheDao(): NewsCacheDao
    abstract fun conversionHistoryDao(): ConversionHistoryDao
    abstract fun recentSearchDao(): RecentSearchDao
    abstract fun paperTradingDao(): PaperTradingDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_assets ADD COLUMN countryCode TEXT")
                db.execSQL("ALTER TABLE cached_assets ADD COLUMN countryName TEXT")
                db.execSQL("ALTER TABLE cached_assets ADD COLUMN exchangeCode TEXT")
                db.execSQL("ALTER TABLE cached_assets ADD COLUMN isIndex INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cached_assets ADD COLUMN isMostActive INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cached_news (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        sourceName TEXT NOT NULL,
                        publishedAtEpochMs INTEGER NOT NULL,
                        articleUrl TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        relatedTicker TEXT,
                        cachedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS conversion_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        amount REAL NOT NULL,
                        fromCurrency TEXT NOT NULL,
                        toCurrency TEXT NOT NULL,
                        rate REAL NOT NULL,
                        convertedAmount REAL NOT NULL,
                        providerName TEXT NOT NULL,
                        timestampEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recent_searches (
                        symbol TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        countryName TEXT,
                        exchangeCode TEXT,
                        searchedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_assets ADD COLUMN openPrice REAL")
                db.execSQL("ALTER TABLE cached_assets ADD COLUMN marketSessionStateName TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE cached_assets ADD COLUMN exchangeTimezone TEXT")
                db.execSQL("ALTER TABLE cached_assets ADD COLUMN dataDelayMinutes INTEGER")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_news ADD COLUMN imageUrl TEXT")
                db.execSQL("ALTER TABLE cached_news ADD COLUMN isBookmarked INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cached_news ADD COLUMN isBreaking INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_news ADD COLUMN videoEmbedUrl TEXT")
                db.execSQL("ALTER TABLE cached_news ADD COLUMN videoDurationLabel TEXT")
                db.execSQL("ALTER TABLE cached_news ADD COLUMN isVideo INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS paper_account (
                        id INTEGER NOT NULL PRIMARY KEY,
                        virtualCashInr REAL NOT NULL,
                        initialCashInr REAL NOT NULL,
                        realizedPnlInr REAL NOT NULL,
                        feePercent REAL NOT NULL,
                        spreadBps REAL NOT NULL,
                        slippageBps REAL NOT NULL,
                        preferredLanguageName TEXT NOT NULL,
                        resetCount INTEGER NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS paper_positions (
                        assetId TEXT NOT NULL PRIMARY KEY,
                        symbol TEXT NOT NULL,
                        name TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        currencyCode TEXT NOT NULL,
                        quantity REAL NOT NULL,
                        avgEntryNative REAL NOT NULL,
                        avgEntryInr REAL NOT NULL,
                        stopLossNative REAL,
                        takeProfitNative REAL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS paper_orders (
                        id TEXT NOT NULL PRIMARY KEY,
                        assetId TEXT NOT NULL,
                        symbol TEXT NOT NULL,
                        name TEXT NOT NULL,
                        currencyCode TEXT NOT NULL,
                        sideName TEXT NOT NULL,
                        orderTypeName TEXT NOT NULL,
                        statusName TEXT NOT NULL,
                        quantity REAL NOT NULL,
                        limitOrStopPriceNative REAL,
                        stopLossNative REAL,
                        takeProfitNative REAL,
                        executedPriceNative REAL,
                        executedPriceInr REAL,
                        feeInr REAL NOT NULL,
                        totalInr REAL NOT NULL,
                        note TEXT NOT NULL,
                        createdAtEpochMs INTEGER NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS paper_trades (
                        id TEXT NOT NULL PRIMARY KEY,
                        orderId TEXT NOT NULL,
                        assetId TEXT NOT NULL,
                        symbol TEXT NOT NULL,
                        name TEXT NOT NULL,
                        currencyCode TEXT NOT NULL,
                        sideName TEXT NOT NULL,
                        orderTypeName TEXT NOT NULL,
                        quantity REAL NOT NULL,
                        executionPriceNative REAL NOT NULL,
                        executionPriceInr REAL NOT NULL,
                        fxToInr REAL NOT NULL,
                        feeInr REAL NOT NULL,
                        grossInr REAL NOT NULL,
                        netInr REAL NOT NULL,
                        realizedPnlInr REAL,
                        isLosingTrade INTEGER NOT NULL,
                        executedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS paper_lesson_progress (
                        lessonId TEXT NOT NULL PRIMARY KEY,
                        completedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS paper_practice_progress (
                        taskId TEXT NOT NULL PRIMARY KEY,
                        completedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): OmniMarketDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                OmniMarketDatabase::class.java,
                "omnimarket.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
