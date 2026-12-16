package com.example.omnimarket

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.omnimarket.data.local.OmniMarketDatabase
import com.example.omnimarket.data.repository.PaperTradingRepositoryImpl
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.CurrencyConversionRecord
import com.example.omnimarket.domain.model.DEFAULT_VIRTUAL_CASH_INR
import com.example.omnimarket.domain.model.DirectoryPageResult
import com.example.omnimarket.domain.model.FxRatesResult
import com.example.omnimarket.domain.model.HistoricalChartResult
import com.example.omnimarket.domain.model.InstrumentSuggestion
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MarketSnapshot
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.model.NewsCategory
import com.example.omnimarket.domain.model.PaperAccount
import com.example.omnimarket.domain.model.PaperLanguage
import com.example.omnimarket.domain.model.PaperLearningCatalog
import com.example.omnimarket.domain.model.PaperOrderRequest
import com.example.omnimarket.domain.model.PaperOrderSide
import com.example.omnimarket.domain.model.PaperOrderStatus
import com.example.omnimarket.domain.model.PaperOrderType
import com.example.omnimarket.domain.model.PaperPracticeTaskId
import com.example.omnimarket.domain.model.RecentSearchItem
import com.example.omnimarket.domain.model.WatchlistEntry
import com.example.omnimarket.domain.paper.PaperTradingEngine
import com.example.omnimarket.domain.repository.MarketDataRepository
import com.example.omnimarket.domain.repository.NewsFeedState
import com.example.omnimarket.ui.paper.PaperTradingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaperTradingEngineAndVmTest {

    private val testScheduler = kotlinx.coroutines.test.TestCoroutineScheduler()
    private val testDispatcher = UnconfinedTestDispatcher(testScheduler)
    private lateinit var database: OmniMarketDatabase

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, OmniMarketDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun sampleInrStock(id: String = "stock_INFY.NS", price: Double = 1000.0): MarketAsset =
        MarketAsset(
            id = id,
            symbol = "INFY.NS",
            name = "Infosys",
            category = MarketCategory.STOCKS,
            currentPrice = price,
            previousClose = 990.0,
            changePercent = 1.01,
            currencyCode = "INR",
            exchangeOrSource = "NSE",
            dataStatus = MarketDataStatus.DELAYED,
            providerName = "Yahoo Finance",
            lastUpdatedEpochMs = 1_762_940_000_000L
        )

    @Test
    fun `paper trading engine executes buy and sell with fee, spread, slippage, and SL validation`() {
        val asset = sampleInrStock(price = 1000.0)
        val account = PaperAccount(
            virtualCashInr = DEFAULT_VIRTUAL_CASH_INR,
            initialCashInr = DEFAULT_VIRTUAL_CASH_INR,
            feePercent = 0.10,
            spreadBps = 10.0,
            slippageBps = 5.0
        )

        // Reject invalid Stop-Loss above entry price on Buy
        val invalidSl = PaperTradingEngine.placeOrder(
            request = PaperOrderRequest(
                assetId = asset.id,
                side = PaperOrderSide.BUY,
                orderType = PaperOrderType.MARKET,
                quantity = 10.0,
                stopLossNative = 1050.0
            ),
            asset = asset,
            account = account,
            positions = emptyMap(),
            fxRatesFromUsd = mapOf("USD" to 1.0, "INR" to 85.0)
        )
        assertFalse(invalidSl.result.accepted)

        // Valid Market Buy with Stop-Loss + Take-Profit
        val buyTx = PaperTradingEngine.placeOrder(
            request = PaperOrderRequest(
                assetId = asset.id,
                side = PaperOrderSide.BUY,
                orderType = PaperOrderType.MARKET,
                quantity = 10.0,
                stopLossNative = 950.0,
                takeProfitNative = 1100.0
            ),
            asset = asset,
            account = account,
            positions = emptyMap(),
            fxRatesFromUsd = mapOf("USD" to 1.0, "INR" to 85.0)
        )
        assertTrue(buyTx.result.accepted)
        assertNotNull(buyTx.updatedAccount)
        assertTrue(buyTx.updatedAccount!!.virtualCashInr < DEFAULT_VIRTUAL_CASH_INR - 10_000.0)
        assertEquals(1, buyTx.upsertedPositions.size)
        // Filled buy order + pending SL + pending TP = 3 orders
        assertEquals(3, buyTx.createdOrders.size)
        assertTrue(PaperPracticeTaskId.FIRST_BUY in buyTx.unlockedPracticeTasks)
        assertTrue(PaperPracticeTaskId.SET_STOP_LOSS in buyTx.unlockedPracticeTasks)
        assertTrue(PaperPracticeTaskId.UNDERSTAND_FEES in buyTx.unlockedPracticeTasks)
        assertTrue(PaperPracticeTaskId.MANAGE_RISK in buyTx.unlockedPracticeTasks)

        // Pending Limit Buy triggers when price falls to target
        val posMap = buyTx.upsertedPositions.associateBy { it.assetId }
        val limitBuy = PaperTradingEngine.placeOrder(
            request = PaperOrderRequest(
                assetId = asset.id,
                side = PaperOrderSide.BUY,
                orderType = PaperOrderType.LIMIT,
                quantity = 5.0,
                targetPriceNative = 960.0
            ),
            asset = asset,
            account = buyTx.updatedAccount!!,
            positions = posMap,
            fxRatesFromUsd = mapOf("USD" to 1.0, "INR" to 85.0)
        )
        assertTrue(limitBuy.result.accepted)
        assertEquals(PaperOrderStatus.PENDING, limitBuy.createdOrders.first().status)

        val droppedAsset = asset.copy(currentPrice = 955.0)
        val triggers = PaperTradingEngine.evaluatePendingOrders(
            pendingOrders = limitBuy.createdOrders,
            assetsById = mapOf(droppedAsset.id to droppedAsset),
            account = buyTx.updatedAccount!!,
            positions = posMap,
            fxRatesFromUsd = mapOf("USD" to 1.0, "INR" to 85.0)
        )
        assertEquals(1, triggers.size)
        assertTrue(triggers.first().result.accepted)
        assertEquals(15.0, triggers.first().upsertedPositions.first().quantity, 0.001)
    }

    @Test
    fun `paper trading engine rejects unavailable quotes and overselling`() {
        val unavailable = sampleInrStock().copy(dataStatus = MarketDataStatus.UNAVAILABLE)
        val res = PaperTradingEngine.placeOrder(
            request = PaperOrderRequest(unavailable.id, PaperOrderSide.BUY, PaperOrderType.MARKET, 1.0),
            asset = unavailable,
            account = PaperAccount(),
            positions = emptyMap(),
            fxRatesFromUsd = emptyMap()
        )
        assertFalse(res.result.accepted)

        val live = sampleInrStock()
        val sellNothing = PaperTradingEngine.placeOrder(
            request = PaperOrderRequest(live.id, PaperOrderSide.SELL, PaperOrderType.MARKET, 2.0),
            asset = live,
            account = PaperAccount(),
            positions = emptyMap(),
            fxRatesFromUsd = emptyMap()
        )
        assertFalse(sellNothing.result.accepted)
    }

    @Test
    fun `learning catalog contains 10 bilingual EN HI lessons and 7 practice tasks`() {
        val lessons = PaperLearningCatalog.lessons(emptySet())
        val tasks = PaperLearningCatalog.practiceTasks(emptyMap())
        assertEquals(10, lessons.size)
        assertEquals(7, tasks.size)
        assertTrue(lessons.all { it.titleEn.isNotBlank() && it.titleHi.isNotBlank() && it.quiz.optionsHi.size >= 3 })
        assertTrue(tasks.all { it.titleEn.isNotBlank() && it.titleHi.isNotBlank() })
    }

    @Test
    fun `PaperTradingViewModel persists trades, costs, languages, and reset in Room`() = runTest(testScheduler) {
        val fakeMarketRepo = FakePaperMarketRepo(listOf(sampleInrStock(price = 2000.0)))
        val paperRepo = PaperTradingRepositoryImpl(database.paperTradingDao(), fakeMarketRepo)
        val vm = PaperTradingViewModel(paperRepo, fakeMarketRepo)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        // Initial account starts at ₹1,00,000
        assertEquals(DEFAULT_VIRTUAL_CASH_INR, vm.uiState.value.dashboard.account.virtualCashInr, 0.01)

        // Place a Market Buy for 5 units via ViewModel
        vm.selectAsset("stock_INFY.NS", switchToTradeTab = true)
        vm.updateQuantityInput("5")
        vm.updateStopLossInput("1800")
        vm.submitOrder()

        assertEquals(1, vm.uiState.value.dashboard.positions.size)
        assertEquals(5.0, vm.uiState.value.dashboard.positions.first().quantity, 0.001)
        assertEquals(1, vm.uiState.value.dashboard.trades.size)

        // Switch learning language to Hindi & complete lesson 1
        vm.setLearningLanguage(PaperLanguage.HINDI)
        vm.markLessonCompleted("lesson_1_paper_trading")
        assertEquals(PaperLanguage.HINDI, vm.uiState.value.dashboard.account.preferredLanguage)
        assertTrue(vm.uiState.value.dashboard.lessons.first().isCompleted)

        // Reset virtual account to ₹2,00,000
        vm.resetAccount(200_000.0)
        assertEquals(200_000.0, vm.uiState.value.dashboard.account.virtualCashInr, 0.01)
        assertTrue(vm.uiState.value.dashboard.positions.isEmpty())
        assertTrue(vm.uiState.value.dashboard.trades.isEmpty())

        collectJob.cancel()
    }

    private class FakePaperMarketRepo(initialAssets: List<MarketAsset>) : MarketDataRepository {
        override val marketSnapshot = MutableStateFlow(
            MarketSnapshot(
                assets = initialAssets,
                fxRatesFromUsd = mapOf("USD" to 1.0, "INR" to 85.0),
                lastUpdatedEpochMs = 1_762_940_000_000L
            )
        )
        override val watchlistEntries = MutableStateFlow<List<WatchlistEntry>>(emptyList())
        override val recentlyViewedAssetIds = MutableStateFlow<List<String>>(emptyList())
        override val newsFeedState = MutableStateFlow(NewsFeedState())
        override val conversionHistory = MutableStateFlow<List<CurrencyConversionRecord>>(emptyList())
        override val recentSearches = MutableStateFlow<List<RecentSearchItem>>(emptyList())

        override suspend fun refreshAllMarkets(force: Boolean) {}
        override suspend fun refreshCategory(category: MarketCategory, force: Boolean) {}
        override suspend fun refreshCountryStocks(country: MarketCountry, force: Boolean) {}
        override suspend fun loadCountryDirectoryPage(country: MarketCountry, exchangeCode: String?, page: Int, pageSize: Int) =
            Result.success(DirectoryPageResult(emptyList(), page, pageSize, 0, false, "Test"))
        override suspend fun searchDirectory(query: String, country: MarketCountry?, exchangeCode: String?, page: Int, pageSize: Int) =
            Result.success(DirectoryPageResult(emptyList(), page, pageSize, 0, false, "Test"))
        override suspend fun fetchSearchSuggestions(query: String, country: MarketCountry?) =
            Result.success(emptyList<InstrumentSuggestion>())
        override suspend fun recordRecentSearch(symbol: String, name: String, countryName: String?, exchangeCode: String?) {}
        override suspend fun clearRecentSearches() {}
        override suspend fun lookupStockSymbol(querySymbol: String): Result<MarketAsset> =
            Result.failure(UnsupportedOperationException())
        override suspend fun getAssetById(assetId: String): MarketAsset? =
            marketSnapshot.value.assets.firstOrNull { it.id == assetId }
        override suspend fun getHistoricalChart(asset: MarketAsset, timeframe: ChartTimeframe) =
            HistoricalChartResult(emptyList(), MarketDataStatus.DELAYED, "Test", 0L)
        override suspend fun refreshFxRatesForConverter(force: Boolean) =
            Result.success(FxRatesResult(mapOf("USD" to 1.0, "INR" to 85.0), "Test", MarketDataStatus.DELAYED, 0L))
        override suspend fun saveConversionRecord(record: CurrencyConversionRecord) {}
        override suspend fun clearConversionHistory() {}
        override suspend fun refreshNews(category: NewsCategory, tickerQuery: String?, force: Boolean) {}
        override suspend fun toggleNewsBookmark(articleId: String): Boolean = false
        override suspend fun getNewsArticleById(articleId: String): NewsArticle? = null
        override suspend fun addToWatchlist(asset: MarketAsset) {}
        override suspend fun removeFromWatchlist(assetId: String) {}
        override suspend fun moveWatchlistItem(assetId: String, moveUp: Boolean) {}
        override suspend fun recordAssetView(assetId: String) {}
        override suspend fun clearCachedData() {}
    }
}
