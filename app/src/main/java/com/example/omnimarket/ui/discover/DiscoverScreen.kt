package com.example.omnimarket.ui.discover

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.omnimarket.domain.model.InstrumentSuggestion
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.RecentSearchItem
import com.example.omnimarket.ui.components.AssetSearchBar
import com.example.omnimarket.ui.components.CategorySelector
import com.example.omnimarket.ui.components.CompactMarketRow
import com.example.omnimarket.ui.components.CountryFlagIcon
import com.example.omnimarket.ui.components.EmptyState
import com.example.omnimarket.ui.components.GlassCard
import com.example.omnimarket.ui.components.GlassFilterChip
import com.example.omnimarket.ui.components.OmniIcons
import com.example.omnimarket.ui.components.SkeletonMarketCard
import com.example.ui.theme.AccentGold
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOmniMarketPalette
import com.example.ui.theme.OmniTypographyTokens

@Composable
fun DiscoverScreen(
    uiState: DiscoverUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (MarketCategory?) -> Unit,
    onSelectCountry: (MarketCountry?) -> Unit = {},
    onSelectExchange: (String?) -> Unit = {},
    onToggleIndicesOnly: (Boolean) -> Unit = {},
    onSubmitSearch: () -> Unit = {},
    onSelectSuggestion: (InstrumentSuggestion) -> Unit = {},
    onSelectRecentSearch: (RecentSearchItem) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onLoadMoreResults: () -> Unit = {},
    onOpenNews: () -> Unit,
    onOpenConverter: () -> Unit,
    onOpenOmniAi: () -> Unit,
    onOpenPaperTrading: () -> Unit = {},
    onOpenAsset: (String) -> Unit,
    onToggleWatchlist: (MarketAsset) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    val showGroupedHighlights = uiState.searchQuery.isBlank() &&
        uiState.selectedCategory == null &&
        uiState.selectedCountry == null &&
        uiState.selectedExchangeCode == null &&
        !uiState.indicesOnly

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("discover_screen")
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Discover Markets",
            style = OmniTypographyTokens.pageTitle,
            color = palette.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Global indices, equities across 12 countries & 15 exchanges, FX, crypto & tools",
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText
        )

        Spacer(modifier = Modifier.height(12.dp))
        AssetSearchBar(
            query = uiState.searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = "Search companies, tickers, countries, or exchanges...",
            testTag = "discover_search_input",
            onSubmit = onSubmitSearch
        )

        if (uiState.suggestions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            GlassCard(
                highlighted = true,
                cornerRadius = 14.dp,
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.testTag("discover_suggestions_card")
            ) {
                uiState.suggestions.take(5).forEachIndexed { idx, sug ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSuggestion(sug) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sug.symbol,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.primaryText
                            )
                            Text(
                                text = sug.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = listOfNotNull(sug.exchangeCode, sug.countryName).joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryAccent
                        )
                    }
                    if (idx < uiState.suggestions.take(5).lastIndex) {
                        HorizontalDivider(color = palette.subtleBorder)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        CategorySelector(
            selectedCategory = uiState.selectedCategory,
            onSelectCategory = {
                onToggleIndicesOnly(false)
                onSelectCategory(it)
            },
            includeAllOption = true,
            onSelectAll = {
                onToggleIndicesOnly(false)
                onSelectCategory(null)
            }
        )

        // Country flag filter chips + Indices filter (12 Global Markets)
        if (uiState.selectedCategory == null || uiState.selectedCategory == MarketCategory.STOCKS) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassFilterChip(
                    label = "Indices",
                    selected = uiState.indicesOnly,
                    accentColor = palette.violetAccent,
                    onClick = { onToggleIndicesOnly(!uiState.indicesOnly) },
                    solidSelectedFill = true,
                    testTag = "discover_indices_chip"
                )
                GlassFilterChip(
                    label = "All Countries",
                    selected = uiState.selectedCountry == null && !uiState.indicesOnly,
                    accentColor = palette.violetAccent,
                    onClick = { onSelectCountry(null) },
                    solidSelectedFill = true,
                    testTag = "discover_country_all"
                )
                MarketCountry.entries.forEach { country ->
                    GlassFilterChip(
                        label = country.shortName,
                        selected = uiState.selectedCountry == country,
                        accentColor = palette.violetAccent,
                        onClick = {
                            onSelectCountry(if (uiState.selectedCountry == country) null else country)
                        },
                        solidSelectedFill = true,
                        leadingContent = {
                            CountryFlagIcon(countryCode = country.code, size = 16.dp)
                        },
                        testTag = "discover_country_${country.code.lowercase()}"
                    )
                }
            }

            if (uiState.selectedCountry != null && uiState.availableExchanges.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassFilterChip(
                        label = "All Exchanges",
                        selected = uiState.selectedExchangeCode == null,
                        accentColor = palette.violetAccent,
                        onClick = { onSelectExchange(null) },
                        solidSelectedFill = true,
                        testTag = "discover_exchange_all"
                    )
                    uiState.availableExchanges.forEach { ex ->
                        GlassFilterChip(
                            label = ex.code,
                            selected = uiState.selectedExchangeCode == ex.code,
                            accentColor = palette.violetAccent,
                            onClick = {
                                onSelectExchange(if (uiState.selectedExchangeCode == ex.code) null else ex.code)
                            },
                            solidSelectedFill = true,
                            testTag = "discover_exchange_${ex.code.lowercase()}"
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showGroupedHighlights) {
                item(key = "discover_tools_row", contentType = "tools") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DiscoverFeaturePill(
                                label = "Market News",
                                icon = OmniIcons.news(selected = true),
                                accent = palette.primaryAccent,
                                onClick = onOpenNews,
                                modifier = Modifier.weight(1f).testTag("discover_open_news")
                            )
                            DiscoverFeaturePill(
                                label = "FX Converter",
                                icon = OmniIcons.currencyConverter(selected = true),
                                accent = palette.positive,
                                onClick = onOpenConverter,
                                modifier = Modifier.weight(1f).testTag("discover_open_converter")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DiscoverFeaturePill(
                                label = "Omni AI",
                                icon = OmniIcons.omniAi(selected = true),
                                accent = palette.violetAccent,
                                onClick = onOpenOmniAi,
                                modifier = Modifier.weight(1f).testTag("discover_open_ai")
                            )
                            DiscoverFeaturePill(
                                label = "OmniTrade Demo",
                                icon = Icons.Rounded.School,
                                accent = AccentGold,
                                onClick = onOpenPaperTrading,
                                modifier = Modifier.weight(1f).testTag("discover_open_paper_trading")
                            )
                        }
                    }
                }

                if (uiState.recentSearches.isNotEmpty()) {
                    item(key = "disc_recent_searches", contentType = "recent_searches") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recently Searched",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primaryAccent
                                )
                                TextButton(onClick = onClearRecentSearches) {
                                    Text("Clear", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(uiState.recentSearches, key = { it.symbol }) { item ->
                                    GlassFilterChip(
                                        label = "${item.symbol}${item.exchangeCode?.let { " · $it" } ?: ""}",
                                        selected = false,
                                        accentColor = palette.violetAccent,
                                        onClick = { onSelectRecentSearch(item) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.globalBenchmarks.isNotEmpty()) {
                    item(key = "disc_hdr_idx", contentType = "header") {
                        DiscoverSectionHeader("Global Benchmark Indices")
                    }
                    items(uiState.globalBenchmarks, key = { "pop_idx_${it.id}" }, contentType = { "card" }) { asset ->
                        DiscoverCard(asset, uiState, onOpenAsset, onToggleWatchlist)
                    }
                }
                if (uiState.popularGlobal.isNotEmpty()) {
                    item(key = "disc_hdr_stock", contentType = "header") {
                        DiscoverSectionHeader("Popular Global Equities")
                    }
                    items(uiState.popularGlobal, key = { "pop_stock_${it.id}" }, contentType = { "card" }) { asset ->
                        DiscoverCard(asset, uiState, onOpenAsset, onToggleWatchlist)
                    }
                }
                if (uiState.popularCrypto.isNotEmpty()) {
                    item(key = "disc_hdr_crypto", contentType = "header") {
                        DiscoverSectionHeader("Popular Cryptocurrencies")
                    }
                    items(uiState.popularCrypto, key = { "pop_crypto_${it.id}" }, contentType = { "card" }) { asset ->
                        DiscoverCard(asset, uiState, onOpenAsset, onToggleWatchlist)
                    }
                }
                if (uiState.majorForex.isNotEmpty()) {
                    item(key = "disc_hdr_fx", contentType = "header") {
                        DiscoverSectionHeader("Major Forex Pairs")
                    }
                    items(uiState.majorForex, key = { "pop_fx_${it.id}" }, contentType = { "card" }) { asset ->
                        DiscoverCard(asset, uiState, onOpenAsset, onToggleWatchlist)
                    }
                }
                if (uiState.preciousMetals.isNotEmpty()) {
                    item(key = "disc_hdr_metal", contentType = "header") {
                        DiscoverSectionHeader("Precious Metals")
                    }
                    items(uiState.preciousMetals, key = { "pop_metal_${it.id}" }, contentType = { "card" }) { asset ->
                        DiscoverCard(asset, uiState, onOpenAsset, onToggleWatchlist)
                    }
                }
            } else if (uiState.isSearchingRemote && uiState.directoryResults.isEmpty()) {
                items(3, key = { "disc_skel_$it" }, contentType = { "skeleton" }) {
                    SkeletonMarketCard()
                }
            } else if (uiState.directoryResults.isEmpty()) {
                item(key = "disc_empty", contentType = "empty") {
                    EmptyState(
                        icon = Icons.Filled.SearchOff,
                        title = "No Supported Assets Found",
                        subtitle = if (uiState.searchQuery.isNotBlank()) {
                            "No instruments matched '${uiState.searchQuery}'. Tap below to search the global API directory."
                        } else {
                            "No cached instruments match the active filters."
                        },
                        actionLabel = if (uiState.searchQuery.isNotBlank()) "Search Global API" else "Reset Filters",
                        onAction = {
                            if (uiState.searchQuery.isNotBlank()) {
                                onSubmitSearch()
                            } else {
                                onSelectCountry(null)
                                onSelectCategory(null)
                                onToggleIndicesOnly(false)
                            }
                        }
                    )
                }
            } else {
                item(key = "disc_hdr_dir", contentType = "header") {
                    val headerLabel = buildString {
                        if (uiState.selectedCountry != null) {
                            append(uiState.selectedCountry.shortName)
                            append(" ")
                        }
                        append(if (uiState.indicesOnly) "Indices" else "Directory")
                        append(" (${uiState.directoryResults.size})")
                    }
                    DiscoverSectionHeader(headerLabel)
                }
                items(uiState.directoryResults, key = { "dir_${it.id}" }, contentType = { "card" }) { asset ->
                    DiscoverCard(asset, uiState, onOpenAsset, onToggleWatchlist)
                }
                if (uiState.hasMorePages) {
                    item(key = "disc_load_more", contentType = "pagination") {
                        OutlinedButton(
                            onClick = onLoadMoreResults,
                            enabled = !uiState.isLoadingMore,
                            border = BorderStroke(1.dp, palette.violetAccent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (uiState.isLoadingMore) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Loading more results...")
                            } else {
                                Text("Load More Results", color = palette.violetAccent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverFeaturePill(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        modifier = modifier,
        onClick = onClick,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DiscoverSectionHeader(title: String) {
    val palette = LocalOmniMarketPalette.current
    Text(
        text = title,
        style = OmniTypographyTokens.sectionHeading,
        color = palette.primaryAccent,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun DiscoverCard(
    asset: MarketAsset,
    uiState: DiscoverUiState,
    onOpenAsset: (String) -> Unit,
    onToggleWatchlist: (MarketAsset) -> Unit
) {
    CompactMarketRow(
        asset = asset,
        preferredCurrency = uiState.preferredCurrency,
        fxRatesFromUsd = uiState.fxRatesFromUsd,
        convertToPreferredCurrency = uiState.convertToPreferredCurrency,
        isWatchlisted = asset.id in uiState.watchlistedIds,
        onClick = { onOpenAsset(asset.id) },
        onToggleWatchlist = { onToggleWatchlist(asset) }
    )
}
