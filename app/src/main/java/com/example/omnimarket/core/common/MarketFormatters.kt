package com.example.omnimarket.core.common

import com.example.omnimarket.domain.model.DisplayCurrency
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MetalUnit
import com.example.omnimarket.domain.model.OhlcCandle
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class DisplayPriceResult(
    val price: Double,
    val currencyCode: String,
    val isConverted: Boolean
)

object MarketFormatters {

    const val GRAMS_PER_TROY_OUNCE = 31.1034768
    const val TROY_OUNCES_PER_KILOGRAM = 32.15074657

    // Cached thread-local DecimalFormat instances to avoid object allocations inside LazyColumn recompositions
    private val usSymbols = DecimalFormatSymbols(Locale.US)
    private val fmt0 = ThreadLocal.withInitial { DecimalFormat("#,##0", usSymbols) }
    private val fmt2 = ThreadLocal.withInitial { DecimalFormat("#,##0.00", usSymbols) }
    private val fmt3 = ThreadLocal.withInitial { DecimalFormat("#,##0.000", usSymbols) }
    private val fmt4 = ThreadLocal.withInitial { DecimalFormat("#,##0.0000", usSymbols) }
    private val fmt04 = ThreadLocal.withInitial { DecimalFormat("0.0000", usSymbols) }
    private val fmt06 = ThreadLocal.withInitial { DecimalFormat("0.000000", usSymbols) }
    private val tsFmt = ThreadLocal.withInitial { SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()) }
    private val chartDateFmt = ThreadLocal.withInitial { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    private val chartTimeFmt = ThreadLocal.withInitial { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    fun calculateChangePercent(currentPrice: Double, previousClose: Double?): Double? {
        if (previousClose == null || previousClose <= 0.0 || !previousClose.isFinite() || !currentPrice.isFinite()) return null
        return ((currentPrice - previousClose) / previousClose) * 100.0
    }

    /**
     * Resolves an accurate previous session close without falling back to multi-week `chartPreviousClose`
     * on `range = "1mo"` chart responses (which previously produced bogus multi-week % changes like +10.66%).
     */
    fun resolveValidPreviousClose(
        previousClose: Double?,
        regularMarketPreviousClose: Double?,
        chartPreviousClose: Double?,
        candles: List<OhlcCandle>,
        isPence: Boolean,
        isMultiDayRange: Boolean = true,
        exchangeTimezone: String? = null,
        regularMarketTimeSec: Long? = null
    ): Pair<Double?, Boolean> {
        fun normalizeRaw(raw: Double?): Double? {
            val v = raw?.takeIf { it.isFinite() && it > 0.0 } ?: return null
            return if (isPence) v / 100.0 else v
        }

        val directQuotePrev = normalizeRaw(previousClose) ?: normalizeRaw(regularMarketPreviousClose)
        if (directQuotePrev != null) {
            return directQuotePrev to true
        }

        if (!isMultiDayRange) {
            val singleDayChartPrev = normalizeRaw(chartPreviousClose)
            if (singleDayChartPrev != null) {
                return singleDayChartPrev to true
            }
        }

        if (candles.size >= 2) {
            val tz = resolveTimeZoneOrUtc(exchangeTimezone)
            val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
            val referenceMs = (regularMarketTimeSec?.times(1000L))
                ?: candles.last().timestampEpochMs
            val currentSessionDay = dayFormat.format(Date(referenceMs))
            val priorSessionCandle = candles.lastOrNull { candle ->
                candle.close.isFinite() &&
                    candle.close > 0.0 &&
                    dayFormat.format(Date(candle.timestampEpochMs)) < currentSessionDay
            }
            if (priorSessionCandle != null) {
                return priorSessionCandle.close to false
            }
            val secondLast = candles.dropLast(1).lastOrNull { it.close.isFinite() && it.close > 0.0 }
            if (secondLast != null) {
                return secondLast.close to false
            }
        }

        return null to false
    }

    private fun resolveTimeZoneOrUtc(zoneId: String?): TimeZone {
        val cleaned = zoneId?.trim().orEmpty()
        if (cleaned.isEmpty()) return TimeZone.getTimeZone("UTC")
        val tz = TimeZone.getTimeZone(cleaned)
        return if (tz.id == "GMT" && !cleaned.equals("GMT", ignoreCase = true) && !cleaned.equals("UTC", ignoreCase = true)) {
            TimeZone.getTimeZone("UTC")
        } else {
            tz
        }
    }

    fun sanitizeCandles(candles: List<OhlcCandle>): List<OhlcCandle> {
        return candles.mapNotNull { c ->
            if (!c.open.isFinite() || !c.high.isFinite() || !c.low.isFinite() || !c.close.isFinite()) return@mapNotNull null
            if (c.open <= 0.0 || c.close <= 0.0) return@mapNotNull null
            val correctedHigh = maxOf(c.high, c.open, c.close)
            val correctedLow = minOf(c.low.takeIf { it > 0.0 } ?: minOf(c.open, c.close), c.open, c.close)
            val vol = c.volume.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            c.copy(high = correctedHigh, low = correctedLow, volume = vol)
        }
    }

    fun validateAndSanitizeAsset(
        asset: MarketAsset,
        usedDirectQuotePreviousClose: Boolean = true
    ): MarketAsset {
        val cleanPrice = if (asset.currentPrice.isFinite() && asset.currentPrice >= 0.0) asset.currentPrice else 0.0
        val cleanPrev = asset.previousClose?.takeIf { it.isFinite() && it > 0.0 }
        val cleanCandles = sanitizeCandles(asset.recentCandles)
        val cleanHigh = asset.high24h?.takeIf { it.isFinite() && it > 0.0 }
        val cleanLow = asset.low24h?.takeIf { it.isFinite() && it > 0.0 }
        val normalizedHigh = if (cleanHigh != null && cleanLow != null && cleanHigh < cleanLow) cleanLow else cleanHigh
        val normalizedLow = if (cleanHigh != null && cleanLow != null && cleanHigh < cleanLow) cleanHigh else cleanLow
        val recomputedPct = if (cleanPrev != null && cleanPrice > 0.0) {
            calculateChangePercent(cleanPrice, cleanPrev)
        } else {
            asset.changePercent?.takeIf { it.isFinite() }
        }
        val extremeThreshold = if (asset.isIndex) 18.0 else 35.0
        val derivedWarning = when {
            !asset.dataWarning.isNullOrBlank() -> asset.dataWarning
            asset.dataStatus == MarketDataStatus.UNAVAILABLE -> null
            recomputedPct != null && abs(recomputedPct) > extremeThreshold && !usedDirectQuotePreviousClose ->
                "Unusually large session swing (${formatPercentChange(recomputedPct)}) — verify against primary exchange."
            recomputedPct != null && abs(recomputedPct) > 50.0 ->
                "Extreme single-session price swing (${formatPercentChange(recomputedPct)}) — confirm quote feed."
            else -> null
        }
        return asset.copy(
            currentPrice = cleanPrice,
            previousClose = cleanPrev,
            changePercent = recomputedPct,
            high24h = normalizedHigh,
            low24h = normalizedLow,
            recentCandles = cleanCandles,
            sparkline = asset.sparkline.filter { it.isFinite() && it > 0.0 },
            dataWarning = derivedWarning
        )
    }

    fun convertMetalPrice(pricePerTroyOunce: Double, targetUnit: MetalUnit): Double {
        return when (targetUnit) {
            MetalUnit.TROY_OUNCE -> pricePerTroyOunce
            MetalUnit.GRAM -> pricePerTroyOunce / GRAMS_PER_TROY_OUNCE
            MetalUnit.KILOGRAM -> pricePerTroyOunce * TROY_OUNCES_PER_KILOGRAM
        }
    }

    /**
     * Normalizes exchange sub-units such as London Stock Exchange pence ("GBp" / "GBX") to "GBP".
     */
    fun normalizeQuoteCurrencyAndPrice(rawPrice: Double, rawCurrency: String?): Pair<Double, String> {
        val trimmed = rawCurrency?.trim().orEmpty()
        return when (trimmed) {
            "GBp", "GBX" -> (rawPrice / 100.0) to "GBP"
            "" -> rawPrice to "USD"
            else -> rawPrice to trimmed.uppercase(Locale.US)
        }
    }

    /**
     * Resolves the display price and currency for an asset.
     * By default (convertToPreferred == false), every instrument retains its original trading currency.
     */
    fun resolveDisplayPrice(
        rawPrice: Double,
        nativeCurrencyCode: String,
        convertToPreferred: Boolean,
        preferredCurrency: DisplayCurrency,
        fxRatesFromUsd: Map<String, Double>,
        isForexPair: Boolean = false
    ): DisplayPriceResult {
        val native = nativeCurrencyCode.uppercase(Locale.US)
        if (isForexPair || !convertToPreferred || native == preferredCurrency.code) {
            return DisplayPriceResult(price = rawPrice, currencyCode = native, isConverted = false)
        }
        val (convertedPrice, resolvedCode) = convertCurrencyPrice(
            amount = rawPrice,
            sourceCurrency = native,
            targetCurrency = preferredCurrency,
            fxRatesFromUsd = fxRatesFromUsd
        )
        return DisplayPriceResult(
            price = convertedPrice,
            currencyCode = resolvedCode,
            isConverted = !resolvedCode.equals(native, ignoreCase = true)
        )
    }

    fun convertCurrencyPrice(
        amount: Double,
        sourceCurrency: String,
        targetCurrency: DisplayCurrency,
        fxRatesFromUsd: Map<String, Double>
    ): Pair<Double, String> {
        return convertBetweenCurrencies(
            amount = amount,
            sourceCurrency = sourceCurrency,
            targetCurrency = targetCurrency.code,
            fxRatesFromUsd = fxRatesFromUsd
        )
    }

    fun convertBetweenCurrencies(
        amount: Double,
        sourceCurrency: String,
        targetCurrency: String,
        fxRatesFromUsd: Map<String, Double>
    ): Pair<Double, String> {
        val src = sourceCurrency.uppercase(Locale.US)
        val dst = targetCurrency.uppercase(Locale.US)
        if (src == dst) return amount to dst

        val srcPerUsd = if (src == "USD") 1.0 else fxRatesFromUsd[src]
        val dstPerUsd = if (dst == "USD") 1.0 else fxRatesFromUsd[dst]

        if (srcPerUsd == null || srcPerUsd <= 0.0 || dstPerUsd == null || dstPerUsd <= 0.0) {
            return amount to src
        }

        val amountInUsd = amount / srcPerUsd
        return (amountInUsd * dstPerUsd) to dst
    }

    fun computeDirectExchangeRate(
        sourceCurrency: String,
        targetCurrency: String,
        fxRatesFromUsd: Map<String, Double>
    ): Double? {
        val src = sourceCurrency.uppercase(Locale.US)
        val dst = targetCurrency.uppercase(Locale.US)
        if (src == dst) return 1.0
        val srcPerUsd = if (src == "USD") 1.0 else fxRatesFromUsd[src] ?: return null
        val dstPerUsd = if (dst == "USD") 1.0 else fxRatesFromUsd[dst] ?: return null
        if (srcPerUsd <= 0.0 || dstPerUsd <= 0.0) return null
        return dstPerUsd / srcPerUsd
    }

    fun currencySymbolFor(currencyCode: String): String {
        return when (currencyCode.uppercase(Locale.US)) {
            "USD" -> "$"
            "EUR" -> "€"
            "GBP" -> "£"
            "INR" -> "₹"
            "JPY" -> "¥"
            "KRW" -> "₩"
            "CNY" -> "CN¥"
            "HKD" -> "HK$"
            "SGD" -> "S$"
            "AUD" -> "A$"
            "CAD" -> "C$"
            "CHF" -> "CHF "
            "AED" -> "AED "
            else -> "$currencyCode "
        }
    }

    fun formatPrice(
        price: Double,
        currencyCode: String = "USD",
        isForexPair: Boolean = false
    ): String {
        if (!price.isFinite()) return "—"
        if (isForexPair) {
            val formatter = if (price >= 20.0) fmt3.get() else fmt4.get()
            return formatter!!.format(price)
        }
        val code = currencyCode.uppercase(Locale.US)
        val symbol = currencySymbolFor(code)
        val absPrice = abs(price)
        val formatter = when {
            (code == "JPY" || code == "KRW") && absPrice >= 100.0 -> fmt0.get()
            code == "INR" -> if (absPrice >= 1.0) fmt2.get() else fmt04.get()
            absPrice >= 1.0 -> fmt2.get()
            absPrice >= 0.01 -> fmt04.get()
            else -> fmt06.get()
        }
        return "$symbol${formatter!!.format(price)}"
    }

    fun formatConverterAmount(amount: Double, currencyCode: String): String {
        if (!amount.isFinite()) return "—"
        val code = currencyCode.uppercase(Locale.US)
        val absVal = abs(amount)
        val formatter = when {
            code == "JPY" && absVal >= 1000.0 -> fmt2.get()
            absVal >= 1.0 -> fmt2.get()
            else -> fmt04.get()
        }
        return "${currencySymbolFor(code)}${formatter!!.format(amount)}"
    }

    fun formatPercentChange(percent: Double?): String {
        if (percent == null || !percent.isFinite()) return "—"
        val sign = if (percent > 0.004) "+" else ""
        return "$sign${String.format(Locale.US, "%.2f", percent)}%"
    }

    fun formatCompactNumber(value: Double?, currencyCode: String? = null): String {
        if (value == null || !value.isFinite() || value <= 0.0) return "—"
        val prefix = if (currencyCode != null) currencySymbolFor(currencyCode) else ""
        val absVal = abs(value)
        return when {
            absVal >= 1_000_000_000_000.0 -> "$prefix${String.format(Locale.US, "%.2fT", value / 1_000_000_000_000.0)}"
            absVal >= 1_000_000_000.0 -> "$prefix${String.format(Locale.US, "%.2fB", value / 1_000_000_000.0)}"
            absVal >= 1_000_000.0 -> "$prefix${String.format(Locale.US, "%.2fM", value / 1_000_000.0)}"
            absVal >= 1_000.0 -> "$prefix${String.format(Locale.US, "%.1fK", value / 1_000.0)}"
            else -> "$prefix${String.format(Locale.US, "%.0f", value)}"
        }
    }

    fun formatTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return "Not updated yet"
        return tsFmt.get()!!.format(Date(epochMs))
    }

    fun formatChartAxisTime(epochMs: Long, showDateOnly: Boolean): String {
        if (epochMs <= 0L) return ""
        val fmt = if (showDateOnly) chartDateFmt.get()!! else chartTimeFmt.get()!!
        return fmt.format(Date(epochMs))
    }

    fun formatRelativeTime(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (epochMs <= 0L) return "Never"
        val diffSec = ((nowMs - epochMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 10 -> "Just now"
            diffSec < 60 -> "${diffSec}s ago"
            diffSec < 3600 -> "${diffSec / 60}m ago"
            diffSec < 86_400 -> "${diffSec / 3600}h ago"
            else -> "${diffSec / 86_400}d ago"
        }
    }
}
