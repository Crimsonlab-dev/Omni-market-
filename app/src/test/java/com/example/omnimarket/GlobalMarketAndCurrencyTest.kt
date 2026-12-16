package com.example.omnimarket

import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.core.network.HttpClientFactory
import com.example.omnimarket.data.model.OpenExchangeRatesDto
import com.example.omnimarket.data.model.YahooChartResultDto
import com.example.omnimarket.data.model.YahooIndicatorsDto
import com.example.omnimarket.data.model.YahooQuoteDto
import com.example.omnimarket.data.remote.BinanceKlinesParser
import com.example.omnimarket.data.remote.YahooOhlcMapper
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.GlobalMarketRegistry
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MarketSessionStatus
import com.example.omnimarket.domain.model.OhlcCandle
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalMarketAndCurrencyTest {

    @Test
    fun `global market registry covers all 12 countries, 15 exchanges, and 17 benchmark indices`() {
        assertEquals(12, MarketCountry.entries.size)
        assertEquals(15, GlobalMarketRegistry.exchanges.size)

        val expectedIndices = listOf(
            "^NSEI", "^BSESN",
            "^GSPC", "^NDX", "^DJI",
            "^N225", "^TOPX",
            "000001.SS", "399001.SZ",
            "^HSI",
            "^FTSE",
            "^GDAXI",
            "^FCHI",
            "^KS11",
            "^GSPTSE",
            "^AXJO",
            "^STI"
        )
        assertEquals(17, expectedIndices.size)
        expectedIndices.forEach { sym ->
            val spec = GlobalMarketRegistry.findSpec(sym)
            assertNotNull("Missing benchmark index $sym", spec)
            assertTrue("$sym should be marked as index", spec!!.isIndex)
        }

        assertEquals(listOf("NSE", "BSE"), GlobalMarketRegistry.exchangesForCountry(MarketCountry.INDIA).map { it.code })
        assertEquals(listOf("SSE", "SZSE"), GlobalMarketRegistry.exchangesForCountry(MarketCountry.CHINA).map { it.code })
        assertEquals(listOf("LSE"), GlobalMarketRegistry.exchangesForCountry(MarketCountry.UNITED_KINGDOM).map { it.code })
        assertEquals(listOf("EURONEXT"), GlobalMarketRegistry.exchangesForCountry(MarketCountry.FRANCE).map { it.code })
        assertEquals(listOf("KRX"), GlobalMarketRegistry.exchangesForCountry(MarketCountry.SOUTH_KOREA).map { it.code })
        assertEquals(listOf("TSX"), GlobalMarketRegistry.exchangesForCountry(MarketCountry.CANADA).map { it.code })
        assertEquals(listOf("ASX"), GlobalMarketRegistry.exchangesForCountry(MarketCountry.AUSTRALIA).map { it.code })
        assertEquals(listOf("SGX"), GlobalMarketRegistry.exchangesForCountry(MarketCountry.SINGAPORE).map { it.code })
        assertEquals(MarketDataStatus.DELAYED, GlobalMarketRegistry.capabilityFor("NSE")?.expectedStatus)
        assertEquals(MarketDataStatus.DELAYED, GlobalMarketRegistry.capabilityFor("KRX")?.expectedStatus)
        assertEquals(MarketDataStatus.DELAYED, GlobalMarketRegistry.capabilityFor("EURONEXT")?.expectedStatus)
    }

    @Test
    fun `normalizeQueryWithExchange appends yahoo suffix when needed and preserves explicit suffixes`() {
        val nse = GlobalMarketRegistry.findExchange("NSE")
        val tse = GlobalMarketRegistry.findExchange("TSE")
        val euronext = GlobalMarketRegistry.findExchange("EURONEXT")
        val krx = GlobalMarketRegistry.findExchange("KRX")

        assertEquals("TCS.NS", GlobalMarketRegistry.normalizeQueryWithExchange("tcs", nse))
        assertEquals("RELIANCE.BO", GlobalMarketRegistry.normalizeQueryWithExchange("RELIANCE.BO", nse))
        assertEquals("^NSEI", GlobalMarketRegistry.normalizeQueryWithExchange("^NSEI", nse))
        assertEquals("7203.T", GlobalMarketRegistry.normalizeQueryWithExchange("7203", tse))
        assertEquals("MC.PA", GlobalMarketRegistry.normalizeQueryWithExchange("MC", euronext))
        assertEquals("005930.KS", GlobalMarketRegistry.normalizeQueryWithExchange("005930", krx))
    }

    @Test
    fun `normalizeQuoteCurrencyAndPrice converts LSE pence GBp and GBX to GBP pounds`() {
        val (gbpFromLower, code1) = MarketFormatters.normalizeQuoteCurrencyAndPrice(2584.0, "GBp")
        assertEquals("GBP", code1)
        assertEquals(25.84, gbpFromLower, 0.0001)

        val (gbpFromUpper, code2) = MarketFormatters.normalizeQuoteCurrencyAndPrice(1234.5, "GBX")
        assertEquals("GBP", code2)
        assertEquals(12.345, gbpFromUpper, 0.0001)

        val (inrPrice, code3) = MarketFormatters.normalizeQuoteCurrencyAndPrice(2950.0, "INR")
        assertEquals("INR", code3)
        assertEquals(2950.0, inrPrice, 0.0001)
    }

    @Test
    fun `resolveDisplayPrice keeps native currency by default and converts only when enabled`() {
        val fx = mapOf("USD" to 1.0, "INR" to 85.0, "JPY" to 150.0, "KRW" to 1398.0, "CNY" to 7.2, "GBP" to 0.78)

        val nativeInr = MarketFormatters.resolveDisplayPrice(
            rawPrice = 3000.0,
            nativeCurrencyCode = "INR",
            convertToPreferred = false,
            preferredCurrency = DisplayCurrency.USD,
            fxRatesFromUsd = fx
        )
        assertEquals("INR", nativeInr.currencyCode)
        assertEquals(3000.0, nativeInr.price, 0.001)
        assertFalse(nativeInr.isConverted)

        val nativeKrw = MarketFormatters.resolveDisplayPrice(
            rawPrice = 58200.0,
            nativeCurrencyCode = "KRW",
            convertToPreferred = false,
            preferredCurrency = DisplayCurrency.USD,
            fxRatesFromUsd = fx
        )
        assertEquals("KRW", nativeKrw.currencyCode)
        assertEquals("₩58,200", MarketFormatters.formatPrice(nativeKrw.price, nativeKrw.currencyCode))

        val nativeJpy = MarketFormatters.resolveDisplayPrice(
            rawPrice = 2850.0,
            nativeCurrencyCode = "JPY",
            convertToPreferred = false,
            preferredCurrency = DisplayCurrency.USD,
            fxRatesFromUsd = fx
        )
        assertEquals("JPY", nativeJpy.currencyCode)
        assertEquals("¥2,850", MarketFormatters.formatPrice(nativeJpy.price, nativeJpy.currencyCode))

        val convertedToUsd = MarketFormatters.resolveDisplayPrice(
            rawPrice = 8500.0,
            nativeCurrencyCode = "INR",
            convertToPreferred = true,
            preferredCurrency = DisplayCurrency.USD,
            fxRatesFromUsd = fx
        )
        assertEquals("USD", convertedToUsd.currencyCode)
        assertEquals(100.0, convertedToUsd.price, 0.01)
        assertTrue(convertedToUsd.isConverted)
    }

    @Test
    fun `currency converter math supports all 13 currencies including KRW and OpenExchangeRatesDto decoding`() {
        assertEquals(13, DisplayCurrency.entries.size)
        val rates = mapOf(
            "USD" to 1.0, "INR" to 84.5, "EUR" to 0.92, "GBP" to 0.79,
            "JPY" to 154.0, "KRW" to 1398.5, "CNY" to 7.24, "HKD" to 7.78, "SGD" to 1.34,
            "AUD" to 1.53, "CAD" to 1.40, "CHF" to 0.88, "AED" to 3.6725
        )
        DisplayCurrency.entries.forEach { src ->
            DisplayCurrency.entries.forEach { dst ->
                val directRate = MarketFormatters.computeDirectExchangeRate(src.code, dst.code, rates)
                assertNotNull("Rate missing for ${src.code}/${dst.code}", directRate)
                val (converted, outCode) = MarketFormatters.convertBetweenCurrencies(100.0, src.code, dst.code, rates)
                assertEquals(dst.code, outCode)
                assertEquals(100.0 * directRate!!, converted, 0.01)
            }
        }

        val dto = HttpClientFactory.json.decodeFromString<OpenExchangeRatesDto>(
            """{"result":"success","base_code":"USD","time_last_update_unix":1731400000,"rates":{"USD":1.0,"INR":84.42,"KRW":1398.5,"HKD":7.78}}"""
        )
        assertEquals("success", dto.result)
        assertEquals("USD", dto.baseCode)
        assertEquals(84.42, dto.rates["INR"]!!, 0.001)
        assertEquals(1398.5, dto.rates["KRW"]!!, 0.001)
    }

    @Test
    fun `BinanceKlinesParser parses real OHLCV klines and excludes stablecoin symbols`() {
        assertEquals("BTCUSDT", BinanceKlinesParser.binanceSymbolFor("btc"))
        assertNull(BinanceKlinesParser.binanceSymbolFor("USDT"))
        assertEquals("1m" to 90, BinanceKlinesParser.toBinanceInterval(ChartTimeframe.MIN1))
        assertEquals("4h" to 90, BinanceKlinesParser.toBinanceInterval(ChartTimeframe.H4))
        assertNull(BinanceKlinesParser.toBinanceInterval(ChartTimeframe.Y1))

        val array: JsonArray = buildJsonArray {
            add(
                buildJsonArray {
                    add(JsonPrimitive(1_762_900_000_000L))
                    add(JsonPrimitive("91200.50"))
                    add(JsonPrimitive("92100.00"))
                    add(JsonPrimitive("90850.25"))
                    add(JsonPrimitive("91980.75"))
                    add(JsonPrimitive("1452.8"))
                }
            )
            add(
                buildJsonArray {
                    add(JsonPrimitive(1_762_903_600_000L))
                    add(JsonPrimitive("invalid"))
                }
            )
        }

        val candles = BinanceKlinesParser.parseKlines(array)
        assertEquals(1, candles.size)
        assertEquals(91200.50, candles.first().open, 0.001)
        assertEquals(92100.00, candles.first().high, 0.001)
        assertEquals(90850.25, candles.first().low, 0.001)
        assertEquals(91980.75, candles.first().close, 0.001)
        assertEquals(1452.8, candles.first().volume, 0.001)
    }

    @Test
    fun `YahooOhlcMapper extracts scaled OHLC candles, aggregates 4H buckets, and parses session state`() {
        assertEquals(MarketSessionStatus.OPEN, YahooOhlcMapper.parseMarketSession("REGULAR"))
        assertEquals(MarketSessionStatus.PRE_MARKET, YahooOhlcMapper.parseMarketSession("PRE"))
        assertEquals(MarketSessionStatus.AFTER_HOURS, YahooOhlcMapper.parseMarketSession("POSTPOST"))
        assertEquals(MarketSessionStatus.CLOSED, YahooOhlcMapper.parseMarketSession("CLOSED"))
        assertEquals(MarketSessionStatus.UNKNOWN, YahooOhlcMapper.parseMarketSession(null))

        val dto = YahooChartResultDto(
            timestamp = listOf(1_762_900_000L, 1_762_903_600L),
            indicators = YahooIndicatorsDto(
                quote = listOf(
                    YahooQuoteDto(
                        open = listOf(2500.0, 2510.0),
                        high = listOf(2540.0, 2560.0),
                        low = listOf(2490.0, 2505.0),
                        close = listOf(2525.0, 2550.0),
                        volume = listOf(100000.0, 120000.0)
                    )
                )
            )
        )
        val gbpCandles = YahooOhlcMapper.extractCandles(dto, isPence = true)
        assertEquals(2, gbpCandles.size)
        assertEquals(25.00, gbpCandles[0].open, 0.001)
        assertEquals(25.40, gbpCandles[0].high, 0.001)
        assertEquals(24.90, gbpCandles[0].low, 0.001)
        assertEquals(25.25, gbpCandles[0].close, 0.001)

        val hourly = listOf(
            OhlcCandle(1000L, 100.0, 105.0, 99.0, 102.0, 10.0),
            OhlcCandle(2000L, 102.0, 108.0, 101.0, 106.0, 20.0),
            OhlcCandle(3000L, 106.0, 107.0, 97.0, 98.0, 30.0),
            OhlcCandle(4000L, 98.0, 104.0, 98.0, 103.0, 40.0)
        )
        val fourHour = YahooOhlcMapper.aggregateFourHourCandles(hourly)
        assertEquals(1, fourHour.size)
        assertEquals(100.0, fourHour.first().open, 0.001)
        assertEquals(108.0, fourHour.first().high, 0.001)
        assertEquals(97.0, fourHour.first().low, 0.001)
        assertEquals(103.0, fourHour.first().close, 0.001)
        assertEquals(100.0, fourHour.first().volume, 0.001)
    }
}

