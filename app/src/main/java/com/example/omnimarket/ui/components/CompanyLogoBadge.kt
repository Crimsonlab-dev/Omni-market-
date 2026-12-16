package com.example.omnimarket.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.omnimarket.domain.model.MarketAsset
import com.example.omnimarket.domain.model.MarketCategory
import com.example.ui.theme.AccentGold
import com.example.ui.theme.AccentSilver
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOmniMarketPalette
import java.net.URLEncoder
import java.util.Locale

/**
 * Resolves real company, cryptocurrency, index, forex, metal, and circular country flag icons
 * without requiring paid API keys, with deterministic offline-safe fallbacks.
 */
object AssetLogoResolver {

    @DrawableRes
    fun flagDrawableForCountryOrCurrency(code: String?): Int? {
        return when (code?.trim()?.uppercase(Locale.US)) {
            "IN", "INR" -> R.drawable.flag_in
            "US", "USD" -> R.drawable.flag_us
            "JP", "JPY" -> R.drawable.flag_jp
            "GB", "UK", "GBP" -> R.drawable.flag_gb
            "DE" -> R.drawable.flag_de
            "FR" -> R.drawable.flag_fr
            "EU", "EUR" -> R.drawable.flag_eu
            "CN", "CNY" -> R.drawable.flag_cn
            "HK", "HKD" -> R.drawable.flag_hk
            "KR", "KRW" -> R.drawable.flag_kr
            "AU", "AUD" -> R.drawable.flag_au
            "CA", "CAD" -> R.drawable.flag_ca
            "SG", "SGD" -> R.drawable.flag_sg
            "CH", "CHF" -> R.drawable.flag_ch
            else -> null
        }
    }

    private val tickerToDomain: Map<String, String> = mapOf(
        // USA Tech & Mega-Cap
        "AAPL" to "apple.com",
        "MSFT" to "microsoft.com",
        "NVDA" to "nvidia.com",
        "GOOGL" to "google.com",
        "GOOG" to "google.com",
        "AMZN" to "amazon.com",
        "META" to "meta.com",
        "TSLA" to "tesla.com",
        "NFLX" to "netflix.com",
        "AMD" to "amd.com",
        "INTC" to "intel.com",
        "ORCL" to "oracle.com",
        "ADBE" to "adobe.com",
        "CRM" to "salesforce.com",
        "AVGO" to "broadcom.com",
        "CSCO" to "cisco.com",
        "QCOM" to "qualcomm.com",
        "IBM" to "ibm.com",
        "UBER" to "uber.com",
        "ABNB" to "airbnb.com",
        "SPOT" to "spotify.com",
        "PYPL" to "paypal.com",
        "SQ" to "block.xyz",
        "SHOP" to "shopify.com",
        "PLTR" to "palantir.com",
        "SNOW" to "snowflake.com",
        "JPM" to "jpmorganchase.com",
        "BAC" to "bankofamerica.com",
        "GS" to "goldmansachs.com",
        "V" to "visa.com",
        "MA" to "mastercard.com",
        "WMT" to "walmart.com",
        "DIS" to "disney.com",
        "KO" to "coca-cola.com",
        "PEP" to "pepsico.com",
        "NKE" to "nike.com",
        "MCD" to "mcdonalds.com",
        "SBUX" to "starbucks.com",
        "BA" to "boeing.com",
        "PFE" to "pfizer.com",
        "JNJ" to "jnj.com",
        "XOM" to "exxonmobil.com",
        "BRK-B" to "berkshirehathaway.com",
        "TSM" to "tsmc.com",
        // India (NSE / BSE)
        "RELIANCE" to "ril.com",
        "TCS" to "tcs.com",
        "HDFCBANK" to "hdfcbank.com",
        "INFY" to "infosys.com",
        "ICICIBANK" to "icicibank.com",
        "SBIN" to "sbi.co.in",
        "BHARTIARTL" to "airtel.in",
        "ITC" to "itcportal.com",
        "LT" to "larsentoubro.com",
        "WIPRO" to "wipro.com",
        "HCLTECH" to "hcltech.com",
        "TATAMOTORS" to "tatamotors.com",
        "TATASTEEL" to "tatasteel.com",
        "MARUTI" to "marutisuzuki.com",
        "ASIANPAINT" to "asianpaints.com",
        "SUNPHARMA" to "sunpharma.com",
        "AXISBANK" to "axisbank.com",
        "KOTAKBANK" to "kotak.com",
        "ADANIENT" to "adani.com",
        "ZOMATO" to "zomato.com",
        "BAJFINANCE" to "bajajfinserv.in",
        // Japan
        "7203" to "toyota-global.com",
        "6758" to "sony.com",
        "9984" to "softbank.jp",
        "7974" to "nintendo.com",
        "6861" to "keyence.com",
        "8306" to "mufg.jp",
        "9432" to "group.ntt",
        // China & Hong Kong
        "600519" to "moutaichina.com",
        "300750" to "catl.com",
        "0700" to "tencent.com",
        "9988" to "alibabagroup.com",
        "BABA" to "alibabagroup.com",
        "3690" to "meituan.com",
        "1810" to "mi.com",
        "1211" to "byd.com",
        "JD" to "jd.com",
        // South Korea
        "005930" to "samsung.com",
        "000660" to "skhynix.com",
        "005380" to "hyundai.com",
        "035420" to "navercorp.com",
        "035720" to "kakaocorp.com",
        // United Kingdom
        "SHEL" to "shell.com",
        "AZN" to "astrazeneca.com",
        "HSBA" to "hsbc.com",
        "BP" to "bp.com",
        "ULVR" to "unilever.com",
        "GSK" to "gsk.com",
        "RIO" to "riotinto.com",
        "BARC" to "barclays.co.uk",
        // Germany
        "SAP" to "sap.com",
        "SIE" to "siemens.com",
        "ALV" to "allianz.com",
        "VOW3" to "volkswagen-group.com",
        "BMW" to "bmwgroup.com",
        "MBG" to "group.mercedes-benz.com",
        "ADS" to "adidas-group.com",
        "DTE" to "telekom.com",
        // France
        "MC" to "lvmh.com",
        "TTE" to "totalenergies.com",
        "OR" to "loreal.com",
        "AIR" to "airbus.com",
        "SAN" to "sanofi.com",
        "BNP" to "group.bnpparibas",
        // Canada
        "RY" to "rbc.com",
        "TD" to "td.com",
        "ENB" to "enbridge.com",
        "CNQ" to "cnrl.com",
        // Australia
        "BHP" to "bhp.com",
        "CBA" to "commbank.com.au",
        "CSL" to "csl.com",
        "NAB" to "nab.com.au",
        // Singapore
        "D05" to "dbs.com",
        "Z74" to "singtel.com",
        "O39" to "ocbc.com",
        "U11" to "uobgroup.com"
    )

