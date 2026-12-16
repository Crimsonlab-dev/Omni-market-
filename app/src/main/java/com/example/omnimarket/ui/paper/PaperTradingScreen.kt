package com.example.omnimarket.ui.paper

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.DEFAULT_VIRTUAL_CASH_INR
import com.example.omnimarket.domain.model.DEMO_MODE_BANNER_TEXT
import com.example.omnimarket.domain.model.EducationalMutualFund
import com.example.omnimarket.domain.model.MarketCategory
import com.example.omnimarket.domain.model.PaperEquityPoint
import com.example.omnimarket.domain.model.PaperLanguage
import com.example.omnimarket.domain.model.PaperOrder
import com.example.omnimarket.domain.model.PaperOrderSide
import com.example.omnimarket.domain.model.PaperOrderStatus
import com.example.omnimarket.domain.model.PaperOrderType
import com.example.omnimarket.domain.model.PaperPosition
import com.example.omnimarket.domain.model.PaperPracticeTaskId
import com.example.omnimarket.domain.model.PaperTradeRecord
import com.example.omnimarket.domain.paper.PaperTradingEngine
import com.example.omnimarket.ui.components.AssetSearchBar
import com.example.omnimarket.ui.components.CompanyLogoBadge
import com.example.omnimarket.ui.components.EmptyState
import com.example.omnimarket.ui.components.GlassCard
import com.example.omnimarket.ui.components.GlassFilterChip
import com.example.omnimarket.ui.components.MarketChart
import com.example.omnimarket.ui.components.SmallMetaPill
import com.example.omnimarket.ui.components.TradeOverlayLine
import com.example.ui.theme.AccentGold
import com.example.ui.theme.LocalOmniChartColors
import com.example.ui.theme.LocalOmniMarketPalette
import com.example.ui.theme.OmniTypographyTokens
import java.util.Locale

