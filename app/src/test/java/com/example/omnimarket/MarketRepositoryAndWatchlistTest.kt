package com.example.omnimarket

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.omnimarket.core.common.ConnectivityObserver
import com.example.omnimarket.data.local.OmniMarketDatabase
import com.example.omnimarket.data.remote.CryptoDataProvider
import com.example.omnimarket.data.remote.ForexDataProvider
import com.example.omnimarket.data.remote.MetalsDataProvider
import com.example.omnimarket.data.remote.StocksDataProvider
import com.example.omnimarket.data.repository.MarketDataRepositoryImpl
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.HistoricalChartResult
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.PricePoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MarketRepositoryAndWatchlistTest {

    private lateinit var database: OmniMarketDatabase
    private val onlineFlow = MutableStateFlow(true)

    private val fakeConnectivity = object : ConnectivityObserver {
        override val isConnected: Flow<Boolean> = onlineFlow
        override fun isCurrentlyConnected(): Boolean = onlineFlow.value
    }

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, OmniMarketDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `repository persists live data to Room cache and labels offline data as CACHED`() = runTest {
        var shouldFail = false
        val repo = createRepository(
            stocksResult = {
                if (shouldFail) Result.failure(RuntimeException("Timeout"))
                else Result.success(listOf(sampleAsset("stock_AAPL", "AAPL", MarketCategory.STOCKS, 230.0)))
            }
        )

        repo.refreshAllMarkets(force = true)
        val liveSnapshot = repo.marketSnapshot.first { it.assets.any { a -> a.id == "stock_AAPL" } }
        val liveApple = liveSnapshot.assets.first { it.id == "stock_AAPL" }
        assertEquals(MarketDataStatus.DELAYED, liveApple.dataStatus)

        // Simulate offline + clear memory via new repository instance pointing to same DB
        onlineFlow.value = false
        shouldFail = true
        val offlineRepo = createRepository(stocksResult = { Result.failure(RuntimeException("Offline")) })
        offlineRepo.refreshAllMarkets(force = true)

        val cachedSnapshot = offlineRepo.marketSnapshot.first { it.assets.any { a -> a.id == "stock_AAPL" } }
        val cachedApple = cachedSnapshot.assets.first { it.id == "stock_AAPL" }
        assertEquals(MarketDataStatus.CACHED, cachedApple.dataStatus)
        assertTrue(cachedSnapshot.isOffline)
    }

    @Test
    fun `repository falls back to DEMO status when provider fails and cache is empty`() = runTest {
        onlineFlow.value = false
        val repo = createRepository(stocksResult = { Result.failure(RuntimeException("Unavailable")) })

        repo.refreshAllMarkets(force = true)
        val snapshot = repo.marketSnapshot.first { it.assets.isNotEmpty() }
        assertTrue(snapshot.assets.all { it.dataStatus == MarketDataStatus.DEMO })
    }

    @Test
    fun `watchlist supports add, reorder up and down, and remove with Room persistence`() = runTest {
        val repo = createRepository()
        val btc = sampleAsset("crypto_bitcoin", "BTC", MarketCategory.CRYPTO, 88000.0)
        val eth = sampleAsset("crypto_ethereum", "ETH", MarketCategory.CRYPTO, 3200.0)

        repo.addToWatchlist(btc)
        repo.addToWatchlist(eth)

        var entries = repo.watchlistEntries.first { it.size == 2 }
        assertEquals(listOf("crypto_bitcoin", "crypto_ethereum"), entries.map { it.assetId })

        repo.moveWatchlistItem("crypto_ethereum", moveUp = true)
        entries = repo.watchlistEntries.first { it.firstOrNull()?.assetId == "crypto_ethereum" }
        assertEquals(listOf("crypto_ethereum", "crypto_bitcoin"), entries.map { it.assetId })

        repo.removeFromWatchlist("crypto_bitcoin")
        entries = repo.watchlistEntries.first { it.size == 1 }
        assertEquals(listOf("crypto_ethereum"), entries.map { it.assetId })
    }

    private fun createRepository(
        stocksResult: suspend () -> Result<List<MarketAsset>> = {
            Result.success(listOf(sampleAsset("stock_AAPL", "AAPL", MarketCategory.STOCKS, 225.0)))
        }
    ): MarketDataRepositoryImpl {
        val stocks = object : StocksDataProvider {
            override val providerName = "Test Stocks"
            override val supportedCategories = setOf(MarketCategory.STOCKS)
            override suspend fun fetchCategoryAssets(category: MarketCategory) = stocksResult()
            override suspend fun fetchCountryStocks(country: MarketCountry) = stocksResult()
            override suspend fun fetchTicker(symbol: String) =
                Result.success(sampleAsset("stock_$symbol", symbol, MarketCategory.STOCKS, 100.0))
            override suspend fun fetchHistoricalChart(asset: MarketAsset, timeframe: ChartTimeframe) =
                HistoricalChartResult(listOf(PricePoint(1L, 100.0), PricePoint(2L, 105.0)), MarketDataStatus.DELAYED, providerName, 2L)
        }
        val forex = object : ForexDataProvider {
            override val providerName = "Test Forex"
            override val supportedCategories = setOf(MarketCategory.FOREX)
            override suspend fun fetchUsdRatesMap() = Result.success(mapOf("USD" to 1.0, "EUR" to 0.92))
            override suspend fun fetchCategoryAssets(category: MarketCategory) =
                Result.success(listOf(sampleAsset("fx_EUR_USD", "EUR/USD", MarketCategory.FOREX, 1.08)))
            override suspend fun fetchHistoricalChart(asset: MarketAsset, timeframe: ChartTimeframe) =
                HistoricalChartResult(emptyList(), MarketDataStatus.DELAYED, providerName, 2L)
        }
        val crypto = object : CryptoDataProvider {
            override val providerName = "Test Crypto"
            override val supportedCategories = setOf(MarketCategory.CRYPTO)
            override suspend fun fetchCategoryAssets(category: MarketCategory) =
                Result.success(listOf(sampleAsset("crypto_bitcoin", "BTC", MarketCategory.CRYPTO, 88000.0)))
            override suspend fun fetchHistoricalChart(asset: MarketAsset, timeframe: ChartTimeframe) =
                HistoricalChartResult(emptyList(), MarketDataStatus.DELAYED, providerName, 2L)
        }
        val metals = object : MetalsDataProvider {
            override val providerName = "Test Metals"
            override val supportedCategories = setOf(MarketCategory.GOLD, MarketCategory.SILVER)
            override suspend fun fetchCategoryAssets(category: MarketCategory) =
                Result.success(listOf(sampleAsset("metal_XAU", "XAU", category, 2680.0)))
            override suspend fun fetchHistoricalChart(asset: MarketAsset, timeframe: ChartTimeframe) =
                HistoricalChartResult(emptyList(), MarketDataStatus.LIVE, providerName, 2L)
        }
        return MarketDataRepositoryImpl(
            stocksProvider = stocks,
            forexProvider = forex,
            cryptoProvider = crypto,
            metalsProvider = metals,
            watchlistDao = database.watchlistDao(),
            cacheDao = database.marketCacheDao(),
            connectivityObserver = fakeConnectivity
        )
    }

    private fun sampleAsset(
        id: String,
        symbol: String,
        category: MarketCategory,
        price: Double
    ): MarketAsset = MarketAsset(
        id = id,
        symbol = symbol,
        name = symbol,
        category = category,
        currentPrice = price,
        previousClose = price * 0.98,
        changePercent = 2.04,
        currencyCode = "USD",
        exchangeOrSource = "Test Exchange",
        supportedTimeframes = listOf(ChartTimeframe.D1, ChartTimeframe.W1),
        dataStatus = MarketDataStatus.DELAYED,
        providerName = "Test Provider",
        lastUpdatedEpochMs = 1_700_000_000_000L
    )
}
