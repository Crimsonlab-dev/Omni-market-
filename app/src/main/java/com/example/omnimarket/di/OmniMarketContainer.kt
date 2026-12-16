package com.example.omnimarket.di

import android.content.Context
import com.example.omnimarket.core.common.ConnectivityObserver
import com.example.omnimarket.core.common.NetworkConnectivityObserver
import com.example.omnimarket.core.network.HttpClientFactory
import com.example.omnimarket.core.security.AiCredentialsStore
import com.example.omnimarket.data.local.OmniMarketDatabase
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.data.remote.BinancePublicApiService
import com.example.omnimarket.data.remote.BinanceTickerWebSocketClient
import com.example.omnimarket.data.remote.CoinGeckoApiService
import com.example.omnimarket.data.remote.CoinGeckoCryptoProvider
import com.example.omnimarket.data.remote.ConfigurableOmniAiAssistant
import com.example.omnimarket.data.remote.FirebaseOmniAiAssistant
import com.example.omnimarket.data.remote.FrankfurterApiService
import com.example.omnimarket.data.remote.FrankfurterForexProvider
import com.example.omnimarket.data.remote.GoldApiMetalsProvider
import com.example.omnimarket.data.remote.GoldApiService
import com.example.omnimarket.data.remote.OmniAiAssistant
import com.example.omnimarket.data.remote.OpenExchangeApiService
import com.example.omnimarket.data.remote.OpenExchangeConverterProvider
import com.example.omnimarket.data.remote.RssNewsProvider
import com.example.omnimarket.data.remote.YahooFinanceApiService
import com.example.omnimarket.data.remote.YahooStocksProvider
import com.example.omnimarket.data.repository.MarketDataRepositoryImpl
import com.example.omnimarket.data.repository.PaperTradingRepositoryImpl
import com.example.omnimarket.domain.repository.MarketDataRepository
import com.example.omnimarket.domain.repository.PaperTradingRepository

class OmniMarketContainer(context: Context) {

    private val appContext = context.applicationContext
    private val okHttpClient = HttpClientFactory.createOkHttpClient()
    private val streamingOkHttpClient = HttpClientFactory.createStreamingOkHttpClient()

    private val coinGeckoApi: CoinGeckoApiService by lazy {
        HttpClientFactory.createRetrofit("https://api.coingecko.com/api/v3/", okHttpClient)
            .create(CoinGeckoApiService::class.java)
    }

    private val frankfurterApi: FrankfurterApiService by lazy {
        HttpClientFactory.createRetrofit("https://api.frankfurter.dev/", okHttpClient)
            .create(FrankfurterApiService::class.java)
    }

    private val openExchangeApi: OpenExchangeApiService by lazy {
        HttpClientFactory.createRetrofit("https://open.er-api.com/", okHttpClient)
            .create(OpenExchangeApiService::class.java)
    }

    private val goldApi: GoldApiService by lazy {
        HttpClientFactory.createRetrofit("https://api.gold-api.com/", okHttpClient)
            .create(GoldApiService::class.java)
    }

    private val yahooApi: YahooFinanceApiService by lazy {
        HttpClientFactory.createRetrofit("https://query1.finance.yahoo.com/", okHttpClient)
            .create(YahooFinanceApiService::class.java)
    }

    private val binanceApi: BinancePublicApiService by lazy {
        HttpClientFactory.createRetrofit("https://api.binance.com/", okHttpClient)
            .create(BinancePublicApiService::class.java)
    }

    private val binanceWsClient: BinanceTickerWebSocketClient by lazy {
        BinanceTickerWebSocketClient(okHttpClient)
    }

    val database: OmniMarketDatabase by lazy {
        OmniMarketDatabase.create(appContext)
    }

    val connectivityObserver: ConnectivityObserver by lazy {
        NetworkConnectivityObserver(appContext)
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    val aiCredentialsStore: AiCredentialsStore by lazy {
        AiCredentialsStore(appContext)
    }

    val omniAiAssistant: OmniAiAssistant by lazy {
        ConfigurableOmniAiAssistant(
            okHttpClient = streamingOkHttpClient,
            credentialsStore = aiCredentialsStore,
            preferencesRepository = userPreferencesRepository,
            firebaseAssistant = FirebaseOmniAiAssistant()
        )
    }

    val marketDataRepository: MarketDataRepository by lazy {
        MarketDataRepositoryImpl(
            stocksProvider = YahooStocksProvider(yahooApi),
            forexProvider = FrankfurterForexProvider(frankfurterApi),
            cryptoProvider = CoinGeckoCryptoProvider(coinGeckoApi, binanceApi),
            metalsProvider = GoldApiMetalsProvider(goldApi, yahooApi),
            watchlistDao = database.watchlistDao(),
            cacheDao = database.marketCacheDao(),
            connectivityObserver = connectivityObserver,
            converterProvider = OpenExchangeConverterProvider(openExchangeApi, frankfurterApi),
            newsProvider = RssNewsProvider(okHttpClient),
            newsCacheDao = database.newsCacheDao(),
            conversionHistoryDao = database.conversionHistoryDao(),
            recentSearchDao = database.recentSearchDao(),
            binanceWsClient = binanceWsClient
        )
    }

    val paperTradingRepository: PaperTradingRepository by lazy {
        PaperTradingRepositoryImpl(
            dao = database.paperTradingDao(),
            marketRepository = marketDataRepository
        )
    }
}
