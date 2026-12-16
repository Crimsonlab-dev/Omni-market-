package com.example.omnimarket

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.omnimarket.data.local.OmniMarketDatabase
import com.example.omnimarket.data.remote.RssNewsProvider
import com.example.omnimarket.data.repository.PaperTradingRepositoryImpl
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.CurrencyConversionRecord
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
import com.example.omnimarket.domain.model.PaperLearningCatalog
import com.example.omnimarket.domain.model.PaperOrderSide
import com.example.omnimarket.domain.model.PaperOrderType
import com.example.omnimarket.domain.model.PaperPosition
import com.example.omnimarket.domain.model.PaperTradeRecord
import com.example.omnimarket.domain.model.RecentSearchItem
import com.example.omnimarket.domain.model.WatchlistEntry
import com.example.omnimarket.domain.paper.PaperTradingEngine
import com.example.omnimarket.domain.repository.MarketDataRepository
import com.example.omnimarket.domain.repository.NewsFeedState
import com.example.omnimarket.ui.components.CandleViewportState
import com.example.omnimarket.ui.components.ChartViewportCalculator
import com.example.omnimarket.ui.news.YouTubeEmbedHelper
import com.example.omnimarket.ui.paper.PaperTradingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OmniMarketV43FeaturesTest {

    private val testScheduler = TestCoroutineScheduler()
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

    // -------------------------------------------------------------------------
    // Batch 2: Advanced Chart Zoom (3-5 Candles + Focal Point + Pan Clamping)
    // -------------------------------------------------------------------------

    @Test
    fun `chart viewport calculator zooms down to 3 candles and preserves focal point`() {
        val total = 60
        var viewport = CandleViewportState(visibleCountFloat = 40f, startIndexFloat = 10f)

        // Zoom in aggressively around center (centroidFraction = 0.5f)
        repeat(8) {
            viewport = ChartViewportCalculator.applyZoomAndPan(
                current = viewport,
                totalCandles = total,
                zoomChange = 1.6f,
                panXPx = 0f,
                centroidFraction = 0.5f,
                plotWidthPx = 900f
            )
        }

        assertEquals(3f, viewport.visibleCountFloat, 0.001f)
        // Center of initial window was 10 + 0.5 * 40 = 30.0
        val zoomedCenter = viewport.startIndexFloat + 0.5f * viewport.visibleCountFloat
        assertEquals(30f, zoomedCenter, 0.05f)

        // Pan beyond right edge and verify clean clamping
        val pannedRight = ChartViewportCalculator.applyZoomAndPan(
            current = viewport,
            totalCandles = total,
            zoomChange = 1f,
            panXPx = -10_000f,
            centroidFraction = 0.5f,
            plotWidthPx = 900f
        )
        assertEquals(total - pannedRight.visibleCountFloat, pannedRight.startIndexFloat, 0.001f)
    }

    // -------------------------------------------------------------------------
    // Batch 3: YouTube Error 153 Fix & Resilient RSS Provider Error Reporting
    // -------------------------------------------------------------------------

    @Test
    fun `youtube embed helper extracts IDs from all URL forms and builds origin-bound IFrame HTML`() {
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubeEmbedHelper.extractVideoId("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?playsinline=1&rel=0", null)
        )
        assertEquals(
            "abc123XYZ89",
            YouTubeEmbedHelper.extractVideoId(null, "https://www.youtube.com/watch?v=abc123XYZ89")
        )
        assertEquals(
            "shortID9988",
            YouTubeEmbedHelper.extractVideoId(null, "https://youtu.be/shortID9988?t=12")
        )
        assertEquals(
            "liveStream77",
            YouTubeEmbedHelper.extractVideoId(null, "https://www.youtube.com/live/liveStream77")
        )
        assertNull(YouTubeEmbedHelper.extractVideoId("https://example.com/news", "https://example.com/article"))

        val html = YouTubeEmbedHelper.buildIFrameHtml("dQw4w9WgXcQ")
        assertTrue(html.contains("origin: '${YouTubeEmbedHelper.OMNI_PLAYER_ORIGIN}'"))
        assertTrue(html.contains("enablejsapi: 1"))
        assertTrue(html.contains("https://www.youtube.com/iframe_api"))
        assertTrue(html.contains("OmniYtBridge.onPlayerError"))
        assertTrue(YouTubeEmbedHelper.playerErrorDescription(153).contains("153"))
    }

    @Test
    fun `rss news provider propagates failure when all feeds fail and succeeds on partial feed recovery`() = runTest {
        val allFailClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(503)
                    .message("Service Unavailable")
                    .body("".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()

        val failingProvider = RssNewsProvider(allFailClient)
        val failResult = failingProvider.fetchNews(NewsCategory.VIDEOS)
        assertTrue("Expected failure when all video feeds fail", failResult.isFailure)

        val atomFeed = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/">
              <title>Bloomberg Television</title>
              <entry>
                <id>yt:video:mktVideo01</id>
                <yt:videoId>mktVideo01</yt:videoId>
                <title>Wall Street Closing Bell &amp; Fed Outlook</title>
                <link rel="alternate" href="https://www.youtube.com/watch?v=mktVideo01" />
                <author><name>Bloomberg Television</name></author>
                <published>2026-11-12T15:00:00+00:00</published>
              </entry>
            </feed>
        """.trimIndent()

        var requestIndex = 0
        val partialClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                requestIndex++
                if (requestIndex == 1) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(500)
                        .message("Internal Error")
                        .body("".toResponseBody("text/plain".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(atomFeed.toResponseBody("application/atom+xml".toMediaType()))
                        .build()
                }
            }
            .build()

        val recoveringProvider = RssNewsProvider(partialClient)
        val okResult = recoveringProvider.fetchNews(NewsCategory.VIDEOS)
        assertTrue("Expected success when at least one video feed succeeds", okResult.isSuccess)
        val videos = okResult.getOrThrow()
        assertEquals(1, videos.size)
        assertTrue(videos.first().isVideo)
        assertEquals("Bloomberg Television", videos.first().sourceName)
    }

    // -------------------------------------------------------------------------
    // Batch 4: Today's P&L + Educational Mutual Funds & SIP + Beginner/Advanced
    // -------------------------------------------------------------------------

    @Test
    fun `paper trading engine calculates todays pnl from previousClose and intraday realized trades`() {
        val nowMs = 1_762_945_000_000L
        val infy = MarketAsset(
            id = "stock_INFY.NS",
            symbol = "INFY.NS",
            name = "Infosys",
            category = MarketCategory.STOCKS,
            currentPrice = 1520.0,
            previousClose = 1500.0,
            changePercent = 1.33,
            currencyCode = "INR",
            exchangeOrSource = "NSE",
            dataStatus = MarketDataStatus.DELAYED,
            providerName = "Yahoo Finance",
            lastUpdatedEpochMs = nowMs
        )
        val openPos = PaperPosition(
            assetId = infy.id,
            symbol = infy.symbol,
            name = infy.name,
            category = infy.category,
            currencyCode = "INR",
            quantity = 10.0,
            avgEntryNative = 1450.0,
            avgEntryInr = 1450.0,
            currentPriceNative = 1520.0,
            currentPriceInr = 1520.0,
            marketValueInr = 15_200.0,
            unrealizedPnlInr = 700.0,
            unrealizedPnlPercent = 4.83,
            updatedAtEpochMs = nowMs
        )
        val sameDaySellTrade = PaperTradeRecord(
            id = "trd_today_1",
            orderId = "ord_1",
            assetId = "stock_TCS.NS",
            symbol = "TCS.NS",
            name = "TCS",
            currencyCode = "INR",
            side = PaperOrderSide.SELL,
            orderType = PaperOrderType.MARKET,
            quantity = 2.0,
            executionPriceNative = 3900.0,
            executionPriceInr = 3900.0,
            fxToInr = 1.0,
            feeInr = 4.0,
            grossInr = 7800.0,
            netInr = 7796.0,
            realizedPnlInr = 350.0,
            isLosingTrade = false,
            executedAtEpochMs = nowMs - 60_000L
        )

        val dashboard = PaperTradingEngine.buildDashboardState(
            account = PaperAccount(virtualCashInr = 85_000.0, initialCashInr = 100_000.0),
            positions = listOf(openPos),
            orders = emptyList(),
            trades = listOf(sameDaySellTrade),
            completedLessonIds = emptySet(),
            completedPracticeMap = emptyMap(),
            assetsById = mapOf(infy.id to infy),
            fxRatesFromUsd = mapOf("USD" to 1.0, "INR" to 85.0),
            nowEpochMs = nowMs
        )

        // Open pos today change: (1520 - 1500) * 10 = +200.0; Today realized sell: +350.0 => +550.0
        assertEquals(200.0, dashboard.positions.first().todayPnlInr, 0.01)
        assertEquals(550.0, dashboard.todayPnlInr, 0.01)
        assertTrue(dashboard.todayPnlPercent > 0.0)
    }

    @Test
    fun `sip simulator and bilingual mutual fund catalog produce accurate illustrative math`() {
        val sip = PaperTradingEngine.simulateSip(
            monthlyInvestmentInr = 5000.0,
            annualReturnPercent = 12.0,
            years = 10
        )
        assertEquals(600_000.0, sip.totalInvestedInr, 0.01)
        assertTrue("Expected compounded maturity > 11.5L", sip.illustrativeMaturityInr > 1_150_000.0)
        assertEquals(sip.illustrativeMaturityInr - sip.totalInvestedInr, sip.illustrativeGainInr, 0.01)

        assertEquals(5, PaperTradingEngine.educationalMutualFundsCatalog.size)
        assertEquals(5, PaperLearningCatalog.mutualFundGuides.size)
        assertTrue(PaperLearningCatalog.mutualFundGuides.all {
            it.titleEn.isNotBlank() && it.titleHi.isNotBlank() && it.bodyEn.isNotBlank() && it.bodyHi.isNotBlank()
        })
    }

    @Test
    fun `PaperTradingViewModel supports Beginner vs Advanced mode toggle and Mutual Fund simulations`() = runTest(testScheduler) {
        val asset = MarketAsset(
            id = "stock_INFY.NS",
            symbol = "INFY.NS",
            name = "Infosys",
            category = MarketCategory.STOCKS,
            currentPrice = 1800.0,
            previousClose = 1780.0,
            changePercent = 1.12,
            currencyCode = "INR",
            exchangeOrSource = "NSE",
            dataStatus = MarketDataStatus.DELAYED,
            providerName = "Yahoo Finance",
            lastUpdatedEpochMs = 1_762_940_000_000L
        )
        val fakeRepo = MinimalPaperMarketRepo(listOf(asset))
        val paperRepo = PaperTradingRepositoryImpl(database.paperTradingDao(), fakeRepo)
        val vm = PaperTradingViewModel(paperRepo, fakeRepo)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        // Starts in Beginner Mode by default
        assertFalse(vm.uiState.value.isAdvancedMode)

        // Toggle to Advanced Mode and choose LIMIT
        vm.setTradingMode(advanced = true)
        assertTrue(vm.uiState.value.isAdvancedMode)
        vm.setOrderType(PaperOrderType.LIMIT)
        assertEquals(PaperOrderType.LIMIT, vm.uiState.value.orderType)

        // Returning to Beginner Mode resets orderType cleanly to MARKET
        vm.setTradingMode(advanced = false)
        assertFalse(vm.uiState.value.isAdvancedMode)
        assertEquals(PaperOrderType.MARKET, vm.uiState.value.orderType)

        // Switch to Mutual Funds tab (index 4) & add/remove virtual simulation
        vm.selectTab(4)
        assertEquals(4, vm.uiState.value.selectedTab)

        val fund = vm.uiState.value.mutualFundCatalog.first()
        vm.addVirtualMutualFundSimulation(fund = fund, isSip = true, amountInr = 5000.0)
        assertEquals(1, vm.uiState.value.mutualFundHoldings.size)
        val created = vm.uiState.value.mutualFundHoldings.first()
        assertEquals(5000.0, created.investedInr, 0.01)
        assertEquals("Monthly Virtual SIP", created.modeLabel)
        assertNotNull(vm.uiState.value.feedbackMessage)

        vm.removeVirtualMutualFundHolding(created.id)
        assertTrue(vm.uiState.value.mutualFundHoldings.isEmpty())

        collectJob.cancel()
    }

    private class MinimalPaperMarketRepo(initialAssets: List<MarketAsset>) : MarketDataRepository {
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
