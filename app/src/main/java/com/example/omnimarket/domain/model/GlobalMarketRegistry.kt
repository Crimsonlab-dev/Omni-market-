package com.example.omnimarket.domain.model

enum class MarketCountry(
    val code: String,
    val displayName: String,
    val shortName: String,
    val defaultCurrency: String,
    val yahooRegion: String
) {
    INDIA("IN", "India", "India", "INR", "IN"),
    USA("US", "United States", "USA", "USD", "US"),
    JAPAN("JP", "Japan", "Japan", "JPY", "JP"),
    UNITED_KINGDOM("GB", "United Kingdom", "UK", "GBP", "GB"),
    GERMANY("DE", "Germany", "Germany", "EUR", "DE"),
    FRANCE("FR", "France", "France", "EUR", "FR"),
    CHINA("CN", "China", "China", "CNY", "HK"),
    HONG_KONG("HK", "Hong Kong", "Hong Kong", "HKD", "HK"),
    SOUTH_KOREA("KR", "South Korea", "S. Korea", "KRW", "KR"),
    AUSTRALIA("AU", "Australia", "Australia", "AUD", "AU"),
    CANADA("CA", "Canada", "Canada", "CAD", "CA"),
    SINGAPORE("SG", "Singapore", "Singapore", "SGD", "SG");

    companion object {
        fun fromCode(code: String?): MarketCountry? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

data class ExchangeCapability(
    val exchangeCode: String,
    val providerName: String,
    val isSupported: Boolean,
    val expectedStatus: MarketDataStatus,
    val coverageNote: String
)

data class ExchangeDefinition(
    val code: String,
    val fullName: String,
    val country: MarketCountry,
    val nativeCurrency: String,
    val yahooSuffix: String,
    val yahooExchangeCodes: Set<String>,
    val directorySearchSeed: String,
    val capability: ExchangeCapability
)

data class StockInstrumentSpec(
    val symbol: String,
    val name: String,
    val country: MarketCountry?,
    val exchangeCode: String,
    val nativeCurrency: String,
    val isIndex: Boolean = false,
    val isPopular: Boolean = false,
    val isMostActive: Boolean = false
)

/**
 * Extensible global registry defining 12 countries, 15 exchanges, 17 benchmark indices,
 * provider capabilities, and Yahoo exchange/suffix inference.
 * Actual equity directories are fetched dynamically via Yahoo Finance search & trending endpoints.
 */
object GlobalMarketRegistry {

    val exchanges: List<ExchangeDefinition> = listOf(
        ExchangeDefinition(
            code = "NSE",
            fullName = "National Stock Exchange of India",
            country = MarketCountry.INDIA,
            nativeCurrency = "INR",
            yahooSuffix = ".NS",
            yahooExchangeCodes = setOf("NSI", "NSE"),
            directorySearchSeed = ".NS",
            capability = ExchangeCapability(
                exchangeCode = "NSE",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed NSE equities & NIFTY 50 quotes (.NS)"
            )
        ),
        ExchangeDefinition(
            code = "BSE",
            fullName = "Bombay Stock Exchange",
            country = MarketCountry.INDIA,
            nativeCurrency = "INR",
            yahooSuffix = ".BO",
            yahooExchangeCodes = setOf("BSE", "BOM"),
            directorySearchSeed = ".BO",
            capability = ExchangeCapability(
                exchangeCode = "BSE",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed BSE equities & SENSEX index quotes (.BO)"
            )
        ),
        ExchangeDefinition(
            code = "NASDAQ",
            fullName = "NASDAQ Stock Market",
            country = MarketCountry.USA,
            nativeCurrency = "USD",
            yahooSuffix = "",
            yahooExchangeCodes = setOf("NMS", "NGM", "NCM", "NAS", "NASDAQ"),
            directorySearchSeed = "NASDAQ",
            capability = ExchangeCapability(
                exchangeCode = "NASDAQ",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed US NASDAQ equities & NASDAQ 100"
            )
        ),
        ExchangeDefinition(
            code = "NYSE",
            fullName = "New York Stock Exchange",
            country = MarketCountry.USA,
            nativeCurrency = "USD",
            yahooSuffix = "",
            yahooExchangeCodes = setOf("NYQ", "NYSE", "ASE", "PCX"),
            directorySearchSeed = "NYSE",
            capability = ExchangeCapability(
                exchangeCode = "NYSE",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed US NYSE equities, S&P 500 & Dow Jones"
            )
        ),
        ExchangeDefinition(
            code = "TSE",
            fullName = "Tokyo Stock Exchange",
            country = MarketCountry.JAPAN,
            nativeCurrency = "JPY",
            yahooSuffix = ".T",
            yahooExchangeCodes = setOf("JPX", "TYO", "TSE"),
            directorySearchSeed = ".T",
            capability = ExchangeCapability(
                exchangeCode = "TSE",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed TSE equities (.T) & Nikkei 225"
            )
        ),
        ExchangeDefinition(
            code = "LSE",
            fullName = "London Stock Exchange",
            country = MarketCountry.UNITED_KINGDOM,
            nativeCurrency = "GBP",
            yahooSuffix = ".L",
            yahooExchangeCodes = setOf("LSE", "IOB"),
            directorySearchSeed = ".L",
            capability = ExchangeCapability(
                exchangeCode = "LSE",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed LSE (.L, normalized from pence to GBP) & FTSE 100"
            )
        ),
        ExchangeDefinition(
            code = "XETRA",
            fullName = "Deutsche Börse Xetra",
            country = MarketCountry.GERMANY,
            nativeCurrency = "EUR",
            yahooSuffix = ".DE",
            yahooExchangeCodes = setOf("GER", "FRA", "XETRA"),
            directorySearchSeed = ".DE",
            capability = ExchangeCapability(
                exchangeCode = "XETRA",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed Xetra (.DE) & DAX benchmark quotes"
            )
        ),
        ExchangeDefinition(
            code = "EURONEXT",
            fullName = "Euronext Paris",
            country = MarketCountry.FRANCE,
            nativeCurrency = "EUR",
            yahooSuffix = ".PA",
            yahooExchangeCodes = setOf("PAR", "EURONEXT", "EPA"),
            directorySearchSeed = ".PA",
            capability = ExchangeCapability(
                exchangeCode = "EURONEXT",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed Euronext Paris (.PA) & CAC 40 benchmark quotes"
            )
        ),
        ExchangeDefinition(
            code = "SSE",
            fullName = "Shanghai Stock Exchange",
            country = MarketCountry.CHINA,
            nativeCurrency = "CNY",
            yahooSuffix = ".SS",
            yahooExchangeCodes = setOf("SHH", "SSE"),
            directorySearchSeed = ".SS",
            capability = ExchangeCapability(
                exchangeCode = "SSE",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed Shanghai (.SS) & SSE Composite quotes"
            )
        ),
        ExchangeDefinition(
            code = "SZSE",
            fullName = "Shenzhen Stock Exchange",
            country = MarketCountry.CHINA,
            nativeCurrency = "CNY",
            yahooSuffix = ".SZ",
            yahooExchangeCodes = setOf("SHZ", "SZSE"),
            directorySearchSeed = ".SZ",
            capability = ExchangeCapability(
                exchangeCode = "SZSE",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed Shenzhen (.SZ) & SZSE Component quotes"
            )
        ),
        ExchangeDefinition(
            code = "HKEX",
            fullName = "Hong Kong Stock Exchange",
            country = MarketCountry.HONG_KONG,
            nativeCurrency = "HKD",
            yahooSuffix = ".HK",
            yahooExchangeCodes = setOf("HKG", "HKEX"),
            directorySearchSeed = ".HK",
            capability = ExchangeCapability(
                exchangeCode = "HKEX",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed HKEX (.HK) & Hang Seng Index quotes"
            )
        ),
        ExchangeDefinition(
            code = "KRX",
            fullName = "Korea Exchange",
            country = MarketCountry.SOUTH_KOREA,
            nativeCurrency = "KRW",
            yahooSuffix = ".KS",
            yahooExchangeCodes = setOf("KSC", "KOE", "KRX"),
            directorySearchSeed = ".KS",
            capability = ExchangeCapability(
                exchangeCode = "KRX",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed KRX (.KS) equities & KOSPI Composite quotes"
            )
        ),
        ExchangeDefinition(
            code = "ASX",
            fullName = "Australian Securities Exchange",
            country = MarketCountry.AUSTRALIA,
            nativeCurrency = "AUD",
            yahooSuffix = ".AX",
            yahooExchangeCodes = setOf("ASX", "AXW"),
            directorySearchSeed = ".AX",
            capability = ExchangeCapability(
                exchangeCode = "ASX",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed ASX (.AX) & S&P/ASX 200 quotes"
            )
        ),
        ExchangeDefinition(
            code = "TSX",
            fullName = "Toronto Stock Exchange",
            country = MarketCountry.CANADA,
            nativeCurrency = "CAD",
            yahooSuffix = ".TO",
            yahooExchangeCodes = setOf("TOR", "TSX"),
            directorySearchSeed = ".TO",
            capability = ExchangeCapability(
                exchangeCode = "TSX",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed Toronto Stock Exchange (.TO) & S&P/TSX Composite"
            )
        ),
        ExchangeDefinition(
            code = "SGX",
            fullName = "Singapore Exchange",
            country = MarketCountry.SINGAPORE,
            nativeCurrency = "SGD",
            yahooSuffix = ".SI",
            yahooExchangeCodes = setOf("SES", "SGX"),
            directorySearchSeed = ".SI",
            capability = ExchangeCapability(
                exchangeCode = "SGX",
                providerName = "Yahoo Finance Public Feed",
                isSupported = true,
                expectedStatus = MarketDataStatus.DELAYED,
                coverageNote = "Delayed SGX (.SI) & Straits Times Index quotes"
            )
        )
    )

    val benchmarkIndices: List<StockInstrumentSpec> = listOf(
        StockInstrumentSpec("^NSEI", "NIFTY 50", MarketCountry.INDIA, "NSE", "INR", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^BSESN", "BSE SENSEX", MarketCountry.INDIA, "BSE", "INR", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^GSPC", "S&P 500", MarketCountry.USA, "NYSE", "USD", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^NDX", "NASDAQ 100", MarketCountry.USA, "NASDAQ", "USD", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^DJI", "Dow Jones Industrial", MarketCountry.USA, "NYSE", "USD", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^N225", "Nikkei 225", MarketCountry.JAPAN, "TSE", "JPY", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^TOPX", "TOPIX Index", MarketCountry.JAPAN, "TSE", "JPY", isIndex = true, isPopular = false, isMostActive = false),
        StockInstrumentSpec("^FTSE", "FTSE 100", MarketCountry.UNITED_KINGDOM, "LSE", "GBP", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^GDAXI", "DAX Index", MarketCountry.GERMANY, "XETRA", "EUR", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^FCHI", "CAC 40", MarketCountry.FRANCE, "EURONEXT", "EUR", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("000001.SS", "SSE Composite", MarketCountry.CHINA, "SSE", "CNY", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("399001.SZ", "SZSE Component", MarketCountry.CHINA, "SZSE", "CNY", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^HSI", "Hang Seng Index", MarketCountry.HONG_KONG, "HKEX", "HKD", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^KS11", "KOSPI Composite", MarketCountry.SOUTH_KOREA, "KRX", "KRW", isIndex = true, isPopular = true, isMostActive = true),
        StockInstrumentSpec("^AXJO", "S&P/ASX 200", MarketCountry.AUSTRALIA, "ASX", "AUD", isIndex = true, isPopular = true),
        StockInstrumentSpec("^GSPTSE", "S&P/TSX Composite", MarketCountry.CANADA, "TSX", "CAD", isIndex = true, isPopular = true),
        StockInstrumentSpec("^STI", "Straits Times Index", MarketCountry.SINGAPORE, "SGX", "SGD", isIndex = true, isPopular = true)
    )

    val seedEquities: List<StockInstrumentSpec> = listOf(
        // India
        StockInstrumentSpec("RELIANCE.NS", "Reliance Industries", MarketCountry.INDIA, "NSE", "INR", isPopular = true, isMostActive = true),
        StockInstrumentSpec("TCS.NS", "Tata Consultancy Services", MarketCountry.INDIA, "NSE", "INR", isPopular = true, isMostActive = true),
        StockInstrumentSpec("HDFCBANK.NS", "HDFC Bank Ltd.", MarketCountry.INDIA, "NSE", "INR", isPopular = true, isMostActive = true),
        StockInstrumentSpec("INFY.NS", "Infosys Limited", MarketCountry.INDIA, "NSE", "INR", isMostActive = true),
        StockInstrumentSpec("RELIANCE.BO", "Reliance Industries (BSE)", MarketCountry.INDIA, "BSE", "INR"),
        // USA
        StockInstrumentSpec("AAPL", "Apple Inc.", MarketCountry.USA, "NASDAQ", "USD", isPopular = true, isMostActive = true),
        StockInstrumentSpec("MSFT", "Microsoft Corp.", MarketCountry.USA, "NASDAQ", "USD", isPopular = true, isMostActive = true),
        StockInstrumentSpec("NVDA", "NVIDIA Corp.", MarketCountry.USA, "NASDAQ", "USD", isPopular = true, isMostActive = true),
        StockInstrumentSpec("JPM", "JPMorgan Chase & Co.", MarketCountry.USA, "NYSE", "USD", isMostActive = true),
        // Japan
        StockInstrumentSpec("7203.T", "Toyota Motor Corp.", MarketCountry.JAPAN, "TSE", "JPY", isPopular = true, isMostActive = true),
        StockInstrumentSpec("6758.T", "Sony Group Corp.", MarketCountry.JAPAN, "TSE", "JPY", isPopular = true, isMostActive = true),
        // UK
        StockInstrumentSpec("SHEL.L", "Shell plc", MarketCountry.UNITED_KINGDOM, "LSE", "GBP", isPopular = true, isMostActive = true),
        StockInstrumentSpec("AZN.L", "AstraZeneca plc", MarketCountry.UNITED_KINGDOM, "LSE", "GBP", isMostActive = true),
        // Germany
        StockInstrumentSpec("SAP.DE", "SAP SE", MarketCountry.GERMANY, "XETRA", "EUR", isPopular = true, isMostActive = true),
        StockInstrumentSpec("SIE.DE", "Siemens AG", MarketCountry.GERMANY, "XETRA", "EUR", isMostActive = true),
        // France
        StockInstrumentSpec("MC.PA", "LVMH Moet Hennessy", MarketCountry.FRANCE, "EURONEXT", "EUR", isPopular = true, isMostActive = true),
        StockInstrumentSpec("TTE.PA", "TotalEnergies SE", MarketCountry.FRANCE, "EURONEXT", "EUR", isMostActive = true),
        // China
        StockInstrumentSpec("600519.SS", "Kweichow Moutai", MarketCountry.CHINA, "SSE", "CNY", isPopular = true, isMostActive = true),
        StockInstrumentSpec("300750.SZ", "CATL", MarketCountry.CHINA, "SZSE", "CNY", isMostActive = true),
        // Hong Kong
        StockInstrumentSpec("0700.HK", "Tencent Holdings Ltd.", MarketCountry.HONG_KONG, "HKEX", "HKD", isPopular = true, isMostActive = true),
        StockInstrumentSpec("9988.HK", "Alibaba Group (HK)", MarketCountry.HONG_KONG, "HKEX", "HKD", isMostActive = true),
        // South Korea
        StockInstrumentSpec("005930.KS", "Samsung Electronics", MarketCountry.SOUTH_KOREA, "KRX", "KRW", isPopular = true, isMostActive = true),
        StockInstrumentSpec("000660.KS", "SK Hynix Inc.", MarketCountry.SOUTH_KOREA, "KRX", "KRW", isMostActive = true),
        // Australia
        StockInstrumentSpec("BHP.AX", "BHP Group Ltd.", MarketCountry.AUSTRALIA, "ASX", "AUD", isPopular = true, isMostActive = true),
        StockInstrumentSpec("CBA.AX", "Commonwealth Bank of Australia", MarketCountry.AUSTRALIA, "ASX", "AUD", isMostActive = true),
        // Canada
        StockInstrumentSpec("RY.TO", "Royal Bank of Canada", MarketCountry.CANADA, "TSX", "CAD", isPopular = true, isMostActive = true),
        StockInstrumentSpec("SHOP.TO", "Shopify Inc. (TSX)", MarketCountry.CANADA, "TSX", "CAD", isMostActive = true),
        // Singapore
        StockInstrumentSpec("D05.SI", "DBS Group Holdings", MarketCountry.SINGAPORE, "SGX", "SGD", isPopular = true, isMostActive = true),
        StockInstrumentSpec("Z74.SI", "Singtel", MarketCountry.SINGAPORE, "SGX", "SGD", isMostActive = true)
    )

    val instruments: List<StockInstrumentSpec> = benchmarkIndices + seedEquities

    val flagshipBatchSymbols: Set<String> = setOf(
        "^NSEI", "^BSESN", "RELIANCE.NS", "TCS.NS", "HDFCBANK.NS",
        "^GSPC", "^NDX", "^DJI", "AAPL", "MSFT", "NVDA",
        "^N225", "7203.T", "6758.T",
        "^FTSE", "SHEL.L",
        "^GDAXI", "SAP.DE",
        "^FCHI", "MC.PA",
        "000001.SS", "399001.SZ", "600519.SS",
        "^HSI", "0700.HK",
        "^KS11", "005930.KS",
        "^AXJO", "BHP.AX",
        "^GSPTSE", "RY.TO",
        "^STI", "D05.SI"
    )

    fun exchangesForCountry(country: MarketCountry): List<ExchangeDefinition> =
        exchanges.filter { it.country == country }

    fun findExchange(exchangeCode: String?): ExchangeDefinition? {
        if (exchangeCode.isNullOrBlank()) return null
        return exchanges.firstOrNull {
            it.code.equals(exchangeCode, ignoreCase = true) ||
                it.yahooExchangeCodes.any { yc -> yc.equals(exchangeCode, ignoreCase = true) }
        }
    }

    fun findSpec(symbol: String): StockInstrumentSpec? =
        instruments.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }

    fun inferSpecFromSymbol(symbol: String, yahooExchange: String? = null): StockInstrumentSpec? {
        findSpec(symbol)?.let { return it }
        val upper = symbol.trim().uppercase()
        return when {
            upper.endsWith(".NS") -> StockInstrumentSpec(upper, upper, MarketCountry.INDIA, "NSE", "INR")
            upper.endsWith(".BO") -> StockInstrumentSpec(upper, upper, MarketCountry.INDIA, "BSE", "INR")
            upper.endsWith(".T") -> StockInstrumentSpec(upper, upper, MarketCountry.JAPAN, "TSE", "JPY")
            upper.endsWith(".SS") -> StockInstrumentSpec(upper, upper, MarketCountry.CHINA, "SSE", "CNY")
            upper.endsWith(".SZ") -> StockInstrumentSpec(upper, upper, MarketCountry.CHINA, "SZSE", "CNY")
            upper.endsWith(".HK") -> StockInstrumentSpec(upper, upper, MarketCountry.HONG_KONG, "HKEX", "HKD")
            upper.endsWith(".KS") || upper.endsWith(".KQ") -> StockInstrumentSpec(upper, upper, MarketCountry.SOUTH_KOREA, "KRX", "KRW")
            upper.endsWith(".L") -> StockInstrumentSpec(upper, upper, MarketCountry.UNITED_KINGDOM, "LSE", "GBP")
            upper.endsWith(".DE") -> StockInstrumentSpec(upper, upper, MarketCountry.GERMANY, "XETRA", "EUR")
            upper.endsWith(".PA") -> StockInstrumentSpec(upper, upper, MarketCountry.FRANCE, "EURONEXT", "EUR")
            upper.endsWith(".TO") -> StockInstrumentSpec(upper, upper, MarketCountry.CANADA, "TSX", "CAD")
            upper.endsWith(".AX") -> StockInstrumentSpec(upper, upper, MarketCountry.AUSTRALIA, "ASX", "AUD")
            upper.endsWith(".SI") -> StockInstrumentSpec(upper, upper, MarketCountry.SINGAPORE, "SGX", "SGD")
            else -> {
                val ex = findExchange(yahooExchange)
                ex?.let {
                    StockInstrumentSpec(
                        symbol = upper,
                        name = upper,
                        country = it.country,
                        exchangeCode = it.code,
                        nativeCurrency = it.nativeCurrency,
                        isIndex = upper.startsWith("^")
                    )
                }
            }
        }
    }

    fun capabilityFor(exchangeCode: String?): ExchangeCapability? =
        findExchange(exchangeCode)?.capability

    fun normalizeQueryWithExchange(rawSymbol: String, selectedExchange: ExchangeDefinition?): String {
        val cleaned = rawSymbol.trim().uppercase()
        if (cleaned.isEmpty() || selectedExchange == null) return cleaned
        val suffix = selectedExchange.yahooSuffix
        if (suffix.isEmpty()) return cleaned
        if (cleaned.startsWith("^") || cleaned.contains(".")) return cleaned
        return "$cleaned$suffix"
    }
}
