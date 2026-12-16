package com.example.omnimarket.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchlistDao {
    @Query("SELECT * FROM watchlist ORDER BY sortOrder ASC, addedAtEpochMs ASC")
    fun observeWatchlist(): Flow<List<WatchlistEntity>>

    @Query("SELECT * FROM watchlist ORDER BY sortOrder ASC, addedAtEpochMs ASC")
    suspend fun getWatchlistOnce(): List<WatchlistEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM watchlist")
    suspend fun getMaxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WatchlistEntity)

    @Update
    suspend fun updateAll(entities: List<WatchlistEntity>)

    @Query("DELETE FROM watchlist WHERE assetId = :assetId")
    suspend fun deleteByAssetId(assetId: String)
}

@Dao
interface MarketCacheDao {
    @Query("SELECT * FROM cached_assets")
    fun observeCachedAssets(): Flow<List<CachedAssetEntity>>

    @Query("SELECT * FROM cached_assets WHERE categoryName = :categoryName")
    suspend fun getByCategory(categoryName: String): List<CachedAssetEntity>

    @Query("SELECT * FROM cached_assets WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CachedAssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedAssetEntity>)

    @Query("DELETE FROM cached_assets")
    suspend fun clearAllCache()

    @Query("SELECT assetId FROM recently_viewed ORDER BY viewedAtEpochMs DESC LIMIT 10")
    fun observeRecentlyViewedIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentlyViewed(entity: RecentlyViewedEntity)

    @Query("DELETE FROM recently_viewed")
    suspend fun clearRecentlyViewed()
}

@Dao
interface NewsCacheDao {
    @Query("SELECT * FROM cached_news ORDER BY publishedAtEpochMs DESC LIMIT 120")
    fun observeNews(): Flow<List<CachedNewsEntity>>

    @Query("SELECT * FROM cached_news WHERE categoryName = :categoryName ORDER BY publishedAtEpochMs DESC LIMIT 60")
    suspend fun getByCategory(categoryName: String): List<CachedNewsEntity>

    @Query("SELECT * FROM cached_news ORDER BY publishedAtEpochMs DESC LIMIT 120")
    suspend fun getAllOnce(): List<CachedNewsEntity>

    @Query("SELECT * FROM cached_news WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CachedNewsEntity?

    @Query("SELECT id FROM cached_news WHERE isBookmarked = 1")
    suspend fun getBookmarkedIds(): List<String>

    @Query("UPDATE cached_news SET isBookmarked = :bookmarked WHERE id = :articleId")
    suspend fun setBookmarked(articleId: String, bookmarked: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedNewsEntity>)

    @Query("DELETE FROM cached_news WHERE isBookmarked = 0")
    suspend fun clearAll()
}

@Dao
interface ConversionHistoryDao {
    @Query("SELECT * FROM conversion_history ORDER BY timestampEpochMs DESC LIMIT 30")
    fun observeHistory(): Flow<List<ConversionHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ConversionHistoryEntity)

    @Query("DELETE FROM conversion_history")
    suspend fun clearHistory()
}

@Dao
interface RecentSearchDao {
    @Query("SELECT * FROM recent_searches ORDER BY searchedAtEpochMs DESC LIMIT 12")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentSearchEntity)

    @Query("DELETE FROM recent_searches")
    suspend fun clearAll()
}

@Dao
interface PaperTradingDao {
    @Query("SELECT * FROM paper_account WHERE id = 1 LIMIT 1")
    fun observeAccount(): Flow<PaperAccountEntity?>

    @Query("SELECT * FROM paper_account WHERE id = 1 LIMIT 1")
    suspend fun getAccountOnce(): PaperAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: PaperAccountEntity)

    @Query("SELECT * FROM paper_positions ORDER BY updatedAtEpochMs DESC")
    fun observePositions(): Flow<List<PaperPositionEntity>>

    @Query("SELECT * FROM paper_positions ORDER BY updatedAtEpochMs DESC")
    suspend fun getPositionsOnce(): List<PaperPositionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosition(position: PaperPositionEntity)

    @Query("DELETE FROM paper_positions WHERE assetId = :assetId")
    suspend fun deletePosition(assetId: String)

    @Query("DELETE FROM paper_positions")
    suspend fun clearPositions()

    @Query("SELECT * FROM paper_orders ORDER BY createdAtEpochMs DESC LIMIT 120")
    fun observeOrders(): Flow<List<PaperOrderEntity>>

    @Query("SELECT * FROM paper_orders WHERE statusName = 'PENDING' ORDER BY createdAtEpochMs ASC")
    suspend fun getPendingOrdersOnce(): List<PaperOrderEntity>

    @Query("SELECT * FROM paper_orders WHERE id = :orderId LIMIT 1")
    suspend fun getOrderById(orderId: String): PaperOrderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrders(orders: List<PaperOrderEntity>)

    @Query("DELETE FROM paper_orders")
    suspend fun clearOrders()

    @Query("SELECT * FROM paper_trades ORDER BY executedAtEpochMs DESC LIMIT 200")
    fun observeTrades(): Flow<List<PaperTradeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrades(trades: List<PaperTradeEntity>)

    @Query("DELETE FROM paper_trades")
    suspend fun clearTrades()

    @Query("SELECT * FROM paper_lesson_progress")
    fun observeCompletedLessons(): Flow<List<PaperLessonProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markLessonCompleted(entity: PaperLessonProgressEntity)

    @Query("SELECT * FROM paper_practice_progress")
    fun observeCompletedPractice(): Flow<List<PaperPracticeProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markPracticeCompleted(entity: PaperPracticeProgressEntity)
}

