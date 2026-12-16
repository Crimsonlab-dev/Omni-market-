package com.example.omnimarket.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.omnimarket.di.OmniMarketContainer
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.ui.ai.OmniAiScreen
import com.example.omnimarket.ui.ai.OmniAiViewModel
import com.example.omnimarket.ui.assetdetails.AssetDetailsScreen
import com.example.omnimarket.ui.assetdetails.AssetDetailsViewModel
import com.example.omnimarket.ui.components.OmniIcons
import com.example.omnimarket.ui.components.OmniMarketBackground
import com.example.omnimarket.ui.converter.CurrencyConverterScreen
import com.example.omnimarket.ui.converter.CurrencyConverterViewModel
import com.example.omnimarket.ui.discover.DiscoverScreen
import com.example.omnimarket.ui.discover.DiscoverViewModel
import com.example.omnimarket.ui.home.HomeScreen
import com.example.omnimarket.ui.home.HomeViewModel
import com.example.omnimarket.ui.markets.MarketsScreen
import com.example.omnimarket.ui.markets.MarketsViewModel
import com.example.omnimarket.ui.news.NewsReaderScreen
import com.example.omnimarket.ui.news.NewsReaderViewModel
import com.example.omnimarket.ui.news.NewsScreen
import com.example.omnimarket.ui.news.NewsViewModel
import com.example.omnimarket.ui.paper.PaperTradingScreen
import com.example.omnimarket.ui.paper.PaperTradingViewModel
import com.example.omnimarket.ui.settings.SettingsScreen
import com.example.omnimarket.ui.settings.SettingsViewModel
import com.example.omnimarket.ui.watchlist.WatchlistScreen
import com.example.omnimarket.ui.watchlist.WatchlistViewModel
import com.example.ui.theme.LocalOmniMarketPalette
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class MarketsRoute(
    val categoryName: String? = null,
    val countryCode: String? = null
)

@Serializable
data object WatchlistRoute

@Serializable
data object DiscoverRoute

@Serializable
data object SettingsRoute

@Serializable
data class AssetDetailsRoute(val assetId: String)

@Serializable
data class NewsRoute(val ticker: String? = null)

@Serializable
data class NewsReaderRoute(val articleId: String)

@Serializable
data object CurrencyConverterRoute

@Serializable
data class OmniAiRoute(val initialPrompt: String? = null)

@Serializable
data class OmniTradeDemoRoute(
    val initialAssetId: String? = null,
    val initialTab: Int = 0
)

private data class TopLevelDestination(
    val label: String,
    val iconProvider: (Boolean) -> ImageVector,
    val route: Any,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination("Home", OmniIcons::home, HomeRoute, "nav_home"),
    TopLevelDestination("Markets", OmniIcons::markets, MarketsRoute(), "nav_markets"),
    TopLevelDestination("Discover", OmniIcons::discover, DiscoverRoute, "nav_discover"),
    TopLevelDestination("Watchlist", OmniIcons::watchlist, WatchlistRoute, "nav_watchlist"),
    TopLevelDestination("Settings", OmniIcons::settings, SettingsRoute, "nav_settings")
)

