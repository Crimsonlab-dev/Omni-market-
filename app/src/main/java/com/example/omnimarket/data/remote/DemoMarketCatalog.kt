package com.example.omnimarket.data.remote

import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MarketSessionStatus
import com.example.omnimarket.domain.model.OhlcCandle
import com.example.omnimarket.domain.model.PricePoint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Provides clearly labeled DEMO sample assets strictly as a last-resort fallback
 * when external market data providers are unreachable and no local Room cache exists.
 * Never labeled as LIVE or current.
 */
object DemoMarketCatalog {

    fun sampleAssetsFor(category: MarketCategory, nowMs: Long = System.currentTimeMillis()): List<MarketAsset> {
        return when (category) {
            MarketCategory.STOCKS -> listOf(
                // India
                demoStock("stock_^NSEI", "^NSEI", "NIFTY 50", 24180.50, 24045.20, "INR", "NSE", "IN", "India", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_^BSESN", "^BSESN", "BSE SENSEX", 79495.80, 79120.40, "INR", "BSE", "IN", "India", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_RELIANCE.NS", "RELIANCE.NS", "Reliance Industries", 1284.50, 1272.00, "INR", "NSE", "IN", "India", isIndex = false, isPopular = true, nowMs = nowMs),
                demoStock("stock_TCS.NS", "TCS.NS", "Tata Consultancy Services", 4112.00, 4135.00, "INR", "NSE", "IN", "India", isIndex = false, isPopular = false, nowMs = nowMs),
                // USA
                demoStock("stock_^GSPC", "^GSPC", "S&P 500 Index", 5985.40, 5948.10, "USD", "NYSE", "US", "USA", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_^NDX", "^NDX", "NASDAQ 100 Index", 21040.20, 20890.00, "USD", "NASDAQ", "US", "USA", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_AAPL", "AAPL", "Apple Inc.", 224.50, 221.10, "USD", "NASDAQ", "US", "USA", isIndex = false, isPopular = true, nowMs = nowMs),
                demoStock("stock_MSFT", "MSFT", "Microsoft Corp.", 418.20, 415.00, "USD", "NASDAQ", "US", "USA", isIndex = false, isPopular = true, nowMs = nowMs),
                demoStock("stock_NVDA", "NVDA", "NVIDIA Corp.", 138.40, 134.20, "USD", "NASDAQ", "US", "USA", isIndex = false, isPopular = true, nowMs = nowMs),
                // Japan
                demoStock("stock_^N225", "^N225", "Nikkei 225", 39240.0, 38980.0, "JPY", "TSE", "JP", "Japan", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_7203.T", "7203.T", "Toyota Motor Corp.", 2745.0, 2710.0, "JPY", "TSE", "JP", "Japan", isIndex = false, isPopular = true, nowMs = nowMs),
                // China
                demoStock("stock_000001.SS", "000001.SS", "SSE Composite Index", 3425.60, 3402.10, "CNY", "SSE", "CN", "China", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_399001.SZ", "399001.SZ", "SZSE Component Index", 11180.40, 11245.00, "CNY", "SZSE", "CN", "China", isIndex = true, isPopular = false, nowMs = nowMs),
                demoStock("stock_600519.SS", "600519.SS", "Kweichow Moutai", 1582.00, 1564.00, "CNY", "SSE", "CN", "China", isIndex = false, isPopular = true, nowMs = nowMs),
                // Hong Kong
                demoStock("stock_^HSI", "^HSI", "Hang Seng Index", 20480.20, 20610.50, "HKD", "HKEX", "HK", "Hong Kong", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_0700.HK", "0700.HK", "Tencent Holdings Ltd.", 418.60, 412.20, "HKD", "HKEX", "HK", "Hong Kong", isIndex = false, isPopular = true, nowMs = nowMs),
                // South Korea
                demoStock("stock_^KS11", "^KS11", "KOSPI Composite", 2482.50, 2468.20, "KRW", "KRX", "KR", "S. Korea", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_005930.KS", "005930.KS", "Samsung Electronics", 56400.0, 55800.0, "KRW", "KRX", "KR", "S. Korea", isIndex = false, isPopular = true, nowMs = nowMs),
                // United Kingdom
                demoStock("stock_^FTSE", "^FTSE", "FTSE 100 Index", 8145.30, 8112.10, "GBP", "LSE", "GB", "UK", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_SHEL.L", "SHEL.L", "Shell plc", 25.84, 25.60, "GBP", "LSE", "GB", "UK", isIndex = false, isPopular = true, nowMs = nowMs),
                // Germany
                demoStock("stock_^GDAXI", "^GDAXI", "DAX Performance Index", 19380.40, 19290.10, "EUR", "XETRA", "DE", "Germany", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_SAP.DE", "SAP.DE", "SAP SE", 218.40, 215.90, "EUR", "XETRA", "DE", "Germany", isIndex = false, isPopular = true, nowMs = nowMs),
                // France
                demoStock("stock_^FCHI", "^FCHI", "CAC 40 Index", 7412.80, 7380.40, "EUR", "EURONEXT", "FR", "France", isIndex = true, isPopular = true, nowMs = nowMs),
                demoStock("stock_MC.PA", "MC.PA", "LVMH Moet Hennessy", 628.40, 621.00, "EUR", "EURONEXT", "FR", "France", isIndex = false, isPopular = true, nowMs = nowMs)
            )
            MarketCategory.FOREX -> listOf(
                demoAsset("fx_EUR_USD", "EUR/USD", "Euro / US Dollar", MarketCategory.FOREX, 1.0842, 1.0815, null, null, null, "USD", "ECB Reference", listOf(1.079, 1.081, 1.0815, 1.083, 1.0842), nowMs, true),
                demoAsset("fx_GBP_USD", "GBP/USD", "British Pound / US Dollar", MarketCategory.FOREX, 1.2935, 1.2960, null, null, null, "USD", "ECB Reference", listOf(1.298, 1.297, 1.296, 1.294, 1.2935), nowMs, true),
                demoAsset("fx_USD_INR", "USD/INR", "US Dollar / Indian Rupee", MarketCategory.FOREX, 84.3800, 84.2900, null, null, null, "INR", "ECB Reference", listOf(84.18, 84.22, 84.29, 84.34, 84.38), nowMs, true),
                demoAsset("fx_USD_JPY", "USD/JPY", "US Dollar / Japanese Yen", MarketCategory.FOREX, 153.850, 152.900, null, null, null, "JPY", "ECB Reference", listOf(152.1, 152.6, 152.9, 153.4, 153.85), nowMs, true),
                demoAsset("fx_USD_CNY", "USD/CNY", "US Dollar / Chinese Yuan", MarketCategory.FOREX, 7.2150, 7.2040, null, null, null, "CNY", "ECB Reference", listOf(7.19, 7.20, 7.204, 7.21, 7.215), nowMs, true),
                demoAsset("fx_USD_KRW", "USD/KRW", "US Dollar / South Korean Won", MarketCategory.FOREX, 1398.50, 1392.00, null, null, null, "KRW", "ECB Reference", listOf(1386.0, 1389.0, 1392.0, 1395.5, 1398.5), nowMs, true)
            )
            MarketCategory.CRYPTO -> listOf(
                demoAsset("crypto_bitcoin", "BTC", "Bitcoin", MarketCategory.CRYPTO, 88450.0, 86200.0, 89100.0, 85800.0, 44_200_000_000.0, "USD", "CoinGecko Demo", listOf(84200.0, 85400.0, 86200.0, 87500.0, 88450.0), nowMs, true, marketCap = 1_750_000_000_000.0),
                demoAsset("crypto_ethereum", "ETH", "Ethereum", MarketCategory.CRYPTO, 3195.0, 3140.0, 3230.0, 3105.0, 21_400_000_000.0, "USD", "CoinGecko Demo", listOf(3080.0, 3110.0, 3140.0, 3175.0, 3195.0), nowMs, true, marketCap = 384_000_000_000.0),
                demoAsset("crypto_solana", "SOL", "Solana", MarketCategory.CRYPTO, 214.60, 208.10, 218.20, 205.50, 6_800_000_000.0, "USD", "CoinGecko Demo", listOf(202.0, 205.0, 208.1, 211.4, 214.6), nowMs, true, marketCap = 101_000_000_000.0),
                demoAsset("crypto_ripple", "XRP", "XRP", MarketCategory.CRYPTO, 0.7240, 0.7350, 0.7420, 0.7180, 2_900_000_000.0, "USD", "CoinGecko Demo", listOf(0.74, 0.738, 0.735, 0.729, 0.724), nowMs, false, marketCap = 41_200_000_000.0)
            )
            MarketCategory.GOLD -> listOf(
                demoAsset("metal_XAU", "XAU", "Gold Spot", MarketCategory.GOLD, 2685.40, 2671.80, 2694.00, 2665.20, null, "USD", "Precious Metals Demo", listOf(2660.0, 2668.0, 2671.8, 2679.0, 2685.4), nowMs, true, unitLabel = "Troy Ounce")
            )
            MarketCategory.SILVER -> listOf(
                demoAsset("metal_XAG", "XAG", "Silver Spot", MarketCategory.SILVER, 31.42, 31.18, 31.80, 30.95, null, "USD", "Precious Metals Demo", listOf(30.90, 31.05, 31.18, 31.30, 31.42), nowMs, true, unitLabel = "Troy Ounce")
            )
        }
    }

    fun demoFxRates(): Map<String, Double> = mapOf(
        "USD" to 1.0,
        "INR" to 84.38,
        "EUR" to 0.922,
        "GBP" to 0.773,
        "JPY" to 153.85,
        "KRW" to 1398.50,
        "CNY" to 7.215,
        "HKD" to 7.775,
        "SGD" to 1.335,
        "AUD" to 1.524,
        "CAD" to 1.394,
        "CHF" to 0.879,
        "AED" to 3.6725
    )

    fun demoChartPoints(asset: MarketAsset, timeframe: ChartTimeframe): List<PricePoint> {
        return demoCandles(asset, timeframe).map { PricePoint(it.timestampEpochMs, it.close) }
    }

    fun demoCandles(asset: MarketAsset, timeframe: ChartTimeframe, nowMs: Long = System.currentTimeMillis()): List<OhlcCandle> {
        val count = 32
        val stepMs = when (timeframe) {
            ChartTimeframe.MIN1 -> 60_000L
            ChartTimeframe.MIN5 -> 5 * 60_000L
            ChartTimeframe.MIN15 -> 15 * 60_000L
            ChartTimeframe.MIN30 -> 30 * 60_000L
            ChartTimeframe.H1 -> 3_600_000L
            ChartTimeframe.H4 -> 4 * 3_600_000L
            ChartTimeframe.D1 -> 86_400_000L
            ChartTimeframe.W1 -> 7 * 86_400_000L
            ChartTimeframe.M1 -> 30 * 86_400_000L
            ChartTimeframe.Y1 -> 15 * 86_400_000L
            ChartTimeframe.ALL -> 45 * 86_400_000L
        }
        val current = asset.currentPrice.takeIf { it > 0.0 } ?: 100.0
        val base = asset.previousClose?.takeIf { it > 0.0 } ?: (current * 0.985)
        val delta = current - base
        var prevClose = base
        return (0 until count).map { idx ->
            val progress = idx.toDouble() / (count - 1)
            val wave = sin(idx * 0.72) * (current * 0.0085)
            val rawClose = if (idx == count - 1) current else (base + delta * progress + wave)
            val close = rawClose.coerceAtLeast(0.0001)
            val open = if (idx == 0) base.coerceAtLeast(0.0001) else prevClose
            val wickPad = abs(close - open) * 0.65 + (current * 0.0025)
            val high = max(open, close) + wickPad
            val low = (min(open, close) - wickPad * 0.9).coerceAtLeast(0.0001)
            val baseVol = asset.volume ?: 1_200_000.0
            val vol = (baseVol / count) * (0.75 + 0.5 * abs(sin(idx * 0.9)))
            prevClose = close
            OhlcCandle(
                timestampEpochMs = nowMs - ((count - 1 - idx) * stepMs),
                open = open,
                high = high,
                low = low,
                close = close,
                volume = vol
            )
        }
    }

    private fun demoStock(
        id: String,
        symbol: String,
        name: String,
        currentPrice: Double,
        previousClose: Double,
        currencyCode: String,
        exchangeCode: String,
        countryCode: String,
        countryName: String,
        isIndex: Boolean,
        isPopular: Boolean,
        nowMs: Long
    ): MarketAsset {
        val change = ((currentPrice - previousClose) / previousClose) * 100.0
        val openVal = (previousClose + currentPrice) * 0.5
        val base = MarketAsset(
            id = id,
            symbol = symbol,
            name = name,
            category = MarketCategory.STOCKS,
            currentPrice = currentPrice,
            previousClose = previousClose,
            changePercent = change,
            high24h = max(currentPrice, previousClose) * 1.008,
            low24h = min(currentPrice, previousClose) * 0.994,
            volume = if (isIndex) null else 8_400_000.0,
            currencyCode = currencyCode,
            exchangeOrSource = exchangeCode,
            sparkline = listOf(previousClose * 0.996, previousClose, openVal, currentPrice),
            supportedTimeframes = listOf(
                ChartTimeframe.MIN5,
                ChartTimeframe.MIN15,
                ChartTimeframe.H1,
                ChartTimeframe.H4,
                ChartTimeframe.D1,
                ChartTimeframe.W1,
                ChartTimeframe.M1,
                ChartTimeframe.Y1
            ),
            dataStatus = MarketDataStatus.DEMO,
            providerName = "Demo Mode (Offline Sample)",
            lastUpdatedEpochMs = nowMs,
            isPopular = isPopular,
            countryCode = countryCode,
            countryName = countryName,
            exchangeCode = exchangeCode,
            isIndex = isIndex,
            isMostActive = true,
            openPrice = openVal,
            marketSessionStatus = MarketSessionStatus.CLOSED,
            dataDelayMinutes = 15
        )
        val candles = demoCandles(base, ChartTimeframe.D1, nowMs).takeLast(24)
        return base.copy(
            recentCandles = candles,
            sparkline = candles.map { it.close }
        )
    }

    private fun demoAsset(
        id: String,
        symbol: String,
        name: String,
        category: MarketCategory,
        currentPrice: Double,
        previousClose: Double,
        high24h: Double?,
        low24h: Double?,
        volume: Double?,
        currencyCode: String,
        exchangeOrSource: String,
        sparkline: List<Double>,
        nowMs: Long,
        isPopular: Boolean,
        marketCap: Double? = null,
        unitLabel: String? = null
    ): MarketAsset {
        val change = ((currentPrice - previousClose) / previousClose) * 100.0
        val session = when (category) {
            MarketCategory.CRYPTO -> MarketSessionStatus.LIVE_24_7
            MarketCategory.FOREX -> MarketSessionStatus.OPEN
            else -> MarketSessionStatus.OPEN
        }
        val frames = when (category) {
            MarketCategory.FOREX -> listOf(ChartTimeframe.D1, ChartTimeframe.W1, ChartTimeframe.M1, ChartTimeframe.Y1, ChartTimeframe.ALL)
            else -> listOf(ChartTimeframe.MIN15, ChartTimeframe.H1, ChartTimeframe.H4, ChartTimeframe.D1, ChartTimeframe.W1, ChartTimeframe.M1, ChartTimeframe.Y1)
        }
        val base = MarketAsset(
            id = id,
            symbol = symbol,
            name = name,
            category = category,
            currentPrice = currentPrice,
            previousClose = previousClose,
            changePercent = change,
            high24h = high24h,
            low24h = low24h,
            volume = volume,
            marketCap = marketCap,
            currencyCode = currencyCode,
            exchangeOrSource = exchangeOrSource,
            unitLabel = unitLabel,
            sparkline = sparkline,
            supportedTimeframes = frames,
            dataStatus = MarketDataStatus.DEMO,
            providerName = "Demo Mode (Offline Sample)",
            lastUpdatedEpochMs = nowMs,
            isPopular = isPopular,
            openPrice = previousClose,
            marketSessionStatus = session
        )
        val candles = if (category == MarketCategory.FOREX) emptyList() else demoCandles(base, ChartTimeframe.D1, nowMs).takeLast(24)
        return base.copy(recentCandles = candles)
    }
}
