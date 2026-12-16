package com.example.omnimarket.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.HomeDashboardSection
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.MarketChartStyle
import com.example.omnimarket.domain.model.MarketCountry
import com.example.omnimarket.domain.model.MarketDataStatus
import com.example.omnimarket.domain.model.NewsArticle
import com.example.omnimarket.ui.components.CompactMarketRow
import com.example.omnimarket.ui.components.CompanyLogoBadge
import com.example.omnimarket.ui.components.CountryFlagIcon
import com.example.omnimarket.ui.components.EmptyState
import com.example.omnimarket.ui.components.GlassCard
import com.example.omnimarket.ui.components.LiveMarketTickerBar
import com.example.omnimarket.ui.components.MarketSessionBadge
import com.example.omnimarket.ui.components.OmniIcons
import com.example.omnimarket.ui.components.PercentageChangeIndicator
import com.example.omnimarket.ui.components.SkeletonMarketCard
import com.example.omnimarket.ui.components.SkeletonOverviewRow
import com.example.omnimarket.ui.components.categoryAccentColor
import com.example.omnimarket.ui.components.categoryVectorIcon
import com.example.ui.theme.AccentGold
import com.example.ui.theme.LocalOmniChartColors
import com.example.ui.theme.LocalOmniMarketPalette
import com.example.ui.theme.OmniTypographyTokens
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private enum class HomeFeedFilter(val label: String) {
    ALL("All"),
    STOCKS("Stocks"),
    CRYPTO("Crypto"),
    FOREX("Forex"),
    METALS("Metals")
}

