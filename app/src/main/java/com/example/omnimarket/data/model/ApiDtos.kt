package com.example.omnimarket.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// --- CoinGecko DTOs ---
@Serializable
data class CoinGeckoMarketDto(
    val id: String,
    val symbol: String,
    val name: String,
    @SerialName("current_price") val currentPrice: Double? = null,
    @SerialName("market_cap") val marketCap: Double? = null,
    @SerialName("total_volume") val totalVolume: Double? = null,
    @SerialName("high_24h") val high24h: Double? = null,
    @SerialName("low_24h") val low24h: Double? = null,
    @SerialName("price_change_percentage_24h") val priceChangePercentage24h: Double? = null,
    @SerialName("sparkline_in_7d") val sparklineIn7d: CoinGeckoSparklineDto? = null,
    @SerialName("last_updated") val lastUpdated: String? = null
)

@Serializable
data class CoinGeckoSparklineDto(
    val price: List<Double> = emptyList()
)

@Serializable
data class CoinGeckoMarketChartDto(
    val prices: List<List<Double>> = emptyList()
)

// --- Binance Public REST & WebSocket DTOs ---
@Serializable
data class BinanceTicker24hrDto(
    val symbol: String = "",
    val lastPrice: String? = null,
    val openPrice: String? = null,
    val highPrice: String? = null,
    val lowPrice: String? = null,
    val volume: String? = null,
    val priceChangePercent: String? = null,
    val closeTime: Long? = null
)

@Serializable
data class BinanceWsMiniTickerDto(
    @SerialName("s") val symbol: String = "",
    @SerialName("c") val closePrice: String? = null,
    @SerialName("o") val openPrice: String? = null,
    @SerialName("h") val highPrice: String? = null,
    @SerialName("l") val lowPrice: String? = null,
    @SerialName("v") val volume: String? = null,
    @SerialName("P") val priceChangePercent: String? = null,
    @SerialName("E") val eventTimeMs: Long? = null
)

// --- Frankfurter Forex DTOs ---
@Serializable
data class FrankfurterLatestDto(
    val amount: Double = 1.0,
    val base: String = "USD",
    val date: String = "",
    val rates: Map<String, Double> = emptyMap()
)

@Serializable
data class FrankfurterSeriesDto(
    val amount: Double = 1.0,
    val base: String = "USD",
    @SerialName("start_date") val startDate: String = "",
    @SerialName("end_date") val endDate: String = "",
    val rates: Map<String, Map<String, Double>> = emptyMap()
)

// --- Gold-API Metals DTO ---
@Serializable
data class GoldApiPriceDto(
    val currency: String = "USD",
    val name: String = "",
    val price: Double? = null,
    val symbol: String = "",
    val updatedAt: String? = null
)

// --- Yahoo Finance v8 Chart DTOs ---
@Serializable
data class YahooChartResponseDto(
    val chart: YahooChartWrapperDto? = null
)

@Serializable
data class YahooChartWrapperDto(
    val result: List<YahooChartResultDto>? = null
)

@Serializable
data class YahooChartResultDto(
    val meta: YahooMetaDto? = null,
    val timestamp: List<Long>? = null,
    val indicators: YahooIndicatorsDto? = null
)

@Serializable
data class YahooMetaDto(
    val currency: String? = null,
    val symbol: String? = null,
    val exchangeName: String? = null,
    val fullExchangeName: String? = null,
    val shortName: String? = null,
    val longName: String? = null,
    val regularMarketPrice: Double? = null,
    val regularMarketOpen: Double? = null,
    val regularMarketPreviousClose: Double? = null,
    val chartPreviousClose: Double? = null,
    val previousClose: Double? = null,
    val regularMarketDayHigh: Double? = null,
    val regularMarketDayLow: Double? = null,
    val regularMarketVolume: Double? = null,
    val regularMarketTime: Long? = null,
    val exchangeTimezoneName: String? = null,
    val gmtOffSetMilliseconds: Long? = null,
    val marketState: String? = null,
    val exchangeDataDelayedBy: Int? = null
)

@Serializable
data class YahooIndicatorsDto(
    val quote: List<YahooQuoteDto>? = null
)

@Serializable
data class YahooQuoteDto(
    val open: List<Double?>? = null,
    val close: List<Double?>? = null,
    val high: List<Double?>? = null,
    val low: List<Double?>? = null,
    val volume: List<Double?>? = null
)

// --- Open Exchange Rates Reference DTO (open.er-api.com) ---
@Serializable
data class OpenExchangeRatesDto(
    val result: String = "",
    @SerialName("time_last_update_unix") val timeLastUpdateUnix: Long? = null,
    @SerialName("base_code") val baseCode: String = "USD",
    val rates: Map<String, Double> = emptyMap()
)

// --- Yahoo Finance Search & Regional Trending Directory DTOs ---
@Serializable
data class YahooSearchResponseDto(
    val quotes: List<YahooSearchQuoteDto> = emptyList()
)

@Serializable
data class YahooSearchQuoteDto(
    val symbol: String = "",
    val shortname: String? = null,
    val longname: String? = null,
    val exchange: String? = null,
    val exchDisp: String? = null,
    val quoteType: String? = null,
    val typeDisp: String? = null,
    val isYahooFinance: Boolean = true
)

@Serializable
data class YahooTrendingResponseDto(
    val finance: YahooTrendingFinanceDto? = null
)

@Serializable
data class YahooTrendingFinanceDto(
    val result: List<YahooTrendingResultDto>? = null
)

@Serializable
data class YahooTrendingResultDto(
    val quotes: List<YahooTrendingQuoteDto>? = null
)

@Serializable
data class YahooTrendingQuoteDto(
    val symbol: String = ""
)
