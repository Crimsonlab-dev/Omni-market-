package com.example.omnimarket.ui.paper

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.omnimarket.core.common.MarketFormatters
import com.example.omnimarket.domain.model.EducationalMutualFund
import com.example.omnimarket.domain.model.MutualFundGuideTopic
import com.example.omnimarket.domain.model.PaperLanguage
import com.example.omnimarket.domain.model.PaperLearningCatalog
import com.example.omnimarket.domain.model.VirtualMutualFundHolding
import com.example.omnimarket.domain.paper.PaperTradingEngine
import com.example.omnimarket.ui.components.GlassCard
import com.example.omnimarket.ui.components.GlassFilterChip
import com.example.omnimarket.ui.components.SmallMetaPill
import com.example.ui.theme.AccentGold
import com.example.ui.theme.LocalOmniMarketPalette
import com.example.ui.theme.OmniTypographyTokens
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MutualFundsSection(
    catalog: List<EducationalMutualFund>,
    holdings: List<VirtualMutualFundHolding>,
    language: PaperLanguage,
    onSelectLanguage: (PaperLanguage) -> Unit,
    onAddSimulation: (EducationalMutualFund, Boolean, Double) -> Unit,
    onRemoveHolding: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    val isHindi = language == PaperLanguage.HINDI

    var monthlySipSlider by remember { mutableFloatStateOf(5000f) }
    var annualRateSlider by remember { mutableFloatStateOf(12.0f) }
    var yearsSlider by remember { mutableFloatStateOf(10f) }
    val sipResult = remember(monthlySipSlider, annualRateSlider, yearsSlider) {
        PaperTradingEngine.simulateSip(
            monthlyInvestmentInr = monthlySipSlider.toDouble(),
            annualReturnPercent = annualRateSlider.toDouble(),
            years = yearsSlider.roundToInt().coerceIn(1, 40)
        )
    }

    var selectedFundId by remember(catalog) { mutableStateOf(catalog.firstOrNull()?.id.orEmpty()) }
    val selectedFund = catalog.firstOrNull { it.id == selectedFundId } ?: catalog.firstOrNull()
    var isSipAllocation by remember { mutableStateOf(true) }
    var simAmountInput by remember { mutableStateOf("5000") }
    var expandedTopicId by remember { mutableStateOf<String?>(PaperLearningCatalog.mutualFundGuides.firstOrNull()?.id) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("paper_mutual_funds_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "mf_edu_banner", contentType = "banner") {
            GlassCard(highlighted = true, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalance,
                        contentDescription = "Educational Mutual Funds",
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHindi) "म्यूचुअल फंड सीखें और SIP डेमो" else "Mutual Funds & SIP Academy",
                            style = OmniTypographyTokens.sectionHeading,
                            color = palette.primaryText
                        )
                        Text(
                            text = if (isHindi) {
                                "शैक्षिक सिमुलेशन — केवल उदाहरण (वास्तविक निवेश या रिटर्न की गारंटी नहीं)"
                            } else {
                                "Educational Demo Only — Illustrative simulation (no real funds or guaranteed returns)"
                            },
                            style = OmniTypographyTokens.secondaryLabel,
                            color = AccentGold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperLanguage.entries.forEach { lang ->
                        GlassFilterChip(
                            label = lang.label,
                            selected = language == lang,
                            accentColor = palette.violetAccent,
                            onClick = { onSelectLanguage(lang) },
                            solidSelectedFill = true
                        )
                    }
                }
            }
        }

        // Interactive SIP Calculator
        item(key = "mf_sip_calc", contentType = "calculator") {
            GlassCard(
                modifier = Modifier.testTag("paper_mf_sip_calculator"),
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) "वर्चुअल SIP कैलकुलेटर" else "Virtual SIP Calculator",
                        style = OmniTypographyTokens.sectionHeading,
                        color = palette.primaryText
                    )
                    SmallMetaPill(label = "Illustrative", color = palette.violetAccent)
                }

                Spacer(modifier = Modifier.height(10.dp))
                SipSliderRow(
                    label = if (isHindi) "मासिक SIP राशि" else "Monthly Virtual SIP",
                    valueLabel = formatMfInr(monthlySipSlider.toDouble()),
                    value = monthlySipSlider,
                    onValueChange = { monthlySipSlider = (it / 500f).roundToInt() * 500f },
                    valueRange = 500f..100_000f,
                    accent = palette.primaryAccent
                )
                SipSliderRow(
                    label = if (isHindi) "अनुमानित वार्षिक दर (उदाहरण)" else "Illustrative Annual Return",
                    valueLabel = "${String.format(Locale.US, "%.1f", annualRateSlider)}%",
                    value = annualRateSlider,
                    onValueChange = { annualRateSlider = (it * 2f).roundToInt() / 2f },
                    valueRange = 4f..20f,
                    accent = palette.violetAccent
                )
                SipSliderRow(
                    label = if (isHindi) "निवेश अवधि (साल)" else "Duration (Years)",
                    valueLabel = "${yearsSlider.roundToInt()} yrs",
                    value = yearsSlider,
                    onValueChange = { yearsSlider = it.roundToInt().toFloat() },
                    valueRange = 1f..30f,
                    accent = palette.positive
                )

                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.glassSurfaceElevated)
                        .border(0.8.dp, palette.subtleBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = if (isHindi) "कुल निवेश" else "Invested",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryText
                                )
                                Text(
                                    text = formatMfInr(sipResult.totalInvestedInr),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.primaryText
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isHindi) "अनुमानित लाभ" else "Est. Gain",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryText
                                )
                                Text(
                                    text = "+${formatMfInr(sipResult.illustrativeGainInr)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.positive
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (isHindi) "अनुमानित मूल्य" else "Illustrative Value",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryText
                                )
                                Text(
                                    text = formatMfInr(sipResult.illustrativeMaturityInr),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.primaryAccent
                                )
                            }
                        }
                        val investedFraction = (sipResult.totalInvestedInr / sipResult.illustrativeMaturityInr.coerceAtLeast(1.0))
                            .toFloat()
                            .coerceIn(0.08f, 0.95f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(palette.positive.copy(alpha = 0.75f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(investedFraction)
                                    .height(8.dp)
                                    .background(palette.primaryAccent)
                            )
                        }
                        Text(
                            text = if (isHindi) {
                                "केवल शैक्षिक गणना — वास्तविक बाजार रिटर्न समय के साथ बदलते हैं।"
                            } else {
                                "Illustrative compounding demo only — real mutual fund returns fluctuate with markets."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText
                        )
                    }
                }
            }
        }

        // Virtual Mutual Fund Simulator
        if (selectedFund != null) {
            item(key = "mf_simulator", contentType = "simulator") {
                GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "डेमो म्यूचुअल फंड चुनें" else "Virtual Mutual Fund Simulator",
                            style = OmniTypographyTokens.sectionHeading,
                            color = palette.primaryText
                        )
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = palette.positive,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        catalog.forEach { fund ->
                            GlassFilterChip(
                                label = if (isHindi) fund.nameHi else fund.nameEn,
                                selected = fund.id == selectedFund.id,
                                accentColor = palette.primaryAccent,
                                onClick = { selectedFundId = fund.id },
                                testTag = "paper_mf_pick_${fund.id}"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = palette.glassSurfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.8.dp, palette.subtleBorder)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isHindi) selectedFund.nameHi else selectedFund.nameEn,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.primaryText,
                                    modifier = Modifier.weight(1f)
                                )
                                SmallMetaPill(
                                    label = "NAV ₹${String.format(Locale.US, "%.2f", selectedFund.navInr)}",
                                    color = palette.primaryAccent
                                )
                            }
                            Text(
                                text = "${if (isHindi) selectedFund.categoryHi else selectedFund.categoryEn} • ${if (isHindi) selectedFund.riskHi else selectedFund.riskEn} • ~${selectedFund.illustrativeAnnualReturnPct}% p.a. (Demo)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText
                            )
                            Text(
                                text = if (isHindi) selectedFund.summaryHi else selectedFund.summaryEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassFilterChip(
                            label = if (isHindi) "मासिक वर्चुअल SIP" else "Monthly Virtual SIP",
                            selected = isSipAllocation,
                            accentColor = palette.violetAccent,
                            onClick = { isSipAllocation = true },
                            solidSelectedFill = true
                        )
                        GlassFilterChip(
                            label = if (isHindi) "एकमुश्त डेमो (Lump-Sum)" else "Virtual Lump-Sum",
                            selected = !isSipAllocation,
                            accentColor = palette.violetAccent,
                            onClick = { isSipAllocation = false },
                            solidSelectedFill = true
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = simAmountInput,
                        onValueChange = { simAmountInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(if (isHindi) "वर्चुअल राशि (₹)" else "Virtual Demo Amount (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("1000" to "₹1,000", "5000" to "₹5,000", "10000" to "₹10,000", "25000" to "₹25,000").forEach { (raw, lbl) ->
                            GlassFilterChip(
                                label = lbl,
                                selected = simAmountInput == raw,
                                accentColor = palette.primaryAccent,
                                onClick = { simAmountInput = raw }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val amt = simAmountInput.toDoubleOrNull() ?: 5000.0
                            onAddSimulation(selectedFund, isSipAllocation, amt)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = Color(0xFF080D19)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("paper_mf_add_button")
                    ) {
                        Text(
                            text = if (isHindi) "वर्चुअल MF पोर्टफोलियो में जोड़ें (Demo)" else "Add Virtual MF Simulation",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Virtual Mutual Fund Holdings
        if (holdings.isNotEmpty()) {
            item(key = "mf_holdings_header", contentType = "section_header") {
                Text(
                    text = if (isHindi) "सिमुलेटेड म्यूचुअल फंड (${holdings.size})" else "Simulated Virtual MF Allocations (${holdings.size})",
                    style = OmniTypographyTokens.sectionHeading,
                    color = palette.primaryText
                )
            }
            items(holdings, key = { it.id }, contentType = { "mf_holding" }) { item ->
                val est1YValue = item.investedInr * (1.0 + item.expectedAnnualReturnPct / 100.0)
                GlassCard(cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SmallMetaPill(label = item.modeLabel, color = palette.violetAccent)
                                SmallMetaPill(label = item.categoryLabel, color = palette.primaryAccent)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.fundName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Invested ${formatMfInr(item.investedInr)} • ${String.format(Locale.US, "%.2f", item.units)} units @ NAV ₹${String.format(Locale.US, "%.2f", item.nav)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText
                            )
                            Text(
                                text = "Illustrative 1Y Projection: ${formatMfInr(est1YValue)} (~${item.expectedAnnualReturnPct}% demo rate)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.positive
                            )
                        }
                        IconButton(
                            onClick = { onRemoveHolding(item.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove simulated fund",
                                tint = palette.negative
                            )
                        }
                    }
                }
            }
        }

        // Bilingual Concept Guides
        item(key = "mf_guides_header", contentType = "section_header") {
            Text(
                text = if (isHindi) "म्यूचुअल फंड गाइड (Beginner Basics)" else "Mutual Fund Basics (5 Guides)",
                style = OmniTypographyTokens.sectionHeading,
                color = palette.primaryText
            )
        }
        items(PaperLearningCatalog.mutualFundGuides, key = { it.id }, contentType = { "mf_guide" }) { topic ->
            MutualFundGuideCard(
                topic = topic,
                isHindi = isHindi,
                expanded = expandedTopicId == topic.id,
                onToggle = {
                    expandedTopicId = if (expandedTopicId == topic.id) null else topic.id
                }
            )
        }
    }
}

@Composable
private fun SipSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color
) {
    val palette = LocalOmniMarketPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.primaryText
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = palette.subtleBorder
            )
        )
    }
}

@Composable
private fun MutualFundGuideCard(
    topic: MutualFundGuideTopic,
    isHindi: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        modifier = Modifier.clickable(onClick = onToggle),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isHindi) topic.titleHi else topic.titleEn,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.primaryText,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse guide" else "Expand guide",
                tint = palette.secondaryText
            )
        }
        if (expanded) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isHindi) topic.bodyHi else topic.bodyEn,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )
        }
    }
}

private fun formatMfInr(amount: Double): String {
    return MarketFormatters.formatPrice(amount, "INR", isForexPair = false)
}
