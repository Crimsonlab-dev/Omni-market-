package com.example.omnimarket.data.remote

import com.example.omnimarket.data.model.CoinGeckoMarketChartDto
import com.example.omnimarket.data.model.CoinGeckoMarketDto
import com.example.omnimarket.data.model.FrankfurterLatestDto
import com.example.omnimarket.data.model.FrankfurterSeriesDto
import com.example.omnimarket.data.model.GoldApiPriceDto
import com.example.omnimarket.data.model.OpenExchangeRatesDto
import com.example.omnimarket.data.model.YahooChartResponseDto
import com.example.omnimarket.data.model.YahooSearchResponseDto
import com.example.omnimarket.data.model.YahooTrendingResponseDto
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.DirectoryPageResult
import com.example.omnimarket.domain.model.FxRatesResult
import com.example.omnimarket.domain.model.HistoricalChartResult
import com.example.omnimarket.domain.model.InstrumentSuggestion
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.model.NewsCategory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface MarketDataProvider {
    val providerName: String
    val supportedCategories: Set<MarketCategory>

    suspend fun fetchCategoryAssets(category: MarketCategory): Result<List<MarketAsset>>
    suspend fun fetchHistoricalChart(asset: MarketAsset, timeframe: ChartTimeframe): HistoricalChartResult
}

interface StocksDataProvider : MarketDataProvider {
    suspend fun fetchCountryStocks(country: MarketCountry): Result<List<MarketAsset>>
    suspend fun fetchTicker(symbol: String): Result<MarketAsset>

    suspend fun fetchCountryDirectoryPage(
        country: MarketCountry,
        exchangeCode: String? = null,
        page: Int = 0,
        pageSize: Int = 12
    ): Result<DirectoryPageResult> = Result.success(
        DirectoryPageResult(emptyList(), page, pageSize, 0, false, providerName)
    )

    suspend fun searchGlobalDirectory(
        query: String,
        country: MarketCountry? = null,
        exchangeCode: String? = null,
        page: Int = 0,
        pageSize: Int = 12
    ): Result<DirectoryPageResult> = Result.success(
        DirectoryPageResult(emptyList(), page, pageSize, 0, false, providerName)
    )

    suspend fun fetchSearchSuggestions(
        query: String,
        country: MarketCountry? = null
    ): Result<List<InstrumentSuggestion>> = Result.success(emptyList())
}

interface ForexDataProvider : MarketDataProvider {
    suspend fun fetchUsdRatesMap(): Result<Map<String, Double>>
}

interface CryptoDataProvider : MarketDataProvider

interface MetalsDataProvider : MarketDataProvider

interface CurrencyConverterDataProvider {
    val providerName: String
    suspend fun fetchLatestUsdRates(): Result<FxRatesResult>
}

interface NewsDataProvider {
    val providerName: String
    suspend fun fetchNews(category: NewsCategory, tickerQuery: String? = null): Result<List<NewsArticle>>
}

// --- Retrofit Service Interfaces ---

interface CoinGeckoApiService {
    @GET("coins/markets")
    suspend fun getMarkets(
        @Query("vs_currency") vsCurrency: String = "usd",
        @Query("ids") ids: String? = null,
        @Query("order") order: String = "market_cap_desc",
        @Query("per_page") perPage: Int = 15,
        @Query("page") page: Int = 1,
        @Query("sparkline") sparkline: Boolean = true,
        @Query("price_change_percentage") priceChangePercentage: String = "24h"
    ): List<CoinGeckoMarketDto>

    @GET("coins/{id}/market_chart")
    suspend fun getMarketChart(
        @Path("id") coinId: String,
        @Query("vs_currency") vsCurrency: String = "usd",
        @Query("days") days: String = "7"
    ): CoinGeckoMarketChartDto
}

interface FrankfurterApiService {
    @GET("v1/latest")
    suspend fun getLatestRates(
        @Query("base") base: String = "USD"
    ): FrankfurterLatestDto

    @GET("v1/{dateRange}")
    suspend fun getTimeSeries(
        @Path("dateRange") dateRange: String,
        @Query("base") base: String = "USD",
        @Query("symbols") symbols: String? = null
    ): FrankfurterSeriesDto
}

interface OpenExchangeApiService {
    @GET("v6/latest/USD")
    suspend fun getLatestUsdRates(): OpenExchangeRatesDto
}

interface GoldApiService {
    @GET("price/{symbol}")
    suspend fun getSpotPrice(
        @Path("symbol") symbol: String
    ): GoldApiPriceDto
}

interface YahooFinanceApiService {
    @GET("v8/finance/chart/{symbol}")
    suspend fun getChart(
        @Path("symbol", encoded = true) symbol: String,
        @Query("range") range: String = "1d",
        @Query("interval") interval: String = "15m"
    ): YahooChartResponseDto

    @GET("v1/finance/search")
    suspend fun searchSymbols(
        @Query("q") query: String,
        @Query("quotesCount") quotesCount: Int = 25,
        @Query("newsCount") newsCount: Int = 0,
        @Query("region") region: String? = null,
        @Query("lang") lang: String = "en-US"
    ): YahooSearchResponseDto

    @GET("v1/finance/trending/{region}")
    suspend fun getTrending(
        @Path("region") region: String,
        @Query("count") count: Int = 25
    ): YahooTrendingResponseDto
}
