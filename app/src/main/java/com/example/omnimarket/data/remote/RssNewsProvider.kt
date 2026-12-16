package com.example.omnimarket.data.remote

import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.model.NewsCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale

class RssNewsProvider(
    private val okHttpClient: OkHttpClient
) : NewsDataProvider {

    override val providerName: String = "Public Financial RSS Feeds"

    override suspend fun fetchNews(
        category: NewsCategory,
        tickerQuery: String?
    ): Result<List<NewsArticle>> = withContext(Dispatchers.IO) {
        runCatching {
            val urls = buildFeedUrls(category, tickerQuery)
            val collected = mutableListOf<NewsArticle>()
            var succeededFeeds = 0
            var lastError: Throwable? = null
            val cleanedTicker = tickerQuery?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotEmpty() }

            for (url in urls) {
                fetchXmlResult(url).fold(
                    onSuccess = { xml ->
                        succeededFeeds++
                        collected += RssXmlParser.parseRssXml(
                            xml = xml,
                            category = category,
                            relatedTicker = cleanedTicker
                        )
                    },
                    onFailure = { error ->
                        lastError = error
                    }
                )
            }

            if (succeededFeeds == 0 && lastError != null) {
                throw lastError!!
            }

            collected
                .distinctBy { it.articleUrl.ifBlank { it.title } }
                .sortedByDescending { it.publishedAtEpochMs }
                .take(30)
        }
    }

    private fun buildFeedUrls(category: NewsCategory, tickerQuery: String?): List<String> {
        val cleanedTicker = tickerQuery?.trim().orEmpty()
        if (cleanedTicker.isNotEmpty()) {
            val encoded = URLEncoder.encode(cleanedTicker, "UTF-8")
            return listOf(
                "https://feeds.finance.yahoo.com/rss/2.0/headline?s=$encoded&region=US&lang=en-US",
                "https://news.google.com/rss/search?q=$encoded+stock+market&hl=en-US&gl=US&ceid=US:en"
            )
        }
        return when (category) {
            NewsCategory.BREAKING -> listOf(
                "https://news.google.com/rss/search?q=breaking+stock+market+OR+central+bank+OR+NIFTY+OR+Fed+when:1d&hl=en-US&gl=US&ceid=US:en",
                "https://feeds.finance.yahoo.com/rss/2.0/headline?s=%5EGSPC,%5ENSEI,BTC-USD,GC%3DF&region=US&lang=en-US"
            )
            NewsCategory.TRENDING -> listOf(
                "https://news.google.com/rss/headlines/section/topic/BUSINESS?hl=en-US&gl=US&ceid=US:en",
                "https://feeds.finance.yahoo.com/rss/2.0/headline?s=NVDA,AAPL,TSLA,RELIANCE.NS,BTC-USD&region=US&lang=en-US"
            )
            NewsCategory.GLOBAL -> listOf(
                "https://feeds.finance.yahoo.com/rss/2.0/headline?s=%5EGSPC,%5ENSEI,%5EN225,BTC-USD&region=US&lang=en-US",
                "https://news.google.com/rss/headlines/section/topic/BUSINESS?hl=en-US&gl=US&ceid=US:en"
            )
            NewsCategory.INDIA -> listOf(
                "https://news.google.com/rss/search?q=NIFTY+OR+SENSEX+OR+NSE+BSE+stock+market+India&hl=en-IN&gl=IN&ceid=IN:en",
                "https://feeds.finance.yahoo.com/rss/2.0/headline?s=%5ENSEI,%5EBSESN,RELIANCE.NS,TCS.NS&region=IN&lang=en-IN"
            )
            NewsCategory.US -> listOf(
                "https://feeds.finance.yahoo.com/rss/2.0/headline?s=%5EGSPC,%5ENDX,AAPL,MSFT,NVDA&region=US&lang=en-US",
                "https://news.google.com/rss/search?q=S%26P+500+OR+NASDAQ+US+stock+market&hl=en-US&gl=US&ceid=US:en"
            )
            NewsCategory.ASIA -> listOf(
                "https://news.google.com/rss/search?q=Nikkei+225+OR+Hang+Seng+OR+Shanghai+Composite+Asia+stocks&hl=en-US&gl=US&ceid=US:en"
            )
            NewsCategory.EUROPE -> listOf(
                "https://news.google.com/rss/search?q=FTSE+100+OR+DAX+European+stock+market&hl=en-GB&gl=GB&ceid=GB:en"
            )
            NewsCategory.CRYPTO -> listOf(
                "https://news.google.com/rss/search?q=Bitcoin+OR+Ethereum+cryptocurrency+market&hl=en-US&gl=US&ceid=US:en",
                "https://feeds.finance.yahoo.com/rss/2.0/headline?s=BTC-USD,ETH-USD,SOL-USD&region=US&lang=en-US"
            )
            NewsCategory.METALS -> listOf(
                "https://news.google.com/rss/search?q=gold+price+OR+silver+price+precious+metals&hl=en-US&gl=US&ceid=US:en",
                "https://feeds.finance.yahoo.com/rss/2.0/headline?s=GC%3DF,SI%3DF&region=US&lang=en-US"
            )
            NewsCategory.VIDEOS -> listOf(
                "https://www.youtube.com/feeds/videos.xml?channel_id=UCrp_UI8XtuYfpiqluWLD7Lw", // CNBC Television
                "https://www.youtube.com/feeds/videos.xml?channel_id=UCIALMKvObZNtJ6AmdCLP7Lg", // Bloomberg Television
                "https://www.youtube.com/feeds/videos.xml?channel_id=UCEAZeUIeJs0IjQiqTCdVSIg", // Yahoo Finance
                "https://www.youtube.com/feeds/videos.xml?channel_id=UCvJJ_dzjViJCoLf5uKUTwoA", // CNBC
                "https://www.youtube.com/feeds/videos.xml?channel_id=UChqUTb7kYRX8-EiaN3XFrSQ"  // Reuters
            )
        }
    }

    private fun fetchXmlResult(url: String): Result<String> {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw java.io.IOException("Feed HTTP ${response.code}")
                }
                response.body?.string() ?: throw java.io.IOException("Empty RSS/Atom feed body")
            }
        }
    }
}