private data class ExploreMarketEntry(
    val title: String,
    val subtitle: String,
    val leadAsset: MarketAsset?,
    val fallbackCategory: MarketCategory,
    val testTag: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNews: () -> Unit,
    onOpenConverter: () -> Unit,
    onOpenOmniAi: () -> Unit,
    onOpenPaperTrading: () -> Unit = {},
    onOpenCategory: (MarketCategory) -> Unit,
    onOpenCountry: (MarketCountry) -> Unit = {},
    onOpenAsset: (String) -> Unit,
    onToggleWatchlist: (MarketAsset) -> Unit,
    onSetSectionVisible: (HomeDashboardSection, Boolean) -> Unit = { _, _ -> },
    onResetDashboardLayout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var selectedFeedFilter by remember { mutableStateOf(HomeFeedFilter.ALL) }
    var selectedChartAssetId by remember { mutableStateOf<String?>(null) }
    var selectedChartTf by remember { mutableStateOf("1D") }

    val filteredFeedAssets = remember(uiState.featuredAssets, selectedFeedFilter) {
        when (selectedFeedFilter) {
            HomeFeedFilter.ALL -> {
                val stocks = uiState.featuredAssets.filter { it.category == MarketCategory.STOCKS }.take(4)
                val crypto = uiState.featuredAssets.filter { it.category == MarketCategory.CRYPTO }.take(2)
                val forex = uiState.featuredAssets.filter { it.category == MarketCategory.FOREX }.take(2)
                val metals = uiState.featuredAssets.filter {
                    it.category == MarketCategory.GOLD || it.category == MarketCategory.SILVER
                }.take(2)
                (stocks + crypto + forex + metals).ifEmpty { uiState.featuredAssets.take(8) }
            }
            HomeFeedFilter.STOCKS -> uiState.featuredAssets.filter { it.category == MarketCategory.STOCKS }.take(8)
            HomeFeedFilter.CRYPTO -> uiState.featuredAssets.filter { it.category == MarketCategory.CRYPTO }.take(8)
            HomeFeedFilter.FOREX -> uiState.featuredAssets.filter { it.category == MarketCategory.FOREX }.take(8)
            HomeFeedFilter.METALS -> uiState.featuredAssets.filter {
                it.category == MarketCategory.GOLD || it.category == MarketCategory.SILVER
            }
        }
    }

    val heroChartCandidates = remember(
        uiState.globalIndices,
        uiState.featuredAssets,
        uiState.favouriteAssets
    ) {
        (uiState.globalIndices.filter { it.sparkline.size >= 2 } +
            uiState.featuredAssets.filter { it.sparkline.size >= 2 } +
            uiState.favouriteAssets.filter { it.sparkline.size >= 2 })
            .distinctBy { it.id }
            .take(6)
    }

    val activeChartAsset = remember(heroChartCandidates, selectedChartAssetId) {
        heroChartCandidates.firstOrNull { it.id == selectedChartAssetId }
            ?: heroChartCandidates.firstOrNull()
    }

    val overviewTiles = remember(
        uiState.globalIndices,
        uiState.featuredAssets,
        uiState.categoryOverviews
    ) {
        val sp500 = uiState.globalIndices.firstOrNull()
        val forexLead = uiState.categoryOverviews.firstOrNull { it.category == MarketCategory.FOREX }?.leadAsset
            ?: uiState.featuredAssets.firstOrNull { it.category == MarketCategory.FOREX }
        val btcLead = uiState.categoryOverviews.firstOrNull { it.category == MarketCategory.CRYPTO }?.leadAsset
            ?: uiState.featuredAssets.firstOrNull { it.category == MarketCategory.CRYPTO }
        val goldLead = uiState.categoryOverviews.firstOrNull { it.category == MarketCategory.GOLD }?.leadAsset
            ?: uiState.featuredAssets.firstOrNull { it.category == MarketCategory.GOLD }
        listOfNotNull(sp500, forexLead, btcLead, goldLead)
            .distinctBy { it.id }
    }

    val cryptoTerminalAssets = remember(uiState.featuredAssets) {
        uiState.featuredAssets.filter { it.category == MarketCategory.CRYPTO }.take(4)
    }

    val commodityForexTerminalAssets = remember(uiState.featuredAssets) {
        (uiState.featuredAssets.filter { it.category == MarketCategory.GOLD || it.category == MarketCategory.SILVER }.take(2) +
            uiState.featuredAssets.filter { it.category == MarketCategory.FOREX }.take(2))
            .distinctBy { it.id }
    }

    val exploreEntries = remember(uiState) {
        val indiaLead = uiState.countryShortcuts.firstOrNull { it.country == MarketCountry.INDIA }?.leadIndex
            ?: uiState.featuredAssets.firstOrNull { it.countryCode == "IN" }
        val usLead = uiState.countryShortcuts.firstOrNull { it.country == MarketCountry.USA }?.leadIndex
            ?: uiState.featuredAssets.firstOrNull { it.countryCode == "US" }
        val cryptoLead = uiState.categoryOverviews.firstOrNull { it.category == MarketCategory.CRYPTO }?.leadAsset
        val forexLead = uiState.categoryOverviews.firstOrNull { it.category == MarketCategory.FOREX }?.leadAsset
        val goldLead = uiState.categoryOverviews.firstOrNull { it.category == MarketCategory.GOLD }?.leadAsset
        val globalIdxLead = uiState.globalIndices.firstOrNull()

        listOf(
            ExploreMarketEntry(
                title = "Indian Stocks",
                subtitle = "NSE • BSE • NIFTY 50",
                leadAsset = indiaLead,
                fallbackCategory = MarketCategory.STOCKS,
                testTag = "explore_indian_stocks",
                onClick = { onOpenCountry(MarketCountry.INDIA) }
            ),
            ExploreMarketEntry(
                title = "US Stocks",
                subtitle = "NYSE • NASDAQ • S&P 500",
                leadAsset = usLead,
                fallbackCategory = MarketCategory.STOCKS,
                testTag = "explore_us_stocks",
                onClick = { onOpenCountry(MarketCountry.USA) }
            ),
            ExploreMarketEntry(
                title = "Cryptocurrency",
                subtitle = "BTC • ETH • SOL",
                leadAsset = cryptoLead,
                fallbackCategory = MarketCategory.CRYPTO,
                testTag = "shortcut_crypto",
                onClick = { onOpenCategory(MarketCategory.CRYPTO) }
            ),
            ExploreMarketEntry(
                title = "Forex",
                subtitle = "Global FX Pairs",
                leadAsset = forexLead,
                fallbackCategory = MarketCategory.FOREX,
                testTag = "shortcut_forex",
                onClick = { onOpenCategory(MarketCategory.FOREX) }
            ),
            ExploreMarketEntry(
                title = "Precious Metals",
                subtitle = "Spot Gold • Silver",
                leadAsset = goldLead,
                fallbackCategory = MarketCategory.GOLD,
                testTag = "shortcut_gold",
                onClick = { onOpenCategory(MarketCategory.GOLD) }
            ),
            ExploreMarketEntry(
                title = "Global Indices",
                subtitle = "12 Countries • 15 Exchanges",
                leadAsset = globalIdxLead,
                fallbackCategory = MarketCategory.STOCKS,
                testTag = "shortcut_stocks",
                onClick = { onOpenCategory(MarketCategory.STOCKS) }
            )
        )
    }

    fun isVisible(section: HomeDashboardSection): Boolean = section !in uiState.hiddenSections

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Clean Native Terminal Header + Pill Search Bar (matching Screenshot 1)
        item(key = "home_header", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_omnimarket_globe_fg),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .border(0.9.dp, palette.primaryAccent.copy(alpha = 0.65f), CircleShape)
                        )
                        Text(
                            text = "OmniMarket",
                            style = OmniTypographyTokens.brandTitle,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LiveStatusPill(isOffline = uiState.isOffline)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onOpenConverter),
                            color = if (palette.isDark) Color(0xFF151C23) else palette.glassSurfaceElevated,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.8.dp, palette.subtleBorder)
                        ) {
                            Text(
                                text = "${uiState.preferredCurrency.symbol} ${uiState.preferredCurrency.code}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.primaryText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(
                            onClick = { showCustomizeSheet = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_customize_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Customize dashboard",
                                tint = palette.secondaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (uiState.isRefreshing) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .testTag("home_refresh_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.primaryAccent
                                )
                            }
                        } else {
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_refresh_button")
                            ) {
                                Icon(
                                    imageVector = OmniIcons.refresh(),
                                    contentDescription = stringResource(R.string.cd_refresh),
                                    tint = palette.primaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Tappable dark pill search bar matching Screenshot 1
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenSearch)
                        .testTag("home_search_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (palette.isDark) Color(0xFF13191F) else palette.glassSurface,
                    border = BorderStroke(0.9.dp, palette.subtleBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = OmniIcons.search(),
                            contentDescription = stringResource(R.string.cd_search),
                            tint = palette.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Search global stocks, crypto, forex, gold...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = palette.violetAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "12 Markets",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.violetAccent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        if (uiState.tickerEnabled && uiState.allTickerAssets.isNotEmpty()) {
            item(key = "home_live_ticker", contentType = "live_ticker") {
                LiveMarketTickerBar(
                    assets = uiState.allTickerAssets,
                    preferredCurrency = uiState.preferredCurrency,
                    fxRatesFromUsd = uiState.fxRatesFromUsd,
                    convertToPreferredCurrency = uiState.convertToPreferredCurrency,
                    tickerSpeed = uiState.tickerSpeed,
                    showPrice = uiState.tickerShowPrice,
                    showPercent = uiState.tickerShowPercent,
                    selectedCategories = uiState.tickerSelectedCategories,
                    reduceAnimations = uiState.reduceAnimations,
                    onOpenAsset = onOpenAsset
                )
            }
        }

        // 2. Hero Emerald Chart Card (Classic curved area or Pro candles)
        if (activeChartAsset != null && activeChartAsset.sparkline.size >= 2) {
            item(key = "home_hero_chart", contentType = "hero_chart") {
                HeroLiveChartCard(
                    asset = activeChartAsset,
                    candidates = heroChartCandidates,
                    selectedTimeframe = selectedChartTf,
                    uiState = uiState,
                    onSelectAsset = { selectedChartAssetId = it.id },
                    onSelectTimeframe = { selectedChartTf = it },
                    onOpenAsset = { onOpenAsset(activeChartAsset.id) }
                )
            }
        }

        // 3. Quick Native Tools Strip (Omni AI, Converter, News + OmniTrade Demo)
        item(key = "home_tools", contentType = "tools") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionPill(
                        title = "Omni AI",
                        subtitle = "AI analyst",
                        icon = OmniIcons.omniAi(selected = true),
                        accentColor = palette.violetAccent,
                        onClick = onOpenOmniAi,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_open_ai")
                    )
                    QuickActionPill(
                        title = "Converter",
                        subtitle = "13 FX rates",
                        icon = OmniIcons.currencyConverter(selected = true),
                        accentColor = palette.positive,
                        onClick = onOpenConverter,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_open_converter")
                    )
                    QuickActionPill(
                        title = "News",
                        subtitle = "Live wires",
                        icon = OmniIcons.news(selected = true),
                        accentColor = Color(0xFF38BDF8),
                        onClick = onOpenNews,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_open_news")
                    )
                }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_open_paper_trading"),
                    onClick = onOpenPaperTrading,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AccentGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = stringResource(R.string.cd_paper_trade),
                                tint = AccentGold,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "OmniTrade Demo • Virtual Money Only",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "₹1,00,000 practice balance • Live chart overlays & 10 EN/HI lessons",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open OmniTrade Demo",
                            tint = AccentGold
                        )
                    }
                }
            }
        }

        // 4. Market Overview Heatmap Strip (matching Screenshot 2 bottom-left panel)
        if (overviewTiles.isNotEmpty()) {
            item(key = "home_market_overview_strip", contentType = "heatmap_strip") {
                MarketOverviewHeatmapCard(
                    tiles = overviewTiles,
                    lastUpdatedEpochMs = uiState.lastUpdatedEpochMs,
                    noticeMessage = uiState.noticeMessage,
                    onOpenAsset = onOpenAsset
                )
            }
        }

        // 5. Market Feed Card with Logos, Filter Pills, Sparklines & Tabular Prices (Screenshot 1)
        if (!uiState.isLoading && filteredFeedAssets.isNotEmpty()) {
            item(key = "home_market_feed_card", contentType = "market_feed_card") {
                GlassCard(
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Market Feed",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.primaryText
                            )
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.primaryAccent
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenCategory(MarketCategory.STOCKS) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "See all",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondaryText
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "See all markets",
                                tint = palette.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HomeFeedFilter.entries.forEach { filter ->
                            val selected = selectedFeedFilter == filter
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedFeedFilter = filter }
                                    .testTag("home_feed_chip_${filter.name.lowercase()}"),
                                shape = RoundedCornerShape(8.dp),
                                color = when {
                                    selected -> palette.violetAccent
                                    palette.isDark -> Color(0xFF10151B)
                                    else -> palette.secondaryBackground
                                },
                                border = BorderStroke(
                                    width = 0.8.dp,
                                    color = if (selected) palette.violetAccent else palette.subtleBorder
                                )
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) Color.White else palette.secondaryText,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    filteredFeedAssets.forEachIndexed { index, asset ->
                        CompactMarketRow(
                            asset = asset,
                            preferredCurrency = uiState.preferredCurrency,
                            fxRatesFromUsd = uiState.fxRatesFromUsd,
                            convertToPreferredCurrency = uiState.convertToPreferredCurrency,
                            isWatchlisted = asset.id in uiState.watchlistedIds,
                            onClick = { onOpenAsset(asset.id) },
                            onToggleWatchlist = { onToggleWatchlist(asset) },
                            showDivider = index < filteredFeedAssets.lastIndex,
                            chartStyle = uiState.chartStyle,
                            compactLayout = uiState.compactLayout
                        )
                    }
                }
            }
        }

        if (uiState.isLoading) {
            item(key = "home_loading_row", contentType = "skeleton") {
                SkeletonOverviewRow()
            }
            items(2, key = { "home_skel_$it" }, contentType = { "skeleton" }) {
                SkeletonMarketCard()
            }
        } else {
            // 6. Terminal Bento Tables (Screenshot 2: GLOBAL INDICES, CRYPTO MARKET, COMMODITIES & FOREX)
            if (isVisible(HomeDashboardSection.MAJOR_INDICES) && uiState.globalIndices.isNotEmpty()) {
                item(key = "home_indices_terminal", contentType = "terminal_table") {
                    TerminalMarketTableCard(
                        title = "GLOBAL INDICES",
                        assets = uiState.globalIndices.take(5),
                        uiState = uiState,
                        onOpenAll = { onOpenCategory(MarketCategory.STOCKS) },
                        onOpenAsset = onOpenAsset
                    )
                }
            }

            if (cryptoTerminalAssets.isNotEmpty()) {
                item(key = "home_crypto_terminal", contentType = "terminal_table") {
                    TerminalMarketTableCard(
                        title = "CRYPTO MARKET",
                        assets = cryptoTerminalAssets,
                        uiState = uiState,
                        onOpenAll = { onOpenCategory(MarketCategory.CRYPTO) },
                        onOpenAsset = onOpenAsset
                    )
                }
            }

            if (commodityForexTerminalAssets.isNotEmpty()) {
                item(key = "home_commodities_fx_terminal", contentType = "terminal_table") {
                    TerminalMarketTableCard(
                        title = "COMMODITIES & FOREX",
                        assets = commodityForexTerminalAssets,
                        uiState = uiState,
                        onOpenAll = { onOpenCategory(MarketCategory.FOREX) },
                        onOpenAsset = onOpenAsset
                    )
                }
            }

            // 7. Country / Exchange Shortcuts (10 Markets)
            if (isVisible(HomeDashboardSection.COUNTRY_SHORTCUTS) && uiState.countryShortcuts.isNotEmpty()) {
                item(key = "home_countries", contentType = "country_shortcuts") {
                    SectionTitle("Countries & Exchanges")
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        modifier = Modifier.testTag("home_country_shortcuts_row"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = uiState.countryShortcuts,
                            key = { "home_ctry_${it.country.code}" },
                            contentType = { "country_shortcut" }
                        ) { shortcut ->
                            CountryShortcutCard(
                                item = shortcut,
                                onClick = { onOpenCountry(shortcut.country) }
                            )
                        }
                    }
                }
            }

            // 8. Explore Markets Directory
            if (isVisible(HomeDashboardSection.CATEGORY_OVERVIEWS)) {
                item(key = "home_categories_header", contentType = "section_header") {
                    SectionTitle("Explore Markets")
                }
                items(
                    items = exploreEntries,
                    key = { "explore_${it.title}" },
                    contentType = { "explore_card" }
                ) { entry ->
                    ExploreMarketCard(
                        entry = entry,
                        uiState = uiState
                    )
                }
            }

            // 9. Market News Headlines Preview
            if (isVisible(HomeDashboardSection.MARKET_NEWS)) {
                item(key = "home_news_preview", contentType = "news_preview") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle("Market News")
                        TextButton(onClick = onOpenNews) {
                            Text("View All", color = palette.primaryAccent)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    NewsPreviewCard(
                        articles = uiState.newsPreview,
                        onOpenNews = onOpenNews
                    )
                }
            }

            // 10. Favourites / Quick Watchlist
            if (isVisible(HomeDashboardSection.FAVOURITES)) {
                item(key = "home_fav_title", contentType = "section_header") {
                    SectionTitle("Favourite Assets")
                }
                if (uiState.favouriteAssets.isEmpty()) {
                    item(key = "home_fav_empty", contentType = "empty") {
                        EmptyState(
                            icon = OmniIcons.watchlist(selected = true),
                            title = "No favourites yet",
                            subtitle = "Bookmark any stock, currency pair, crypto, or metal to pin it here.",
                            actionLabel = "Browse Markets",
                            onAction = { onOpenCategory(MarketCategory.STOCKS) }
                        )
                    }
                } else {
                    item(key = "home_fav_card", contentType = "fav_card") {
                        GlassCard(
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            uiState.favouriteAssets.forEachIndexed { idx, asset ->
                                CompactMarketRow(
                                    asset = asset,
                                    preferredCurrency = uiState.preferredCurrency,
                                    fxRatesFromUsd = uiState.fxRatesFromUsd,
                                    convertToPreferredCurrency = uiState.convertToPreferredCurrency,
                                    isWatchlisted = true,
                                    onClick = { onOpenAsset(asset.id) },
                                    onToggleWatchlist = { onToggleWatchlist(asset) },
                                    showDivider = idx < uiState.favouriteAssets.lastIndex,
                                    chartStyle = uiState.chartStyle,
                                    compactLayout = uiState.compactLayout
                                )
                            }
                        }
                    }
                }
            }

            // 11. Optional Top Movers Section
            if (isVisible(HomeDashboardSection.TOP_MOVERS) &&
                (uiState.topGainers.isNotEmpty() || uiState.topLosers.isNotEmpty())
            ) {
                item(key = "home_movers", contentType = "movers") {
                    SectionTitle("Top Movers")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MoversColumnCard(
                            title = "Top Gainers",
                            assets = uiState.topGainers.take(4),
                            onOpenAsset = onOpenAsset,
                            modifier = Modifier.weight(1f)
                        )
                        MoversColumnCard(
                            title = "Top Losers",
                            assets = uiState.topLosers.take(4),
                            onOpenAsset = onOpenAsset,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 12. Recently Viewed
            if (isVisible(HomeDashboardSection.RECENTLY_VIEWED) && uiState.recentlyViewedAssets.isNotEmpty()) {
                item(key = "home_recent_title", contentType = "section_header") {
                    SectionTitle("Recently Viewed")
                }
                item(key = "home_recent_card", contentType = "recent_card") {
                    val recents = uiState.recentlyViewedAssets.take(5)
                    GlassCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        recents.forEachIndexed { idx, asset ->
                            CompactMarketRow(
                                asset = asset,
                                preferredCurrency = uiState.preferredCurrency,
                                fxRatesFromUsd = uiState.fxRatesFromUsd,
                                convertToPreferredCurrency = uiState.convertToPreferredCurrency,
                                isWatchlisted = asset.id in uiState.watchlistedIds,
                                onClick = { onOpenAsset(asset.id) },
                                onToggleWatchlist = { onToggleWatchlist(asset) },
                                showDivider = idx < recents.lastIndex,
                                chartStyle = uiState.chartStyle,
                                compactLayout = uiState.compactLayout
                            )
                        }
                    }
                }
            }
        }

        // Observation disclaimer footer
        item(key = "home_footer", contentType = "footer") {
            Text(
                text = "${stringResource(R.string.observation_notice)} • Updated ${MarketFormatters.formatTimestamp(uiState.lastUpdatedEpochMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
    }

    if (showCustomizeSheet) {
        val customizeSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCustomizeSheet = false },
            sheetState = customizeSheetState,
            containerColor = palette.secondaryBackground,
            contentColor = palette.primaryText,
            modifier = Modifier.testTag("home_customize_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Customize Dashboard",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primaryText
                        )
                        Text(
                            text = "Choose which market panels appear on Home",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText
                        )
                    }
                    TextButton(onClick = onResetDashboardLayout) {
                        Text("Reset", color = palette.primaryAccent)
                    }
                }
                HorizontalDivider(color = palette.subtleBorder)
                HomeDashboardSection.entries.forEach { section ->
                    val checked = section !in uiState.hiddenSections
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = section.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.primaryText,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        Switch(
                            checked = checked,
                            onCheckedChange = { onSetSectionVisible(section, it) },
                            modifier = Modifier.testTag("home_section_switch_${section.name.lowercase()}"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = if (palette.isDark) Color(0xFF0A0E12) else Color.White,
                                checkedTrackColor = palette.primaryAccent
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LiveStatusPill(isOffline: Boolean) {
    val palette = LocalOmniMarketPalette.current
    val color = if (isOffline) palette.warning else palette.positive
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.7.dp, color.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = if (isOffline) "OFFLINE" else "LIVE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun HeroLiveChartCard(
    asset: MarketAsset,
    candidates: List<MarketAsset>,
    selectedTimeframe: String,
    uiState: HomeUiState,
    onSelectAsset: (MarketAsset) -> Unit,
    onSelectTimeframe: (String) -> Unit,
    onOpenAsset: () -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    val displayResult = MarketFormatters.resolveDisplayPrice(
        rawPrice = asset.currentPrice,
        nativeCurrencyCode = asset.currencyCode,
        convertToPreferred = uiState.convertToPreferredCurrency,
        preferredCurrency = uiState.preferredCurrency,
        fxRatesFromUsd = uiState.fxRatesFromUsd,
        isForexPair = asset.category == MarketCategory.FOREX
    )
    val formattedPrice = MarketFormatters.formatPrice(
        price = displayResult.price,
        currencyCode = displayResult.currencyCode,
        isForexPair = asset.category == MarketCategory.FOREX
    )

    val heroCandles = remember(asset.recentCandles, selectedTimeframe) {
        val raw = asset.recentCandles
        when (selectedTimeframe) {
            "1D" -> if (raw.size > 10) raw.takeLast((raw.size * 0.6f).toInt().coerceAtLeast(8)) else raw
            "1W" -> if (raw.size > 12) raw.takeLast((raw.size * 0.8f).toInt().coerceAtLeast(10)) else raw
            else -> raw
        }
    }
    val seriesPoints = remember(asset.sparkline, selectedTimeframe) {
        val raw = asset.sparkline
        when (selectedTimeframe) {
            "1D" -> if (raw.size > 6) raw.takeLast((raw.size * 0.55f).toInt().coerceAtLeast(5)) else raw
            "1W" -> if (raw.size > 8) raw.takeLast((raw.size * 0.72f).toInt().coerceAtLeast(6)) else raw
            "1M" -> if (raw.size > 10) raw.takeLast((raw.size * 0.85f).toInt().coerceAtLeast(7)) else raw
            else -> raw
        }
    }

    val chartColors = LocalOmniChartColors.current
    val isPositive = (asset.changePercent ?: 0.0) >= 0.0
    val curveColor = if (isPositive) chartColors.bullish else chartColors.bearish
    val useCandles = uiState.chartStyle == MarketChartStyle.PRO && heroCandles.size >= 4
    val minVal = remember(heroCandles, seriesPoints, useCandles) {
        if (useCandles) heroCandles.minOf { it.low } else (seriesPoints.minOrNull() ?: 0.0)
    }
    val maxVal = remember(heroCandles, seriesPoints, useCandles) {
        if (useCandles) heroCandles.maxOf { it.high } else (seriesPoints.maxOrNull() ?: 0.0)
    }
    val midVal = remember(minVal, maxVal) { (minVal + maxVal) * 0.5 }

    GlassCard(
        modifier = Modifier.testTag("home_hero_chart"),
        highlighted = true,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenAsset)
            ) {
                CompanyLogoBadge(asset = asset, size = 30.dp)
                Column {
                    Text(
                        text = asset.name,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${asset.symbol.removePrefix("^")} • ${asset.exchangeOrSource}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryText,
                        maxLines = 1
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MarketSessionBadge(
                    sessionStatus = asset.marketSessionStatus,
                    delayMinutes = asset.dataDelayMinutes
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenAsset)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Details",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.violetAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open full chart",
                        tint = palette.violetAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = formattedPrice,
            style = OmniTypographyTokens.marketPriceHero,
            color = palette.primaryText,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "${MarketFormatters.formatPercentChange(asset.changePercent)} Today",
            style = OmniTypographyTokens.percentChange,
            color = curveColor,
            maxLines = 1,
            softWrap = false
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Timeframe tabs with violet selection highlight
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("1D", "1W", "1M", "3M", "1Y").forEach { tf ->
                val active = selectedTimeframe == tf
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (active) palette.violetAccent else Color.Transparent
                        )
                        .border(
                            width = if (active) 0.8.dp else 0.dp,
                            color = if (active) palette.violetAccent else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelectTimeframe(tf) }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = tf,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) Color.White else palette.secondaryText,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Axis labels + Candlestick or Emerald area preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clickable(onClick = onOpenAsset),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .height(132.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatCompactAxisPrice(maxVal),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.secondaryText
                )
                Text(
                    text = formatCompactAxisPrice(midVal),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.secondaryText
                )
                Text(
                    text = formatCompactAxisPrice(minVal),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.secondaryText
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(136.dp)
            ) {
                val w = size.width
                val h = size.height
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                listOf(0.15f, 0.5f, 0.85f).forEach { ratio ->
                    val y = h * ratio
                    drawLine(
                        color = Color.White.copy(alpha = if (palette.isDark) 0.06f else 0.12f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f,
                        pathEffect = dashEffect
                    )
                }

                if (useCandles) {
                    val span = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
                    val slotW = w / heroCandles.size
                    val bodyW = (slotW * 0.62f).coerceIn(3.dp.toPx(), 11.dp.toPx())
                    val wickW = (bodyW * 0.24f).coerceIn(1.dp.toPx(), 2.dp.toPx())

                    fun toY(v: Double): Float {
                        val norm = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
                        return h * (0.88f - norm * 0.76f)
                    }

                    heroCandles.forEachIndexed { idx, c ->
                        val color = if (c.close >= c.open) chartColors.bullish else chartColors.bearish
                        val cx = idx * slotW + slotW * 0.5f
                        drawLine(
                            color = color,
                            start = Offset(cx, toY(c.high)),
                            end = Offset(cx, toY(c.low)),
                            strokeWidth = wickW,
                            cap = StrokeCap.Round
                        )
                        val oY = toY(c.open)
                        val cY = toY(c.close)
                        val top = min(oY, cY)
                        val bodyH = (max(oY, cY) - top).coerceAtLeast(2.dp.toPx())
                        drawRect(
                            color = color,
                            topLeft = Offset(cx - bodyW * 0.5f, top),
                            size = androidx.compose.ui.geometry.Size(bodyW, bodyH)
                        )
                    }
                } else if (seriesPoints.size >= 2) {
                    val span = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
                    val points = seriesPoints.mapIndexed { index, value ->
                        val x = w * index / (seriesPoints.size - 1)
                        val norm = ((value - minVal) / span).toFloat()
                        val y = h * (0.86f - norm * 0.72f)
                        Offset(x, y)
                    }

                    val line = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 1 until points.size) {
                            val prev = points[i - 1]
                            val curr = points[i]
                            val midX = (prev.x + curr.x) * 0.5f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }

                    val fill = Path().apply {
                        addPath(line)
                        lineTo(points.last().x, h)
                        lineTo(points.first().x, h)
                        close()
                    }

                    drawPath(
                        path = fill,
                        brush = Brush.verticalGradient(
                            listOf(
                                curveColor.copy(alpha = 0.36f),
                                curveColor.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )

                    if (!uiState.reduceAnimations) {
                        drawPath(
                            path = line,
                            color = curveColor.copy(alpha = 0.25f),
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    drawPath(
                        path = line,
                        color = curveColor,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    val lastPt = points.last()
                    if (!uiState.reduceAnimations) {
                        drawCircle(
                            color = curveColor.copy(alpha = 0.28f),
                            radius = 8.dp.toPx(),
                            center = lastPt
                        )
                    }
                    drawCircle(
                        color = curveColor,
                        radius = 4.dp.toPx(),
                        center = lastPt
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Switchable Benchmark Pills with circular flags / logos
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            candidates.forEach { cand ->
                val selected = cand.id == asset.id
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelectAsset(cand) },
                    color = if (selected) {
                        palette.violetAccent
                    } else if (palette.isDark) {
                        Color(0xFF10151B)
                    } else {
                        palette.secondaryBackground
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        0.8.dp,
                        if (selected) palette.violetAccent else palette.subtleBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CompanyLogoBadge(asset = cand, size = 16.dp)
                        Text(
                            text = cand.symbol.removePrefix("^"),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) Color.White else palette.secondaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        modifier = modifier,
        onClick = onClick,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MarketOverviewHeatmapCard(
    tiles: List<MarketAsset>,
    lastUpdatedEpochMs: Long,
    noticeMessage: String?,
    onOpenAsset: (String) -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Market Overview",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.primaryText
            )
            Text(
                text = "Updated ${MarketFormatters.formatTimestamp(lastUpdatedEpochMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondaryText
            )
        }

        if (noticeMessage != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = noticeMessage,
                style = MaterialTheme.typography.bodySmall,
                color = palette.warning
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tiles.forEach { asset ->
                val pct = asset.changePercent ?: 0.0
                val isPositive = pct >= 0.0
                val tileAccent = if (isPositive) palette.positive else palette.negative
                val tileBg = if (palette.isDark) {
                    if (isPositive) Color(0xFF102A1D) else Color(0xFF2B1419)
                } else {
                    tileAccent.copy(alpha = 0.12f)
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenAsset(asset.id) },
                    shape = RoundedCornerShape(10.dp),
                    color = tileBg,
                    border = BorderStroke(0.8.dp, tileAccent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = asset.symbol.removePrefix("^"),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.primaryText,
                            maxLines = 1
                        )
                        Text(
                            text = MarketFormatters.formatPercentChange(asset.changePercent),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = tileAccent,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalMarketTableCard(
    title: String,
    assets: List<MarketAsset>,
    uiState: HomeUiState,
    onOpenAll: () -> Unit,
    onOpenAsset: (String) -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = palette.primaryText
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = palette.secondaryText,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenAll)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        assets.forEachIndexed { idx, asset ->
            val displayResult = MarketFormatters.resolveDisplayPrice(
                rawPrice = asset.currentPrice,
                nativeCurrencyCode = asset.currencyCode,
                convertToPreferred = uiState.convertToPreferredCurrency,
                preferredCurrency = uiState.preferredCurrency,
                fxRatesFromUsd = uiState.fxRatesFromUsd,
                isForexPair = asset.category == MarketCategory.FOREX
            )
            val priceStr = if (asset.dataStatus == MarketDataStatus.UNAVAILABLE && asset.currentPrice <= 0.0) {
                "—"
            } else {
                MarketFormatters.formatPrice(
                    price = displayResult.price,
                    currencyCode = displayResult.currencyCode,
                    isForexPair = asset.category == MarketCategory.FOREX
                )
            }
            val pct = asset.changePercent
            val isPos = (pct ?: 0.0) >= 0.0
            val deltaColor = when {
                pct == null -> palette.secondaryText
                isPos -> palette.positive
                else -> palette.negative
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenAsset(asset.id) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1.3f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompanyLogoBadge(asset = asset, size = 24.dp)
                    Column {
                        Text(
                            text = asset.name,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = asset.symbol.removePrefix("^"),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText,
                            maxLines = 1
                        )
                    }
                }

                Text(
                    text = priceStr,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.primaryText,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.width(76.dp)
                ) {
                    Icon(
                        imageVector = if (isPos) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        tint = deltaColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = MarketFormatters.formatPercentChange(pct),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = deltaColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (idx < assets.lastIndex) {
                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = palette.subtleBorder.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun ExploreMarketCard(
    entry: ExploreMarketEntry,
    uiState: HomeUiState
) {
    val palette = LocalOmniMarketPalette.current
    val lead = entry.leadAsset
    val accent = categoryAccentColor(entry.fallbackCategory)
    val priceText = if (lead != null && !(lead.dataStatus == MarketDataStatus.UNAVAILABLE && lead.currentPrice <= 0.0)) {
        val displayResult = MarketFormatters.resolveDisplayPrice(
            rawPrice = lead.currentPrice,
            nativeCurrencyCode = lead.currencyCode,
            convertToPreferred = uiState.convertToPreferredCurrency,
            preferredCurrency = uiState.preferredCurrency,
            fxRatesFromUsd = uiState.fxRatesFromUsd,
            isForexPair = lead.category == MarketCategory.FOREX
        )
        MarketFormatters.formatPrice(
            price = displayResult.price,
            currencyCode = displayResult.currencyCode,
            isForexPair = lead.category == MarketCategory.FOREX
        )
    } else {
        null
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(entry.testTag),
        onClick = entry.onClick,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (lead != null) {
                    CompanyLogoBadge(asset = lead, size = 38.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryVectorIcon(entry.fallbackCategory, selected = true),
                            contentDescription = entry.title,
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = entry.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (priceText != null && lead != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = priceText,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.primaryText,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    PercentageChangeIndicator(changePercent = lead.changePercent)
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open ${entry.title}",
                    tint = palette.secondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CountryShortcutCard(
    item: CountryShortcutItem,
    onClick: () -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        modifier = Modifier
            .width(152.dp)
            .testTag("country_shortcut_${item.country.code.lowercase()}"),
        onClick = onClick,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                CountryFlagIcon(countryCode = item.country.code, size = 18.dp)
                Text(
                    text = item.country.shortName,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.primaryText,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = palette.violetAccent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = item.country.defaultCurrency,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.violetAccent,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.exchangeLabel,
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        val lead = item.leadIndex
        if (lead != null && !(lead.dataStatus == MarketDataStatus.UNAVAILABLE && lead.currentPrice <= 0.0)) {
            PercentageChangeIndicator(changePercent = lead.changePercent)
        } else {
            Text(
                text = "Tap to explore",
                style = MaterialTheme.typography.labelSmall,
                color = palette.primaryAccent
            )
        }
    }
}

@Composable
private fun NewsPreviewCard(
    articles: List<NewsArticle>,
    onOpenNews: () -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        onClick = onOpenNews,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag("home_news_preview_card")
    ) {
        if (articles.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = OmniIcons.news(false),
                    contentDescription = null,
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Tap to open live global financial news headlines & RSS wires",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
        } else {
            articles.forEachIndexed { idx, article ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${article.sourceName} • ${MarketFormatters.formatRelativeTime(article.publishedAtEpochMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryAccent,
                        maxLines = 1
                    )
                }
                if (idx < articles.lastIndex) {
                    HorizontalDivider(
                        color = palette.subtleBorder,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MoversColumnCard(
    title: String,
    assets: List<MarketAsset>,
    onOpenAsset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = palette.primaryText
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (assets.isEmpty()) {
            Text(
                text = "No change data yet",
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )
        } else {
            assets.forEach { asset ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenAsset(asset.id) }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompanyLogoBadge(asset = asset, size = 24.dp)
                        Column {
                            Text(
                                text = asset.symbol,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = asset.countryName ?: asset.category.shortLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    PercentageChangeIndicator(changePercent = asset.changePercent)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    val palette = LocalOmniMarketPalette.current
    Text(
        text = text,
        style = OmniTypographyTokens.sectionHeading,
        color = palette.primaryText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

private fun formatCompactAxisPrice(value: Double): String = when {
    value >= 1000.0 -> String.format(Locale.US, "%,.0f", value)
    value >= 10.0 -> String.format(Locale.US, "%.2f", value)
    else -> String.format(Locale.US, "%.4f", value)
}