    fun candidateUrlsForAsset(asset: MarketAsset): List<String> {
        if (asset.isIndex) return emptyList()
        return when (asset.category) {
            MarketCategory.CRYPTO -> {
                val sym = asset.symbol.lowercase(Locale.US).trim()
                listOf("https://assets.coincap.io/assets/icons/$sym@2x.png")
            }
            MarketCategory.STOCKS -> {
                val rawSymbol = asset.symbol.trim().uppercase(Locale.US)
                val baseTicker = rawSymbol.substringBefore('.')
                val encodedSymbol = runCatching { URLEncoder.encode(rawSymbol, "UTF-8") }.getOrDefault(rawSymbol)
                val domain = tickerToDomain[rawSymbol] ?: tickerToDomain[baseTicker]

                buildList {
                    if (domain != null) {
                        add("https://www.google.com/s2/favicons?domain=$domain&sz=128")
                    }
                    add("https://assets.parqet.com/logos/symbol/$encodedSymbol?format=png")
                    if (!rawSymbol.contains('.')) {
                        add("https://financialmodelingprep.com/image-stock/$baseTicker.png")
                    }
                }
            }
            MarketCategory.FOREX, MarketCategory.GOLD, MarketCategory.SILVER -> emptyList()
        }
    }

    fun currencyGlyph(code: String): String = when (code.uppercase(Locale.US)) {
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "JPY" -> "¥"
        "KRW" -> "₩"
        "INR" -> "₹"
        "CNY" -> "¥"
        "HKD" -> "H$"
        "AUD" -> "A$"
        "CAD" -> "C$"
        "SGD" -> "S$"
        "CHF" -> "Fr"
        else -> code.take(2)
    }
}

@Composable
fun CountryFlagIcon(
    countryCode: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    val palette = LocalOmniMarketPalette.current
    val flagRes = remember(countryCode) {
        AssetLogoResolver.flagDrawableForCountryOrCurrency(countryCode)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.glassSurfaceElevated)
            .border(0.8.dp, palette.subtleBorder.copy(alpha = 0.85f), CircleShape)
            .let { mod ->
                if (!countryCode.isNullOrBlank()) mod.testTag("flag_icon_${countryCode.lowercase(Locale.US)}") else mod
            },
        contentAlignment = Alignment.Center
    ) {
        if (flagRes != null) {
            Image(
                painter = painterResource(id = flagRes),
                contentDescription = contentDescription ?: "$countryCode flag",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Public,
                contentDescription = contentDescription ?: "Global market",
                tint = palette.secondaryText,
                modifier = Modifier.size(size * 0.68f)
            )
        }
    }
}

