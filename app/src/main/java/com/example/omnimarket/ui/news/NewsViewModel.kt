package com.example.omnimarket.ui.news

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.omnimarket.data.local.UserPreferencesRepository
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.model.NewsCategory
import com.example.omnimarket.domain.model.UserPreferences
import com.example.omnimarket.domain.repository.MarketDataRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class VideoNewsSubFilter(val label: String) {
    ALL("All Videos"),
    LIVE("Live Briefings"),
    STOCKS("Stocks & Markets"),
    CRYPTO_MACRO("Crypto & Macro")
}

enum class NewsEmptyReason {
    NONE,
    OFFLINE,
    FEED_ERROR,
    FILTER_NO_MATCH,
    EMPTY_SAVED,
    EMPTY_VIDEOS
}

data class NewsUiState(
    val selectedCategory: NewsCategory = NewsCategory.GLOBAL,
    val videoSubFilter: VideoNewsSubFilter = VideoNewsSubFilter.ALL,
    val searchQuery: String = "",
    val tickerFilter: String = "",
    val bookmarkedOnly: Boolean = false,
    val featuredArticles: List<NewsArticle> = emptyList(),
    val articles: List<NewsArticle> = emptyList(),
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val showThumbnails: Boolean = true,
    val inAppReaderEnabled: Boolean = true,
    val errorMessage: String? = null,
    val emptyReason: NewsEmptyReason = NewsEmptyReason.NONE,
    val lastUpdatedEpochMs: Long = 0L
)

