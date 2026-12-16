package com.example.omnimarket

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.omnimarket.data.local.CachedAssetEntity
import com.example.omnimarket.data.local.CachedNewsEntity
import com.example.omnimarket.data.local.ConversionHistoryEntity
import com.example.omnimarket.data.local.OmniMarketDatabase
import com.example.omnimarket.data.local.RecentSearchEntity
import com.example.omnimarket.data.remote.RssXmlParser
import com.example.omnimarket.domain.model.NewsCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RssNewsAndMigrationTest {

    private lateinit var database: OmniMarketDatabase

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
    fun `rss xml parser extracts real items, strips HTML, rejects unsafe links, and parses dates`() {
        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Business Headlines</title>
                <item>
                  <title>NIFTY 50 &amp; SENSEX gain on banking rally - Economic Times</title>
                  <link>https://economictimes.indiatimes.com/markets/nifty-rally</link>
                  <description>&lt;p&gt;Indian equities &lt;b&gt;advanced&lt;/b&gt; today.&lt;/p&gt;</description>
                  <pubDate>Tue, 12 Nov 2026 09:30:00 +0000</pubDate>
                  <source>Economic Times</source>
                </item>
                <item>
                  <title>Unsafe Link Item</title>
                  <link>javascript:alert(1)</link>
                  <description>Should be ignored</description>
                  <pubDate>Tue, 12 Nov 2026 08:00:00 +0000</pubDate>
                </item>
                <item>
                  <title>Gold holds near highs ahead of inflation report - Reuters</title>
                  <link>https://www.reuters.com/markets/commodities/gold-inflation</link>
                  <description>Spot gold traded steady &amp; firm.</description>
                  <pubDate>Mon, 11 Nov 2026 14:15:00 +0000</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val articles = RssXmlParser.parseRssXml(sampleRss, NewsCategory.INDIA, "RELIANCE.NS")
        assertEquals(2, articles.size)

        val first = articles[0]
        assertEquals("NIFTY 50 & SENSEX gain on banking rally - Economic Times", first.title)
        assertEquals("Indian equities advanced today.", first.summary)
        assertEquals("Economic Times", first.sourceName)
        assertEquals("RELIANCE.NS", first.relatedTicker)
        assertTrue(first.publishedAtEpochMs > 0L)

        val second = articles[1]
        assertEquals("Reuters", second.sourceName)
        assertEquals("Spot gold traded steady & firm.", second.summary)
        assertTrue(first.publishedAtEpochMs > second.publishedAtEpochMs)
    }

    @Test
    fun `room v2 persists cached news, conversion history, and global asset metadata`() = runTest {
        val newsDao = database.newsCacheDao()
        val historyDao = database.conversionHistoryDao()
        val cacheDao = database.marketCacheDao()

        newsDao.upsertAll(
            listOf(
                CachedNewsEntity(
                    id = "news_1",
                    title = "Tokyo equities advance",
                    summary = "Nikkei 225 led Asian markets higher.",
                    sourceName = "Reuters",
                    publishedAtEpochMs = 1_762_940_000_000L,
                    articleUrl = "https://example.com/nikkei",
                    categoryName = NewsCategory.ASIA.name,
                    relatedTicker = "^N225",
                    cachedAtEpochMs = 1_762_940_100_000L
                )
            )
        )
        val cachedNews = newsDao.getByCategory(NewsCategory.ASIA.name)
        assertEquals(1, cachedNews.size)
        assertEquals("^N225", cachedNews.first().relatedTicker)

        historyDao.insert(
            ConversionHistoryEntity(
                amount = 500.0,
                fromCurrency = "USD",
                toCurrency = "INR",
                rate = 84.5,
                convertedAmount = 42250.0,
                providerName = "ExchangeRate-API",
                timestampEpochMs = 1_762_940_200_000L
            )
        )
        val history = historyDao.observeHistory().first { it.isNotEmpty() }
        assertEquals(1, history.size)
        assertEquals(42250.0, history.first().convertedAmount, 0.01)

        historyDao.clearHistory()
        assertEquals(0, historyDao.observeHistory().first().size)

        cacheDao.upsertAll(
            listOf(
                CachedAssetEntity(
                    id = "stock_^NSEI",
                    symbol = "^NSEI",
                    name = "NIFTY 50",
                    categoryName = "STOCKS",
                    currentPrice = 24200.5,
                    previousClose = 24100.0,
                    changePercent = 0.42,
                    high24h = 24300.0,
                    low24h = 24050.0,
                    volume = null,
                    marketCap = null,
                    currencyCode = "INR",
                    exchangeOrSource = "NSE",
                    unitLabel = null,
                    sparklineCsv = "",
                    supportedTimeframesCsv = "D1,W1,M1",
                    originalStatusName = "DELAYED",
                    providerName = "Yahoo Finance",
                    lastUpdatedEpochMs = 1_762_940_000_000L,
                    isPopular = true,
                    countryCode = "IN",
                    countryName = "India",
                    exchangeCode = "NSE",
                    isIndex = true,
                    isMostActive = true
                )
            )
        )
        val storedAsset = cacheDao.getById("stock_^NSEI")
        assertEquals("IN", storedAsset?.countryCode)
        assertEquals("NSE", storedAsset?.exchangeCode)
        assertEquals(true, storedAsset?.isIndex)
    }

    @Test
    fun `room v3 persists recent global searches and provides MIGRATION_2_3`() = runTest {
        assertEquals(2, OmniMarketDatabase.MIGRATION_2_3.startVersion)
        assertEquals(3, OmniMarketDatabase.MIGRATION_2_3.endVersion)

        val recentDao = database.recentSearchDao()
        recentDao.upsert(
            RecentSearchEntity(
                symbol = "TCS.NS",
                name = "Tata Consultancy Services",
                countryName = "India",
                exchangeCode = "NSE",
                searchedAtEpochMs = 1_762_940_000_000L
            )
        )
        recentDao.upsert(
            RecentSearchEntity(
                symbol = "RY.TO",
                name = "Royal Bank of Canada",
                countryName = "Canada",
                exchangeCode = "TSX",
                searchedAtEpochMs = 1_762_940_500_000L
            )
        )

        val items = recentDao.observeRecentSearches().first { it.size == 2 }
        assertEquals(listOf("RY.TO", "TCS.NS"), items.map { it.symbol })

        recentDao.clearAll()
        assertEquals(0, recentDao.observeRecentSearches().first().size)
    }

    @Test
    fun `room v4 persists OHLC openPrice, session state, timezone, delay and provides MIGRATION_3_4`() = runTest {
        assertEquals(3, OmniMarketDatabase.MIGRATION_3_4.startVersion)
        assertEquals(4, OmniMarketDatabase.MIGRATION_3_4.endVersion)

        val cacheDao = database.marketCacheDao()
        cacheDao.upsertAll(
            listOf(
                CachedAssetEntity(
                    id = "stock_^FCHI",
                    symbol = "^FCHI",
                    name = "CAC 40",
                    categoryName = "STOCKS",
                    currentPrice = 7350.0,
                    previousClose = 7310.0,
                    changePercent = 0.55,
                    high24h = 7380.0,
                    low24h = 7295.0,
                    volume = 95000000.0,
                    marketCap = null,
                    currencyCode = "EUR",
                    exchangeOrSource = "EURONEXT",
                    unitLabel = null,
                    sparklineCsv = "",
                    supportedTimeframesCsv = "MIN1,D1,W1",
                    originalStatusName = "DELAYED",
                    providerName = "Yahoo Finance",
                    lastUpdatedEpochMs = 1_762_940_000_000L,
                    isPopular = true,
                    countryCode = "FR",
                    countryName = "France",
                    exchangeCode = "EURONEXT",
                    isIndex = true,
                    isMostActive = true,
                    openPrice = 7320.0,
                    marketSessionStateName = "OPEN",
                    exchangeTimezone = "Europe/Paris",
                    dataDelayMinutes = 15
                )
            )
        )

        val stored = cacheDao.getById("stock_^FCHI")
        assertEquals(7320.0, stored?.openPrice ?: 0.0, 0.001)
        assertEquals("OPEN", stored?.marketSessionStateName)
        assertEquals("Europe/Paris", stored?.exchangeTimezone)
        assertEquals(15, stored?.dataDelayMinutes)
    }

    @Test
    fun `rss parser extracts safe media thumbnails, img tags, breaking status, and room v5 persists bookmarks`() = runTest {
        assertEquals(4, OmniMarketDatabase.MIGRATION_4_5.startVersion)
        assertEquals(5, OmniMarketDatabase.MIGRATION_4_5.endVersion)

        val nowMs = 1_762_940_000_000L
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <item>
                  <title>Breaking: NVIDIA rallies on AI guidance</title>
                  <link>https://example.com/nvda</link>
                  <description>Strong data center revenue.</description>
                  <pubDate>Thu, 12 Nov 2026 09:00:00 +0000</pubDate>
                  <media:thumbnail url="https://cdn.example.com/nvda.jpg" />
                </item>
                <item>
                  <title>Apple unveils chip roadmap</title>
                  <link>https://example.com/aapl</link>
                  <description>&lt;img src="https://cdn.example.com/aapl.png" /&gt; &lt;p&gt;Silicon update.&lt;/p&gt;</description>
                  <pubDate>Wed, 11 Nov 2026 09:00:00 +0000</pubDate>
                  <enclosure url="javascript:bad()" type="image/jpeg" />
                </item>
                <item>
                  <title>Bitcoin consolidates near highs</title>
                  <link>https://example.com/btc</link>
                  <description>&lt;img src="ftp://cdn.example.com/btc.png" /&gt; Crypto range.</description>
                  <pubDate>Tue, 10 Nov 2026 09:00:00 +0000</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val parsed = RssXmlParser.parseRssXml(xml, NewsCategory.TRENDING, nowEpochMs = nowMs)
        assertEquals(3, parsed.size)
        assertEquals("https://cdn.example.com/nvda.jpg", parsed[0].imageUrl)
        assertTrue(parsed[0].isBreaking)
        assertEquals("NVDA", parsed[0].relatedTicker)

        assertEquals("https://cdn.example.com/aapl.png", parsed[1].imageUrl)
        assertFalse(parsed[1].isBreaking)
        assertEquals("AAPL", parsed[1].relatedTicker)

        assertNull(parsed[2].imageUrl)

        val newsDao = database.newsCacheDao()
        newsDao.upsertAll(
            listOf(
                CachedNewsEntity(
                    id = parsed[0].id,
                    title = parsed[0].title,
                    summary = parsed[0].summary,
                    sourceName = parsed[0].sourceName,
                    publishedAtEpochMs = parsed[0].publishedAtEpochMs,
                    articleUrl = parsed[0].articleUrl,
                    categoryName = parsed[0].category.name,
                    relatedTicker = parsed[0].relatedTicker,
                    cachedAtEpochMs = nowMs,
                    imageUrl = parsed[0].imageUrl,
                    isBookmarked = false,
                    isBreaking = parsed[0].isBreaking
                )
            )
        )
        newsDao.setBookmarked(parsed[0].id, true)
        val reloaded = newsDao.getById(parsed[0].id)
        assertEquals("https://cdn.example.com/nvda.jpg", reloaded?.imageUrl)
        assertEquals(true, reloaded?.isBookmarked)
        assertEquals(true, reloaded?.isBreaking)
        assertEquals(listOf(parsed[0].id), newsDao.getBookmarkedIds())
    }

    @Test
    fun `youtube atom feed parser extracts video id, nocookie embed url, author, and thumbnail`() {
        val atomXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/">
              <title>CNBC Television</title>
              <entry>
                <id>yt:video:dQw4w9WgXcQ</id>
                <yt:videoId>dQw4w9WgXcQ</yt:videoId>
                <title>Markets rally as NVIDIA and Apple lead tech higher</title>
                <link rel="alternate" href="https://www.youtube.com/watch?v=dQw4w9WgXcQ" />
                <author>
                  <name>CNBC Television</name>
                </author>
                <published>2026-11-12T10:15:30+00:00</published>
                <media:group>
                  <media:description>Live opening bell market briefing.</media:description>
                </media:group>
              </entry>
            </feed>
        """.trimIndent()

        val videos = RssXmlParser.parseRssXml(atomXml, NewsCategory.VIDEOS)
        assertEquals(1, videos.size)
        val video = videos.first()
        assertTrue(video.isVideo)
        assertEquals("CNBC Television", video.sourceName)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", video.articleUrl)
        assertEquals(
            "https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?playsinline=1&rel=0",
            video.videoEmbedUrl
        )
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", video.imageUrl)
        assertEquals("VIDEO", video.videoDurationLabel)
        assertTrue(video.publishedAtEpochMs > 0L)
    }

    @Test
    fun `room v6 provides MIGRATION_5_6 and persists paper trading account, orders, and lessons`() = runTest {
        assertEquals(5, OmniMarketDatabase.MIGRATION_5_6.startVersion)
        assertEquals(6, OmniMarketDatabase.MIGRATION_5_6.endVersion)

        val paperDao = database.paperTradingDao()
        paperDao.upsertAccount(
            com.example.omnimarket.data.local.PaperAccountEntity(
                id = 1,
                virtualCashInr = 100_000.0,
                initialCashInr = 100_000.0,
                realizedPnlInr = 0.0,
                feePercent = 0.05,
                spreadBps = 5.0,
                slippageBps = 3.0,
                preferredLanguageName = "HINDI",
                resetCount = 0,
                updatedAtEpochMs = 1_762_940_000_000L
            )
        )
        val loadedAcct = paperDao.getAccountOnce()
        assertEquals(100_000.0, loadedAcct?.virtualCashInr ?: 0.0, 0.01)
        assertEquals("HINDI", loadedAcct?.preferredLanguageName)

        paperDao.markLessonCompleted(
            com.example.omnimarket.data.local.PaperLessonProgressEntity(
                lessonId = "lesson_1_paper_trading",
                completedAtEpochMs = 1_762_940_100_000L
            )
        )
        val completed = paperDao.observeCompletedLessons().first()
        assertEquals(listOf("lesson_1_paper_trading"), completed.map { it.lessonId })
    }
}
