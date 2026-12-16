package com.example.omnimarket

import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.core.network.HttpClientFactory
import com.example.omnimarket.data.model.CoinGeckoMarketDto
import com.example.omnimarket.data.model.FrankfurterSeriesDto
import com.example.omnimarket.data.model.GoldApiPriceDto
import com.example.omnimarket.data.model.YahooChartResponseDto
import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MetalUnit
import com.example.omnimarket.domain.model.OhlcCandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketFormattersAndParsingTest {

    @Test
    fun `calculateChangePercent computes positive and negative percentages accurately`() {
        val gain = MarketFormatters.calculateChangePercent(110.0, 100.0)
        val loss = MarketFormatters.calculateChangePercent(95.0, 100.0)
        val invalid = MarketFormatters.calculateChangePercent(100.0, 0.0)

        assertNotNull(gain)
        assertEquals(10.0, gain!!, 0.001)
        assertEquals(-5.0, loss!!, 0.001)
        assertNull(invalid)
    }

    @Test
    fun `formatPercentChange formats positive, negative, and null values`() {
        assertEquals("+2.35%", MarketFormatters.formatPercentChange(2.346))
        assertEquals("-1.18%", MarketFormatters.formatPercentChange(-1.182))
        assertEquals("—", MarketFormatters.formatPercentChange(null))
    }

    @Test
    fun `convertMetalPrice converts troy ounce to gram and kilogram`() {
        val ozPrice = 3110.34768
        val gramPrice = MarketFormatters.convertMetalPrice(ozPrice, MetalUnit.GRAM)
        val kgPrice = MarketFormatters.convertMetalPrice(ozPrice, MetalUnit.KILOGRAM)

        assertEquals(100.0, gramPrice, 0.001)
        assertEquals(100_000.0, kgPrice, 0.5)
        assertEquals(ozPrice, MarketFormatters.convertMetalPrice(ozPrice, MetalUnit.TROY_OUNCE), 0.0001)
    }

    @Test
    fun `convertCurrencyPrice converts USD to INR and EUR using FX map`() {
        val fx = mapOf("USD" to 1.0, "INR" to 84.0, "EUR" to 0.90)
        val (inInr, codeInr) = MarketFormatters.convertCurrencyPrice(10.0, "USD", DisplayCurrency.INR, fx)
        val (inEur, codeEur) = MarketFormatters.convertCurrencyPrice(840.0, "INR", DisplayCurrency.EUR, fx)

        assertEquals("INR", codeInr)
        assertEquals(840.0, inInr, 0.01)
        assertEquals("EUR", codeEur)
        assertEquals(9.0, inEur, 0.01)
    }

    @Test
    fun `formatPrice formats standard currencies and forex pairs`() {
        assertEquals("$1,234.56", MarketFormatters.formatPrice(1234.56, "USD"))
        assertEquals("₹84.38", MarketFormatters.formatPrice(84.38, "INR"))
        assertEquals("1.0842", MarketFormatters.formatPrice(1.0842, "USD", isForexPair = true))
        assertEquals("153.850", MarketFormatters.formatPrice(153.85, "JPY", isForexPair = true))
    }

    @Test
    fun `kotlinx serialization parses CoinGecko, Frankfurter, GoldApi, and Yahoo DTOs`() {
        val json = HttpClientFactory.json

        val cg = json.decodeFromString<List<CoinGeckoMarketDto>>(
            """[{"id":"bitcoin","symbol":"btc","name":"Bitcoin","current_price":88000.5,"price_change_percentage_24h":2.5,"total_volume":40000000000,"market_cap":1700000000000}]"""
        )
        assertEquals("bitcoin", cg.first().id)
        assertEquals(88000.5, cg.first().currentPrice!!, 0.01)

        val fx = json.decodeFromString<FrankfurterSeriesDto>(
            """{"amount":1.0,"base":"USD","start_date":"2026-11-01","end_date":"2026-11-10","rates":{"2026-11-10":{"EUR":0.92,"INR":84.4}}}"""
        )
        assertEquals(0.92, fx.rates["2026-11-10"]?.get("EUR")!!, 0.001)

        val gold = json.decodeFromString<GoldApiPriceDto>(
            """{"currency":"USD","name":"Gold","price":2685.4,"symbol":"XAU","updatedAt":"2026-11-12T00:00:00Z"}"""
        )
        assertEquals("XAU", gold.symbol)
        assertEquals(2685.4, gold.price!!, 0.01)

        val yahoo = json.decodeFromString<YahooChartResponseDto>(
            """{"chart":{"result":[{"meta":{"symbol":"AAPL","currency":"USD","exchangeName":"NMS","regularMarketPrice":225.1,"chartPreviousClose":220.0},"timestamp":[1700000000],"indicators":{"quote":[{"close":[225.1]}]}}]}}"""
        )
        assertEquals("AAPL", yahoo.chart?.result?.first()?.meta?.symbol)
        assertEquals(225.1, yahoo.chart?.result?.first()?.meta?.regularMarketPrice!!, 0.01)
    }

    @Test
    fun `resolveValidPreviousClose ignores multi-week chartPreviousClose on 1mo range and uses prior session candle`() {
        val day1Ms = 1_762_905_600_000L // 2026-11-12 UTC
        val day2Ms = day1Ms + 86_400_000L // 2026-11-13 UTC
        val candles = listOf(
            OhlcCandle(day1Ms, 24000.0, 24150.0, 23950.0, 24100.0, 1000.0),
            OhlcCandle(day2Ms, 24110.0, 24250.0, 24080.0, 24220.0, 1200.0)
        )

        // When previousClose and regularMarketPreviousClose are absent on a 1mo chart,
        // stale 1-month-old chartPreviousClose (21000.0) must NOT be used.
        val (resolvedFromCandle, isDirect) = MarketFormatters.resolveValidPreviousClose(
            previousClose = null,
            regularMarketPreviousClose = null,
            chartPreviousClose = 21000.0,
            candles = candles,
            isPence = false,
            isMultiDayRange = true,
            exchangeTimezone = "UTC",
            regularMarketTimeSec = day2Ms / 1000L
        )
        assertFalse(isDirect)
        assertEquals(24100.0, resolvedFromCandle!!, 0.001)

        // When regularMarketPreviousClose IS present (e.g. UK pence 2500p), it takes priority and converts pence -> GBP
        val (resolvedFromDirect, directFlag) = MarketFormatters.resolveValidPreviousClose(
            previousClose = null,
            regularMarketPreviousClose = 2500.0,
            chartPreviousClose = 2100.0,
            candles = candles,
            isPence = true,
            isMultiDayRange = true
        )
        assertTrue(directFlag)
        assertEquals(25.0, resolvedFromDirect!!, 0.001)
    }

    @Test
    fun `sanitizeCandles drops invalid OHLC entries and repairs high low envelopes`() {
        val raw = listOf(
            OhlcCandle(1000L, 100.0, 98.0, 103.0, 105.0, -50.0), // inverted high/low & negative volume
            OhlcCandle(2000L, 0.0, 10.0, 5.0, 8.0, 100.0),       // invalid zero open
            OhlcCandle(3000L, 100.0, Double.NaN, 95.0, 102.0, 10.0) // NaN high
        )
        val clean = MarketFormatters.sanitizeCandles(raw)
        assertEquals(1, clean.size)
        assertEquals(105.0, clean[0].high, 0.001)
        assertEquals(100.0, clean[0].low, 0.001)
        assertEquals(0.0, clean[0].volume, 0.001)
    }

    @Test
    fun `validateAndSanitizeAsset flags extreme swings when direct quote previousClose is missing`() {
        val asset = MarketAsset(
            id = "stock_TEST",
            symbol = "TEST",
            name = "Test Corp",
            category = MarketCategory.STOCKS,
            currentPrice = 150.0,
            previousClose = 100.0,
            changePercent = 50.0,
            high24h = 140.0,
            low24h = 155.0, // inverted
            exchangeOrSource = "NSE",
            dataStatus = MarketDataStatus.DELAYED,
            providerName = "Test",
            lastUpdatedEpochMs = 1_762_940_000_000L
        )
        val validated = MarketFormatters.validateAndSanitizeAsset(asset, usedDirectQuotePreviousClose = false)
        assertNotNull(validated.dataWarning)
        assertEquals(155.0, validated.high24h!!, 0.001)
        assertEquals(140.0, validated.low24h!!, 0.001)
        assertEquals(50.0, validated.changePercent!!, 0.001)
    }
}