@Composable
fun OmniMarketAppScaffold(
    container: OmniMarketContainer,
    navController: NavHostController = rememberNavController()
) {
    val palette = LocalOmniMarketPalette.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isSubScreen = currentDestination?.hasRoute<AssetDetailsRoute>() == true ||
        currentDestination?.hasRoute<NewsRoute>() == true ||
        currentDestination?.hasRoute<NewsReaderRoute>() == true ||
        currentDestination?.hasRoute<CurrencyConverterRoute>() == true ||
        currentDestination?.hasRoute<OmniAiRoute>() == true ||
        currentDestination?.hasRoute<OmniTradeDemoRoute>() == true

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun isRouteSelected(route: Any): Boolean {
        return when (route) {
            is HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
            is MarketsRoute -> currentDestination?.hasRoute<MarketsRoute>() == true
            is WatchlistRoute -> currentDestination?.hasRoute<WatchlistRoute>() == true
            is DiscoverRoute -> currentDestination?.hasRoute<DiscoverRoute>() == true
            is SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
            else -> false
        }
    }

    OmniMarketBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useNavRail && !isSubScreen) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(
                                thickness = 0.8.dp,
                                color = palette.subtleBorder
                            )
                            NavigationBar(
                                containerColor = when {
                                    palette.isDark && palette.isAmoled -> Color(0xFF030509)
                                    palette.isDark -> Color(0xFF080D18)
                                    else -> palette.glassSurfaceElevated
                                },
                                contentColor = palette.primaryText,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                topLevelDestinations.forEach { dest ->
                                    val selected = isRouteSelected(dest.route)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        modifier = Modifier.testTag(dest.testTag),
                                        icon = {
                                            Icon(
                                                imageVector = dest.iconProvider(selected),
                                                contentDescription = dest.label,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Clip,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                )
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = palette.primaryAccent,
                                            selectedTextColor = palette.primaryAccent,
                                            indicatorColor = palette.violetAccent.copy(alpha = 0.22f),
                                            unselectedIconColor = palette.secondaryText,
                                            unselectedTextColor = palette.secondaryText
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail && !isSubScreen) {
                        NavigationRail(
                            containerColor = palette.glassSurfaceElevated,
                            contentColor = palette.primaryText,
                            modifier = Modifier
                                .background(palette.glassSurfaceElevated)
                                .windowInsetsPadding(WindowInsets.statusBars)
                        ) {
                            topLevelDestinations.forEach { dest ->
                                val selected = isRouteSelected(dest.route)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    modifier = Modifier.testTag(dest.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = dest.iconProvider(selected),
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = palette.primaryAccent,
                                        selectedTextColor = palette.primaryAccent,
                                        unselectedIconColor = palette.secondaryText,
                                        unselectedTextColor = palette.secondaryText,
                                        indicatorColor = palette.primaryAccent.copy(alpha = 0.18f)
                                    )
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .let { mod ->
                                if (isSubScreen) {
                                    mod.windowInsetsPadding(WindowInsets.navigationBars).imePadding()
                                } else {
                                    mod
                                }
                            },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute,
                            enterTransition = { fadeIn(animationSpec = tween(180)) },
                            exitTransition = { fadeOut(animationSpec = tween(140)) },
                            popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                            popExitTransition = { fadeOut(animationSpec = tween(140)) },
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp)
                        ) {
                            composable<HomeRoute> {
                                val vm: HomeViewModel = viewModel(
                                    factory = HomeViewModel.Factory(
                                        container.marketDataRepository,
                                        container.userPreferencesRepository
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                HomeScreen(
                                    uiState = uiState,
                                    onRefresh = vm::refresh,
                                    onOpenSearch = { navigateTopLevel(DiscoverRoute) },
                                    onOpenNews = { navController.navigate(NewsRoute()) },
                                    onOpenConverter = { navController.navigate(CurrencyConverterRoute) },
                                    onOpenOmniAi = { navController.navigate(OmniAiRoute()) },
                                    onOpenPaperTrading = { navController.navigate(OmniTradeDemoRoute()) },
                                    onOpenCategory = { cat ->
                                        navController.navigate(MarketsRoute(categoryName = cat.name)) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenCountry = { country ->
                                        navController.navigate(
                                            MarketsRoute(
                                                categoryName = MarketCategory.STOCKS.name,
                                                countryCode = country.code
                                            )
                                        ) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenAsset = { assetId ->
                                        navController.navigate(AssetDetailsRoute(assetId))
                                    },
                                    onToggleWatchlist = vm::toggleWatchlist,
                                    onSetSectionVisible = vm::setSectionVisible,
                                    onResetDashboardLayout = vm::resetDashboardLayout
                                )
                            }

                            composable<MarketsRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<MarketsRoute>()
                                val initialCategory = route.categoryName?.let {
                                    runCatching { MarketCategory.valueOf(it) }.getOrNull()
                                }
                                val vm: MarketsViewModel = viewModel(
                                    key = "markets_${route.categoryName ?: "default"}_${route.countryCode ?: "all"}",
                                    factory = MarketsViewModel.Factory(
                                        repository = container.marketDataRepository,
                                        preferencesRepository = container.userPreferencesRepository,
                                        initialCategory = initialCategory,
                                        initialCountryCode = route.countryCode
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                MarketsScreen(
                                    uiState = uiState,
                                    onSelectCategory = vm::selectCategory,
                                    onSelectCountry = vm::selectCountry,
                                    onSelectExchange = vm::selectExchange,
                                    onSelectStockSubFilter = vm::selectStockSubFilter,
                                    onSearchQueryChange = vm::updateSearchQuery,
                                    onLookupStockSymbol = vm::lookupStockSymbol,
                                    onSelectSuggestion = vm::selectSuggestion,
                                    onSelectRecentSearch = vm::selectRecentSearch,
                                    onClearRecentSearches = vm::clearRecentSearches,
                                    onLoadMoreStocks = vm::loadMoreStocks,
                                    onSelectMetalUnit = vm::selectMetalUnit,
                                    onRefreshCategory = vm::refreshCurrentCategory,
                                    onOpenAsset = { assetId ->
                                        navController.navigate(AssetDetailsRoute(assetId))
                                    },
                                    onToggleWatchlist = vm::toggleWatchlist
                                )
                            }

                            composable<WatchlistRoute> {
                                val vm: WatchlistViewModel = viewModel(
                                    factory = WatchlistViewModel.Factory(
                                        container.marketDataRepository,
                                        container.userPreferencesRepository
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                WatchlistScreen(
                                    uiState = uiState,
                                    onMoveUp = vm::moveUp,
                                    onMoveDown = vm::moveDown,
                                    onRemove = vm::remove,
                                    onOpenAsset = { assetId ->
                                        navController.navigate(AssetDetailsRoute(assetId))
                                    },
                                    onBrowseMarkets = { navigateTopLevel(DiscoverRoute) },
                                    onRefresh = vm::refresh
                                )
                            }

                            composable<DiscoverRoute> {
                                val vm: DiscoverViewModel = viewModel(
                                    factory = DiscoverViewModel.Factory(
                                        container.marketDataRepository,
                                        container.userPreferencesRepository
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                DiscoverScreen(
                                    uiState = uiState,
                                    onSearchQueryChange = vm::updateSearchQuery,
                                    onSelectCategory = vm::selectCategory,
                                    onSelectCountry = vm::selectCountry,
                                    onSelectExchange = vm::selectExchange,
                                    onToggleIndicesOnly = vm::toggleIndicesOnly,
                                    onSubmitSearch = vm::submitDirectorySearch,
                                    onSelectSuggestion = vm::selectSuggestion,
                                    onSelectRecentSearch = vm::selectRecentSearch,
                                    onClearRecentSearches = vm::clearRecentSearches,
                                    onLoadMoreResults = vm::loadMoreSearchResults,
                                    onOpenNews = { navController.navigate(NewsRoute()) },
                                    onOpenConverter = { navController.navigate(CurrencyConverterRoute) },
                                    onOpenOmniAi = { navController.navigate(OmniAiRoute()) },
                                    onOpenPaperTrading = { navController.navigate(OmniTradeDemoRoute()) },
                                    onOpenAsset = { assetId ->
                                        navController.navigate(AssetDetailsRoute(assetId))
                                    },
                                    onToggleWatchlist = vm::toggleWatchlist
                                )
                            }

                            composable<SettingsRoute> {
                                val vm: SettingsViewModel = viewModel(
                                    factory = SettingsViewModel.Factory(
                                        preferencesRepository = container.userPreferencesRepository,
                                        marketRepository = container.marketDataRepository,
                                        credentialsStore = container.aiCredentialsStore,
                                        aiAssistant = container.omniAiAssistant
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                SettingsScreen(
                                    uiState = uiState,
                                    onSetDarkTheme = vm::setDarkTheme,
                                    onSetPreferredCurrency = vm::setPreferredCurrency,
                                    onSetConvertToPreferredCurrency = vm::setConvertToPreferredCurrency,
                                    onSetDefaultCategory = vm::setDefaultCategory,
                                    onSetRefreshInterval = vm::setRefreshInterval,
                                    onSetNotificationsEnabled = vm::setNotificationsEnabled,
                                    onClearCache = vm::clearCachedData,
                                    onDismissCacheMessage = vm::dismissCacheMessage,
                                    onSetThemeMode = vm::setThemeMode,
                                    onSetChartStyle = vm::setChartStyle,
                                    onSetChartColorPreset = vm::setChartColorPreset,
                                    onSetFontScale = vm::setFontScale,
                                    onSetCompactLayout = vm::setCompactLayout,
                                    onSetDefaultCountryAndExchange = vm::setDefaultCountryAndExchange,
                                    onSetTickerEnabled = vm::setTickerEnabled,
                                    onSetTickerSpeed = vm::setTickerSpeed,
                                    onSetTickerShowPrice = vm::setTickerShowPrice,
                                    onSetTickerShowPercent = vm::setTickerShowPercent,
                                    onToggleTickerCategory = vm::toggleTickerCategory,
                                    onSelectAiProvider = vm::selectAiProvider,
                                    onSelectAiModel = vm::selectAiModel,
                                    onUpdateCustomEndpoint = vm::updateCustomEndpoint,
                                    onUpdateApiKeyInput = vm::updateApiKeyInput,
                                    onSetAiStreamingEnabled = vm::setAiStreamingEnabled,
                                    onSetAiResponseLength = vm::setAiResponseLength,
                                    onSetAiTemperature = vm::setAiTemperature,
                                    onSetAiPerformanceMode = vm::setAiPerformanceMode,
                                    onSaveAiConfiguration = vm::saveAiConfiguration,
                                    onClearAiCredentials = vm::clearAiCredentials,
                                    onFetchAiModels = vm::fetchAiModels,
                                    onTestAiConnection = vm::testAiConnection,
                                    onSetPreferredNewsCategory = vm::setPreferredNewsCategory,
                                    onSetNewsThumbnailsEnabled = vm::setNewsThumbnailsEnabled,
                                    onSetInAppNewsReaderEnabled = vm::setInAppNewsReaderEnabled,
                                    onSetBreakingNewsAlertsEnabled = vm::setBreakingNewsAlertsEnabled,
                                    onSetReduceAnimations = vm::setReduceAnimations,
                                    onSetDataSaverMode = vm::setDataSaverMode,
                                    onSetChartRenderQuality = vm::setChartRenderQuality
                                )
                            }

                            composable<AssetDetailsRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<AssetDetailsRoute>()
                                val vm: AssetDetailsViewModel = viewModel(
                                    key = "details_${route.assetId}",
                                    factory = AssetDetailsViewModel.Factory(
                                        route.assetId,
                                        container.marketDataRepository,
                                        container.userPreferencesRepository
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                AssetDetailsScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onSelectTimeframe = vm::selectTimeframe,
                                    onSelectMetalUnit = vm::selectMetalUnit,
                                    onToggleWatchlist = vm::toggleWatchlist,
                                    onRefresh = vm::refreshAsset,
                                    onOpenRelatedNews = { ticker ->
                                        navController.navigate(NewsRoute(ticker = ticker))
                                    },
                                    onAskOmniAi = { prompt ->
                                        navController.navigate(OmniAiRoute(initialPrompt = prompt))
                                    },
                                    onPracticeInDemo = { assetId ->
                                        navController.navigate(OmniTradeDemoRoute(initialAssetId = assetId, initialTab = 1))
                                    }
                                )
                            }

                            composable<NewsRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<NewsRoute>()
                                val vm: NewsViewModel = viewModel(
                                    key = "news_${route.ticker ?: "global"}",
                                    factory = NewsViewModel.Factory(
                                        repository = container.marketDataRepository,
                                        initialTicker = route.ticker,
                                        preferencesRepository = container.userPreferencesRepository
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                NewsScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onSelectCategory = vm::selectCategory,
                                    onSearchQueryChange = vm::updateSearchQuery,
                                    onApplyTickerFilter = vm::applyTickerFilter,
                                    onRefresh = vm::refresh,
                                    onOpenArticleInApp = { article ->
                                        navController.navigate(NewsReaderRoute(article.id))
                                    },
                                    onToggleBookmarkFilter = vm::toggleBookmarkFilter,
                                    onToggleBookmark = vm::toggleBookmark,
                                    onSelectVideoSubFilter = vm::selectVideoSubFilter,
                                    onClearFilters = vm::clearAllFilters
                                )
                            }

                            composable<NewsReaderRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<NewsReaderRoute>()
                                val vm: NewsReaderViewModel = viewModel(
                                    key = "news_reader_${route.articleId}",
                                    factory = NewsReaderViewModel.Factory(
                                        articleId = route.articleId,
                                        repository = container.marketDataRepository
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                NewsReaderScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onToggleBookmark = vm::toggleBookmark
                                )
                            }

                            composable<CurrencyConverterRoute> {
                                val vm: CurrencyConverterViewModel = viewModel(
                                    factory = CurrencyConverterViewModel.Factory(
                                        container.marketDataRepository
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                CurrencyConverterScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onAmountChange = vm::updateAmount,
                                    onSelectFromCurrency = vm::selectFromCurrency,
                                    onSelectToCurrency = vm::selectToCurrency,
                                    onSwapCurrencies = vm::swapCurrencies,
                                    onClearAmount = vm::clearAmount,
                                    onSaveConversion = vm::saveCurrentConversion,
                                    onClearHistory = vm::clearHistory,
                                    onRefreshRates = vm::refreshRates
                                )
                            }

                            composable<OmniAiRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<OmniAiRoute>()
                                val vm: OmniAiViewModel = viewModel(
                                    key = "ai_${route.initialPrompt ?: "default"}",
                                    factory = OmniAiViewModel.Factory(
                                        aiAssistant = container.omniAiAssistant,
                                        repository = container.marketDataRepository,
                                        initialPrompt = route.initialPrompt,
                                        preferencesRepository = container.userPreferencesRepository
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                OmniAiScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onInputChange = vm::updateInput,
                                    onSendPrompt = vm::sendCurrentPrompt,
                                    onSendSuggestedPrompt = vm::sendSuggestedPrompt,
                                    onRetryLastPrompt = vm::retryLastFailedPrompt,
                                    onCancelGeneration = vm::cancelGeneration,
                                    onClearConversation = vm::clearConversation,
                                    onRegenerateLast = vm::regenerateLastResponse,
                                    onOpenAiSettings = { navigateTopLevel(SettingsRoute) }
                                )
                            }

                            composable<OmniTradeDemoRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<OmniTradeDemoRoute>()
                                val vm: PaperTradingViewModel = viewModel(
                                    key = "paper_${route.initialAssetId ?: "default"}_${route.initialTab}",
                                    factory = PaperTradingViewModel.Factory(
                                        paperRepository = container.paperTradingRepository,
                                        marketRepository = container.marketDataRepository,
                                        preferencesRepository = container.userPreferencesRepository,
                                        initialAssetId = route.initialAssetId,
                                        initialTab = route.initialTab
                                    )
                                )
                                val uiState by vm.uiState.collectAsStateWithLifecycle()
                                PaperTradingScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onSelectTab = vm::selectTab,
                                    onSelectAsset = vm::selectAsset,
                                    onAssetFilterQueryChange = vm::updateAssetFilterQuery,
                                    onSelectTimeframe = vm::selectTimeframe,
                                    onSelectChartStyle = vm::setChartStyle,
                                    onSetOrderSide = vm::setOrderSide,
                                    onSetOrderType = vm::setOrderType,
                                    onQuantityChange = vm::updateQuantityInput,
                                    onTargetPriceChange = vm::updateTargetPriceInput,
                                    onStopLossChange = vm::updateStopLossInput,
                                    onTakeProfitChange = vm::updateTakeProfitInput,
                                    onApplySizePreset = vm::applyCashPercentagePreset,
                                    onSubmitOrder = vm::submitOrder,
                                    onQuickClosePosition = vm::quickClosePosition,
                                    onCancelOrder = vm::cancelOrder,
                                    onRefresh = vm::refreshMarketAndEvaluate,
                                    onResetAccount = vm::resetAccount,
                                    onUpdateSimConfig = vm::updateSimulationConfig,
                                    onSelectLanguage = vm::setLearningLanguage,
                                    onCompleteLesson = vm::markLessonCompleted,
                                    onCompletePracticeTask = vm::markPracticeTaskCompleted,
                                    onDismissFeedback = vm::dismissFeedback,
                                    onToggleTradingMode = vm::setTradingMode,
                                    onAddVirtualMf = vm::addVirtualMutualFundSimulation,
                                    onRemoveVirtualMf = vm::removeVirtualMutualFundHolding
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
