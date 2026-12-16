package com.example.omnimarket.data.remote

import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.FxRatesResult
import com.example.omnimarket.domain.model.HistoricalChartResult
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MarketSessionStatus
import com.example.omnimarket.domain.model.PricePoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class CoinGeckoCryptoProvider(
    private val api: CoinGeckoApiService,
    private val binanceApi: BinancePublicApiService? = null
) : CryptoDataProvider {

    override val providerName: String = "CoinGecko + Binance Public Feed"
    override val supportedCategories: Set<MarketCategory> = setOf(MarketCategory.CRYPTO)

    private val defaultCoinIds = listOf(
        "bitcoin", "ethereum", "solana", "ripple", "binancecoin",
        "cardano", "dogecoin", "avalanche-2", "chainlink", "polkadot"
    )

    private val fullCryptoFrames = listOf(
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

    private val coinGeckoOnlyFrames = listOf(
        ChartTimeframe.D1,
        ChartTimeframe.W1,
        ChartTimeframe.M1,
        ChartTimeframe.Y1,
        ChartTimeframe.ALL
    )

    override suspend fun fetchCategoryAssets(category: MarketCategory): Result<List<MarketAsset>> = runCatching {
        val now = System.currentTimeMillis()
        val response = api.getMarkets(
            vsCurrency = "usd",
            ids = defaultCoinIds.joinToString(","),
            perPage = 15,
            sparkline = true
        )
        response.mapNotNull { dto ->
            val price = dto.currentPrice ?: return@mapNotNull null
            val pct = dto.priceChangePercentage24h
            val prevClose = if (pct != null && pct != -100.0) price / (1.0 + pct / 100.0) else null
            val symUpper = dto.symbol.uppercase(Locale.US)
            val supportsBinance = binanceApi != null && BinanceKlinesParser.binanceSymbolFor(symUpper) != null
            MarketAsset(
                id = "crypto_${dto.id}",
                symbol = symUpper,
                name = dto.name,
                category = MarketCategory.CRYPTO,
                currentPrice = price,
                previousClose = prevClose,
                changePercent = pct,
                high24h = dto.high24h,
                low24h = dto.low24h,
                volume = dto.totalVolume,
                marketCap = dto.marketCap,
                currencyCode = "USD",
                exchangeOrSource = if (supportsBinance) "Binance / CoinGecko" else "CoinGecko Global",
                sparkline = dto.sparklineIn7d?.price?.takeLast(28) ?: emptyList(),
                supportedTimeframes = if (supportsBinance) fullCryptoFrames else coinGeckoOnlyFrames,
                dataStatus = MarketDataStatus.DELAYED,
                providerName = providerName,
                lastUpdatedEpochMs = now,
                isPopular = dto.id in setOf("bitcoin", "ethereum", "solana", "ripple", "binancecoin"),
                openPrice = prevClose,
                marketSessionStatus = MarketSessionStatus.LIVE_24_7,
                exchangeTimezone = "UTC",
                dataDelayMinutes = 1
            )
        }
    }

    override suspend fun fetchHistoricalChart(
        asset: MarketAsset,
        timeframe: ChartTimeframe
    ): HistoricalChartResult {
        // 1. Prefer Binance public Klines when available for true OHLC + Volume candles across 1m..1M
        val binanceInterval = BinanceKlinesParser.toBinanceInterval(timeframe)
        val binancePair = BinanceKlinesParser.binanceSymbolFor(asset.symbol)
        val binance = binanceApi
        if (binance != null && binanceInterval != null && binancePair != null) {
            val klinesResult = runCatching {
                val (interval, limit) = binanceInterval
                val raw = binance.getKlines(symbol = binancePair, interval = interval, limit = limit)
                val candles = BinanceKlinesParser.parseKlines(raw)
                if (candles.size >= 2) {
                    HistoricalChartResult(
                        points = candles.map { PricePoint(it.timestampEpochMs, it.close) },
                        dataStatus = MarketDataStatus.LIVE,
                        providerName = "Binance Public Klines",
                        fetchedAtEpochMs = System.currentTimeMillis(),
                        candles = candles
                    )
                } else null
            }.getOrNull()
            if (klinesResult != null) return klinesResult
        }

        // 2. Fallback to CoinGecko market_chart for Y1/ALL or when Binance pair is unavailable
        val coinId = asset.id.removePrefix("crypto_")
        val days = when (timeframe) {
            ChartTimeframe.MIN1, ChartTimeframe.MIN5, ChartTimeframe.MIN15, ChartTimeframe.MIN30,
            ChartTimeframe.H1, ChartTimeframe.H4, ChartTimeframe.D1 -> "1"
            ChartTimeframe.W1 -> "7"
            ChartTimeframe.M1 -> "30"
            ChartTimeframe.Y1 -> "365"
            ChartTimeframe.ALL -> "max"
        }
        return runCatching {
            val dto = api.getMarketChart(coinId = coinId, days = days)
            val points = dto.prices.mapNotNull { pair ->
                if (pair.size >= 2) PricePoint(pair[0].toLong(), pair[1]) else null
            }
            HistoricalChartResult(
                points = points,
                dataStatus = MarketDataStatus.DELAYED,
                providerName = "CoinGecko Public API",
                fetchedAtEpochMs = System.currentTimeMillis()
            )
        }.getOrElse { err ->
            HistoricalChartResult(
                points = emptyList(),
                dataStatus = MarketDataStatus.CACHED,
                providerName = providerName,
                fetchedAtEpochMs = System.currentTimeMillis(),
                errorMessage = err.message ?: "Unable to fetch crypto chart"
            )
        }
    }
}

class FrankfurterForexProvider(
    private val api: FrankfurterApiService
) : ForexDataProvider {

    override val providerName: String = "Frankfurter (ECB Rates)"
    override val supportedCategories: Set<MarketCategory> = setOf(MarketCategory.FOREX)

    private val pairs = listOf(
        Triple("EUR", "USD", "Euro / US Dollar"),
        Triple("GBP", "USD", "British Pound / US Dollar"),
        Triple("USD", "INR", "US Dollar / Indian Rupee"),
        Triple("USD", "JPY", "US Dollar / Japanese Yen"),
        Triple("USD", "KRW", "US Dollar / South Korean Won"),
        Triple("USD", "CNY", "US Dollar / Chinese Yuan"),
        Triple("USD", "HKD", "US Dollar / Hong Kong Dollar"),
        Triple("USD", "SGD", "US Dollar / Singapore Dollar"),
        Triple("USD", "CHF", "US Dollar / Swiss Franc"),
        Triple("AUD", "USD", "Australian Dollar / US Dollar"),
        Triple("USD", "CAD", "US Dollar / Canadian Dollar"),
        Triple("EUR", "GBP", "Euro / British Pound"),
        Triple("EUR", "INR", "Euro / Indian Rupee")
    )

    // Frankfurter ECB provides daily reference rates; intraday timeframes are intentionally excluded
    private val supportedFrames = listOf(
        ChartTimeframe.D1,
        ChartTimeframe.W1,
        ChartTimeframe.M1,
        ChartTimeframe.Y1,
        ChartTimeframe.ALL
    )

    override suspend fun fetchUsdRatesMap(): Result<Map<String, Double>> = runCatching {
        val latest = api.getLatestRates(base = "USD")
        latest.rates + ("USD" to 1.0)
    }

    override suspend fun fetchCategoryAssets(category: MarketCategory): Result<List<MarketAsset>> = runCatching {
        val now = System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val endDate = dateFormat.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -10)
        val startDate = dateFormat.format(cal.time)

        val series = api.getTimeSeries(
            dateRange = "$startDate..$endDate",
            base = "USD",
            symbols = "EUR,GBP,INR,JPY,KRW,CNY,HKD,SGD,CHF,AUD,CAD"
        )
        val sortedDates = series.rates.keys.sorted()
        val latestRates = sortedDates.lastOrNull()?.let { series.rates[it] } ?: emptyMap()
        val prevRates = if (sortedDates.size >= 2) series.rates[sortedDates[sortedDates.size - 2]] else null

        pairs.mapNotNull { (base, quote, name) ->
            val current = computePairRate(base, quote, latestRates) ?: return@mapNotNull null
            val previous = prevRates?.let { computePairRate(base, quote, it) }
            val pct = MarketFormatters.calculateChangePercent(current, previous)
            val sparkline = sortedDates.mapNotNull { date ->
                series.rates[date]?.let { dayMap -> computePairRate(base, quote, dayMap) }
            }
            MarketAsset(
                id = "fx_${base}_$quote",
                symbol = "$base/$quote",
                name = name,
                category = MarketCategory.FOREX,
                currentPrice = current,
                previousClose = previous,
                changePercent = pct,
                currencyCode = quote,
                exchangeOrSource = "ECB Daily Reference",
                sparkline = sparkline,
                supportedTimeframes = supportedFrames,
                dataStatus = MarketDataStatus.DELAYED,
                providerName = providerName,
                lastUpdatedEpochMs = now,
                isPopular = "$base/$quote" in setOf("EUR/USD", "GBP/USD", "USD/INR", "USD/JPY", "USD/CNY"),
                openPrice = previous,
                marketSessionStatus = MarketSessionStatus.LIVE_24_7,
                exchangeTimezone = "CET (ECB Daily)"
            )
        }
    }

    override suspend fun fetchHistoricalChart(
        asset: MarketAsset,
        timeframe: ChartTimeframe
    ): HistoricalChartResult {
        val parts = asset.symbol.split("/")
        if (parts.size != 2) {
            return HistoricalChartResult(emptyList(), MarketDataStatus.CACHED, providerName, System.currentTimeMillis(), "Invalid forex pair")
        }
        val base = parts[0]
        val quote = parts[1]
        val daysBack = when (timeframe) {
            ChartTimeframe.MIN1, ChartTimeframe.MIN5, ChartTimeframe.MIN15, ChartTimeframe.MIN30,
            ChartTimeframe.H1, ChartTimeframe.H4, ChartTimeframe.D1 -> 14
            ChartTimeframe.W1 -> 30
            ChartTimeframe.M1 -> 90
            ChartTimeframe.Y1 -> 365
            ChartTimeframe.ALL -> 1825
        }
        return runCatching {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance()
            val endDate = dateFormat.format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, -daysBack)
            val startDate = dateFormat.format(cal.time)

            val querySymbols = listOf(base, quote).filter { it != "USD" }.distinct().joinToString(",")
            val series = api.getTimeSeries(
                dateRange = "$startDate..$endDate",
                base = "USD",
                symbols = querySymbols.ifEmpty { "EUR" }
            )
            val points = series.rates.keys.sorted().mapNotNull { dateStr ->
                val dayMap = series.rates[dateStr] ?: return@mapNotNull null
                val rate = computePairRate(base, quote, dayMap) ?: return@mapNotNull null
                val epoch = runCatching { dateFormat.parse(dateStr)?.time }.getOrNull() ?: return@mapNotNull null
                PricePoint(epoch, rate)
            }
            HistoricalChartResult(
                points = points,
                dataStatus = MarketDataStatus.DELAYED,
                providerName = providerName,
                fetchedAtEpochMs = System.currentTimeMillis()
            )
        }.getOrElse { err ->
            HistoricalChartResult(
                points = emptyList(),
                dataStatus = MarketDataStatus.CACHED,
                providerName = providerName,
                fetchedAtEpochMs = System.currentTimeMillis(),
                errorMessage = err.message ?: "Unable to fetch forex history"
            )
        }
    }

    private fun computePairRate(base: String, quote: String, usdRates: Map<String, Double>): Double? {
        val baseInUsd = if (base == "USD") 1.0 else usdRates[base] ?: return null
        val quoteInUsd = if (quote == "USD") 1.0 else usdRates[quote] ?: return null
        if (baseInUsd <= 0.0) return null
        return quoteInUsd / baseInUsd
    }
}