object RssXmlParser {

    private val dateFormats = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'"
    )

    private val imgSrcRegex = Regex("<img[^>]+src\\s*=\\s*['\"]([^'\"]+)['\"]", RegexOption.IGNORE_CASE)
    private val youtubeVideoIdRegex = Regex("^[A-Za-z0-9_-]{6,20}$")
    private val youtubeWatchUrlRegex = Regex("[?&]v=([A-Za-z0-9_-]{6,20})")

    private val knownTickerKeywords = listOf(
        "NIFTY" to "NIFTY 50",
        "SENSEX" to "SENSEX",
        "APPLE" to "AAPL",
        "AAPL" to "AAPL",
        "NVIDIA" to "NVDA",
        "NVDA" to "NVDA",
        "MICROSOFT" to "MSFT",
        "MSFT" to "MSFT",
        "TESLA" to "TSLA",
        "TSLA" to "TSLA",
        "RELIANCE" to "RELIANCE.NS",
        "TCS" to "TCS.NS",
        "BITCOIN" to "BTC",
        "BTC" to "BTC",
        "ETHEREUM" to "ETH",
        "ETH" to "ETH",
        "GOLD" to "XAU",
        "SILVER" to "XAG",
        "S&P 500" to "SPX",
        "NASDAQ" to "NDX",
        "NIKKEI" to "NI225"
    )

    fun parseRssXml(
        xml: String,
        category: NewsCategory,
        relatedTicker: String? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<NewsArticle> {
        if (xml.isBlank()) return emptyList()
        val articles = mutableListOf<NewsArticle>()
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var insideItem = false
        var insideEntry = false
        var insideAuthor = false
        var title = ""
        var link = ""
        var description = ""
        var contentEncoded = ""
        var pubDate = ""
        var source = ""
        var mediaImageUrl: String? = null
        var ytVideoId: String? = null
        var durationSeconds: Int? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase(Locale.US)
                    if (tag == "item" || tag == "entry") {
                        insideItem = tag == "item"
                        insideEntry = tag == "entry"
                        insideAuthor = false
                        title = ""
                        link = ""
                        description = ""
                        contentEncoded = ""
                        pubDate = ""
                        source = ""
                        mediaImageUrl = null
                        ytVideoId = null
                        durationSeconds = null
                    } else if (insideItem || insideEntry) {
                        when (tag) {
                            "title" -> title = readElementText(parser)
                            "author" -> insideAuthor = true
                            "name" -> if (insideAuthor && source.isBlank()) {
                                source = readElementText(parser)
                            }
                            "link" -> {
                                val href = parser.getAttributeValue(null, "href")?.trim().orEmpty()
                                val rel = parser.getAttributeValue(null, "rel")?.lowercase(Locale.US)
                                val textVal = readElementText(parser).trim()
                                val candidate = when {
                                    isSafeWebUrl(href) && (rel == null || rel == "alternate") -> href
                                    isSafeWebUrl(textVal) -> textVal
                                    else -> ""
                                }
                                if (candidate.isNotBlank() && link.isBlank()) {
                                    link = candidate
                                }
                            }
                            "description", "summary", "media:description" -> {
                                val text = readElementText(parser)
                                if (text.isNotBlank() && description.isBlank()) {
                                    description = text
                                }
                            }
                            "content:encoded", "content" -> {
                                val text = readElementText(parser)
                                if (text.isNotBlank() && contentEncoded.isBlank()) {
                                    contentEncoded = text
                                }
                            }
                            "pubdate", "published" -> {
                                val text = readElementText(parser)
                                if (text.isNotBlank()) pubDate = text
                            }
                            "updated" -> {
                                val text = readElementText(parser)
                                if (pubDate.isBlank() && text.isNotBlank()) pubDate = text
                            }
                            "source" -> source = readElementText(parser)
                            "yt:videoid" -> {
                                val rawId = readElementText(parser).trim()
                                if (youtubeVideoIdRegex.matches(rawId)) {
                                    ytVideoId = rawId
                                }
                            }
                            "yt:duration" -> {
                                durationSeconds = parser.getAttributeValue(null, "seconds")?.toIntOrNull()
                            }
                            "media:content", "media:thumbnail" -> {
                                val candidate = parser.getAttributeValue(null, "url")?.trim().orEmpty()
                                val medium = parser.getAttributeValue(null, "medium")?.lowercase(Locale.US)
                                val dur = parser.getAttributeValue(null, "duration")?.toIntOrNull()
                                if (durationSeconds == null && dur != null && dur > 0) {
                                    durationSeconds = dur
                                }
                                if (mediaImageUrl == null && isSafeWebUrl(candidate) && (medium == null || medium == "image" || tag == "media:thumbnail")) {
                                    mediaImageUrl = candidate
                                }
                            }
                            "enclosure" -> {
                                val candidate = parser.getAttributeValue(null, "url")?.trim().orEmpty()
                                val type = parser.getAttributeValue(null, "type")?.lowercase(Locale.US).orEmpty()
                                if (mediaImageUrl == null && isSafeWebUrl(candidate) && (type.isBlank() || type.startsWith("image/"))) {
                                    mediaImageUrl = candidate
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase(Locale.US)
                    if (tag == "author") {
                        insideAuthor = false
                    } else if ((tag == "item" && insideItem) || (tag == "entry" && insideEntry)) {
                        insideItem = false
                        insideEntry = false
                        insideAuthor = false
                        val cleanTitle = cleanHtmlText(title)
                        val cleanUrl = link.trim()
                        if (cleanTitle.isNotBlank() && isSafeWebUrl(cleanUrl)) {
                            val parsedSource = cleanHtmlText(source).ifBlank { inferSourceFromTitle(cleanTitle) }
                            val rawHtmlBody = contentEncoded.ifBlank { description }
                            val resolvedVideoId = ytVideoId ?: youtubeWatchUrlRegex.find(cleanUrl)?.groupValues?.getOrNull(1)
                                ?.takeIf { youtubeVideoIdRegex.matches(it) }
                            val isVideoArticle = resolvedVideoId != null
                            val embedUrl = resolvedVideoId?.let {
                                "https://www.youtube-nocookie.com/embed/$it?playsinline=1&rel=0"
                            }
                            val extractedImage = mediaImageUrl
                                ?: extractImageUrlFromHtml(rawHtmlBody)
                                ?: resolvedVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                            val rawSummary = cleanHtmlText(rawHtmlBody)
                            val cleanSummary = if (rawSummary.isNotBlank() && !rawSummary.equals(cleanTitle, ignoreCase = true)) {
                                rawSummary.take(260)
                            } else if (isVideoArticle) {
                                "Watch market briefing from $parsedSource inside the OmniMarket player or open on YouTube."
                            } else {
                                "Open original publisher link for full coverage from $parsedSource."
                            }
                            val epochMs = parseDateEpochMs(pubDate)
                            val resolvedTicker = relatedTicker ?: inferTickerFromTitle(cleanTitle)
                            val isBreaking = category == NewsCategory.BREAKING ||
                                (epochMs > 0L && (nowEpochMs - epochMs) in 0L..7_200_000L) ||
                                cleanTitle.contains("breaking", ignoreCase = true)
                            val durationLabel = durationSeconds?.takeIf { it > 0 }?.let { secs ->
                                val mins = secs / 60
                                val rem = secs % 60
                                String.format(Locale.US, "%d:%02d", mins, rem)
                            } ?: if (isVideoArticle) "VIDEO" else null
                            val stableId = "news_${(cleanUrl.hashCode().toLong() and 0xFFFFFFFFL)}"
                            articles += NewsArticle(
                                id = stableId,
                                title = cleanTitle,
                                summary = cleanSummary,
                                sourceName = parsedSource,
                                publishedAtEpochMs = epochMs,
                                articleUrl = cleanUrl,
                                category = category,
                                relatedTicker = resolvedTicker,
                                dataStatus = MarketDataStatus.DELAYED,
                                imageUrl = extractedImage,
                                isBreaking = isBreaking,
                                videoEmbedUrl = embedUrl,
                                videoDurationLabel = durationLabel,
                                isVideo = isVideoArticle
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return articles
    }

    private fun readElementText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.TEXT -> sb.append(parser.text.orEmpty())
                XmlPullParser.CDSECT -> sb.append(parser.text.orEmpty())
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return sb.toString()
    }

    private fun extractImageUrlFromHtml(html: String): String? {
        if (html.isBlank()) return null
        val decoded = html
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&amp;", "&")
        val match = imgSrcRegex.find(decoded) ?: return null
        val url = match.groupValues.getOrNull(1)?.trim().orEmpty()
        return url.takeIf { isSafeWebUrl(it) }
    }

    private fun inferTickerFromTitle(title: String): String? {
        val upper = title.uppercase(Locale.US)
        return knownTickerKeywords.firstOrNull { (keyword, _) -> upper.contains(keyword) }?.second
    }

    fun cleanHtmlText(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun isSafeWebUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)

    fun parseDateEpochMs(rawDate: String): Long {
        val trimmed = rawDate.trim()
        if (trimmed.isEmpty()) return 0L
        for (pattern in dateFormats) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(trimmed)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }

    private fun inferSourceFromTitle(title: String): String {
        val idx = title.lastIndexOf(" - ")
        if (idx in 4 until title.length - 2) {
            return title.substring(idx + 3).trim()
        }
        return "Market News Wire"
    }
}