@Composable
fun PaperTradingScreen(
    uiState: PaperTradingUiState,
    onBack: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSelectAsset: (String, Boolean) -> Unit,
    onAssetFilterQueryChange: (String) -> Unit,
    onSelectTimeframe: (com.example.omnimarket.domain.model.ChartTimeframe) -> Unit,
    onSelectChartStyle: (com.example.omnimarket.domain.model.MarketChartStyle) -> Unit,
    onSetOrderSide: (PaperOrderSide) -> Unit,
    onSetOrderType: (PaperOrderType) -> Unit,
    onQuantityChange: (String) -> Unit,
    onTargetPriceChange: (String) -> Unit,
    onStopLossChange: (String) -> Unit,
    onTakeProfitChange: (String) -> Unit,
    onApplySizePreset: (Double) -> Unit,
    onSubmitOrder: () -> Unit,
    onQuickClosePosition: (String) -> Unit,
    onCancelOrder: (String) -> Unit,
    onRefresh: () -> Unit,
    onResetAccount: (Double) -> Unit,
    onUpdateSimConfig: (Double, Double, Double) -> Unit,
    onSelectLanguage: (PaperLanguage) -> Unit,
    onCompleteLesson: (String) -> Unit,
    onCompletePracticeTask: (PaperPracticeTaskId) -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleTradingMode: (Boolean) -> Unit = {},
    onAddVirtualMf: (EducationalMutualFund, Boolean, Double) -> Unit = { _, _, _ -> },
    onRemoveVirtualMf: (String) -> Unit = {}
) {
    val palette = LocalOmniMarketPalette.current
    val chartColors = LocalOmniChartColors.current
    var showConfigDialog by remember { mutableStateOf(false) }
    var activeHelpInfo by remember { mutableStateOf<Pair<String, String>?>(null) }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("paper_trading_screen")
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Mandatory Demo Mode Banner
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("demo_mode_banner"),
            color = AccentGold.copy(alpha = 0.16f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = DEMO_MODE_BANNER_TEXT,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = AccentGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Educational",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentGold.copy(alpha = 0.9f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("paper_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.primaryText
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "OmniTrade Demo",
                    style = OmniTypographyTokens.pageTitle,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Learn Trading with Virtual Money",
                    style = OmniTypographyTokens.secondaryLabel,
                    color = palette.secondaryText
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("paper_refresh_button")
            ) {
                if (uiState.isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = palette.primaryAccent
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = palette.primaryAccent
                    )
                }
            }
            IconButton(
                onClick = { showConfigDialog = true },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("paper_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Simulation settings and virtual balance reset",
                    tint = palette.primaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Beginner vs Advanced Mode Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("paper_mode_toggle"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (uiState.isAdvancedMode) "Mode: Advanced" else "Mode: Beginner",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.primaryText
                )
                IconButton(
                    onClick = {
                        activeHelpInfo = "Beginner vs Advanced Mode" to
                            "Beginner Mode keeps Buy & Sell tickets simple so you can practice shares and P&L calmly. Advanced Mode unlocks Limit orders, Stop-Loss, Take-Profit, Risk-Reward ratio, and spread/slippage controls."
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Explain Beginner vs Advanced Mode",
                        tint = palette.secondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassFilterChip(
                    label = "Beginner",
                    selected = !uiState.isAdvancedMode,
                    accentColor = palette.positive,
                    onClick = { onToggleTradingMode(false) },
                    solidSelectedFill = true,
                    testTag = "paper_mode_beginner"
                )
                GlassFilterChip(
                    label = "Advanced",
                    selected = uiState.isAdvancedMode,
                    accentColor = palette.violetAccent,
                    onClick = { onToggleTradingMode(true) },
                    solidSelectedFill = true,
                    testTag = "paper_mode_advanced"
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 5 Navigation Tabs inside OmniTrade Demo
        val tabLabels = listOf("Portfolio", "Trade", "Orders", "Learn", "Funds")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabLabels.forEachIndexed { idx, label ->
                val selected = uiState.selectedTab == idx
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(idx) }
                        .testTag("paper_tab_${label.lowercase()}"),
                    color = if (selected) palette.primaryAccent.copy(alpha = 0.2f) else palette.glassSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) palette.primaryAccent else palette.subtleBorder
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) palette.primaryText else palette.secondaryText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (uiState.feedbackMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            val bannerColor = if (uiState.isFeedbackError) palette.negative else palette.positive
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("paper_feedback_banner"),
                color = bannerColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.9.dp, bannerColor.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = uiState.feedbackMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissFeedback) {
                        Text("OK", color = bannerColor, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (uiState.selectedTab) {
            0 -> PortfolioOverviewTab(
                uiState = uiState,
                onOpenAssetInTrade = { onSelectAsset(it, true) },
                onQuickClose = onQuickClosePosition,
                onGoToTrade = { onSelectTab(1) },
                onGoToLearn = { onSelectTab(3) },
                onShowHelp = { title, desc -> activeHelpInfo = title to desc }
            )
            1 -> DemoTradeTab(
                uiState = uiState,
                chartColors = chartColors,
                onSelectAsset = { onSelectAsset(it, false) },
                onAssetFilterQueryChange = onAssetFilterQueryChange,
                onSelectTimeframe = onSelectTimeframe,
                onSelectChartStyle = onSelectChartStyle,
                onSetOrderSide = onSetOrderSide,
                onSetOrderType = onSetOrderType,
                onQuantityChange = onQuantityChange,
                onTargetPriceChange = onTargetPriceChange,
                onStopLossChange = onStopLossChange,
                onTakeProfitChange = onTakeProfitChange,
                onApplySizePreset = onApplySizePreset,
                onSubmitOrder = onSubmitOrder,
                onEnableAdvancedMode = { onToggleTradingMode(true) },
                onShowHelp = { title, desc -> activeHelpInfo = title to desc }
            )
            2 -> OrdersAndHistoryTab(
                orders = uiState.dashboard.orders,
                trades = uiState.dashboard.trades,
                onCancelOrder = onCancelOrder,
                onOpenAsset = { onSelectAsset(it, true) }
            )
            3 -> LearnTradingScreen(
                lessons = uiState.dashboard.lessons,
                practiceTasks = uiState.dashboard.practiceTasks,
                language = uiState.dashboard.account.preferredLanguage,
                onSelectLanguage = onSelectLanguage,
                onCompleteLesson = onCompleteLesson,
                onCompletePracticeTask = onCompletePracticeTask,
                onGoToTradeTab = { onSelectTab(1) },
                onGoToHistoryTab = { onSelectTab(2) }
            )
            else -> MutualFundsSection(
                catalog = uiState.mutualFundCatalog,
                holdings = uiState.mutualFundHoldings,
                language = uiState.dashboard.account.preferredLanguage,
                onSelectLanguage = onSelectLanguage,
                onAddSimulation = onAddVirtualMf,
                onRemoveHolding = onRemoveVirtualMf
            )
        }
    }

    if (showConfigDialog) {
        SimulationSettingsDialog(
            initialCashInr = uiState.dashboard.account.initialCashInr,
            feePercent = uiState.dashboard.account.feePercent,
            spreadBps = uiState.dashboard.account.spreadBps,
            slippageBps = uiState.dashboard.account.slippageBps,
            onDismiss = { showConfigDialog = false },
            onSaveCosts = { fee, spread, slip ->
                onUpdateSimConfig(fee, spread, slip)
                showConfigDialog = false
            },
            onConfirmReset = { newCash ->
                onResetAccount(newCash)
                showConfigDialog = false
            }
        )
    }

    val helpInfo = activeHelpInfo
    if (helpInfo != null) {
        AlertDialog(
            onDismissRequest = { activeHelpInfo = null },
            containerColor = palette.secondaryBackground,
            title = {
                Text(
                    text = helpInfo.first,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.primaryText
                )
            },
            text = {
                Text(
                    text = helpInfo.second,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = { activeHelpInfo = null }) {
                    Text("Got it", color = palette.primaryAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun PortfolioOverviewTab(
    uiState: PaperTradingUiState,
    onOpenAssetInTrade: (String) -> Unit,
    onQuickClose: (String) -> Unit,
    onGoToTrade: () -> Unit,
    onGoToLearn: () -> Unit,
    onShowHelp: (String, String) -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    val dash = uiState.dashboard
    val totalPnlColor = if (dash.totalPnlInr >= 0.0) palette.positive else palette.negative
    val todayPnlColor = if (dash.todayPnlInr >= 0.0) palette.positive else palette.negative

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "paper_equity_hero", contentType = "hero") {
            GlassCard(highlighted = true, cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Total Virtual Equity",
                    style = OmniTypographyTokens.secondaryLabel,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatInr(dash.totalEquityInr),
                    style = OmniTypographyTokens.marketPriceHero,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${if (dash.totalPnlInr >= 0.0) "+" else ""}${formatInr(dash.totalPnlInr)} (${MarketFormatters.formatPercentChange(dash.totalPnlPercent)}) overall",
                        style = OmniTypographyTokens.percentChange,
                        color = totalPnlColor
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(todayPnlColor.copy(alpha = 0.14f))
                            .clickable {
                                onShowHelp(
                                    "Today's Virtual P&L",
                                    "Measures how much your open demo holdings and any closed trades changed in virtual value today compared to the previous session close."
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("paper_today_pnl")
                    ) {
                        Text(
                            text = "Today ${if (dash.todayPnlInr >= 0.0) "+" else ""}${formatInr(dash.todayPnlInr)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = todayPnlColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = palette.subtleBorder)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    EquityStatColumn("Virtual Cash", formatInr(dash.account.virtualCashInr), palette.primaryAccent)
                    EquityStatColumn("Holdings", formatInr(dash.portfolioMarketValueInr), palette.primaryText)
                    EquityStatColumn(
                        "Unrealized",
                        "${if (dash.unrealizedPnlInr >= 0) "+" else ""}${formatInr(dash.unrealizedPnlInr)}",
                        if (dash.unrealizedPnlInr >= 0) palette.positive else palette.negative
                    )
                    EquityStatColumn(
                        "Realized",
                        "${if (dash.account.realizedPnlInr >= 0) "+" else ""}${formatInr(dash.account.realizedPnlInr)}",
                        if (dash.account.realizedPnlInr >= 0) palette.positive else palette.negative
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onGoToTrade,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = Color(0xFF080D19)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("paper_go_to_trade_btn")
                    ) {
                        Text("Open Demo Trade", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onGoToLearn,
                        border = BorderStroke(1.dp, palette.violetAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("paper_go_to_learn_btn")
                    ) {
                        Text("10 Lessons", color = palette.violetAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (dash.equityCurve.size >= 2) {
            item(key = "paper_equity_curve", contentType = "equity_curve") {
                EquityCurveCard(points = dash.equityCurve)
            }
        }

        item(key = "paper_positions_header", contentType = "section_header") {
            Text(
                text = "Open Positions (${dash.positions.size})",
                style = OmniTypographyTokens.sectionHeading,
                color = palette.primaryText
            )
        }

        if (dash.positions.isEmpty()) {
            item(key = "paper_positions_empty", contentType = "empty") {
                EmptyState(
                    icon = Icons.Rounded.School,
                    title = "No Open Demo Positions",
                    subtitle = "Switch to the Trade tab to place your first virtual Buy order using ₹1,00,000 demo cash.",
                    actionLabel = "Place First Demo Buy",
                    onAction = onGoToTrade
                )
            }
        } else {
            items(dash.positions, key = { it.assetId }, contentType = { "position" }) { position ->
                PositionCard(
                    position = position,
                    onChartTrade = { onOpenAssetInTrade(position.assetId) },
                    onQuickClose = { onQuickClose(position.assetId) }
                )
            }
        }
    }
}

@Composable
private fun EquityStatColumn(label: String, value: String, valueColor: Color) {
    val palette = LocalOmniMarketPalette.current
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondaryText
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun EquityCurveCard(points: List<PaperEquityPoint>) {
    val palette = LocalOmniMarketPalette.current
    val isGain = (points.lastOrNull()?.equityInr ?: 0.0) >= (points.firstOrNull()?.equityInr ?: 0.0)
    val curveColor = if (isGain) palette.positive else palette.negative

    GlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Virtual Equity Curve",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.primaryText
            )
            SmallMetaPill(
                label = "${points.size - 1} steps",
                color = curveColor
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .testTag("paper_equity_curve_canvas")
        ) {
            val minEq = points.minOf { it.equityInr }
            val maxEq = points.maxOf { it.equityInr }
            val span = (maxEq - minEq).takeIf { it > 0.0 } ?: (maxEq * 0.05).coerceAtLeast(1.0)
            val coords = points.mapIndexed { idx, pt ->
                val x = (idx.toFloat() / (points.size - 1).coerceAtLeast(1)) * size.width
                val norm = ((pt.equityInr - minEq) / span).toFloat().coerceIn(0f, 1f)
                val y = size.height * (0.88f - norm * 0.76f)
                Offset(x, y)
            }
            val line = Path().apply {
                coords.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
            }
            val fill = Path().apply {
                addPath(line)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(listOf(curveColor.copy(alpha = 0.28f), Color.Transparent))
            )
            drawPath(
                path = line,
                color = curveColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(color = curveColor, radius = 4.dp.toPx(), center = coords.last())
        }
    }
}

@Composable
private fun PositionCard(
    position: PaperPosition,
    onChartTrade: () -> Unit,
    onQuickClose: () -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    val pnlColor = if (position.unrealizedPnlInr >= 0.0) palette.positive else palette.negative
    GlassCard(
        modifier = Modifier.testTag("paper_position_${position.assetId}"),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${position.symbol.removePrefix("^")} • ${formatQty(position.quantity)} units",
                    style = OmniTypographyTokens.stockSymbol,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${position.name} • Avg ${MarketFormatters.formatPrice(position.avgEntryNative, position.currencyCode, position.category == MarketCategory.FOREX)}",
                    style = OmniTypographyTokens.companyName,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatInr(position.marketValueInr),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = palette.primaryText
                )
                Text(
                    text = "${if (position.unrealizedPnlInr >= 0) "+" else ""}${formatInr(position.unrealizedPnlInr)} (${MarketFormatters.formatPercentChange(position.unrealizedPnlPercent)})",
                    style = OmniTypographyTokens.percentChange,
                    color = pnlColor
                )
            }
        }
        if (position.stopLossNative != null || position.takeProfitNative != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                position.stopLossNative?.let {
                    SmallMetaPill("SL ${MarketFormatters.formatPrice(it, position.currencyCode)}", palette.negative)
                }
                position.takeProfitNative?.let {
                    SmallMetaPill("TP ${MarketFormatters.formatPrice(it, position.currencyCode)}", palette.positive)
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onChartTrade,
                border = BorderStroke(1.dp, palette.primaryAccent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Chart / Manage", color = palette.primaryAccent)
            }
            Button(
                onClick = onQuickClose,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.negative.copy(alpha = 0.2f),
                    contentColor = palette.negative
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("paper_close_position_${position.assetId}")
            ) {
                Text("Sell All (Demo)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DemoTradeTab(
    uiState: PaperTradingUiState,
    chartColors: com.example.ui.theme.OmniChartColors,
    onSelectAsset: (String) -> Unit,
    onAssetFilterQueryChange: (String) -> Unit,
    onSelectTimeframe: (com.example.omnimarket.domain.model.ChartTimeframe) -> Unit,
    onSelectChartStyle: (com.example.omnimarket.domain.model.MarketChartStyle) -> Unit,
    onSetOrderSide: (PaperOrderSide) -> Unit,
    onSetOrderType: (PaperOrderType) -> Unit,
    onQuantityChange: (String) -> Unit,
    onTargetPriceChange: (String) -> Unit,
    onStopLossChange: (String) -> Unit,
    onTakeProfitChange: (String) -> Unit,
    onApplySizePreset: (Double) -> Unit,
    onSubmitOrder: () -> Unit,
    onEnableAdvancedMode: () -> Unit,
    onShowHelp: (String, String) -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    val asset = uiState.selectedAsset
    val position = asset?.let { a -> uiState.dashboard.positions.firstOrNull { it.assetId == a.id } }
    val pendingAssetOrders = remember(uiState.dashboard.orders, asset?.id) {
        uiState.dashboard.orders.filter {
            it.assetId == asset?.id && it.status == PaperOrderStatus.PENDING
        }
    }
    val latestSellTrade = remember(uiState.dashboard.trades, asset?.id) {
        uiState.dashboard.trades.firstOrNull {
            it.assetId == asset?.id && it.side == PaperOrderSide.SELL
        }
    }

    val overlays = remember(position, pendingAssetOrders, latestSellTrade, palette, chartColors) {
        buildList {
            position?.let { pos ->
                add(TradeOverlayLine("ENTRY", pos.avgEntryNative, palette.primaryAccent))
                pos.stopLossNative?.let { add(TradeOverlayLine("SL", it, chartColors.bearish)) }
                pos.takeProfitNative?.let { add(TradeOverlayLine("TP", it, chartColors.bullish)) }
            }
            pendingAssetOrders.forEach { ord ->
                ord.limitOrStopPriceNative?.let { p ->
                    val label = when (ord.orderType) {
                        PaperOrderType.STOP_LOSS -> "SL"
                        PaperOrderType.TAKE_PROFIT -> "TP"
                        PaperOrderType.LIMIT -> "LIMIT"
                        PaperOrderType.MARKET -> "ORD"
                    }
                    val color = when (ord.orderType) {
                        PaperOrderType.STOP_LOSS -> chartColors.bearish
                        PaperOrderType.TAKE_PROFIT -> chartColors.bullish
                        else -> AccentGold
                    }
                    add(TradeOverlayLine(label, p, color))
                }
            }
            latestSellTrade?.let { sell ->
                add(TradeOverlayLine("EXIT", sell.executionPriceNative, palette.violetAccent))
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "paper_asset_picker", contentType = "picker") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AssetSearchBar(
                    query = uiState.assetFilterQuery,
                    onQueryChange = onAssetFilterQueryChange,
                    placeholder = "Filter symbol (NIFTY, AAPL, BTC, GOLD...)",
                    testTag = "paper_asset_search"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    uiState.filteredAssets.take(15).forEach { cand ->
                        val selected = cand.id == asset?.id
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectAsset(cand.id) }
                                .testTag("paper_pick_${cand.id}"),
                            color = if (selected) palette.primaryAccent.copy(alpha = 0.2f) else palette.glassSurface,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (selected) palette.primaryAccent else palette.subtleBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CompanyLogoBadge(asset = cand, size = 18.dp)
                                Text(
                                    text = cand.symbol.removePrefix("^"),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) palette.primaryText else palette.secondaryText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        if (asset != null) {
            item(key = "paper_demo_chart", contentType = "chart") {
                MarketChart(
                    points = uiState.chartResult.points,
                    currencyCode = asset.currencyCode,
                    isForexPair = asset.category == MarketCategory.FOREX,
                    supportedTimeframes = asset.supportedTimeframes,
                    selectedTimeframe = uiState.selectedTimeframe,
                    onSelectTimeframe = onSelectTimeframe,
                    isLoading = uiState.isLoadingChart,
                    dataStatus = uiState.chartResult.dataStatus,
                    errorMessage = uiState.chartResult.errorMessage,
                    candles = uiState.chartResult.candles,
                    marketSessionStatus = asset.marketSessionStatus,
                    exchangeTimezone = asset.exchangeTimezone,
                    dataDelayMinutes = asset.dataDelayMinutes,
                    chartStyle = uiState.chartStyle,
                    onSelectChartStyle = onSelectChartStyle,
                    highQuality = uiState.highQualityCharts,
                    tradeOverlays = overlays
                )
            }

            item(key = "paper_order_ticket", contentType = "order_ticket") {
                val fx = PaperTradingEngine.fxToInr(asset.currencyCode, uiState.fxRatesFromUsd)
                val qtyNum = uiState.quantityInput.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                val refPrice = if (uiState.orderType == PaperOrderType.MARKET) {
                    PaperTradingEngine.computeExecutionPriceNative(
                        quotedPriceNative = asset.currentPrice,
                        side = uiState.orderSide,
                        spreadBps = uiState.dashboard.account.spreadBps,
                        slippageBps = uiState.dashboard.account.slippageBps
                    )
                } else {
                    uiState.targetPriceInput.toDoubleOrNull()?.takeIf { it > 0.0 } ?: asset.currentPrice
                }
                val estGrossInr = qtyNum * refPrice * fx
                val estFeeInr = estGrossInr * (uiState.dashboard.account.feePercent / 100.0)
                val estTotalInr = if (uiState.orderSide == PaperOrderSide.BUY) estGrossInr + estFeeInr else (estGrossInr - estFeeInr).coerceAtLeast(0.0)

                GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${asset.symbol.removePrefix("^")} • ${asset.name}",
                                style = OmniTypographyTokens.sectionHeading,
                                color = palette.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Quote: ${MarketFormatters.formatPrice(asset.currentPrice, asset.currencyCode, asset.category == MarketCategory.FOREX)} • Cash: ${formatInr(uiState.dashboard.account.virtualCashInr)}",
                                style = OmniTypographyTokens.secondaryLabel,
                                color = palette.secondaryText
                            )
                        }
                        if (position != null) {
                            SmallMetaPill("Held ${formatQty(position.quantity)}", palette.primaryAccent)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Buy vs Sell Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaperOrderSide.entries.forEach { side ->
                            val selected = uiState.orderSide == side
                            val accent = if (side == PaperOrderSide.BUY) palette.positive else palette.negative
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSetOrderSide(side) }
                                    .testTag("paper_side_${side.name.lowercase()}"),
                                color = if (selected) accent.copy(alpha = 0.22f) else palette.glassSurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selected) accent else palette.subtleBorder)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = side.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) accent else palette.secondaryText
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (uiState.isAdvancedMode) {
                        // Order Type Chips (Advanced Mode)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PaperOrderType.entries.forEach { type ->
                                GlassFilterChip(
                                    label = type.label,
                                    selected = uiState.orderType == type,
                                    accentColor = palette.violetAccent,
                                    onClick = { onSetOrderType(type) },
                                    solidSelectedFill = true,
                                    testTag = "paper_type_${type.name.lowercase()}"
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    } else {
                        Text(
                            text = "Beginner Market Ticket — Buy or sell at live virtual market price.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    OutlinedTextField(
                        value = uiState.quantityInput,
                        onValueChange = onQuantityChange,
                        label = { Text("Quantity (Units / Shares)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("paper_quantity_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("1" to "1", "5" to "5", "10" to "10").forEach { (label, valStr) ->
                            GlassFilterChip(
                                label = label,
                                selected = uiState.quantityInput == valStr,
                                accentColor = palette.primaryAccent,
                                onClick = { onQuantityChange(valStr) }
                            )
                        }
                        GlassFilterChip(
                            label = if (uiState.orderSide == PaperOrderSide.BUY) "10% Cash" else "50% Held",
                            selected = false,
                            accentColor = palette.violetAccent,
                            onClick = { onApplySizePreset(if (uiState.orderSide == PaperOrderSide.BUY) 0.10 else 0.50) }
                        )
                        GlassFilterChip(
                            label = if (uiState.orderSide == PaperOrderSide.BUY) "25% Cash" else "100% Held",
                            selected = false,
                            accentColor = palette.violetAccent,
                            onClick = { onApplySizePreset(if (uiState.orderSide == PaperOrderSide.BUY) 0.25 else 1.0) }
                        )
                    }

                    if (uiState.isAdvancedMode && uiState.orderType != PaperOrderType.MARKET) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = uiState.targetPriceInput,
                            onValueChange = onTargetPriceChange,
                            label = { Text("${uiState.orderType.label} Trigger Price (${asset.currencyCode})") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("paper_target_price_input")
                        )
                    }

                    if (uiState.isAdvancedMode && uiState.orderSide == PaperOrderSide.BUY) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = uiState.stopLossInput,
                                onValueChange = onStopLossChange,
                                label = { Text("Stop-Loss (${asset.currencyCode})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("paper_sl_input")
                            )
                            OutlinedTextField(
                                value = uiState.takeProfitInput,
                                onValueChange = onTakeProfitChange,
                                label = { Text("Take-Profit (${asset.currencyCode})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("paper_tp_input")
                            )
                        }
                        val slNum = uiState.stopLossInput.toDoubleOrNull()?.takeIf { it > 0.0 && it < refPrice }
                        val tpNum = uiState.takeProfitInput.toDoubleOrNull()?.takeIf { it > refPrice }
                        if (slNum != null && tpNum != null) {
                            val rrRatio = (tpNum - refPrice) / (refPrice - slNum).coerceAtLeast(1e-6)
                            Spacer(modifier = Modifier.height(6.dp))
                            SmallMetaPill(
                                label = "Risk : Reward = 1 : ${String.format(Locale.US, "%.2f", rrRatio)}",
                                color = if (rrRatio >= 1.5) palette.positive else palette.warning
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.glassSurfaceElevated)
                            .border(0.8.dp, palette.subtleBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable {
                                        onShowHelp(
                                            "Simulated Trading Fee",
                                            "In real markets, exchanges and brokers charge small fees on each trade. OmniTrade simulates this so your practice reflects realistic costs."
                                        )
                                    }
                                ) {
                                    Text(
                                        "Simulated Est. Fee (${uiState.dashboard.account.feePercent}%)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.secondaryText
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = "Explain simulated fee",
                                        tint = palette.secondaryText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(formatInr(estFeeInr), style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = palette.primaryText)
                            }
                            if (uiState.isAdvancedMode) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Spread / Slippage", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                                    Text("${uiState.dashboard.account.spreadBps.toInt()} + ${uiState.dashboard.account.slippageBps.toInt()} bps", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Est. Virtual Total", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = palette.primaryText)
                                Text(formatInr(estTotalInr), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = palette.primaryAccent)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onSubmitOrder,
                        enabled = !uiState.isSubmitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.orderSide == PaperOrderSide.BUY) palette.positive else palette.negative,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("paper_submit_order_button")
                    ) {
                        Text(
                            text = if (uiState.orderSide == PaperOrderSide.BUY) "Place Demo Buy Order" else "Place Demo Sell Order",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!uiState.isAdvancedMode) {
                        TextButton(
                            onClick = onEnableAdvancedMode,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = "Switch to Advanced Mode for Limit & Stop-Loss",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.violetAccent
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = "Virtual Money Only — Zero real funds or brokerage connections.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun OrdersAndHistoryTab(
    orders: List<PaperOrder>,
    trades: List<PaperTradeRecord>,
    onCancelOrder: (String) -> Unit,
    onOpenAsset: (String) -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    val pending = remember(orders) { orders.filter { it.status == PaperOrderStatus.PENDING } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "pending_header", contentType = "section_header") {
            Text(
                text = "Pending Limit / SL / TP Orders (${pending.size})",
                style = OmniTypographyTokens.sectionHeading,
                color = palette.primaryText
            )
        }
        if (pending.isEmpty()) {
            item(key = "pending_empty", contentType = "text") {
                Text(
                    text = "No pending orders waiting for price triggers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
        } else {
            items(pending, key = { "pend_${it.id}" }, contentType = { "order" }) { order ->
                GlassCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${order.side.label} ${order.orderType.label} • ${order.symbol.removePrefix("^")}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.primaryText
                            )
                            Text(
                                text = "Qty ${formatQty(order.quantity)} @ ${order.limitOrStopPriceNative?.let { MarketFormatters.formatPrice(it, order.currencyCode) } ?: "Market"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText
                            )
                        }
                        OutlinedButton(
                            onClick = { onCancelOrder(order.id) },
                            border = BorderStroke(1.dp, palette.negative),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("paper_cancel_order_${order.id}")
                        ) {
                            Text("Cancel", color = palette.negative)
                        }
                    }
                }
            }
        }

        item(key = "trades_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Simulated Trade History (${trades.size})",
                style = OmniTypographyTokens.sectionHeading,
                color = palette.primaryText
            )
        }
        if (trades.isEmpty()) {
            item(key = "trades_empty", contentType = "empty") {
                EmptyState(
                    icon = Icons.Rounded.School,
                    title = "No Executed Demo Trades Yet",
                    subtitle = "Your executed Buy and Sell fills, fee breakdowns, and realized P&L will appear here."
                )
            }
        } else {
            items(trades, key = { "trd_${it.id}" }, contentType = { "trade" }) { trade ->
                val isBuy = trade.side == PaperOrderSide.BUY
                GlassCard(
                    modifier = Modifier.clickable { onOpenAsset(trade.assetId) },
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SmallMetaPill(
                                    label = if (isBuy) "BUY" else "SELL",
                                    color = if (isBuy) palette.positive else palette.negative
                                )
                                SmallMetaPill(label = trade.orderType.label, color = palette.primaryAccent)
                                if (trade.isLosingTrade) {
                                    SmallMetaPill(label = "REVIEW LOSS", color = palette.warning)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${trade.symbol.removePrefix("^")} • ${formatQty(trade.quantity)} @ ${MarketFormatters.formatPrice(trade.executionPriceNative, trade.currencyCode)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.primaryText
                            )
                            Text(
                                text = "Fee: ${formatInr(trade.feeInr)} • ${MarketFormatters.formatTimestamp(trade.executedAtEpochMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatInr(trade.netInr),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                                color = palette.primaryText
                            )
                            trade.realizedPnlInr?.let { pnl ->
                                Text(
                                    text = "${if (pnl >= 0) "+" else ""}${formatInr(pnl)}",
                                    style = OmniTypographyTokens.percentChange,
                                    color = if (pnl >= 0) palette.positive else palette.negative
                                )
                            }
                        }
                    }
                    if (trade.isLosingTrade) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Learning tip: Check whether a tighter Stop-Loss or waiting for support confirmation could have lowered this loss.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warning
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulationSettingsDialog(
    initialCashInr: Double,
    feePercent: Double,
    spreadBps: Double,
    slippageBps: Double,
    onDismiss: () -> Unit,
    onSaveCosts: (Double, Double, Double) -> Unit,
    onConfirmReset: (Double) -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    var feeStr by remember { mutableStateOf(feePercent.toString()) }
    var spreadStr by remember { mutableStateOf(spreadBps.toInt().toString()) }
    var slippageStr by remember { mutableStateOf(slippageBps.toInt().toString()) }
    var resetCashStr by remember { mutableStateOf(initialCashInr.toLong().toString()) }
    var armedReset by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.secondaryBackground,
        title = {
            Text("Demo Simulation & Reset", color = palette.primaryText, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Adjust simulated fees, spread & slippage, or reset your virtual ₹ balance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
                OutlinedTextField(
                    value = feeStr,
                    onValueChange = { feeStr = it },
                    label = { Text("Simulated Fee (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = spreadStr,
                        onValueChange = { spreadStr = it },
                        label = { Text("Spread (bps)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = slippageStr,
                        onValueChange = { slippageStr = it },
                        label = { Text("Slippage (bps)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = palette.subtleBorder)
                Text(
                    text = "Reset Virtual Cash (INR)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.primaryText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(50_000L to "₹50k", 100_000L to "₹1L", 500_000L to "₹5L").forEach { (amt, label) ->
                        GlassFilterChip(
                            label = label,
                            selected = resetCashStr.toLongOrNull() == amt,
                            accentColor = palette.primaryAccent,
                            onClick = { resetCashStr = amt.toString() }
                        )
                    }
                }
                OutlinedTextField(
                    value = resetCashStr,
                    onValueChange = { resetCashStr = it.filter(Char::isDigit) },
                    label = { Text("Starting Virtual Cash (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                if (armedReset) {
                    Text(
                        text = "Tap Confirm Reset again to clear all open demo positions, orders, and trade history.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.negative
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (!armedReset) {
                            armedReset = true
                        } else {
                            val amt = resetCashStr.toDoubleOrNull()?.coerceAtLeast(1_000.0) ?: DEFAULT_VIRTUAL_CASH_INR
                            onConfirmReset(amt)
                        }
                    },
                    border = BorderStroke(1.dp, palette.negative),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paper_reset_balance_button")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = palette.negative, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (armedReset) "Confirm Reset Virtual Account" else "Reset Virtual Balance",
                        color = palette.negative,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val f = feeStr.toDoubleOrNull() ?: feePercent
                    val sp = spreadStr.toDoubleOrNull() ?: spreadBps
                    val sl = slippageStr.toDoubleOrNull() ?: slippageBps
                    onSaveCosts(f, sp, sl)
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent, contentColor = Color(0xFF080D19))
            ) {
                Text("Save Costs", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.secondaryText)
            }
        }
    )
}

private fun formatInr(amount: Double): String {
    return MarketFormatters.formatPrice(amount, "INR", isForexPair = false)
}

private fun formatQty(q: Double): String {
    return if (kotlin.math.abs(q - q.toLong()) < 1e-4) {
        q.toLong().toString()
    } else {
        String.format(Locale.US, "%.4f", q).trimEnd('0').trimEnd('.')
    }
}
