package com.example.omnimarket.ui.markets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.InstrumentSuggestion
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.MetalUnit
import com.example.omnimarket.domain.model.RecentSearchItem
import com.example.omnimarket.domain.model.StockSubFilter
import com.example.omnimarket.ui.components.AssetSearchBar
import com.example.omnimarket.ui.components.CircularGlassIconButton
import com.example.omnimarket.ui.components.CompactMarketRow
import com.example.omnimarket.ui.components.CompanyLogoBadge
import com.example.omnimarket.ui.components.CountryFlagIcon
import com.example.omnimarket.ui.components.DataStatusBadge
import com.example.omnimarket.ui.components.EmptyState
import com.example.omnimarket.ui.components.GlassCard
import com.example.omnimarket.ui.components.GlassFilterChip
import com.example.omnimarket.ui.components.OmniIcons
import com.example.omnimarket.ui.components.PercentageChangeIndicator
import com.example.omnimarket.ui.components.SkeletonMarketCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOmniMarketPalette
import com.example.ui.theme.OmniTypographyTokens

@Composable
fun MarketsScreen(
    uiState: MarketsUiState,
    onSelectCategory: (MarketCategory) -> Unit,
    onSelectCountry: (MarketCountry?) -> Unit,
    onSelectExchange: (String?) -> Unit,
    onSelectStockSubFilter: (StockSubFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLookupStockSymbol: () -> Unit,
    onSelectSuggestion: (InstrumentSuggestion) -> Unit = {},
    onSelectRecentSearch: (RecentSearchItem) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onLoadMoreStocks: () -> Unit = {},
    onSelectMetalUnit: (MetalUnit) -> Unit,
    onRefreshCategory: () -> Unit,
    onOpenAsset: (String) -> Unit,
    onToggleWatchlist: (MarketAsset) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("markets_screen")
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live Markets",
                    style = OmniTypographyTokens.pageTitle,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (uiState.selectedCategory == MarketCategory.STOCKS && uiState.selectedCountry != null) {
                        "${uiState.selectedCountry.displayName} • ${uiState.selectedExchangeCode ?: "All Exchanges"}"
                    } else {
                        uiState.selectedCategory.label
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = palette.glassSurfaceElevated,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.8.dp, palette.subtleBorder)
                ) {
                    Text(
                        text = "${uiState.preferredCurrency.symbol} ${uiState.preferredCurrency.code}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.primaryText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                if (uiState.isRefreshing) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.glassSurface)
                            .border(0.9.dp, palette.subtleBorder, CircleShape)
                            .testTag("markets_refresh_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.limeAccent
                        )
                    }
                } else {
                    CircularGlassIconButton(
                        icon = OmniIcons.refresh(),
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = palette.limeAccent,
                        onClick = onRefreshCategory,
                        modifier = Modifier.testTag("markets_refresh_button")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Underlined Category Tabs matching Screen 1
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            MarketCategory.entries.forEach { category ->
                val isSelected = uiState.selectedCategory == category
                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectCategory(category) }
                        .padding(horizontal = 4.dp)
                        .testTag("category_chip_${category.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = category.shortLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isSelected) palette.primaryText else palette.secondaryText,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (isSelected) palette.limeAccent else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.7.dp, color = palette.subtleBorder.copy(alpha = 0.6f))

        Spacer(modifier = Modifier.height(10.dp))

        when (uiState.selectedCategory) {
            MarketCategory.STOCKS -> {
                // Country Selector (12 Global Markets with Circular Flags)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassFilterChip(
                        label = "All Countries",
                        selected = uiState.selectedCountry == null,
                        accentColor = palette.violetAccent,
                        onClick = { onSelectCountry(null) },
                        solidSelectedFill = true,
                        testTag = "country_chip_all"
                    )
                    MarketCountry.entries.forEach { country ->
                        GlassFilterChip(
                            label = country.shortName,
                            selected = uiState.selectedCountry == country,
                            accentColor = palette.violetAccent,
                            onClick = { onSelectCountry(country) },
                            solidSelectedFill = true,
                            leadingContent = {
                                CountryFlagIcon(countryCode = country.code, size = 16.dp)
                            },
                            testTag = "country_chip_${country.code.lowercase()}"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Exchange Selector (15 Global Exchanges)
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
                        testTag = "exchange_chip_all"
                    )
                    uiState.availableExchanges.forEach { exchange ->
                        GlassFilterChip(
                            label = "${exchange.code} (${exchange.nativeCurrency})",
                            selected = uiState.selectedExchangeCode == exchange.code,
                            accentColor = palette.violetAccent,
                            onClick = { onSelectExchange(exchange.code) },
                            solidSelectedFill = true,
                            testTag = "exchange_chip_${exchange.code.lowercase()}"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Stock Sub-Filters: All, Indices, Most Active, Gainers, Losers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StockSubFilter.entries.forEach { sub ->
                        GlassFilterChip(
                            label = sub.label,
                            selected = uiState.selectedStockSubFilter == sub,
                            accentColor = palette.violetAccent,
                            onClick = { onSelectStockSubFilter(sub) },
                            solidSelectedFill = true,
                            testTag = "stock_sub_${sub.name.lowercase()}"
                        )
                    }
                }

                if (uiState.activeCapability != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.glassSurface)
                            .border(0.7.dp, palette.subtleBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.activeCapability.coverageNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        DataStatusBadge(status = uiState.activeCapability.expectedStatus)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search Bar + Circular Global Directory Lookup Button (matching Screen 1)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssetSearchBar(
                        query = uiState.searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = "Search company or ticker (TCS, Apple, RY.TO)...",
                        testTag = "markets_search_input",
                        onSubmit = onLookupStockSymbol,
                        modifier = Modifier.weight(1f)
                    )
                    CircularGlassIconButton(
                        icon = Icons.Rounded.TravelExplore,
                        contentDescription = "Search Global Directory",
                        tint = if (uiState.searchQuery.isNotBlank()) palette.limeAccent else palette.secondaryText,
                        highlighted = uiState.searchQuery.isNotBlank(),
                        onClick = onLookupStockSymbol,
                        modifier = Modifier.testTag("markets_search_directory_btn")
                    )
                }

                // Live Search Autocomplete Suggestions
                if (uiState.suggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    GlassCard(
                        highlighted = true,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.testTag("markets_suggestions_card")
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
                                        color = palette.primaryText,
                                        maxLines = 1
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
                                    color = palette.limeAccent,
                                    maxLines = 1
                                )
                            }
                            if (idx < uiState.suggestions.take(5).lastIndex) {
                                HorizontalDivider(color = palette.subtleBorder)
                            }
                        }
                    }
                }

                // Recently Searched Instruments (when query is blank)
                if (uiState.searchQuery.isBlank() && uiState.recentSearches.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Searches",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.secondaryText
                        )
                        TextButton(
                            onClick = onClearRecentSearches,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Clear", style = MaterialTheme.typography.labelSmall, color = palette.primaryAccent)
                        }
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("markets_recent_searches_row")
                    ) {
                        items(uiState.recentSearches, key = { it.symbol }) { item ->
                            GlassFilterChip(
                                label = "${item.symbol}${item.exchangeCode?.let { " · $it" } ?: ""}",
                                selected = false,
                                accentColor = palette.secondaryAccent,
                                onClick = { onSelectRecentSearch(item) },
                                testTag = "recent_search_${item.symbol}"
                            )
                        }
                    }
                }

                if (uiState.tickerLookupError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uiState.tickerLookupError,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.negative
                    )
                }
            }

            MarketCategory.FOREX, MarketCategory.CRYPTO -> {
                val placeholder = if (uiState.selectedCategory == MarketCategory.FOREX) {
                    "Search pairs (e.g. EUR/USD, USD/INR, USD/CNY)"
                } else {
                    "Search coins (e.g. BTC, Ethereum)"
                }
                AssetSearchBar(
                    query = uiState.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = placeholder,
                    testTag = "markets_search_input"
                )
            }

            MarketCategory.GOLD, MarketCategory.SILVER -> {
                val displayCode = if (uiState.convertToPreferredCurrency) uiState.preferredCurrency.code else "USD"
                MetalUnitSelectorBar(
                    selectedUnit = uiState.selectedMetalUnit,
                    onSelectUnit = onSelectMetalUnit,
                    currencyCode = displayCode
                )
            }
        }

        if (uiState.noticeMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = uiState.noticeMessage,
                style = MaterialTheme.typography.bodySmall,
                color = palette.warning
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Country Market Overview Card (Benchmark Indices Summary)
            if (uiState.selectedCategory == MarketCategory.STOCKS &&
                uiState.selectedCountry != null &&
                uiState.countryIndices.isNotEmpty() &&
                uiState.searchQuery.isBlank()
            ) {
                item(key = "country_overview_${uiState.selectedCountry.code}", contentType = "country_overview") {
                    CountryOverviewCard(
                        country = uiState.selectedCountry,
                        indices = uiState.countryIndices,
                        onOpenAsset = onOpenAsset
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            if ((uiState.isRefreshing || uiState.isLookingUpTicker || uiState.isLoadingMore) && uiState.assets.isEmpty()) {
                items(4, key = { "skeleton_mkt_$it" }, contentType = { "skeleton" }) {
                    SkeletonMarketCard()
                    Spacer(modifier = Modifier.height(8.dp))
                }
            } else if (uiState.assets.isEmpty()) {
                item(key = "markets_empty", contentType = "empty") {
                    EmptyState(
                        icon = Icons.Rounded.SearchOff,
                        title = "No matching instruments",
                        subtitle = if (uiState.selectedCategory == MarketCategory.STOCKS) {
                            "No cached matches yet. Tap below to search the live global Yahoo directory."
                        } else {
                            "No instruments matched '${uiState.searchQuery}'."
                        },
                        actionLabel = when {
                            uiState.selectedCategory == MarketCategory.STOCKS && uiState.searchQuery.isNotBlank() -> "Search Global API"
                            uiState.searchQuery.isNotEmpty() -> "Clear Filter"
                            else -> "Refresh"
                        },
                        onAction = {
                            when {
                                uiState.selectedCategory == MarketCategory.STOCKS && uiState.searchQuery.isNotBlank() -> onLookupStockSymbol()
                                uiState.searchQuery.isNotEmpty() -> onSearchQueryChange("")
                                else -> onRefreshCategory()
                            }
                        }
                    )
                }
            } else {
                items(
                    items = uiState.assets,
                    key = { it.id },
                    contentType = { it.category.name }
                ) { asset ->
                    Column {
                        CompactMarketRow(
                            asset = asset,
                            preferredCurrency = uiState.preferredCurrency,
                            fxRatesFromUsd = uiState.fxRatesFromUsd,
                            convertToPreferredCurrency = uiState.convertToPreferredCurrency,
                            isWatchlisted = asset.id in uiState.watchlistedIds,
                            onClick = { onOpenAsset(asset.id) },
                            onToggleWatchlist = { onToggleWatchlist(asset) },
                            metalUnit = uiState.selectedMetalUnit,
                            showDivider = !(asset.category == MarketCategory.CRYPTO || asset.category == MarketCategory.GOLD || asset.category == MarketCategory.SILVER),
                            chartStyle = uiState.chartStyle,
                            compactLayout = uiState.compactLayout
                        )
                        if (asset.category == MarketCategory.CRYPTO && (asset.volume != null || asset.marketCap != null)) {
                            CryptoStatsStrip(
                                asset = asset,
                                convertToPreferred = uiState.convertToPreferredCurrency,
                                targetCurrency = uiState.preferredCurrency,
                                fxRates = uiState.fxRatesFromUsd
                            )
                            HorizontalDivider(
                                thickness = 0.7.dp,
                                color = palette.subtleBorder.copy(alpha = 0.55f),
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        if (asset.category == MarketCategory.GOLD || asset.category == MarketCategory.SILVER) {
                            MetalTimestampNote(asset = asset, selectedUnit = uiState.selectedMetalUnit)
                            HorizontalDivider(
                                thickness = 0.7.dp,
                                color = palette.subtleBorder.copy(alpha = 0.55f),
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }

                if (uiState.selectedCategory == MarketCategory.STOCKS && uiState.hasMorePages) {
                    item(key = "markets_load_more", contentType = "pagination") {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onLoadMoreStocks,
                            enabled = !uiState.isLoadingMore,
                            border = BorderStroke(1.dp, palette.limeAccent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .testTag("markets_load_more_btn")
                        ) {
                            if (uiState.isLoadingMore) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.limeAccent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Loading more ${uiState.selectedCountry?.shortName ?: ""} stocks...")
                            } else {
                                Text(
                                    text = "Load More Stocks (${uiState.assets.size} / ${uiState.totalDirectoryCount})",
                                    color = palette.limeAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountryOverviewCard(
    country: MarketCountry,
    indices: List<MarketAsset>,
    onOpenAsset: (String) -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        highlighted = true,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag("country_overview_card_${country.code.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                CountryFlagIcon(countryCode = country.code, size = 22.dp)
                Text(
                    text = "${country.displayName} Overview",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Currency: ${country.defaultCurrency}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.positive
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(indices, key = { "co_idx_${it.id}" }) { idxAsset ->
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenAsset(idxAsset.id) },
                    color = palette.background.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.subtleBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompanyLogoBadge(asset = idxAsset, size = 22.dp)
                            Text(
                                text = idxAsset.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primaryText,
                                maxLines = 1
                            )
                            DataStatusBadge(status = idxAsset.dataStatus)
                        }
                        if (idxAsset.dataStatus == MarketDataStatus.UNAVAILABLE && idxAsset.currentPrice <= 0.0) {
                            Text(
                                text = "Unavailable on feed",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = MarketFormatters.formatPrice(idxAsset.currentPrice, idxAsset.currencyCode),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.primaryText
                                )
                                PercentageChangeIndicator(changePercent = idxAsset.changePercent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetalUnitSelectorBar(
    selectedUnit: MetalUnit,
    onSelectUnit: (MetalUnit) -> Unit,
    currencyCode: String
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(contentPadding = PaddingValues(12.dp)) {
        Text(
            text = "Measurement Unit ($currencyCode)",
            style = MaterialTheme.typography.labelMedium,
            color = palette.secondaryText
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetalUnit.entries.forEach { unit ->
                val isSelected = unit == selectedUnit
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectUnit(unit) }
                        .testTag("metal_unit_${unit.name.lowercase()}"),
                    color = if (isSelected) palette.limeAccent else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isSelected) palette.limeAccent else palette.subtleBorder)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = unit.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) Color(0xFF070A16) else palette.secondaryText,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CryptoStatsStrip(
    asset: MarketAsset,
    convertToPreferred: Boolean,
    targetCurrency: com.example.omnimarket.domain.model.DisplayCurrency,
    fxRates: Map<String, Double>
) {
    val palette = LocalOmniMarketPalette.current
    val resolvedVol = asset.volume?.let {
        MarketFormatters.resolveDisplayPrice(it, asset.currencyCode, convertToPreferred, targetCurrency, fxRates)
    }
    val resolvedCap = asset.marketCap?.let {
        MarketFormatters.resolveDisplayPrice(it, asset.currencyCode, convertToPreferred, targetCurrency, fxRates)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "24h Vol: ${MarketFormatters.formatCompactNumber(resolvedVol?.price, resolvedVol?.currencyCode)}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText
        )
        Text(
            text = "MCap: ${MarketFormatters.formatCompactNumber(resolvedCap?.price, resolvedCap?.currencyCode)}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText
        )
    }
}

@Composable
private fun MetalTimestampNote(
    asset: MarketAsset,
    selectedUnit: MetalUnit
) {
    val palette = LocalOmniMarketPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Unit: ${selectedUnit.label} (${selectedUnit.shortUnit})",
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText
        )
        Text(
            text = "Updated: ${MarketFormatters.formatTimestamp(asset.lastUpdatedEpochMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText
        )
    }
}
