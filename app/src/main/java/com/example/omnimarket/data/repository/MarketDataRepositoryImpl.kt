package com.example.omnimarket.data.repository

import com.example.omnimarket.core.common.ConnectivityObserver
import com.example.omnimarket.data.local.CachedAssetEntity
import com.example.omnimarket.data.local.CachedNewsEntity
import com.example.omnimarket.data.local.ConversionHistoryDao
import com.example.omnimarket.data.local.ConversionHistoryEntity
import com.example.omnimarket.data.local.MarketCacheDao
import com.example.omnimarket.data.local.NewsCacheDao
import com.example.omnimarket.data.local.RecentSearchDao
import com.example.omnimarket.data.local.RecentSearchEntity
import com.example.omnimarket.data.local.RecentlyViewedEntity
import com.example.omnimarket.data.local.WatchlistDao
import com.example.omnimarket.data.local.WatchlistEntity
import com.example.omnimarket.data.remote.BinanceTickerWebSocketClient
import com.example.omnimarket.data.remote.CryptoDataProvider
import com.example.omnimarket.data.remote.CryptoLiveTick
import com.example.omnimarket.data.remote.CurrencyConverterDataProvider
import com.example.omnimarket.data.remote.DemoMarketCatalog
import com.example.omnimarket.data.remote.ForexDataProvider
import com.example.omnimarket.data.remote.MetalsDataProvider
import com.example.omnimarket.data.remote.NewsDataProvider
import com.example.omnimarket.data.remote.StocksDataProvider
import com.example.omnimarket.domain.model.ChartTimeframe
import com.example.omnimarket.domain.model.CurrencyConversionRecord
import com.example.omnimarket.domain.model.DirectoryPageResult
import com.example.omnimarket.domain.model.FxRatesResult
import com.example.omnimarket.domain.model.GlobalMarketRegistry
import com.example.omnimarket.domain.model.HistoricalChartResult
import com.example.omnimarket.domain.model.InstrumentSuggestion
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MarketSessionStatus
import com.example.omnimarket.domain.model.MarketSnapshot
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.model.NewsCategory
import com.example.omnimarket.domain.model.PricePoint
import com.example.omnimarket.domain.model.RecentSearchItem
import com.example.omnimarket.domain.model.WatchlistEntry
import com.example.omnimarket.domain.repository.MarketDataRepository
import com.example.omnimarket.domain.repository.NewsFeedState
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.util.concurrent.ConcurrentHashMap

