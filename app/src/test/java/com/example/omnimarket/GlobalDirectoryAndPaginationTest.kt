package com.example.omnimarket

import com.example.omnimarket.data.model.YahooChartResponseDto
import com.example.omnimarket.data.model.YahooChartResultDto
import com.example.omnimarket.data.model.YahooChartWrapperDto
import com.example.omnimarket.data.model.YahooMetaDto
import com.example.omnimarket.data.model.YahooSearchQuoteDto
import com.example.omnimarket.data.model.YahooSearchResponseDto
import com.example.omnimarket.data.model.YahooTrendingFinanceDto
import com.example.omnimarket.data.model.YahooTrendingQuoteDto
import com.example.omnimarket.data.model.YahooTrendingResponseDto
import com.example.omnimarket.data.model.YahooTrendingResultDto
import com.example.omnimarket.data.remote.YahooFinanceApiService
import com.example.omnimarket.data.remote.YahooStocksProvider
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketDataStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalDirectoryAndPaginationTest {

    @Test
    fun `china directory filters out HKEX symbols returned under HK region and paginates`() = runTest {
        val fakeApi = object : YahooFinanceApiService {
            override suspend fun getChart(symbol: String, range: String, interval: String): YahooChartResponseDto {
                val currency = when {
                    symbol.endsWith(".SS") || symbol.endsWith(".SZ") -> "CNY"
                    symbol.endsWith(".HK") -> "HKD"
                    else -> "USD"
                }
                return YahooChartResponseDto(
                    chart = YahooChartWrapperDto(
                        result = listOf(
                            YahooChartResultDto(
                                meta = YahooMetaDto(
                                    symbol = symbol,
                                    currency = currency,
                                    shortName = "Company $symbol",
                                    regularMarketPrice = 123.45,
                                    previousClose = 120.0,
                                    regularMarketTime = 1_762_940_000L
                                )
                            )
                        )
                    )
                )
            }

            override suspend fun searchSymbols(
                query: String,
                quotesCount: Int,
                newsCount: Int,
                region: String?,
                lang: String
            ): YahooSearchResponseDto = YahooSearchResponseDto(
                quotes = listOf(
                    YahooSearchQuoteDto("601318.SS", "Ping An Insurance", exchange = "SHH", quoteType = "EQUITY"),
                    YahooSearchQuoteDto("000858.SZ", "Wuliangye Yibin", exchange = "SHZ", quoteType = "EQUITY"),
                    YahooSearchQuoteDto("0700.HK", "Tencent Holdings", exchange = "HKG", quoteType = "EQUITY"),
                    YahooSearchQuoteDto("9988.HK", "Alibaba HK", exchange = "HKG", quoteType = "EQUITY")
                )
            )

            override suspend fun getTrending(region: String, count: Int): YahooTrendingResponseDto =
                YahooTrendingResponseDto(
                    finance = YahooTrendingFinanceDto(
                        result = listOf(
                            YahooTrendingResultDto(
                                quotes = listOf(
                                    YahooTrendingQuoteDto("600036.SS"),
                                    YahooTrendingQuoteDto("0700.HK")
                                )
                            )
                        )
                    )
                )
        }

        val provider = YahooStocksProvider(fakeApi)

        val page0 = provider.fetchCountryDirectoryPage(
            country = MarketCountry.CHINA,
            exchangeCode = null,
            page = 0,
            pageSize = 3
        ).getOrThrow()

        assertEquals(3, page0.items.size)
        assertTrue(page0.hasMorePages)
        assertTrue(page0.items.none { it.symbol.endsWith(".HK") })
        assertTrue(page0.items.all { it.countryCode == "CN" && it.currencyCode == "CNY" })

        val page1 = provider.fetchCountryDirectoryPage(
            country = MarketCountry.CHINA,
            exchangeCode = null,
            page = 1,
            pageSize = 3
        ).getOrThrow()

        assertTrue(page1.items.isNotEmpty())
        assertTrue(page1.items.none { it.symbol.endsWith(".HK") })
        assertTrue(page1.items.all { it.countryCode == "CN" })
    }

    @Test
    fun `japan directory emits honest UNAVAILABLE card when benchmark TOPX feed fails`() = runTest {
        val fakeApi = object : YahooFinanceApiService {
            override suspend fun getChart(symbol: String, range: String, interval: String): YahooChartResponseDto {
                if (symbol == "^TOPX") error("Feed unavailable for ^TOPX")
                return YahooChartResponseDto(
                    chart = YahooChartWrapperDto(
                        result = listOf(
                            YahooChartResultDto(
                                meta = YahooMetaDto(
                                    symbol = symbol,
                                    currency = "JPY",
                                    shortName = symbol,
                                    regularMarketPrice = 38500.0,
                                    previousClose = 38200.0,
                                    regularMarketTime = 1_762_940_000L
                                )
                            )
                        )
                    )
                )
            }

            override suspend fun searchSymbols(
                query: String,
                quotesCount: Int,
                newsCount: Int,
                region: String?,
                lang: String
            ): YahooSearchResponseDto = YahooSearchResponseDto()

            override suspend fun getTrending(region: String, count: Int): YahooTrendingResponseDto =
                YahooTrendingResponseDto()
        }

        val provider = YahooStocksProvider(fakeApi)
        val page0 = provider.fetchCountryDirectoryPage(
            country = MarketCountry.JAPAN,
            exchangeCode = "TSE",
            page = 0,
            pageSize = 10
        ).getOrThrow()

        val topx = page0.items.firstOrNull { it.symbol == "^TOPX" }
        assertTrue(topx != null)
        assertEquals(MarketDataStatus.UNAVAILABLE, topx!!.dataStatus)
        assertEquals(0.0, topx.currentPrice, 0.0001)

        val nikkei = page0.items.firstOrNull { it.symbol == "^N225" }
        assertEquals(MarketDataStatus.DELAYED, nikkei?.dataStatus)
        assertEquals("JPY", nikkei?.currencyCode)
    }

    @Test
    fun `search suggestions deduplicate tickers and respect country filter`() = runTest {
        val fakeApi = object : YahooFinanceApiService {
            override suspend fun getChart(symbol: String, range: String, interval: String) = YahooChartResponseDto()

            override suspend fun searchSymbols(
                query: String,
                quotesCount: Int,
                newsCount: Int,
                region: String?,
                lang: String
            ): YahooSearchResponseDto = YahooSearchResponseDto(
                quotes = listOf(
                    YahooSearchQuoteDto("RY.TO", "Royal Bank of Canada", exchange = "TOR", quoteType = "EQUITY"),
                    YahooSearchQuoteDto("RY.TO", "Royal Bank Duplicate", exchange = "TOR", quoteType = "EQUITY"),
                    YahooSearchQuoteDto("TCS.NS", "Tata Consultancy Services", exchange = "NSI", quoteType = "EQUITY"),
                    YahooSearchQuoteDto("USD=X", "Forex Noise", exchange = "CCY", quoteType = "CURRENCY")
                )
            )

            override suspend fun getTrending(region: String, count: Int) = YahooTrendingResponseDto()
        }

        val provider = YahooStocksProvider(fakeApi)
        val canadaSuggestions = provider.fetchSearchSuggestions("Royal", MarketCountry.CANADA).getOrThrow()
        assertEquals(1, canadaSuggestions.size)
        assertEquals("RY.TO", canadaSuggestions.first().symbol)
        assertEquals("TSX", canadaSuggestions.first().exchangeCode)
        assertFalse(canadaSuggestions.any { it.symbol == "TCS.NS" || it.symbol == "USD=X" })
    }

    @Test
    fun `global directory search preserves authentic exchange and currency for unlisted countries`() = runTest {
        val fakeApi = object : YahooFinanceApiService {
            override suspend fun getChart(symbol: String, range: String, interval: String) = YahooChartResponseDto(
                chart = YahooChartWrapperDto(
                    result = listOf(
                        YahooChartResultDto(
                            meta = YahooMetaDto(
                                symbol = symbol,
                                currency = "CHF",
                                exchangeName = "EBS",
                                fullExchangeName = "Swiss Exchange",
                                shortName = "Nestle S.A.",
                                regularMarketPrice = 82.4,
                                previousClose = 81.9,
                                regularMarketTime = 1_762_940_000L
                            )
                        )
                    )
                )
            )

            override suspend fun searchSymbols(
                query: String,
                quotesCount: Int,
                newsCount: Int,
                region: String?,
                lang: String
            ) = YahooSearchResponseDto(
                quotes = listOf(
                    YahooSearchQuoteDto(
                        symbol = "NESN.SW",
                        shortname = "Nestle S.A.",
                        exchange = "EBS",
                        exchDisp = "Swiss",
                        quoteType = "EQUITY"
                    )
                )
            )

            override suspend fun getTrending(region: String, count: Int) = YahooTrendingResponseDto()
        }

        val provider = YahooStocksProvider(fakeApi)
        val result = provider.searchGlobalDirectory(
            query = "Nestle",
            country = null,
            exchangeCode = null,
            page = 0,
            pageSize = 12
        ).getOrThrow()

        val nestle = result.items.firstOrNull { it.symbol == "NESN.SW" }
        assertTrue(nestle != null)
        assertEquals("CHF", nestle!!.currencyCode)
        assertEquals("Swiss", nestle.exchangeCode)
        assertEquals(null, nestle.countryName)
    }
}