@Composable
fun CompanyLogoBadge(
    asset: MarketAsset,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    showCountryFlagOverlay: Boolean = true
) {
    val palette = LocalOmniMarketPalette.current

    when {
        asset.category == MarketCategory.FOREX && asset.symbol.contains("/") -> {
            val parts = asset.symbol.split("/")
            val baseCode = parts.getOrNull(0).orEmpty()
            val quoteCode = parts.getOrNull(1).orEmpty()
            val baseFlag = AssetLogoResolver.flagDrawableForCountryOrCurrency(baseCode)
            val quoteFlag = AssetLogoResolver.flagDrawableForCountryOrCurrency(quoteCode)

            Box(
                modifier = modifier.size(width = size + 10.dp, height = size),
                contentAlignment = Alignment.CenterStart
            ) {
                if (baseFlag != null) {
                    CountryFlagIcon(
                        countryCode = baseCode,
                        size = size * 0.76f,
                        contentDescription = "$baseCode flag"
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(size * 0.76f)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.dp, palette.subtleBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = AssetLogoResolver.currencyGlyph(baseCode),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = (size.value * 0.34f).sp
                            ),
                            color = Color(0xFF0A1024),
                            maxLines = 1
                        )
                    }
                }

                Box(modifier = Modifier.offset(x = size * 0.42f)) {
                    if (quoteFlag != null) {
                        CountryFlagIcon(
                            countryCode = quoteCode,
                            size = size * 0.76f,
                            contentDescription = "$quoteCode flag",
                            modifier = Modifier.border(1.5.dp, palette.background, CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(size * 0.76f)
                                .clip(CircleShape)
                                .background(palette.violetAccent)
                                .border(1.5.dp, palette.background, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = AssetLogoResolver.currencyGlyph(quoteCode),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = (size.value * 0.34f).sp
                                ),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        asset.category == MarketCategory.GOLD || asset.category == MarketCategory.SILVER -> {
            val isGold = asset.category == MarketCategory.GOLD
            val metalBrush = remember(isGold) {
                if (isGold) {
                    Brush.linearGradient(listOf(Color(0xFFFFDF6B), AccentGold, Color(0xFFB45309)))
                } else {
                    Brush.linearGradient(listOf(Color(0xFFF8FAFC), AccentSilver, Color(0xFF64748B)))
                }
            }
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(metalBrush)
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isGold) "Au" else "Ag",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = Color(0xFF0A0F1F),
                    maxLines = 1
                )
            }
        }

        asset.isIndex -> {
            CountryFlagIcon(
                countryCode = asset.countryCode,
                size = size,
                contentDescription = "${asset.countryName ?: asset.name} index flag",
                modifier = modifier
            )
        }

        else -> {
            val candidateUrls = remember(asset.id, asset.symbol) {
                AssetLogoResolver.candidateUrlsForAsset(asset)
            }
            var urlIndex by remember(asset.id) { mutableIntStateOf(0) }
            val currentUrl = candidateUrls.getOrNull(urlIndex)
            val isCrypto = asset.category == MarketCategory.CRYPTO
            val containerColor = if (isCrypto) {
                palette.glassSurfaceElevated
            } else {
                Color.White
            }

            Box(
                modifier = modifier.size(size),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                        .background(containerColor)
                        .border(
                            width = 0.9.dp,
                            color = if (isCrypto) palette.subtleBorder else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentUrl != null) {
                        val context = LocalContext.current
                        val request = remember(currentUrl, context) {
                            ImageRequest.Builder(context)
                                .data(currentUrl)
                                .crossfade(true)
                                .build()
                        }
                        SubcomposeAsyncImage(
                            model = request,
                            contentDescription = "${asset.name} logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(if (isCrypto) size * 0.86f else size * 0.68f)
                                .clip(CircleShape),
                            loading = {
                                MonogramLogoText(
                                    symbol = asset.symbol,
                                    tint = if (isCrypto) palette.primaryText else Color(0xFF0A1024)
                                )
                            },
                            error = {
                                if (urlIndex + 1 < candidateUrls.size) {
                                    urlIndex++
                                }
                                MonogramLogoText(
                                    symbol = asset.symbol,
                                    tint = if (isCrypto) palette.primaryText else Color(0xFF0A1024)
                                )
                            }
                        )
                    } else {
                        MonogramLogoText(
                            symbol = asset.symbol,
                            tint = if (isCrypto) palette.primaryText else Color(0xFF0A1024)
                        )
                    }
                }

                if (showCountryFlagOverlay &&
                    asset.category == MarketCategory.STOCKS &&
                    !asset.countryCode.isNullOrBlank() &&
                    size >= 28.dp
                ) {
                    val miniSize = (size * 0.40f).coerceIn(13.dp, 18.dp)
                    CountryFlagIcon(
                        countryCode = asset.countryCode,
                        size = miniSize,
                        contentDescription = "${asset.countryName} flag",
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp)
                            .border(1.2.dp, palette.background, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun MonogramLogoText(
    symbol: String,
    tint: Color
) {
    val clean = symbol.substringBefore('.').removePrefix("^").take(3)
    Text(
        text = clean,
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp
        ),
        color = tint,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.padding(2.dp)
    )
}