class NewsViewModel(
    private val repository: MarketDataRepository,
    initialTicker: String? = null,
    private val preferencesRepository: UserPreferencesRepository? = null
) : ViewModel() {

    private val selectedCategory = MutableStateFlow(NewsCategory.GLOBAL)
    private val videoSubFilter = MutableStateFlow(VideoNewsSubFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val tickerFilter = MutableStateFlow(initialTicker.orEmpty())
    private val bookmarkedOnly = MutableStateFlow(false)
    private var fetchJob: Job? = null

    private val prefsFlow = preferencesRepository?.preferences ?: flowOf(UserPreferences())

    init {
        viewModelScope.launch {
            if (initialTicker.isNullOrBlank() && preferencesRepository != null) {
                selectedCategory.value = preferencesRepository.preferences.first().preferredNewsCategory
            }
            loadNews(force = false)
        }
    }

    val uiState: StateFlow<NewsUiState> = combine(
        repository.newsFeedState,
        combine(selectedCategory, videoSubFilter) { cat, vid -> cat to vid },
        searchQuery,
        combine(tickerFilter, bookmarkedOnly) { t, b -> t to b },
        prefsFlow
    ) { feed, catAndSub, query, tickerAndSaved, prefs ->
        val (category, activeVideoSubFilter) = catAndSub
        val (ticker, savedOnly) = tickerAndSaved
        val trimmedQuery = query.trim()
        val trimmedTicker = ticker.trim()

        val filtered = feed.articles
            .filter { article ->
                val savedMatch = !savedOnly || article.isBookmarked
                val catMatch = savedOnly || trimmedTicker.isNotEmpty() || article.category == category
                val videoSubMatch = savedOnly || category != NewsCategory.VIDEOS || when (activeVideoSubFilter) {
                    VideoNewsSubFilter.ALL -> true
                    VideoNewsSubFilter.LIVE -> article.isBreaking ||
                        article.title.contains("live", ignoreCase = true) ||
                        article.title.contains("briefing", ignoreCase = true) ||
                        article.title.contains("squawk", ignoreCase = true) ||
                        article.title.contains("bloomberg", ignoreCase = true)
                    VideoNewsSubFilter.STOCKS -> (article.relatedTicker != null &&
                        article.relatedTicker !in setOf("BTC", "ETH", "XAU", "XAG")) ||
                        article.title.contains("stock", ignoreCase = true) ||
                        article.title.contains("nasdaq", ignoreCase = true) ||
                        article.title.contains("s&p", ignoreCase = true) ||
                        article.title.contains("dow", ignoreCase = true) ||
                        article.title.contains("nifty", ignoreCase = true) ||
                        article.title.contains("earnings", ignoreCase = true) ||
                        article.title.contains("fed", ignoreCase = true)
                    VideoNewsSubFilter.CRYPTO_MACRO -> article.relatedTicker in setOf("BTC", "ETH", "XAU", "XAG") ||
                        article.title.contains("bitcoin", ignoreCase = true) ||
                        article.title.contains("crypto", ignoreCase = true) ||
                        article.title.contains("gold", ignoreCase = true) ||
                        article.title.contains("oil", ignoreCase = true) ||
                        article.title.contains("inflation", ignoreCase = true) ||
                        article.title.contains("rate", ignoreCase = true) ||
                        article.title.contains("economy", ignoreCase = true) ||
                        article.title.contains("tariff", ignoreCase = true)
                }
                val tickerMatch = trimmedTicker.isEmpty() ||
                    article.relatedTicker.equals(trimmedTicker, ignoreCase = true) ||
                    article.title.contains(trimmedTicker, ignoreCase = true)
                val queryMatch = trimmedQuery.isEmpty() ||
                    article.title.contains(trimmedQuery, ignoreCase = true) ||
                    article.summary.contains(trimmedQuery, ignoreCase = true) ||
                    article.sourceName.contains(trimmedQuery, ignoreCase = true)
                savedMatch && catMatch && videoSubMatch && tickerMatch && queryMatch
            }
            .sortedByDescending { it.publishedAtEpochMs }

        val featured = filtered
            .sortedWith(
                compareByDescending<NewsArticle> { it.isBreaking }
                    .thenByDescending { !it.imageUrl.isNullOrBlank() }
                    .thenByDescending { it.publishedAtEpochMs }
            )
            .take(5)

        val emptyReason = when {
            filtered.isNotEmpty() || feed.isLoading -> NewsEmptyReason.NONE
            savedOnly -> NewsEmptyReason.EMPTY_SAVED
            feed.isOffline -> NewsEmptyReason.OFFLINE
            !feed.errorMessage.isNullOrBlank() -> NewsEmptyReason.FEED_ERROR
            trimmedQuery.isNotEmpty() || trimmedTicker.isNotEmpty() ||
                (category == NewsCategory.VIDEOS && activeVideoSubFilter != VideoNewsSubFilter.ALL) ->
                NewsEmptyReason.FILTER_NO_MATCH
            category == NewsCategory.VIDEOS -> NewsEmptyReason.EMPTY_VIDEOS
            else -> NewsEmptyReason.FILTER_NO_MATCH
        }

        NewsUiState(
            selectedCategory = category,
            videoSubFilter = activeVideoSubFilter,
            searchQuery = query,
            tickerFilter = ticker,
            bookmarkedOnly = savedOnly,
            featuredArticles = featured,
            articles = filtered,
            isLoading = feed.isLoading,
            isOffline = feed.isOffline,
            showThumbnails = prefs.newsThumbnailsEnabled && !prefs.dataSaverMode,
            inAppReaderEnabled = prefs.inAppNewsReaderEnabled,
            errorMessage = feed.errorMessage,
            emptyReason = emptyReason,
            lastUpdatedEpochMs = feed.lastUpdatedEpochMs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NewsUiState(tickerFilter = initialTicker.orEmpty())
    )

    fun selectCategory(category: NewsCategory) {
        bookmarkedOnly.value = false
        selectedCategory.value = category
        videoSubFilter.value = VideoNewsSubFilter.ALL
        tickerFilter.value = ""
        loadNews(force = false)
    }

    fun selectVideoSubFilter(filter: VideoNewsSubFilter) {
        videoSubFilter.value = filter
    }

    fun clearAllFilters() {
        searchQuery.value = ""
        tickerFilter.value = ""
        videoSubFilter.value = VideoNewsSubFilter.ALL
        bookmarkedOnly.value = false
    }

    fun toggleBookmarkFilter() {
        bookmarkedOnly.value = !bookmarkedOnly.value
    }

    fun toggleBookmark(articleId: String) {
        viewModelScope.launch {
            repository.toggleNewsBookmark(articleId)
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun applyTickerFilter(ticker: String) {
        bookmarkedOnly.value = false
        tickerFilter.value = ticker.trim()
        loadNews(force = true)
    }

    fun refresh() {
        loadNews(force = true)
    }

    private fun loadNews(force: Boolean) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            repository.refreshNews(
                category = selectedCategory.value,
                tickerQuery = tickerFilter.value.takeIf { it.isNotBlank() },
                force = force
            )
        }
    }

    class Factory(
        private val repository: MarketDataRepository,
        private val initialTicker: String? = null,
        private val preferencesRepository: UserPreferencesRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NewsViewModel(repository, initialTicker, preferencesRepository) as T
        }
    }
}
