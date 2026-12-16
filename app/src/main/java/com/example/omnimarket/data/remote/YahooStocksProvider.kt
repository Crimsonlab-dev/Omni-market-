package com.example.omnimarket.data.remote

import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.data.model.YahooChartResultDto
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.DirectoryPageResult
import com.example.omnimarket.domain.model.GlobalMarketRegistry
import com.example.omnimarket.domain.model.HistoricalChartResult
import com.example.omnimarket.domain.model.InstrumentSuggestion
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MarketSessionStatus
import com.example.omnimarket.domain.model.OhlcCandle
import com.example.omnimarket.domain.model.PricePoint
import com.example.omnimarket.domain.model.StockInstrumentSpec
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.Locale

internal object YahooOhlcMapper {

    fun parseMarketSession(marketState: String?): MarketSessionStatus {
        return when (marketState?.trim()?.uppercase(Locale.US)) {
            "REGULAR" -> MarketSessionStatus.OPEN
            "PRE", "PREPRE" -> MarketSessionStatus.PRE_MARKET
            "POST", "POSTPOST" -> MarketSessionStatus.AFTER_HOURS
            "CLOSED" -> MarketSessionStatus.CLOSED
            else -> MarketSessionStatus.UNKNOWN
        }
    }

    fun extractCandles(result: YahooChartResultDto, isPence: Boolean): List<OhlcCandle> {
        val timestamps = result.timestamp.orEmpty()
        val quote = result.indicators?.quote?.firstOrNull() ?: return emptyList()
        val opens = quote.open.orEmpty()
        val highs = quote.high.orEmpty()
        val lows = quote.low.orEmpty()
        val closes = quote.close.orEmpty()
        val volumes = quote.volume.orEmpty()

        val scale = if (isPence) 0.01 else 1.0
        val out = ArrayList<OhlcCandle>(timestamps.size)
        for (i in timestamps.indices) {
            val close = closes.getOrNull(i)?.takeIf { it.isFinite() } ?: continue
            val open = opens.getOrNull(i)?.takeIf { it.isFinite() } ?: close
            val highRaw = highs.getOrNull(i)?.takeIf { it.isFinite() } ?: maxOf(open, close)
            val lowRaw = lows.getOrNull(i)?.takeIf { it.isFinite() } ?: minOf(open, close)
            val vol = volumes.getOrNull(i)?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0

            val o = open * scale
            val c = close * scale
            val h = maxOf(highRaw * scale, o, c)
            val l = minOf(lowRaw * scale, o, c)
            out.add(
                OhlcCandle(
                    timestampEpochMs = timestamps[i] * 1000L,
                    open = o,
                    high = h,
                    low = l,
                    close = c,
                    volume = vol
                )
            )
        }
        return out
    }

    fun aggregateFourHourCandles(hourlyCandles: List<OhlcCandle>): List<OhlcCandle> {
        if (hourlyCandles.isEmpty()) return emptyList()
        return hourlyCandles.chunked(4).map { bucket ->
            OhlcCandle(
                timestampEpochMs = bucket.first().timestampEpochMs,
                open = bucket.first().open,
                high = bucket.maxOf { it.high },
                low = bucket.minOf { it.low },
                close = bucket.last().close,
                volume = bucket.sumOf { it.volume }
            )
        }
    }

    fun yahooRangeAndInterval(timeframe: ChartTimeframe): Pair<String, String> = when (timeframe) {
        ChartTimeframe.MIN1 -> "1d" to "1m"
        ChartTimeframe.MIN5 -> "1d" to "5m"
        ChartTimeframe.MIN15 -> "5d" to "15m"
        ChartTimeframe.MIN30 -> "5d" to "30m"
        ChartTimeframe.H1 -> "1mo" to "1h"
        ChartTimeframe.H4 -> "1mo" to "1h"
        ChartTimeframe.D1 -> "3mo" to "1d"
        ChartTimeframe.W1 -> "2y" to "1wk"
        ChartTimeframe.M1 -> "5y" to "1mo"
        ChartTimeframe.Y1 -> "1y" to "1d"
        ChartTimeframe.ALL -> "5y" to "1mo"
    }
}