class OpenExchangeConverterProvider(
    private val openExchangeApi: OpenExchangeApiService,
    private val frankfurterApi: FrankfurterApiService
) : CurrencyConverterDataProvider {

    override val providerName: String = "ExchangeRate-API Reference"

    override suspend fun fetchLatestUsdRates(): Result<FxRatesResult> {
        val primary = runCatching {
            val dto = openExchangeApi.getLatestUsdRates()
            if (dto.rates.isEmpty()) error("Empty rates map")
            FxRatesResult(
                ratesFromUsd = dto.rates + ("USD" to 1.0),
                providerName = "ExchangeRate-API (Open Reference)",
                dataStatus = MarketDataStatus.DELAYED,
                updatedAtEpochMs = (dto.timeLastUpdateUnix?.times(1000L)) ?: System.currentTimeMillis()
            )
        }
        if (primary.isSuccess) return primary

        return runCatching {
            val ecb = frankfurterApi.getLatestRates(base = "USD")
            FxRatesResult(
                ratesFromUsd = ecb.rates + ("USD" to 1.0),
                providerName = "Frankfurter (ECB Reference)",
                dataStatus = MarketDataStatus.DELAYED,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        }
    }
}

class GoldApiMetalsProvider(
    private val goldApi: GoldApiService,
    private val yahooApi: YahooFinanceApiService
) : MetalsDataProvider {

    override val providerName: String = "Gold-API Spot Feed"
    override val supportedCategories: Set<MarketCategory> = setOf(MarketCategory.GOLD, MarketCategory.SILVER)

    private val supportedFrames = listOf(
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

    override suspend fun fetchCategoryAssets(category: MarketCategory): Result<List<MarketAsset>> = runCatching {
        val now = System.currentTimeMillis()
        val symbol = if (category == MarketCategory.GOLD) "XAU" else "XAG"
        val displayName = if (category == MarketCategory.GOLD) "Gold Spot" else "Silver Spot"
        val yahooFuturesSymbol = if (category == MarketCategory.GOLD) "GC=F" else "SI=F"

        val spotDto = runCatching { goldApi.getSpotPrice(symbol) }.getOrNull()
        val futuresDto = runCatching { yahooApi.getChart(yahooFuturesSymbol, range = "1mo", interval = "1d") }.getOrNull()
        val futuresResult = futuresDto?.chart?.result?.firstOrNull()
        val futuresMeta = futuresResult?.meta
        val futuresCandles = futuresResult?.let { YahooOhlcMapper.extractCandles(it, isPence = false) }.orEmpty()
        val futuresCloses = futuresCandles.map { it.close }

        val spotPrice = spotDto?.price ?: futuresMeta?.regularMarketPrice
            ?: error("Unable to fetch $displayName spot price")
        val (prevClose, usedDirectPrevClose) = MarketFormatters.resolveValidPreviousClose(
            previousClose = futuresMeta?.previousClose,
            regularMarketPreviousClose = futuresMeta?.regularMarketPreviousClose,
            chartPreviousClose = futuresMeta?.chartPreviousClose,
            candles = futuresCandles,
            isPence = false,
            isMultiDayRange = true,
            exchangeTimezone = futuresMeta?.exchangeTimezoneName,
            regularMarketTimeSec = futuresMeta?.regularMarketTime
        )
        val changePct = MarketFormatters.calculateChangePercent(spotPrice, prevClose)

        val status = if (spotDto?.price != null) MarketDataStatus.LIVE else MarketDataStatus.DELAYED
        val sourceLabel = if (spotDto?.price != null) "Gold-API Spot (Troy Oz)" else "COMEX Futures (Troy Oz)"

        val rawAsset = MarketAsset(
            id = "metal_$symbol",
            symbol = symbol,
            name = displayName,
            category = category,
            currentPrice = spotPrice,
            previousClose = prevClose,
            changePercent = changePct,
            high24h = futuresMeta?.regularMarketDayHigh ?: futuresCandles.lastOrNull()?.high,
            low24h = futuresMeta?.regularMarketDayLow ?: futuresCandles.lastOrNull()?.low,
            volume = futuresMeta?.regularMarketVolume ?: futuresCandles.lastOrNull()?.volume?.takeIf { it > 0.0 },
            currencyCode = "USD",
            exchangeOrSource = sourceLabel,
            unitLabel = "Troy Ounce",
            sparkline = futuresCloses.takeLast(14).ifEmpty { listOfNotNull(prevClose, spotPrice) },
            supportedTimeframes = if (futuresDto != null) supportedFrames else emptyList(),
            dataStatus = status,
            providerName = if (spotDto?.price != null) providerName else "Yahoo Futures Fallback",
            lastUpdatedEpochMs = now,
            isPopular = true,
            openPrice = futuresMeta?.regularMarketOpen ?: futuresCandles.lastOrNull()?.open,
            marketSessionStatus = futuresMeta?.marketState?.let { YahooOhlcMapper.parseMarketSession(it) }
                ?: MarketSessionStatus.LIVE_24_7,
            exchangeTimezone = futuresMeta?.exchangeTimezoneName ?: "America/New_York",
            dataDelayMinutes = if (spotDto?.price != null) 0 else 10,
            recentCandles = futuresCandles.takeLast(24)
        )
        listOf(MarketFormatters.validateAndSanitizeAsset(rawAsset, usedDirectPrevClose))
    }

    override suspend fun fetchHistoricalChart(
        asset: MarketAsset,
        timeframe: ChartTimeframe
    ): HistoricalChartResult {
        val yahooSymbol = if (asset.category == MarketCategory.GOLD) "GC=F" else "SI=F"
        val (range, interval) = YahooOhlcMapper.yahooRangeAndInterval(timeframe)
        return runCatching {
            val dto = yahooApi.getChart(symbol = yahooSymbol, range = range, interval = interval)
            val result = dto.chart?.result?.firstOrNull() ?: error("No chart data")
            var candles = YahooOhlcMapper.extractCandles(result, isPence = false)
            if (timeframe == ChartTimeframe.H4) {
                candles = YahooOhlcMapper.aggregateFourHourCandles(candles)
            }
            HistoricalChartResult(
                points = candles.map { PricePoint(it.timestampEpochMs, it.close) },
                dataStatus = MarketDataStatus.DELAYED,
                providerName = "COMEX Futures OHLC",
                fetchedAtEpochMs = System.currentTimeMillis(),
                candles = candles
            )
        }.getOrElse { err ->
            HistoricalChartResult(
                points = emptyList(),
                dataStatus = MarketDataStatus.CACHED,
                providerName = providerName,
                fetchedAtEpochMs = System.currentTimeMillis(),
                errorMessage = err.message ?: "Historical metals chart unavailable"
            )
        }
    }
}