class MarketDataRepositoryImpl(
    private val stocksProvider: StocksDataProvider,
    private val forexProvider: ForexDataProvider,
    private val cryptoProvider: CryptoDataProvider,
    private val metalsProvider: MetalsDataProvider,
    private val watchlistDao: WatchlistDao,
    private val cacheDao: MarketCacheDao,
    private val connectivityObserver: ConnectivityObserver,
    private val converterProvider: CurrencyConverterDataProvider? = null,
    private val newsProvider: NewsDataProvider? = null,
    private val newsCacheDao: NewsCacheDao? = null,
    private val conversionHistoryDao: ConversionHistoryDao? = null,
    private val recentSearchDao: RecentSearchDao? = null,
    private val binanceWsClient: BinanceTickerWebSocketClient? = null
) : MarketDataRepository {

    private val inMemoryAssets = MutableStateFlow<Map<String, MarketAsset>>(emptyMap())
    private val fxRatesState = MutableStateFlow(DemoMarketCatalog.demoFxRates())
    private val fxMetaState = MutableStateFlow(
        Triple("Demo Reference Rates", 0L, MarketDataStatus.DEMO)
    )
    private val isRefreshingState = MutableStateFlow(false)
    private val noticeMessageState = MutableStateFlow<String?>(null)
    private val lastUpdatedState = MutableStateFlow(0L)

    private val inMemoryNews = MutableStateFlow<List<NewsArticle>>(emptyList())
    private val isNewsLoadingState = MutableStateFlow(false)
    private val newsErrorState = MutableStateFlow<String?>(null)
    private val newsLastUpdatedState = MutableStateFlow(0L)

    private val categoryFetchTimes = ConcurrentHashMap<MarketCategory, Long>()
    private val countryFetchTimes = ConcurrentHashMap<MarketCountry, Long>()
    private val refreshMutex = Mutex()
    private val countryMutex = Mutex()
    private val newsMutex = Mutex()
    private val minCooldownMs = 15_000L

    override val marketSnapshot: Flow<MarketSnapshot> = combine(
        inMemoryAssets,
        cacheDao.observeCachedAssets(),
        combine(fxRatesState, fxMetaState) { rates, meta -> rates to meta },
        connectivityObserver.isConnected,
        combine(isRefreshingState, noticeMessageState, lastUpdatedState) { r, n, u -> Triple(r, n, u) }
    ) { liveMap, cachedEntities, fxPair, isConnected, statusTriple ->
        val (fxRates, fxMeta) = fxPair
        val (isRefreshing, notice, lastUpdated) = statusTriple
        val mergedAssets = buildMergedAssetList(liveMap, cachedEntities)
        val computedTimestamp = if (lastUpdated > 0L) {
            lastUpdated
        } else {
            mergedAssets.maxOfOrNull { it.lastUpdatedEpochMs } ?: 0L
        }

        MarketSnapshot(
            assets = mergedAssets,
            fxRatesFromUsd = fxRates,
            fxProviderName = fxMeta.first,
            fxUpdatedEpochMs = fxMeta.second,
            fxStatus = if (!isConnected && fxMeta.third != MarketDataStatus.DEMO) MarketDataStatus.CACHED else fxMeta.third,
            lastUpdatedEpochMs = computedTimestamp,
            isOffline = !isConnected,
            isRefreshing = isRefreshing,
            noticeMessage = notice
        )
    }

    override val watchlistEntries: Flow<List<WatchlistEntry>> =
        watchlistDao.observeWatchlist().map { list ->
            list.mapNotNull { entity ->
                val cat = runCatching { MarketCategory.valueOf(entity.categoryName) }.getOrNull()
                    ?: return@mapNotNull null
                WatchlistEntry(
                    assetId = entity.assetId,
                    symbol = entity.symbol,
                    name = entity.name,
                    category = cat,
                    sortOrder = entity.sortOrder,
                    addedAtEpochMs = entity.addedAtEpochMs
                )
            }
        }

    override val recentlyViewedAssetIds: Flow<List<String>> = cacheDao.observeRecentlyViewedIds()

    override val recentSearches: Flow<List<RecentSearchItem>> =
        (recentSearchDao?.observeRecentSearches() ?: flowOf(emptyList())).map { rows ->
            rows.map {
                RecentSearchItem(
                    symbol = it.symbol,
                    name = it.name,
                    countryName = it.countryName,
                    exchangeCode = it.exchangeCode,
                    searchedAtEpochMs = it.searchedAtEpochMs
                )
            }
        }

    override val newsFeedState: Flow<NewsFeedState> = combine(
        inMemoryNews,
        newsCacheDao?.observeNews() ?: flowOf(emptyList()),
        combine(isNewsLoadingState, newsErrorState, newsLastUpdatedState) { l, e, u -> Triple(l, e, u) },
        connectivityObserver.isConnected
    ) { liveArticles, cachedEntities, metaTriple, isConnected ->
        val (loading, err, updated) = metaTriple
        val cachedBookmarks = cachedEntities.filter { it.isBookmarked }.map { it.id }.toSet()
        val combined = LinkedHashMap<String, NewsArticle>()
        liveArticles.forEach { article ->
            val resolvedArticle = if (article.id in cachedBookmarks && !article.isBookmarked) {
                article.copy(isBookmarked = true)
            } else {
                article
            }
            combined[article.id] = resolvedArticle
        }
        cachedEntities.forEach { entity ->
            if (!combined.containsKey(entity.id)) {
                combined[entity.id] = entity.toDomain(isConnected)
            }
        }
        NewsFeedState(
            articles = combined.values.toList(),
            isLoading = loading,
            isOffline = !isConnected,
            errorMessage = err,
            lastUpdatedEpochMs = updated.takeIf { it > 0L }
                ?: cachedEntities.maxOfOrNull { it.cachedAtEpochMs }
                ?: 0L
        )
    }

    override val conversionHistory: Flow<List<CurrencyConversionRecord>> =
        (conversionHistoryDao?.observeHistory() ?: flowOf(emptyList())).map { rows ->
            rows.map {
                CurrencyConversionRecord(
                    id = it.id,
                    amount = it.amount,
                    fromCurrency = it.fromCurrency,
                    toCurrency = it.toCurrency,
                    rate = it.rate,
                    convertedAmount = it.convertedAmount,
                    providerName = it.providerName,
                    timestampEpochMs = it.timestampEpochMs
                )
            }
        }

    override suspend fun refreshAllMarkets(force: Boolean) {
        if (!connectivityObserver.isCurrentlyConnected()) {
            noticeMessageState.value = "Offline mode: showing cached or demo market snapshots."
            ensureDemoFallbackIfEmpty()
            return
        }

        if (refreshMutex.isLocked && !force) return

        refreshMutex.withLock {
            isRefreshingState.value = true
            noticeMessageState.value = null
            val errors = mutableListOf<String>()

            coroutineScope {
                val fxJob = async { refreshFxRatesInternal() }
                val stocksJob = async { fetchAndStoreCategory(MarketCategory.STOCKS, force) }
                val forexJob = async { fetchAndStoreCategory(MarketCategory.FOREX, force) }
                val cryptoJob = async { fetchAndStoreCategory(MarketCategory.CRYPTO, force) }
                val goldJob = async { fetchAndStoreCategory(MarketCategory.GOLD, force) }
                val silverJob = async { fetchAndStoreCategory(MarketCategory.SILVER, force) }

                fxJob.await()
                listOf(
                    stocksJob.await(),
                    forexJob.await(),
                    cryptoJob.await(),
                    goldJob.await(),
                    silverJob.await()
                ).forEach { err ->
                    if (err != null) errors.add(err)
                }
            }

            ensureDemoFallbackIfEmpty()
            if (errors.isNotEmpty()) {
                noticeMessageState.value = errors.first()
            } else {
                lastUpdatedState.value = System.currentTimeMillis()
            }
            isRefreshingState.value = false
        }
    }

    override suspend fun refreshCategory(category: MarketCategory, force: Boolean) {
        if (!connectivityObserver.isCurrentlyConnected()) {
            noticeMessageState.value = "No internet connection. Displaying cached or demo data."
            ensureDemoFallbackIfEmpty()
            return
        }
        isRefreshingState.value = true
        val err = fetchAndStoreCategory(category, force)
        ensureDemoFallbackIfEmpty()
        if (err != null) {
            noticeMessageState.value = err
        } else {
            lastUpdatedState.value = System.currentTimeMillis()
        }
        isRefreshingState.value = false
    }

    override suspend fun refreshCountryStocks(country: MarketCountry, force: Boolean) {
        if (!connectivityObserver.isCurrentlyConnected()) {
            noticeMessageState.value = "Offline mode: showing cached or demo ${country.shortName} instruments."
            ensureDemoFallbackIfEmpty()
            return
        }
        val now = System.currentTimeMillis()
        val lastFetch = countryFetchTimes[country] ?: 0L
        if (!force && (now - lastFetch) < minCooldownMs &&
            inMemoryAssets.value.values.any { it.countryCode == country.code && !it.isDemoOnly() }
        ) {
            return
        }

        countryMutex.withLock {
            isRefreshingState.value = true
            val result = stocksProvider.fetchCountryStocks(country)
            result.fold(
                onSuccess = { fetched ->
                    countryFetchTimes[country] = System.currentTimeMillis()
                    mergeFetchedStocks(fetched)
                    lastUpdatedState.value = System.currentTimeMillis()
                    noticeMessageState.value = null
                },
                onFailure = { err ->
                    noticeMessageState.value = mapProviderError(stocksProvider.providerName, err)
                }
            )
            ensureDemoFallbackIfEmpty()
            isRefreshingState.value = false
        }
    }

    override suspend fun loadCountryDirectoryPage(
        country: MarketCountry,
        exchangeCode: String?,
        page: Int,
        pageSize: Int
    ): Result<DirectoryPageResult> {
        if (!connectivityObserver.isCurrentlyConnected()) {
            val cached = inMemoryAssets.value.values.filter {
                it.category == MarketCategory.STOCKS &&
                    it.countryCode == country.code &&
                    (exchangeCode == null || it.exchangeCode.equals(exchangeCode, ignoreCase = true))
            }
            return Result.success(
                DirectoryPageResult(
                    items = cached,
                    page = 0,
                    pageSize = pageSize,
                    totalCandidates = cached.size,
                    hasMorePages = false,
                    providerName = "Offline Cache",
                    notice = "Offline mode: showing locally cached ${country.shortName} quotes."
                )
            )
        }
        return stocksProvider.fetchCountryDirectoryPage(country, exchangeCode, page, pageSize)
            .onSuccess { pageResult ->
                if (pageResult.items.isNotEmpty()) {
                    countryFetchTimes[country] = System.currentTimeMillis()
                    mergeFetchedStocks(pageResult.items)
                    lastUpdatedState.value = System.currentTimeMillis()
                }
            }
    }

    override suspend fun searchDirectory(
        query: String,
        country: MarketCountry?,
        exchangeCode: String?,
        page: Int,
        pageSize: Int
    ): Result<DirectoryPageResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return Result.success(DirectoryPageResult(emptyList(), page, pageSize, 0, false, stocksProvider.providerName))
        }
        if (!connectivityObserver.isCurrentlyConnected()) {
            val localMatches = inMemoryAssets.value.values.filter { asset ->
                asset.category == MarketCategory.STOCKS &&
                    (country == null || asset.countryCode == country.code) &&
                    (exchangeCode == null || asset.exchangeCode.equals(exchangeCode, ignoreCase = true)) &&
                    (asset.symbol.contains(trimmed, ignoreCase = true) || asset.name.contains(trimmed, ignoreCase = true))
            }
            return Result.success(
                DirectoryPageResult(
                    items = localMatches,
                    page = 0,
                    pageSize = pageSize,
                    totalCandidates = localMatches.size,
                    hasMorePages = false,
                    providerName = "Offline Cache",
                    notice = "Offline mode: searched locally cached stocks."
                )
            )
        }
        return stocksProvider.searchGlobalDirectory(trimmed, country, exchangeCode, page, pageSize)
            .onSuccess { pageResult ->
                if (pageResult.items.isNotEmpty()) {
                    mergeFetchedStocks(pageResult.items)
                    lastUpdatedState.value = System.currentTimeMillis()
                }
            }
    }

    override suspend fun fetchSearchSuggestions(
        query: String,
        country: MarketCountry?
    ): Result<List<InstrumentSuggestion>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList())
        val registryMatches = GlobalMarketRegistry.instruments.filter { spec ->
            (country == null || spec.country == country) &&
                (spec.symbol.contains(trimmed, ignoreCase = true) || spec.name.contains(trimmed, ignoreCase = true))
        }.map { spec ->
            InstrumentSuggestion(
                symbol = spec.symbol,
                name = spec.name,
                exchangeCode = spec.exchangeCode,
                countryName = spec.country?.shortName,
                quoteType = if (spec.isIndex) "INDEX" else "EQUITY"
            )
        }
        if (!connectivityObserver.isCurrentlyConnected()) {
            return Result.success(registryMatches.take(8))
        }
        return stocksProvider.fetchSearchSuggestions(trimmed, country).map { remote ->
            (remote + registryMatches).distinctBy { it.symbol }.take(10)
        }.recover { registryMatches.take(8) }
    }

    override suspend fun recordRecentSearch(
        symbol: String,
        name: String,
        countryName: String?,
        exchangeCode: String?
    ) {
        val cleaned = symbol.trim().uppercase()
        if (cleaned.isEmpty()) return
        recentSearchDao?.upsert(
            RecentSearchEntity(
                symbol = cleaned,
                name = name.ifBlank { cleaned },
                countryName = countryName,
                exchangeCode = exchangeCode,
                searchedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun clearRecentSearches() {
        recentSearchDao?.clearAll()
    }

    private suspend fun mergeFetchedStocks(fetched: List<MarketAsset>) {
        val updatedMap = inMemoryAssets.value.toMutableMap()
        fetched.forEach { asset -> updatedMap[asset.id] = asset }
        inMemoryAssets.value = updatedMap
        val persistable = fetched.filter { it.dataStatus != MarketDataStatus.UNAVAILABLE }
        if (persistable.isNotEmpty()) {
            cacheDao.upsertAll(persistable.map { it.toEntity() })
        }
    }

    override suspend fun refreshFxRatesForConverter(force: Boolean): Result<FxRatesResult> {
        if (!connectivityObserver.isCurrentlyConnected()) {
            return Result.failure(IllegalStateException("Offline: using ${fxMetaState.value.first}"))
        }
        val provider = converterProvider
        if (provider != null) {
            val res = provider.fetchLatestUsdRates()
            if (res.isSuccess) {
                val data = res.getOrThrow()
                fxRatesState.value = data.ratesFromUsd
                fxMetaState.value = Triple(data.providerName, data.updatedAtEpochMs, data.dataStatus)
                return res
            }
        }
        return forexProvider.fetchUsdRatesMap().map { rates ->
            val now = System.currentTimeMillis()
            fxRatesState.value = rates
            fxMetaState.value = Triple(forexProvider.providerName, now, MarketDataStatus.DELAYED)
            FxRatesResult(rates, forexProvider.providerName, MarketDataStatus.DELAYED, now)
        }
    }

    private suspend fun refreshFxRatesInternal() {
        val convResult = converterProvider?.fetchLatestUsdRates()
        if (convResult != null && convResult.isSuccess) {
            val data = convResult.getOrThrow()
            fxRatesState.value = data.ratesFromUsd
            fxMetaState.value = Triple(data.providerName, data.updatedAtEpochMs, data.dataStatus)
            return
        }
        forexProvider.fetchUsdRatesMap().onSuccess { rates ->
            val now = System.currentTimeMillis()
            fxRatesState.value = rates
            fxMetaState.value = Triple(forexProvider.providerName, now, MarketDataStatus.DELAYED)
        }
    }

    override suspend fun saveConversionRecord(record: CurrencyConversionRecord) {
        conversionHistoryDao?.insert(
            ConversionHistoryEntity(
                amount = record.amount,
                fromCurrency = record.fromCurrency,
                toCurrency = record.toCurrency,
                rate = record.rate,
                convertedAmount = record.convertedAmount,
                providerName = record.providerName,
                timestampEpochMs = record.timestampEpochMs
            )
        )
    }

    override suspend fun clearConversionHistory() {
        conversionHistoryDao?.clearHistory()
    }

    override suspend fun refreshNews(
        category: NewsCategory,
        tickerQuery: String?,
        force: Boolean
    ) {
        val provider = newsProvider ?: return
        if (!connectivityObserver.isCurrentlyConnected()) {
            newsErrorState.value = "Offline mode: showing cached headlines."
            return
        }

        newsMutex.withLock {
            isNewsLoadingState.value = true
            newsErrorState.value = null

            val result = provider.fetchNews(category, tickerQuery)
            result.fold(
                onSuccess = { fetched ->
                    val now = System.currentTimeMillis()
                    if (fetched.isNotEmpty()) {
                        val bookmarkedIds = newsCacheDao?.getBookmarkedIds()?.toSet().orEmpty()
                        val merged = fetched.map { article ->
                            if (article.id in bookmarkedIds) article.copy(isBookmarked = true) else article
                        }
                        inMemoryNews.value = merged
                        newsCacheDao?.upsertAll(merged.map { it.toEntity(now) })
                        newsLastUpdatedState.value = now
                    } else {
                        val cached = if (tickerQuery.isNullOrBlank()) {
                            newsCacheDao?.getByCategory(category.name).orEmpty()
                        } else {
                            newsCacheDao?.getAllOnce().orEmpty().filter {
                                it.title.contains(tickerQuery, ignoreCase = true) ||
                                    it.relatedTicker.equals(tickerQuery, ignoreCase = true)
                            }
                        }
                        if (cached.isNotEmpty()) {
                            inMemoryNews.value = cached.map { it.toDomain(isConnected = true) }
                        } else {
                            inMemoryNews.value = emptyList()
                        }
                    }
                },
                onFailure = { throwable ->
                    newsErrorState.value = mapProviderError(provider.providerName, throwable)
                }
            )
            isNewsLoadingState.value = false
        }
    }

    override suspend fun toggleNewsBookmark(articleId: String): Boolean {
        val currentLive = inMemoryNews.value
        val existingInMemory = currentLive.firstOrNull { it.id == articleId }
        val existingInDb = newsCacheDao?.getById(articleId)
        val newBookmarkState = !(existingInMemory?.isBookmarked ?: existingInDb?.isBookmarked ?: false)

        if (existingInDb != null) {
            newsCacheDao?.setBookmarked(articleId, newBookmarkState)
        } else if (existingInMemory != null) {
            newsCacheDao?.upsertAll(
                listOf(existingInMemory.copy(isBookmarked = newBookmarkState).toEntity(System.currentTimeMillis()))
            )
        }

        if (existingInMemory != null) {
            inMemoryNews.value = currentLive.map {
                if (it.id == articleId) it.copy(isBookmarked = newBookmarkState) else it
            }
        }
        return newBookmarkState
    }

    override suspend fun getNewsArticleById(articleId: String): NewsArticle? {
        inMemoryNews.value.firstOrNull { it.id == articleId }?.let { live ->
            val bookmarked = newsCacheDao?.getById(articleId)?.isBookmarked ?: live.isBookmarked
            return live.copy(isBookmarked = bookmarked)
        }
        return newsCacheDao?.getById(articleId)?.toDomain(connectivityObserver.isCurrentlyConnected())
    }

    private suspend fun fetchAndStoreCategory(category: MarketCategory, force: Boolean): String? {
        val now = System.currentTimeMillis()
        val lastFetch = categoryFetchTimes[category] ?: 0L
        if (!force && (now - lastFetch) < minCooldownMs && inMemoryAssets.value.values.any { it.category == category && !it.isDemoOnly() }) {
            return null
        }

        val provider = when (category) {
            MarketCategory.STOCKS -> stocksProvider
            MarketCategory.FOREX -> forexProvider
            MarketCategory.CRYPTO -> cryptoProvider
            MarketCategory.GOLD, MarketCategory.SILVER -> metalsProvider
        }

        val result = provider.fetchCategoryAssets(category)
        return result.fold(
            onSuccess = { fetched ->
                categoryFetchTimes[category] = System.currentTimeMillis()
                val updatedMap = inMemoryAssets.value.toMutableMap()
                fetched.forEach { asset -> updatedMap[asset.id] = asset }
                inMemoryAssets.value = updatedMap
                cacheDao.upsertAll(fetched.map { it.toEntity() })
                null
            },
            onFailure = { throwable ->
                val message = mapProviderError(provider.providerName, throwable)
                val cached = cacheDao.getByCategory(category.name)
                if (cached.isNotEmpty()) {
                    val updatedMap = inMemoryAssets.value.toMutableMap()
                    cached.forEach { entity ->
                        if (!updatedMap.containsKey(entity.id)) {
                            updatedMap[entity.id] = entity.toDomainAsCached()
                        }
                    }
                    inMemoryAssets.value = updatedMap
                }
                message
            }
        )
    }

    private suspend fun ensureDemoFallbackIfEmpty() {
        val currentMap = inMemoryAssets.value.toMutableMap()
        val allCached = MarketCategory.entries.flatMap { cacheDao.getByCategory(it.name) }
        allCached.forEach { entity ->
            if (!currentMap.containsKey(entity.id)) {
                currentMap[entity.id] = entity.toDomainAsCached()
            }
        }
        MarketCategory.entries.forEach { category ->
            if (currentMap.values.none { it.category == category }) {
                DemoMarketCatalog.sampleAssetsFor(category).forEach { demo ->
                    currentMap[demo.id] = demo
                }
            }
        }
        inMemoryAssets.value = currentMap
    }

    override suspend fun lookupStockSymbol(querySymbol: String): Result<MarketAsset> {
        val trimmed = querySymbol.trim().uppercase()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Enter a stock ticker symbol"))
        if (!connectivityObserver.isCurrentlyConnected()) {
            val cached = inMemoryAssets.value.values.firstOrNull {
                it.category == MarketCategory.STOCKS && it.symbol.equals(trimmed, ignoreCase = true)
            }
            return if (cached != null) Result.success(cached)
            else Result.failure(IllegalStateException("Offline: cannot search remote ticker $trimmed"))
        }

        return stocksProvider.fetchTicker(trimmed).onSuccess { asset ->
            val updated = inMemoryAssets.value.toMutableMap()
            updated[asset.id] = asset
            inMemoryAssets.value = updated
            cacheDao.upsertAll(listOf(asset.toEntity()))
        }
    }

    override suspend fun getAssetById(assetId: String): MarketAsset? {
        inMemoryAssets.value[assetId]?.let { return it }
        cacheDao.getById(assetId)?.let { return it.toDomainAsCached() }
        return MarketCategory.entries
            .flatMap { DemoMarketCatalog.sampleAssetsFor(it) }
            .firstOrNull { it.id == assetId }
    }

    override suspend fun getHistoricalChart(
        asset: MarketAsset,
        timeframe: ChartTimeframe
    ): HistoricalChartResult {
        if (asset.dataStatus == MarketDataStatus.DEMO ||
            asset.dataStatus == MarketDataStatus.UNAVAILABLE ||
            !connectivityObserver.isCurrentlyConnected()
        ) {
            val status = if (asset.dataStatus == MarketDataStatus.DEMO) MarketDataStatus.DEMO else MarketDataStatus.CACHED
            val candles = when {
                status == MarketDataStatus.CACHED && asset.recentCandles.size >= 2 -> asset.recentCandles
                asset.category == MarketCategory.FOREX -> emptyList()
                else -> DemoMarketCatalog.demoCandles(asset, timeframe)
            }
            val pts = if (candles.isNotEmpty()) {
                candles.map { PricePoint(it.timestampEpochMs, it.close) }
            } else {
                DemoMarketCatalog.demoChartPoints(asset, timeframe)
            }
            return HistoricalChartResult(
                points = pts,
                dataStatus = status,
                providerName = if (status == MarketDataStatus.DEMO) "Demo Sample Series" else "Offline Cached Preview",
                fetchedAtEpochMs = asset.lastUpdatedEpochMs,
                errorMessage = if (!connectivityObserver.isCurrentlyConnected()) "Offline: showing cached trend" else null,
                candles = candles
            )
        }

        val provider = when (asset.category) {
            MarketCategory.STOCKS -> stocksProvider
            MarketCategory.FOREX -> forexProvider
            MarketCategory.CRYPTO -> cryptoProvider
            MarketCategory.GOLD, MarketCategory.SILVER -> metalsProvider
        }
        val result = provider.fetchHistoricalChart(asset, timeframe)
        return when {
            result.candles.isNotEmpty() && result.points.isEmpty() -> {
                result.copy(points = result.candles.map { PricePoint(it.timestampEpochMs, it.close) })
            }
            result.points.isEmpty() && asset.recentCandles.size >= 2 -> {
                result.copy(
                    points = asset.recentCandles.map { PricePoint(it.timestampEpochMs, it.close) },
                    candles = asset.recentCandles,
                    dataStatus = MarketDataStatus.CACHED
                )
            }
            result.points.isEmpty() && asset.sparkline.isNotEmpty() -> {
                val now = System.currentTimeMillis()
                val fallbackPoints = asset.sparkline.mapIndexed { idx, v ->
                    val ts = now - ((asset.sparkline.size - 1 - idx) * 3_600_000L)
                    PricePoint(ts, v)
                }
                result.copy(points = fallbackPoints, dataStatus = MarketDataStatus.CACHED)
            }
            else -> result
        }
    }

    override fun observeCryptoLiveTicks(asset: MarketAsset): Flow<CryptoLiveTick> {
        val client = binanceWsClient ?: return emptyFlow()
        if (asset.category != MarketCategory.CRYPTO || !connectivityObserver.isCurrentlyConnected()) {
            return emptyFlow()
        }
        return client.streamCryptoTicker(asset.symbol).onEach { tick ->
            val currentMap = inMemoryAssets.value.toMutableMap()
            val base = currentMap[asset.id] ?: asset
            val updatedCandles = if (base.recentCandles.isNotEmpty()) {
                val last = base.recentCandles.last()
                val updatedLast = last.copy(
                    close = tick.lastPrice,
                    high = maxOf(last.high, tick.lastPrice),
                    low = minOf(last.low, tick.lastPrice)
                )
                base.recentCandles.dropLast(1) + updatedLast
            } else {
                base.recentCandles
            }
            val updatedSparkline = if (base.sparkline.size >= 2) {
                base.sparkline.dropLast(1) + tick.lastPrice
            } else {
                base.sparkline
            }
            currentMap[asset.id] = base.copy(
                currentPrice = tick.lastPrice,
                openPrice = tick.openPrice ?: base.openPrice,
                high24h = tick.high24h ?: base.high24h,
                low24h = tick.low24h ?: base.low24h,
                volume = tick.volume ?: base.volume,
                changePercent = tick.changePercent ?: base.changePercent,
                dataStatus = MarketDataStatus.LIVE,
                marketSessionStatus = MarketSessionStatus.LIVE_24_7,
                dataDelayMinutes = 0,
                providerName = "Binance Spot Live Stream",
                lastUpdatedEpochMs = tick.eventTimeMs,
                recentCandles = updatedCandles,
                sparkline = updatedSparkline
            )
            inMemoryAssets.value = currentMap
        }
    }

    override suspend fun addToWatchlist(asset: MarketAsset) {
        val nextOrder = watchlistDao.getMaxSortOrder() + 1
        watchlistDao.insert(
            WatchlistEntity(
                assetId = asset.id,
                symbol = asset.symbol,
                name = asset.name,
                categoryName = asset.category.name,
                sortOrder = nextOrder,
                addedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun removeFromWatchlist(assetId: String) {
        watchlistDao.deleteByAssetId(assetId)
    }

    override suspend fun moveWatchlistItem(assetId: String, moveUp: Boolean) {
        val items = watchlistDao.getWatchlistOnce().toMutableList()
        val index = items.indexOfFirst { it.assetId == assetId }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in items.indices) return

        val swapped = items[targetIndex]
        items[targetIndex] = items[index]
        items[index] = swapped
        val reindexed = items.mapIndexed { idx, entity -> entity.copy(sortOrder = idx) }
        watchlistDao.updateAll(reindexed)
    }

    override suspend fun recordAssetView(assetId: String) {
        cacheDao.insertRecentlyViewed(
            RecentlyViewedEntity(
                assetId = assetId,
                viewedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun clearCachedData() {
        cacheDao.clearAllCache()
        cacheDao.clearRecentlyViewed()
        newsCacheDao?.clearAll()
        recentSearchDao?.clearAll()
        inMemoryAssets.value = emptyMap()
        inMemoryNews.value = emptyList()
        categoryFetchTimes.clear()
        countryFetchTimes.clear()
        lastUpdatedState.value = 0L
        ensureDemoFallbackIfEmpty()
    }

    private fun buildMergedAssetList(
        liveMap: Map<String, MarketAsset>,
        cachedEntities: List<CachedAssetEntity>
    ): List<MarketAsset> {
        val combined = LinkedHashMap<String, MarketAsset>()
        cachedEntities.forEach { entity ->
            combined[entity.id] = entity.toDomainAsCached()
        }
        liveMap.forEach { (id, asset) ->
            val existing = combined[id]
            if (existing == null || asset.dataStatus != MarketDataStatus.DEMO) {
                combined[id] = asset
            }
        }
        return combined.values.toList()
    }

    private fun mapProviderError(providerName: String, throwable: Throwable): String {
        return when (throwable) {
            is HttpException -> when (throwable.code()) {
                429 -> "$providerName rate limit reached. Showing cached quotes."
                in 500..599 -> "$providerName temporarily unavailable (${throwable.code()})."
                else -> "$providerName request failed (HTTP ${throwable.code()})."
            }
            else -> "$providerName unavailable: ${throwable.localizedMessage ?: "Network error"}"
        }
    }

    private fun MarketAsset.isDemoOnly(): Boolean = dataStatus == MarketDataStatus.DEMO

    private fun MarketAsset.toEntity(): CachedAssetEntity = CachedAssetEntity(
        id = id,
        symbol = symbol,
        name = name,
        categoryName = category.name,
        currentPrice = currentPrice,
        previousClose = previousClose,
        changePercent = changePercent,
        high24h = high24h,
        low24h = low24h,
        volume = volume,
        marketCap = marketCap,
        currencyCode = currencyCode,
        exchangeOrSource = exchangeOrSource,
        unitLabel = unitLabel,
        sparklineCsv = sparkline.joinToString(","),
        supportedTimeframesCsv = supportedTimeframes.joinToString(",") { it.name },
        originalStatusName = dataStatus.name,
        providerName = providerName,
        lastUpdatedEpochMs = lastUpdatedEpochMs,
        isPopular = isPopular,
        countryCode = countryCode,
        countryName = countryName,
        exchangeCode = exchangeCode,
        isIndex = isIndex,
        isMostActive = isMostActive,
        openPrice = openPrice,
        marketSessionStateName = marketSessionStatus.name,
        exchangeTimezone = exchangeTimezone,
        dataDelayMinutes = dataDelayMinutes
    )

    private fun CachedAssetEntity.toDomainAsCached(): MarketAsset {
        val cat = runCatching { MarketCategory.valueOf(categoryName) }.getOrDefault(MarketCategory.STOCKS)
        val spark = sparklineCsv.split(",").mapNotNull { it.toDoubleOrNull() }
        val frames = supportedTimeframesCsv.split(",")
            .mapNotNull { name -> runCatching { ChartTimeframe.valueOf(name) }.getOrNull() }
        val inferred = GlobalMarketRegistry.inferSpecFromSymbol(symbol)
        val session = runCatching { MarketSessionStatus.valueOf(marketSessionStateName) }
            .getOrDefault(MarketSessionStatus.UNKNOWN)
        return MarketAsset(
            id = id,
            symbol = symbol,
            name = name,
            category = cat,
            currentPrice = currentPrice,
            previousClose = previousClose,
            changePercent = changePercent,
            high24h = high24h,
            low24h = low24h,
            volume = volume,
            marketCap = marketCap,
            currencyCode = currencyCode,
            exchangeOrSource = exchangeOrSource,
            unitLabel = unitLabel,
            sparkline = spark,
            supportedTimeframes = frames,
            dataStatus = MarketDataStatus.CACHED,
            providerName = "$providerName (Cached)",
            lastUpdatedEpochMs = lastUpdatedEpochMs,
            isPopular = isPopular,
            countryCode = countryCode ?: inferred?.country?.code,
            countryName = countryName ?: inferred?.country?.shortName,
            exchangeCode = exchangeCode ?: inferred?.exchangeCode,
            isIndex = isIndex || (inferred?.isIndex == true),
            isMostActive = isMostActive || (inferred?.isMostActive == true),
            openPrice = openPrice,
            marketSessionStatus = session,
            exchangeTimezone = exchangeTimezone,
            dataDelayMinutes = dataDelayMinutes
        )
    }

    private fun NewsArticle.toEntity(cachedAt: Long): CachedNewsEntity = CachedNewsEntity(
        id = id,
        title = title,
        summary = summary,
        sourceName = sourceName,
        publishedAtEpochMs = publishedAtEpochMs,
        articleUrl = articleUrl,
        categoryName = category.name,
        relatedTicker = relatedTicker,
        cachedAtEpochMs = cachedAt,
        imageUrl = imageUrl,
        isBookmarked = isBookmarked,
        isBreaking = isBreaking,
        videoEmbedUrl = videoEmbedUrl,
        videoDurationLabel = videoDurationLabel,
        isVideo = isVideo
    )

    private fun CachedNewsEntity.toDomain(isConnected: Boolean): NewsArticle = NewsArticle(
        id = id,
        title = title,
        summary = summary,
        sourceName = sourceName,
        publishedAtEpochMs = publishedAtEpochMs,
        articleUrl = articleUrl,
        category = runCatching { NewsCategory.valueOf(categoryName) }.getOrDefault(NewsCategory.GLOBAL),
        relatedTicker = relatedTicker,
        dataStatus = if (isConnected) MarketDataStatus.DELAYED else MarketDataStatus.CACHED,
        imageUrl = imageUrl,
        isBookmarked = isBookmarked,
        isBreaking = isBreaking,
        videoEmbedUrl = videoEmbedUrl,
        videoDurationLabel = videoDurationLabel,
        isVideo = isVideo
    )
}