class YahooStocksProvider(
    private val api: YahooFinanceApiService
) : StocksDataProvider {

    override val providerName: String = "Yahoo Finance Public Feed"
    override val supportedCategories: Set<MarketCategory> = setOf(MarketCategory.STOCKS)

    private val supportedFrames = listOf(
        ChartTimeframe.MIN1,
        ChartTimeframe.MIN5,
        ChartTimeframe.MIN15,
        ChartTimeframe.MIN30,
        ChartTimeframe.H1,
        ChartTimeframe.H4,
        ChartTimeframe.D1,
        ChartTimeframe.W1,
        ChartTimeframe.M1,
        ChartTimeframe.Y1,
        ChartTimeframe.ALL
    )

    private val allowedQuoteTypes = setOf("EQUITY", "INDEX", "ETF")

    override suspend fun fetchCategoryAssets(category: MarketCategory): Result<List<MarketAsset>> = runCatching {
        val specs = GlobalMarketRegistry.instruments.filter {
            it.symbol in GlobalMarketRegistry.flagshipBatchSymbols
        }
        val fetched = fetchSpecsConcurrently(specs, emitUnavailableForBenchmarks = false)
        if (fetched.isEmpty()) error("No global stock quotes returned from $providerName")
        fetched
    }

    override suspend fun fetchCountryStocks(country: MarketCountry): Result<List<MarketAsset>> = runCatching {
        val page0 = fetchCountryDirectoryPage(country = country, exchangeCode = null, page = 0, pageSize = 18)
            .getOrThrow()
        if (page0.items.isEmpty()) error("No quotes returned for ${country.displayName} from $providerName")
        page0.items
    }

    override suspend fun fetchCountryDirectoryPage(
        country: MarketCountry,
        exchangeCode: String?,
        page: Int,
        pageSize: Int
    ): Result<DirectoryPageResult> = runCatching {
        val countryExchanges = GlobalMarketRegistry.exchangesForCountry(country)
            .let { list ->
                if (exchangeCode != null) list.filter { it.code.equals(exchangeCode, ignoreCase = true) }
                else list
            }

        val candidates = LinkedHashMap<String, StockInstrumentSpec>()

        GlobalMarketRegistry.instruments
            .filter { it.country == country && (exchangeCode == null || it.exchangeCode.equals(exchangeCode, ignoreCase = true)) }
            .forEach { candidates[it.symbol] = it }

        coroutineScope {
            val trendingDeferred = async {
                runCatching { api.getTrending(region = country.yahooRegion, count = 25) }.getOrNull()
            }
            val searchDeferreds = countryExchanges.map { exDef ->
                async {
                    runCatching {
                        api.searchSymbols(
                            query = exDef.directorySearchSeed,
                            quotesCount = 30,
                            region = country.yahooRegion
                        )
                    }.getOrNull()
                }
            }

            val trendingResp = trendingDeferred.await()
            trendingResp?.finance?.result?.firstOrNull()?.quotes.orEmpty().forEach { q ->
                val sym = q.symbol.trim().uppercase(Locale.US)
                if (sym.isBlank() || candidates.containsKey(sym)) return@forEach
                val spec = inferCandidateSpec(sym, yahooExchange = null, fallbackCountry = country)
                if (spec != null && spec.country == country &&
                    (exchangeCode == null || spec.exchangeCode.equals(exchangeCode, ignoreCase = true))
                ) {
                    candidates[sym] = spec
                }
            }

            searchDeferreds.awaitAll().filterNotNull().forEach { resp ->
                resp.quotes.forEach { q ->
                    if (!isEligibleQuoteType(q.quoteType)) return@forEach
                    val sym = q.symbol.trim().uppercase(Locale.US)
                    if (sym.isBlank() || candidates.containsKey(sym)) return@forEach
                    val inferred = GlobalMarketRegistry.inferSpecFromSymbol(sym, q.exchange)
                    if (inferred != null && inferred.country == country &&
                        (exchangeCode == null || inferred.exchangeCode.equals(exchangeCode, ignoreCase = true))
                    ) {
                        candidates[sym] = inferred.copy(
                            name = q.shortname ?: q.longname ?: inferred.name,
                            isIndex = q.quoteType.equals("INDEX", ignoreCase = true) || sym.startsWith("^")
                        )
                    }
                }
            }
        }

        val allSpecs = candidates.values.toList()
        val startIndex = page * pageSize
        if (startIndex >= allSpecs.size) {
            return@runCatching DirectoryPageResult(
                items = emptyList(),
                page = page,
                pageSize = pageSize,
                totalCandidates = allSpecs.size,
                hasMorePages = false,
                providerName = providerName
            )
        }
        val slice = allSpecs.subList(startIndex, minOf(startIndex + pageSize, allSpecs.size))
        val hydrated = fetchSpecsConcurrently(slice, emitUnavailableForBenchmarks = true)
        val hasMore = (startIndex + slice.size) < allSpecs.size

        DirectoryPageResult(
            items = hydrated,
            page = page,
            pageSize = pageSize,
            totalCandidates = allSpecs.size,
            hasMorePages = hasMore,
            providerName = providerName
        )
    }

    override suspend fun searchGlobalDirectory(
        query: String,
        country: MarketCountry?,
        exchangeCode: String?,
        page: Int,
        pageSize: Int
    ): Result<DirectoryPageResult> = runCatching {
        val trimmed = query.trim()
        require(trimmed.isNotEmpty()) { "Search query cannot be empty" }

        val candidates = LinkedHashMap<String, StockInstrumentSpec>()

        GlobalMarketRegistry.instruments.filter { spec ->
            val matchCountry = country == null || spec.country == country
            val matchEx = exchangeCode == null || spec.exchangeCode.equals(exchangeCode, ignoreCase = true)
            val matchQuery = spec.symbol.contains(trimmed, ignoreCase = true) ||
                spec.name.contains(trimmed, ignoreCase = true)
            matchCountry && matchEx && matchQuery
        }.forEach { candidates[it.symbol] = it }

        val searchQueries = buildList {
            add(trimmed)
            val selectedEx = GlobalMarketRegistry.findExchange(exchangeCode)
            if (selectedEx != null && !trimmed.contains(".") && !trimmed.startsWith("^") && selectedEx.yahooSuffix.isNotEmpty()) {
                add("${trimmed.uppercase(Locale.US)}${selectedEx.yahooSuffix}")
            }
        }

        coroutineScope {
            searchQueries.map { qStr ->
                async {
                    runCatching {
                        api.searchSymbols(
                            query = qStr,
                            quotesCount = 35,
                            region = country?.yahooRegion
                        )
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull().forEach { resp ->
                resp.quotes.forEach { q ->
                    if (!isEligibleQuoteType(q.quoteType)) return@forEach
                    val sym = q.symbol.trim().uppercase(Locale.US)
                    if (sym.isBlank()) return@forEach
                    val inferred = GlobalMarketRegistry.inferSpecFromSymbol(sym, q.exchange)
                    val resolvedCountry = inferred?.country
                    val resolvedExchange = inferred?.exchangeCode ?: q.exchDisp ?: q.exchange ?: "Global Exchange"
                    val resolvedCurrency = inferred?.nativeCurrency ?: inferCurrencyHintFromSymbol(sym) ?: "USD"

                    if (country != null && resolvedCountry != country) return@forEach
                    if (exchangeCode != null && !resolvedExchange.equals(exchangeCode, ignoreCase = true)) return@forEach

                    if (!candidates.containsKey(sym)) {
                        candidates[sym] = StockInstrumentSpec(
                            symbol = sym,
                            name = q.shortname ?: q.longname ?: sym,
                            country = resolvedCountry ?: country,
                            exchangeCode = resolvedExchange,
                            nativeCurrency = resolvedCurrency,
                            isIndex = q.quoteType.equals("INDEX", ignoreCase = true) || sym.startsWith("^")
                        )
                    }
                }
            }
        }

        val upperDirect = GlobalMarketRegistry.normalizeQueryWithExchange(
            trimmed,
            GlobalMarketRegistry.findExchange(exchangeCode)
        )
        if (!trimmed.contains(" ") && !candidates.containsKey(upperDirect)) {
            val directSpec = GlobalMarketRegistry.inferSpecFromSymbol(upperDirect)
                ?: StockInstrumentSpec(
                    symbol = upperDirect,
                    name = upperDirect,
                    country = country,
                    exchangeCode = exchangeCode ?: "Global Exchange",
                    nativeCurrency = country?.defaultCurrency ?: inferCurrencyHintFromSymbol(upperDirect) ?: "USD",
                    isIndex = upperDirect.startsWith("^")
                )
            candidates[upperDirect] = directSpec
        }

        val allSpecs = candidates.values.toList()
        val startIndex = page * pageSize
        if (startIndex >= allSpecs.size) {
            return@runCatching DirectoryPageResult(
                items = emptyList(),
                page = page,
                pageSize = pageSize,
                totalCandidates = allSpecs.size,
                hasMorePages = false,
                providerName = providerName
            )
        }
        val slice = allSpecs.subList(startIndex, minOf(startIndex + pageSize, allSpecs.size))
        val hydrated = fetchSpecsConcurrently(slice, emitUnavailableForBenchmarks = false)
        val hasMore = (startIndex + slice.size) < allSpecs.size

        DirectoryPageResult(
            items = hydrated,
            page = page,
            pageSize = pageSize,
            totalCandidates = allSpecs.size,
            hasMorePages = hasMore,
            providerName = providerName
        )
    }

    override suspend fun fetchSearchSuggestions(
        query: String,
        country: MarketCountry?
    ): Result<List<InstrumentSuggestion>> = runCatching {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@runCatching emptyList()

        val response = api.searchSymbols(
            query = trimmed,
            quotesCount = 15,
            region = country?.yahooRegion
        )
        response.quotes
            .filter { isEligibleQuoteType(it.quoteType) && it.symbol.isNotBlank() }
            .mapNotNull { q ->
                val sym = q.symbol.trim().uppercase(Locale.US)
                val inferred = GlobalMarketRegistry.inferSpecFromSymbol(sym, q.exchange)
                if (country != null && inferred != null && inferred.country != country) {
                    return@mapNotNull null
                }
                InstrumentSuggestion(
                    symbol = sym,
                    name = q.shortname ?: q.longname ?: sym,
                    exchangeCode = inferred?.exchangeCode ?: q.exchDisp ?: q.exchange ?: "Global",
                    countryName = inferred?.country?.shortName,
                    quoteType = q.quoteType ?: "EQUITY"
                )
            }
            .distinctBy { it.symbol }
            .take(10)
    }

    override suspend fun fetchTicker(symbol: String): Result<MarketAsset> = runCatching {
        val cleaned = symbol.trim().uppercase(Locale.US)
        require(cleaned.isNotEmpty()) { "Symbol cannot be blank" }
        val spec = GlobalMarketRegistry.inferSpecFromSymbol(cleaned)
        if (spec != null) {
            val capability = GlobalMarketRegistry.capabilityFor(spec.exchangeCode)
            if (capability != null && !capability.isSupported) {
                error("${spec.exchangeCode} is marked unavailable in provider capability registry")
            }
        }
        fetchSingleStock(
            symbol = cleaned,
            fallbackName = spec?.name ?: cleaned,
            fallbackExchange = spec?.exchangeCode ?: "Global Exchange",
            spec = spec
        )
    }

    private suspend fun fetchSpecsConcurrently(
        specs: List<StockInstrumentSpec>,
        emitUnavailableForBenchmarks: Boolean
    ): List<MarketAsset> = coroutineScope {
        val gate = Semaphore(4)
        specs.map { spec ->
            async {
                val capability = GlobalMarketRegistry.capabilityFor(spec.exchangeCode)
                if (capability != null && !capability.isSupported) {
                    return@async if (emitUnavailableForBenchmarks && spec.isIndex) {
                        buildUnavailableAsset(spec)
                    } else null
                }
                gate.withPermit {
                    runCatching {
                        fetchSingleStock(
                            symbol = spec.symbol,
                            fallbackName = spec.name,
                            fallbackExchange = spec.exchangeCode,
                            spec = spec
                        )
                    }.getOrElse {
                        if (emitUnavailableForBenchmarks && spec.isIndex) {
                            buildUnavailableAsset(spec)
                        } else {
                            null
                        }
                    }
                }
            }
        }.awaitAll().filterNotNull()
    }

    private fun buildUnavailableAsset(spec: StockInstrumentSpec): MarketAsset {
        return MarketAsset(
            id = "stock_${spec.symbol}",
            symbol = spec.symbol,
            name = spec.name,
            category = MarketCategory.STOCKS,
            currentPrice = 0.0,
            previousClose = null,
            changePercent = null,
            currencyCode = spec.nativeCurrency,
            exchangeOrSource = spec.exchangeCode,
            sparkline = emptyList(),
            supportedTimeframes = emptyList(),
            dataStatus = MarketDataStatus.UNAVAILABLE,
            providerName = "$providerName (Unavailable)",
            lastUpdatedEpochMs = System.currentTimeMillis(),
            isPopular = spec.isPopular,
            countryCode = spec.country?.code,
            countryName = spec.country?.shortName,
            exchangeCode = spec.exchangeCode,
            isIndex = spec.isIndex,
            isMostActive = false,
            marketSessionStatus = MarketSessionStatus.UNKNOWN
        )
    }

    private suspend fun fetchSingleStock(
        symbol: String,
        fallbackName: String,
        fallbackExchange: String,
        spec: StockInstrumentSpec?
    ): MarketAsset {
        val now = System.currentTimeMillis()
        val response = api.getChart(symbol = symbol, range = "1mo", interval = "1d")
        val result = response.chart?.result?.firstOrNull()
            ?: error("Ticker $symbol not found")
        val meta = result.meta ?: error("Missing metadata for $symbol")
        val rawPrice = meta.regularMarketPrice ?: error("Missing price for $symbol")

        val rawCurrency = meta.currency ?: spec?.nativeCurrency
        val isPence = rawCurrency == "GBp" || rawCurrency == "GBX"
        val (normalizedPrice, resolvedCurrency) = MarketFormatters.normalizeQuoteCurrencyAndPrice(
            rawPrice = rawPrice,
            rawCurrency = rawCurrency
        )

        val candles = YahooOhlcMapper.extractCandles(result, isPence)
        val normalizedCloses = candles.map { it.close }

        val (normalizedPrevClose, usedDirectPrevClose) = MarketFormatters.resolveValidPreviousClose(
            previousClose = meta.previousClose,
            regularMarketPreviousClose = meta.regularMarketPreviousClose,
            chartPreviousClose = meta.chartPreviousClose,
            candles = candles,
            isPence = isPence,
            isMultiDayRange = true,
            exchangeTimezone = meta.exchangeTimezoneName,
            regularMarketTimeSec = meta.regularMarketTime
        )

        val normalizedOpen = meta.regularMarketOpen?.let { if (isPence) it / 100.0 else it }
            ?: candles.lastOrNull()?.open
        val normalizedHigh = meta.regularMarketDayHigh?.let { if (isPence) it / 100.0 else it }
            ?: candles.lastOrNull()?.high
        val normalizedLow = meta.regularMarketDayLow?.let { if (isPence) it / 100.0 else it }
            ?: candles.lastOrNull()?.low

        val change = MarketFormatters.calculateChangePercent(normalizedPrice, normalizedPrevClose)
        val resolvedSpec = spec ?: GlobalMarketRegistry.inferSpecFromSymbol(symbol, meta.exchangeName)
        val exchangeDisplay = resolvedSpec?.exchangeCode
            ?: meta.fullExchangeName
            ?: meta.exchangeName
            ?: fallbackExchange

        val delayMins = meta.exchangeDataDelayedBy?.takeIf { it > 0 }?.let { (it / 60).coerceAtLeast(1) } ?: 15

        val rawAsset = MarketAsset(
            id = "stock_$symbol",
            symbol = symbol,
            name = resolvedSpec?.name?.takeIf { it != symbol }
                ?: meta.shortName
                ?: meta.longName
                ?: fallbackName,
            category = MarketCategory.STOCKS,
            currentPrice = normalizedPrice,
            previousClose = normalizedPrevClose,
            changePercent = change,
            high24h = normalizedHigh,
            low24h = normalizedLow,
            volume = meta.regularMarketVolume ?: candles.lastOrNull()?.volume?.takeIf { it > 0.0 },
            currencyCode = resolvedCurrency,
            exchangeOrSource = exchangeDisplay,
            sparkline = normalizedCloses.takeLast(14).ifEmpty { listOfNotNull(normalizedPrevClose, normalizedPrice) },
            supportedTimeframes = supportedFrames,
            dataStatus = MarketDataStatus.DELAYED,
            providerName = providerName,
            lastUpdatedEpochMs = (meta.regularMarketTime?.times(1000L)) ?: now,
            isPopular = resolvedSpec?.isPopular ?: false,
            countryCode = resolvedSpec?.country?.code,
            countryName = resolvedSpec?.country?.shortName,
            exchangeCode = resolvedSpec?.exchangeCode ?: meta.exchangeName ?: fallbackExchange,
            isIndex = resolvedSpec?.isIndex ?: symbol.startsWith("^"),
            isMostActive = resolvedSpec?.isMostActive ?: false,
            openPrice = normalizedOpen,
            marketSessionStatus = YahooOhlcMapper.parseMarketSession(meta.marketState),
            exchangeTimezone = meta.exchangeTimezoneName,
            dataDelayMinutes = delayMins,
            recentCandles = candles.takeLast(24)
        )
        return MarketFormatters.validateAndSanitizeAsset(
            asset = rawAsset,
            usedDirectQuotePreviousClose = usedDirectPrevClose
        )
    }

    override suspend fun fetchHistoricalChart(
        asset: MarketAsset,
        timeframe: ChartTimeframe
    ): HistoricalChartResult {
        val (range, interval) = YahooOhlcMapper.yahooRangeAndInterval(timeframe)
        return runCatching {
            val dto = api.getChart(symbol = asset.symbol, range = range, interval = interval)
            val result = dto.chart?.result?.firstOrNull() ?: error("Empty chart response")
            val rawCurrency = result.meta?.currency
            val isPence = rawCurrency == "GBp" || rawCurrency == "GBX"
            var candles = YahooOhlcMapper.extractCandles(result, isPence)
            if (timeframe == ChartTimeframe.H4) {
                candles = YahooOhlcMapper.aggregateFourHourCandles(candles)
            } else if (timeframe == ChartTimeframe.MIN1 && candles.size > 90) {
                candles = candles.takeLast(90)
            }
            val points = candles.map { PricePoint(it.timestampEpochMs, it.close) }
            HistoricalChartResult(
                points = points,
                dataStatus = MarketDataStatus.DELAYED,
                providerName = providerName,
                fetchedAtEpochMs = System.currentTimeMillis(),
                candles = candles
            )
        }.getOrElse { err ->
            HistoricalChartResult(
                points = emptyList(),
                dataStatus = MarketDataStatus.CACHED,
                providerName = providerName,
                fetchedAtEpochMs = System.currentTimeMillis(),
                errorMessage = err.message ?: "Unable to fetch stock chart"
            )
        }
    }

    private fun isEligibleQuoteType(quoteType: String?): Boolean {
        if (quoteType.isNullOrBlank()) return true
        return quoteType.uppercase(Locale.US) in allowedQuoteTypes
    }

    private fun inferCandidateSpec(
        symbol: String,
        yahooExchange: String?,
        fallbackCountry: MarketCountry
    ): StockInstrumentSpec? {
        GlobalMarketRegistry.inferSpecFromSymbol(symbol, yahooExchange)?.let { return it }
        if (fallbackCountry == MarketCountry.USA && !symbol.contains(".") && !symbol.contains("-USD")) {
            return StockInstrumentSpec(
                symbol = symbol,
                name = symbol,
                country = MarketCountry.USA,
                exchangeCode = "NASDAQ",
                nativeCurrency = "USD",
                isIndex = symbol.startsWith("^")
            )
        }
        return null
    }

    private fun inferCurrencyHintFromSymbol(symbol: String): String? {
        val upper = symbol.uppercase(Locale.US)
        return when {
            upper.endsWith(".PA") || upper.endsWith(".AS") || upper.endsWith(".MI") ||
                upper.endsWith(".MC") || upper.endsWith(".BR") -> "EUR"
            upper.endsWith(".SW") -> "CHF"
            upper.endsWith(".KS") || upper.endsWith(".KQ") -> "KRW"
            upper.endsWith(".TW") || upper.endsWith(".TWO") -> "TWD"
            upper.endsWith(".SA") -> "BRL"
            upper.endsWith(".MX") -> "MXN"
            upper.endsWith(".NZ") -> "NZD"
            else -> null
        }
    }
}
