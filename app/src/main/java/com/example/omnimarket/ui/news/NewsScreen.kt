package com.example.omnimarket.ui.news

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.domain.model.NewsCategory
import com.example.omnimarket.ui.components.AssetSearchBar
import com.example.omnimarket.ui.components.EmptyState
import com.example.omnimarket.ui.components.ErrorState
import com.example.omnimarket.ui.components.FeaturedNewsCarouselCard
import com.example.omnimarket.ui.components.GlassCard
import com.example.omnimarket.ui.components.GlassFilterChip
import com.example.omnimarket.ui.components.NewsArticleCard
import com.example.omnimarket.ui.components.OmniIcons
import com.example.omnimarket.ui.components.SkeletonMarketCard
import com.example.omnimarket.ui.components.VideoNewsCard
import com.example.ui.theme.AccentGold
import com.example.ui.theme.LocalOmniMarketPalette
import com.example.ui.theme.OmniTypographyTokens

@Composable
fun NewsScreen(
    uiState: NewsUiState,
    onBack: (() -> Unit)?,
    onSelectCategory: (NewsCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onApplyTickerFilter: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenArticleInApp: ((NewsArticle) -> Unit)? = null,
    onToggleBookmarkFilter: () -> Unit = {},
    onToggleBookmark: (String) -> Unit = {},
    onSelectVideoSubFilter: (VideoNewsSubFilter) -> Unit = {},
    onClearFilters: () -> Unit = {}
) {
    val palette = LocalOmniMarketPalette.current
    val uriHandler = LocalUriHandler.current
    var linkError by remember { mutableStateOf<String?>(null) }

    fun handleOpenArticle(article: NewsArticle) {
        if (uiState.inAppReaderEnabled && onOpenArticleInApp != null) {
            onOpenArticleInApp(article)
        } else {
            runCatching {
                uriHandler.openUri(article.articleUrl)
            }.onFailure {
                linkError = "Unable to open article link on this device."
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("news_screen")
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("news_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.primaryText
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Market News",
                    style = OmniTypographyTokens.pageTitle,
                    color = palette.primaryText
                )
                Text(
                    text = if (uiState.lastUpdatedEpochMs > 0L) {
                        "Public RSS wires • Updated ${MarketFormatters.formatRelativeTime(uiState.lastUpdatedEpochMs)}"
                    } else {
                        "Verified headlines & publisher links"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("news_refresh_button")
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = palette.primaryAccent
                    )
                } else {
                    Icon(
                        imageVector = OmniIcons.refresh(),
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = palette.primaryAccent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        AssetSearchBar(
            query = uiState.searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = "Search headlines or type ticker (e.g. RELIANCE.NS, AAPL)...",
            testTag = "news_search_input",
            onSubmit = {
                if (uiState.searchQuery.isNotBlank()) {
                    onApplyTickerFilter(uiState.searchQuery)
                }
            }
        )

        if (uiState.searchQuery.trim().length in 2..12) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fetch company-specific RSS feed?",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
                Button(
                    onClick = { onApplyTickerFilter(uiState.searchQuery) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = Color(0xFF080D19)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Fetch ${uiState.searchQuery.trim().uppercase()}")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassFilterChip(
                label = "Saved",
                selected = uiState.bookmarkedOnly,
                accentColor = AccentGold,
                onClick = onToggleBookmarkFilter,
                leadingContent = {
                    Icon(
                        imageVector = Icons.Filled.Bookmark,
                        contentDescription = null,
                        tint = if (uiState.bookmarkedOnly) AccentGold else palette.secondaryText,
                        modifier = Modifier.size(14.dp)
                    )
                },
                testTag = "news_cat_saved"
            )
            NewsCategory.entries.forEach { category ->
                val isSelected = !uiState.bookmarkedOnly &&
                    uiState.selectedCategory == category &&
                    uiState.tickerFilter.isBlank()
                GlassFilterChip(
                    label = category.label,
                    selected = isSelected,
                    accentColor = when (category) {
                        NewsCategory.BREAKING -> palette.negative
                        NewsCategory.VIDEOS -> palette.violetAccent
                        else -> palette.primaryAccent
                    },
                    onClick = { onSelectCategory(category) },
                    leadingContent = if (category == NewsCategory.VIDEOS) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircleFilled,
                                contentDescription = null,
                                tint = if (isSelected) palette.violetAccent else palette.secondaryText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else null,
                    testTag = "news_cat_${category.name.lowercase()}"
                )
            }
        }

        if (uiState.selectedCategory == NewsCategory.VIDEOS && !uiState.bookmarkedOnly) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoNewsSubFilter.entries.forEach { subFilter ->
                    GlassFilterChip(
                        label = subFilter.label,
                        selected = uiState.videoSubFilter == subFilter,
                        accentColor = palette.violetAccent,
                        onClick = { onSelectVideoSubFilter(subFilter) },
                        testTag = "news_video_filter_${subFilter.name.lowercase()}"
                    )
                }
            }
        }

        if (uiState.isOffline) {
            Spacer(modifier = Modifier.height(8.dp))
            GlassCard(contentPadding = PaddingValues(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = palette.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Offline: showing locally cached headlines only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warning
                    )
                }
            }
        }

        if (linkError != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = linkError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = palette.negative
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when {
                uiState.isLoading && uiState.articles.isEmpty() -> {
                    items(4, key = { "news_skel_$it" }, contentType = { "skeleton" }) {
                        SkeletonMarketCard()
                    }
                }
                uiState.emptyReason == NewsEmptyReason.FEED_ERROR && uiState.articles.isEmpty() -> {
                    item(key = "news_error", contentType = "error") {
                        ErrorState(
                            message = uiState.errorMessage ?: "Unable to fetch live financial headlines right now.",
                            onRetry = onRefresh,
                            isOffline = uiState.isOffline
                        )
                    }
                }
                uiState.articles.isEmpty() -> {
                    item(key = "news_empty", contentType = "empty") {
                        val (title, subtitle, actionLabel) = when (uiState.emptyReason) {
                            NewsEmptyReason.EMPTY_SAVED -> Triple(
                                "No Saved Articles Yet",
                                "Tap the bookmark icon on any article or video briefing to save it here.",
                                "Browse All News"
                            )
                            NewsEmptyReason.OFFLINE -> Triple(
                                "You Are Offline",
                                "Reconnect to the internet to stream live RSS financial headlines and market video briefings.",
                                "Retry"
                            )
                            NewsEmptyReason.EMPTY_VIDEOS -> Triple(
                                "Video Briefings Temporarily Empty",
                                "No market videos arrived from public YouTube channel feeds yet. Tap Retry or browse Global headlines.",
                                "Retry Videos"
                            )
                            else -> Triple(
                                "No Headlines Matched Your Filter",
                                "No stories matched your active keyword, ticker, or video sub-filter.",
                                "Reset Filters"
                            )
                        }
                        EmptyState(
                            icon = OmniIcons.news(false),
                            title = title,
                            subtitle = subtitle,
                            actionLabel = actionLabel,
                            onAction = {
                                when (uiState.emptyReason) {
                                    NewsEmptyReason.EMPTY_SAVED -> onToggleBookmarkFilter()
                                    NewsEmptyReason.OFFLINE, NewsEmptyReason.EMPTY_VIDEOS, NewsEmptyReason.FEED_ERROR -> onRefresh()
                                    else -> {
                                        onClearFilters()
                                        if (uiState.selectedCategory != NewsCategory.VIDEOS) {
                                            onSelectCategory(NewsCategory.GLOBAL)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
                else -> {
                    if (!uiState.bookmarkedOnly &&
                        uiState.selectedCategory != NewsCategory.VIDEOS &&
                        uiState.tickerFilter.isBlank() &&
                        uiState.searchQuery.isBlank() &&
                        uiState.featuredArticles.isNotEmpty()
                    ) {
                        item(key = "news_featured_carousel", contentType = "featured_carousel") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Trending Now",
                                    style = OmniTypographyTokens.sectionHeading,
                                    color = palette.primaryText
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(
                                        items = uiState.featuredArticles,
                                        key = { "feat_${it.id}" }
                                    ) { featured ->
                                        FeaturedNewsCarouselCard(
                                            article = featured,
                                            onOpenArticle = ::handleOpenArticle,
                                            onToggleBookmark = onToggleBookmark,
                                            showThumbnail = uiState.showThumbnails
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(
                        items = uiState.articles,
                        key = { it.id },
                        contentType = { if (it.isVideo) "video_article" else "news_article" }
                    ) { article ->
                        if (article.isVideo) {
                            VideoNewsCard(
                                article = article,
                                onOpenArticle = ::handleOpenArticle,
                                showThumbnails = uiState.showThumbnails,
                                onToggleBookmark = onToggleBookmark
                            )
                        } else {
                            NewsArticleCard(
                                article = article,
                                onOpenArticle = ::handleOpenArticle,
                                showThumbnails = uiState.showThumbnails,
                                onToggleBookmark = onToggleBookmark
                            )
                        }
                    }
                }
            }
        }
    }
}
