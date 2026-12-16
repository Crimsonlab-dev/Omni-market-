package com.example.omnimarket.domain.model

import kotlinx.serialization.Serializable

const val DEFAULT_VIRTUAL_CASH_INR = 100_000.0
const val DEMO_MODE_BANNER_TEXT = "DEMO MODE — Virtual Money Only"
const val DEFAULT_PAPER_FEE_PERCENT = 0.05
const val DEFAULT_PAPER_SPREAD_BPS = 5.0
const val DEFAULT_PAPER_SLIPPAGE_BPS = 3.0

enum class PaperOrderSide(val label: String) {
    BUY("Buy (Demo)"),
    SELL("Sell (Demo)")
}

enum class PaperOrderType(val label: String) {
    MARKET("Market"),
    LIMIT("Limit"),
    STOP_LOSS("Stop-Loss"),
    TAKE_PROFIT("Take-Profit")
}

enum class PaperOrderStatus(val label: String) {
    PENDING("Pending"),
    FILLED("Filled"),
    CANCELLED("Cancelled"),
    REJECTED("Rejected")
}

enum class PaperLanguage(val label: String) {
    ENGLISH("English"),
    HINDI("हिंदी")
}

enum class PaperPracticeTaskId(
    val orderNumber: Int,
    val titleEn: String,
    val titleHi: String,
    val descriptionEn: String,
    val descriptionHi: String
) {
    FIRST_BUY(
        orderNumber = 1,
        titleEn = "First demo buy",
        titleHi = "पहली डेमो खरीदारी",
        descriptionEn = "Place a Market or Limit demo Buy order using your ₹1,00,000 virtual cash balance.",
        descriptionHi = "अपने ₹1,00,000 वर्चुअल बैलेंस से पहला डेमो बाय ऑर्डर पूरा करें।"
    ),
    FIRST_SELL(
        orderNumber = 2,
        titleEn = "First demo sell",
        titleHi = "पहली डेमो बिक्री",
        descriptionEn = "Sell part or all of an open demo position to see realized profit or loss.",
        descriptionHi = "रियलाइज़्ड प्रॉफिट या लॉस देखने के लिए किसी ओपन डेमो पोजीशन को बेचें।"
    ),
    READ_CANDLESTICK(
        orderNumber = 3,
        titleEn = "Read a candlestick",
        titleHi = "कैंडलस्टिक चार्ट समझें",
        descriptionEn = "Open the candlestick chart lesson or inspect OHLC bars on the Demo Chart and complete its check.",
        descriptionHi = "डेमो चार्ट पर Open, High, Low, Close कैंडल बार देखें और क्विक चेक पूरा करें।"
    ),
    SET_STOP_LOSS(
        orderNumber = 4,
        titleEn = "Set a stop-loss",
        titleHi = "स्टॉप-लॉस सेट करें",
        descriptionEn = "Attach a Stop-Loss level on a demo buy or place a Stop-Loss order to cap downside risk.",
        descriptionHi = "नुकसान सीमित रखने के लिए डेमो ट्रेड पर स्टॉप-लॉस कीमत सेट करें।"
    ),
    UNDERSTAND_FEES(
        orderNumber = 5,
        titleEn = "Understand trading fees",
        titleHi = "ट्रेडिंग शुल्क और स्प्रेड समझें",
        descriptionEn = "Execute a simulated trade and inspect how fee %, spread, and slippage shift your break-even cost.",
        descriptionHi = "देखें कि शुल्क %, स्प्रेड और स्लिपेज आपकी कुल ट्रेड लागत पर कैसे असर डालते हैं।"
    ),
    REVIEW_LOSS(
        orderNumber = 6,
        titleEn = "Review a losing trade",
        titleHi = "नुकसान वाले ट्रेड की समीक्षा करें",
        descriptionEn = "Inspect your trade history or close an unfavorable demo trade to practice calm risk review.",
        descriptionHi = "गलतियों से सीखने के लिए ट्रेड हिस्ट्री में किसी लॉस या क्लोज़्ड ट्रेड की समीक्षा करें।"
    ),
    MANAGE_RISK(
        orderNumber = 7,
        titleEn = "Manage portfolio risk",
        titleHi = "पोर्टफोलियो रिस्क मैनेज करें",
        descriptionEn = "Keep at least 30% virtual cash reserve while holding a position protected with Stop-Loss or Take-Profit.",
        descriptionHi = "स्टॉप-लॉस या टेक-प्रॉफिट के साथ पोजीशन रखते हुए कम से कम 30% वर्चुअल कैश सुरक्षित रखें।"
    )
}

data class PaperAccount(
    val virtualCashInr: Double = DEFAULT_VIRTUAL_CASH_INR,
    val initialCashInr: Double = DEFAULT_VIRTUAL_CASH_INR,
    val realizedPnlInr: Double = 0.0,
    val feePercent: Double = DEFAULT_PAPER_FEE_PERCENT,
    val spreadBps: Double = DEFAULT_PAPER_SPREAD_BPS,
    val slippageBps: Double = DEFAULT_PAPER_SLIPPAGE_BPS,
    val preferredLanguage: PaperLanguage = PaperLanguage.ENGLISH,
    val resetCount: Int = 0,
    val updatedAtEpochMs: Long = 0L
)

data class PaperPosition(
    val assetId: String,
    val symbol: String,
    val name: String,
    val category: MarketCategory,
    val currencyCode: String,
    val quantity: Double,
    val avgEntryNative: Double,
    val avgEntryInr: Double,
    val stopLossNative: Double? = null,
    val takeProfitNative: Double? = null,
    val currentPriceNative: Double = avgEntryNative,
    val currentPriceInr: Double = avgEntryInr,
    val marketValueInr: Double = avgEntryInr * quantity,
    val unrealizedPnlInr: Double = 0.0,
    val unrealizedPnlPercent: Double = 0.0,
    val todayPnlInr: Double = 0.0,
    val updatedAtEpochMs: Long = 0L
)

data class PaperOrder(
    val id: String,
    val assetId: String,
    val symbol: String,
    val name: String,
    val currencyCode: String,
    val side: PaperOrderSide,
    val orderType: PaperOrderType,
    val status: PaperOrderStatus,
    val quantity: Double,
    val limitOrStopPriceNative: Double? = null,
    val stopLossNative: Double? = null,
    val takeProfitNative: Double? = null,
    val executedPriceNative: Double? = null,
    val executedPriceInr: Double? = null,
    val feeInr: Double = 0.0,
    val totalInr: Double = 0.0,
    val note: String = "",
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

data class PaperTradeRecord(
    val id: String,
    val orderId: String,
    val assetId: String,
    val symbol: String,
    val name: String,
    val currencyCode: String,
    val side: PaperOrderSide,
    val orderType: PaperOrderType,
    val quantity: Double,
    val executionPriceNative: Double,
    val executionPriceInr: Double,
    val fxToInr: Double,
    val feeInr: Double,
    val grossInr: Double,
    val netInr: Double,
    val realizedPnlInr: Double? = null,
    val isLosingTrade: Boolean = false,
    val executedAtEpochMs: Long
)

data class PaperEquityPoint(
    val timestampEpochMs: Long,
    val equityInr: Double,
    val cashInr: Double,
    val label: String
)

data class PaperOrderRequest(
    val assetId: String,
    val side: PaperOrderSide,
    val orderType: PaperOrderType,
    val quantity: Double,
    val targetPriceNative: Double? = null,
    val stopLossNative: Double? = null,
    val takeProfitNative: Double? = null
)

data class PaperExecutionResult(
    val accepted: Boolean,
    val message: String,
    val order: PaperOrder? = null,
    val trade: PaperTradeRecord? = null
)

data class PaperLessonQuiz(
    val questionEn: String,
    val questionHi: String,
    val optionsEn: List<String>,
    val optionsHi: List<String>,
    val correctOptionIndex: Int,
    val explanationEn: String,
    val explanationHi: String
)

data class PaperLesson(
    val id: String,
    val orderNumber: Int,
    val titleEn: String,
    val titleHi: String,
    val summaryEn: String,
    val summaryHi: String,
    val keyTakeawaysEn: List<String>,
    val keyTakeawaysHi: List<String>,
    val quiz: PaperLessonQuiz,
    val isCompleted: Boolean = false
)

data class PaperPracticeTask(
    val id: PaperPracticeTaskId,
    val orderNumber: Int,
    val titleEn: String,
    val titleHi: String,
    val descriptionEn: String,
    val descriptionHi: String,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long = 0L
)

data class PaperTradingDashboardState(
    val account: PaperAccount = PaperAccount(),
    val positions: List<PaperPosition> = emptyList(),
    val orders: List<PaperOrder> = emptyList(),
    val trades: List<PaperTradeRecord> = emptyList(),
    val equityCurve: List<PaperEquityPoint> = emptyList(),
    val lessons: List<PaperLesson> = PaperLearningCatalog.lessons(emptySet()),
    val practiceTasks: List<PaperPracticeTask> = PaperLearningCatalog.practiceTasks(emptyMap()),
    val portfolioMarketValueInr: Double = 0.0,
    val totalEquityInr: Double = DEFAULT_VIRTUAL_CASH_INR,
    val unrealizedPnlInr: Double = 0.0,
    val totalPnlInr: Double = 0.0,
    val totalPnlPercent: Double = 0.0,
    val todayPnlInr: Double = 0.0,
    val todayPnlPercent: Double = 0.0
)

@Serializable
data class VirtualMutualFundHolding(
    val id: String,
    val fundId: String,
    val fundName: String,
    val categoryLabel: String,
    val modeLabel: String,
    val investedInr: Double,
    val currentValueInr: Double,
    val units: Double,
    val nav: Double,
    val expectedAnnualReturnPct: Double,
    val createdAtEpochMs: Long
)

data class EducationalMutualFund(
    val id: String,
    val nameEn: String,
    val nameHi: String,
    val categoryEn: String,
    val categoryHi: String,
    val riskEn: String,
    val riskHi: String,
    val navInr: Double,
    val illustrativeAnnualReturnPct: Double,
    val summaryEn: String,
    val summaryHi: String
)

data class SipSimulationResult(
    val monthlyInvestmentInr: Double,
    val years: Int,
    val annualReturnPercent: Double,
    val totalInvestedInr: Double,
    val illustrativeMaturityInr: Double,
    val illustrativeGainInr: Double
)

data class MutualFundGuideTopic(
    val id: String,
    val titleEn: String,
    val titleHi: String,
    val bodyEn: String,
    val bodyHi: String
)

object PaperLearningCatalog {

    fun lessons(completedIds: Set<String>): List<PaperLesson> = baseLessons.map { lesson ->
        lesson.copy(isCompleted = lesson.id in completedIds)
    }

    fun practiceTasks(completedMap: Map<String, Long>): List<PaperPracticeTask> =
        PaperPracticeTaskId.entries.sortedBy { it.orderNumber }.map { id ->
            val completedAt = completedMap[id.name] ?: 0L
            PaperPracticeTask(
                id = id,
                orderNumber = id.orderNumber,
                titleEn = id.titleEn,
                titleHi = id.titleHi,
                descriptionEn = id.descriptionEn,
                descriptionHi = id.descriptionHi,
                isCompleted = completedAt > 0L,
                completedAtEpochMs = completedAt
            )
        }

    private val baseLessons: List<PaperLesson> = listOf(
        PaperLesson(
            id = "lesson_1_paper_trading",
            orderNumber = 1,
            titleEn = "1. What is a Stock & Demo Trading?",
            titleHi = "1. शेयर (Stock) और डेमो ट्रेडिंग क्या है?",
            summaryEn = "A stock represents tiny ownership in a real company. Paper trading lets you practice buying and selling shares, crypto, and gold using real market prices and virtual money — zero real financial risk.",
            summaryHi = "शेयर किसी कंपनी में आपकी छोटी हिस्सेदारी होती है। पेपर (डेमो) ट्रेडिंग आपको असली बाजार कीमतों पर वर्चुअल पैसों से शेयर खरीदना-बेचना सिखाती है — बिना किसी असली नुकसान के।",
            keyTakeawaysEn = listOf(
                "OmniTrade Demo starts you with ₹1,00,000 virtual cash.",
                "Stock prices move based on company results, demand, and market news.",
                "Always build habits in Demo Mode before risking real capital."
            ),
            keyTakeawaysHi = listOf(
                "OmniTrade Demo आपको ₹1,00,000 वर्चुअल बैलेंस देता है।",
                "शेयर का दाम कंपनी के मुनाफे और मांग-आपूर्ति के अनुसार बदलता है।",
                "असली निवेश से पहले नियम और अनुशासन सीखने का यह सबसे सुरक्षित तरीका है।"
            ),
            quiz = PaperLessonQuiz(
                questionEn = "Can you lose real bank money while trading in OmniTrade Demo?",
                questionHi = "क्या OmniTrade Demo में ट्रेड करने पर आपके बैंक का असली पैसा कटता है?",
                optionsEn = listOf("Yes, real money is deducted", "No, all balances and orders are 100% virtual", "Only on cryptocurrency trades"),
                optionsHi = listOf("हाँ, असली पैसा कटता है", "नहीं, यह 100% वर्चुअल मनी और डेमो है", "केवल क्रिप्टो ट्रेड में"),
                correctOptionIndex = 1,
                explanationEn = "OmniTrade Demo is an educational simulator using virtual cash only.",
                explanationHi = "OmniTrade Demo केवल सीखने के लिए है और इसमें सिर्फ वर्चुअल कैश का उपयोग होता है।"
            )
        ),
        PaperLesson(
            id = "lesson_2_asset_classes",
            orderNumber = 2,
            titleEn = "2. Stocks, Indices, Crypto & Metals",
            titleHi = "2. शेयर, इंडेक्स, क्रिप्टो और धातु (Metals)",
            summaryEn = "Different markets behave differently. Indices track broad baskets like NIFTY 50 or S&P 500, stocks represent companies, while crypto trades 24/7 with higher volatility.",
            summaryHi = "हर मार्केट का स्वभाव अलग होता है। इंडेक्स (जैसे NIFTY 50, S&P 500) पूरे बाजार की दिशा दिखाते हैं, शेयर किसी कंपनी की हिस्सेदारी हैं, जबकि क्रिप्टो 24/7 चलता है और ज्यादा उतार-चढ़ाव वाला होता है।",
            keyTakeawaysEn = listOf(
                "Check market hours and currency (INR, USD, EUR) before placing orders.",
                "Indices are generally steadier than single small-cap stocks or crypto.",
                "Gold & Silver often move differently from equities during uncertainty."
            ),
            keyTakeawaysHi = listOf(
                "ऑर्डर देने से पहले मार्केट का समय और करेंसी (INR/USD) ज़रूर देखें।",
                "क्रिप्टो में उतार-चढ़ाव बहुत तेज़ होता है, इसलिए छोटी मात्रा से अभ्यास करें।",
                "गोल्ड और सिल्वर अनिश्चित समय में बचाव (hedge) के रूप में काम आते हैं।"
            ),
            quiz = PaperLessonQuiz(
                questionEn = "Which market trades continuously 24 hours a day, 7 days a week?",
                questionHi = "कौन-सा मार्केट सप्ताह के 7 दिन और 24 घंटे खुला रहता है?",
                optionsEn = listOf("NSE India Equities", "Cryptocurrency (e.g. BTC, ETH)", "NYSE US Stocks"),
                optionsHi = listOf("भारतीय शेयर बाजार (NSE)", "क्रिप्टोकरेंसी (जैसे BTC, ETH)", "अमेरिकी शेयर बाजार (NYSE)"),
                correctOptionIndex = 1,
                explanationEn = "Cryptocurrency exchanges operate 24/7, unlike stock exchanges with fixed session hours.",
                explanationHi = "शेयर बाजार तय घंटों में खुलते हैं, जबकि क्रिप्टो मार्केट 24/7 चलता है।"
            )
        ),
        PaperLesson(
            id = "lesson_3_order_types",
            orderNumber = 3,
            titleEn = "3. How to Buy & Sell (Market vs Limit)",
            titleHi = "3. शेयर खरीदना-बेचना: मार्केट बनाम लिमिट ऑर्डर",
            summaryEn = "To buy or sell shares, choose quantity and order type. A Market order fills right away at the best live quote; a Limit order waits until the market reaches your chosen price.",
            summaryHi = "शेयर खरीदने या बेचने के लिए मात्रा (Quantity) और ऑर्डर टाइप चुनें। मार्केट ऑर्डर मौजूदा दाम पर तुरंत पूरा होता है; लिमिट ऑर्डर आपकी तय कीमत आने पर ही भरता है।",
            keyTakeawaysEn = listOf(
                "Beginner Mode uses clean Market Buy & Sell tickets first.",
                "Switch to Advanced Mode whenever you want Limit or Stop-Loss triggers.",
                "Profit & Loss (P&L) equals Current Value minus Entry Cost and Fees."
            ),
            keyTakeawaysHi = listOf(
                "बिगिनर मोड में आप सरल मार्केट Buy और Sell का अभ्यास कर सकते हैं।",
                "लिमिट और स्टॉप-लॉस के लिए Advanced Mode चालू करें।",
                "Profit/Loss = मौजूदा कीमत − खरीद लागत − शुल्क।"
            ),
            quiz = PaperLessonQuiz(
                questionEn = "Which order guarantees your price limit (or better) rather than instant execution?",
                questionHi = "कौन-सा ऑर्डर आपकी तय की गई कीमत की गारंटी देता है, भले ही थोड़ा इंतज़ार करना पड़े?",
                optionsEn = listOf("Market Order", "Limit Order", "Slippage Fee"),
                optionsHi = listOf("मार्केट ऑर्डर", "लिमिट ऑर्डर", "स्लिपेज शुल्क"),
                correctOptionIndex = 1,
                explanationEn = "A Limit order only fills at your target price or better.",
                explanationHi = "लिमिट ऑर्डर केवल आपकी तय कीमत या उससे बेहतर दाम मिलने पर ही भरता है।"
            )
        ),
        PaperLesson(
            id = "lesson_4_candlesticks",
            orderNumber = 4,
            titleEn = "4. How to Read Candlestick Charts",
            titleHi = "4. कैंडलस्टिक चार्ट कैसे पढ़ें?",
            summaryEn = "Each candlestick summarizes four prices for one time period: Open, High, Low, and Close (OHLC). Green candles close higher than they opened; red candles close lower.",
            summaryHi = "हर कैंडल एक समय अवधि की 4 कीमतें दिखाती है: Open (शुरुआत), High (सबसे ऊंचा), Low (सबसे नीचा) और Close (समापन)। हरी कैंडल तेजी और लाल कैंडल मंदी दिखाती है।",
            keyTakeawaysEn = listOf(
                "The thick rectangle (body) shows Open vs Close price.",
                "Thin lines above and below (wicks) show the High and Low extremes.",
                "Volume bars below confirm whether buyers or sellers had strong participation."
            ),
            keyTakeawaysHi = listOf(
                "कैंडल का चौड़ा हिस्सा (Body) Open और Close के बीच का अंतर बताता है।",
                "ऊपर-नीचे की पतली लाइनें (Wicks) High और Low स्तर दिखाती हैं।",
                "नीचे के वॉल्यूम बार बताते हैं कि ट्रेड में कितनी ताकत थी।"
            ),
            quiz = PaperLessonQuiz(
                questionEn = "What does a green (bullish) candlestick tell you?",
                questionHi = "हरी (Bullish) कैंडलस्टिक क्या दर्शाती है?",
                optionsEn = listOf("Closing price was lower than opening price", "Closing price was higher than opening price", "Trading was halted"),
                optionsHi = listOf("बंद कीमत शुरुआती कीमत से कम थी", "बंद कीमत शुरुआती कीमत से अधिक थी", "मार्केट बंद था"),
                correctOptionIndex = 1,
                explanationEn = "A bullish green candle means buyers pushed the Close above the Open.",
                explanationHi = "हरी कैंडल का मतलब है कि क्लोज़िंग प्राइस ओपनिंग प्राइस से ऊपर रही।"
            )
        ),
        PaperLesson(
            id = "lesson_5_stop_loss",
            orderNumber = 5,
            titleEn = "5. Stop-Loss Protection",
            titleHi = "5. स्टॉप-लॉस (Stop-Loss) सुरक्षा",
            summaryEn = "A Stop-Loss is a pre-planned exit price below your entry (for a Buy) that automatically closes a losing trade before a small dip becomes a huge loss.",
            summaryHi = "स्टॉप-लॉस एक पहले से तय सुरक्षा स्तर है। यदि कीमत आपके विरुद्ध जाती है, तो यह अपने-आप ट्रेड बंद कर देता है ताकि छोटा नुकसान बड़े नुकसान में न बदले।",
            keyTakeawaysEn = listOf(
                "Decide your Stop-Loss BEFORE you click Buy.",
                "Never move a Stop-Loss further away just hoping a losing trade bounces back.",
                "OmniTrade Demo draws your Stop-Loss line directly on the chart."
            ),
            keyTakeawaysHi = listOf(
                "खरीदारी करने से पहले ही अपना स्टॉप-लॉस तय कर लें।",
                "नुकसान बढ़ता देख स्टॉप-लॉस को कभी नीचे न खिसकाएं।",
                "OmniTrade Demo चार्ट पर आपकी स्टॉप-लॉस लाइन स्पष्ट दिखती है।"
            ),
            quiz = PaperLessonQuiz(
                questionEn = "Why do disciplined traders always set a Stop-Loss?",
                questionHi = "अनुभवी ट्रेडर हर ट्रेड में स्टॉप-लॉस क्यों लगाते हैं?",
                optionsEn = listOf("To increase trading fees", "To cap maximum loss and protect capital", "To double leverage"),
                optionsHi = listOf("फीस बढ़ाने के लिए", "अधिकतम नुकसान सीमित करके पूंजी बचाने के लिए", "बिना सोचे ट्रेड करने के लिए"),
                correctOptionIndex = 1,
                explanationEn = "Protecting your capital lets you stay in the game after an unexpected move.",
                explanationHi = "स्टॉप-लॉस आपकी पूंजी को बड़े झटके से बचाता है।"
            )
        ),
        PaperLesson(
            id = "lesson_6_take_profit",
            orderNumber = 6,
            titleEn = "6. Take-Profit & Risk-Reward Ratio",
            titleHi = "6. टेक-प्रॉफिट और रिस्क-रिवॉर्ड अनुपात",
            summaryEn = "Take-Profit locks in gains at a pre-set target. Aiming for a 1:2 Risk-to-Reward ratio means you risk ₹1,000 on Stop-Loss to aim for ₹2,000 on Take-Profit.",
            summaryHi = "टेक-प्रॉफिट एक तय लक्ष्य पर मुनाफा पक्का करता है। 1:2 रिस्क-रिवॉर्ड का अर्थ है कि ₹1,000 के जोखिम पर आप ₹2,000 के मुनाफे का लक्ष्य रखते हैं।",
            keyTakeawaysEn = listOf(
                "With 1:2 Risk-Reward, even winning 40% of trades can be profitable.",
                "Set Take-Profit near resistance levels, not random wishful numbers.",
                "Greed often turns winning trades into losing ones without a target."
            ),
            keyTakeawaysHi = listOf(
                "1:2 रिस्क-रिवॉर्ड के साथ 40% सही ट्रेड भी मुनाफा दे सकते हैं।",
                "लालच से बचने के लिए पहले से टेक-प्रॉफिट टारगेट तय रखें।",
                "चार्ट पर एंट्री, स्टॉप-लॉस और टेक-प्रॉफिट की दूरी साफ दिखनी चाहिए।"
            ),
            quiz = PaperLessonQuiz(
                questionEn = "If your Stop-Loss risk is ₹500 and Take-Profit target is ₹1,500, what is your Risk-to-Reward ratio?",
                questionHi = "यदि आपका स्टॉप-लॉस जोखिम ₹500 है और टेक-प्रॉफिट लक्ष्य ₹1,500 है, तो रिस्क-रिवॉर्ड अनुपात क्या है?",
                optionsEn = listOf("1 : 1", "1 : 3", "3 : 1"),
                optionsHi = listOf("1 : 1", "1 : 3", "3 : 1"),
                correctOptionIndex = 1,
                explanationEn = "Risking ₹500 to target ₹1,500 is a healthy 1:3 Risk-to-Reward ratio.",
                explanationHi = "₹500 के जोखिम पर ₹1,500 का लक्ष्य 1:3 रिस्क-रिवॉर्ड अनुपात कहलाता है।"
            )
        ),
        PaperLesson(
            id = "lesson_7_fees_spread",
            orderNumber = 7,
            titleEn = "7. Fees, Spread & Slippage Explained",
            titleHi = "7. ट्रेडिंग फीस, स्प्रेड और स्लिपेज क्या हैं?",
            summaryEn = "Every real trade has hidden friction: brokerage/exchange fees (%), the Bid-Ask spread, and slippage in fast markets. Ignoring costs leads to overtrading.",
            summaryHi = "हर असली ट्रेड में खर्च होता है: ब्रोकरेज फीस (%), खरीदने-बेचने के दाम का अंतर (Spread) और तेज मार्केट में स्लिपेज। बार-बार छोटे ट्रेड करने से फीस मुनाफा खा जाती है।",
            keyTakeawaysEn = listOf(
                "OmniTrade simulates configurable fee %, spread bps, and slippage bps.",
                "Your position starts slightly negative right after buying because of spread + fee.",
                "Fewer high-conviction trades beat frantic scalping."
            ),
            keyTakeawaysHi = listOf(
                "OmniTrade में आप फीस %, स्प्रेड और स्लिपेज की असली झलक देख सकते हैं।",
                "खरीदते ही ट्रेड थोड़ा लाल दिखना स्प्रेड और फीस का सामान्य असर है।",
                "ज्यादा बार ट्रेड करने के बजाय गुणवत्ता वाले ट्रेड चुनें।"
            ),
            quiz = PaperLessonQuiz(
                questionEn = "What happens if you place dozens of tiny rapid trades every hour?",
                questionHi = "यदि आप हर घंटे बहुत सारे छोटे-छोटे ट्रेड करते हैं तो क्या असर होता है?",
                optionsEn = listOf("Fees and spread quietly eat into your equity", "Your fees drop to zero automatically", "Slippage turns positive"),
                optionsHi = listOf("फीस और स्प्रेड धीरे-धीरे आपका बैलेंस कम कर देते हैं", "फीस अपने आप शून्य हो जाती है", "मुनाफा दोगुना हो जाता है"),
                correctOptionIndex = 0,
                explanationEn = "Frequent overtrading compounds fees and spread drag.",
                explanationHi = "बार-बार ट्रेड करने से फीस और स्प्रेड की लागत बहुत बढ़ जाती है।"
            )
        ),
        PaperLesson(
            id = "lesson_8_position_sizing",
            orderNumber = 8,
            titleEn = "8. Position Sizing & Diversification",
            titleHi = "8. सही पोजीशन साइज़ और डाइवर्सिफिकेशन",
            summaryEn = "Never risk your whole ₹1,00,000 balance on a single asset. Risking only 1%–2% of total equity per trade keeps one bad day from wiping you out.",
            summaryHi = "कभी भी अपना पूरा ₹1,00,000 एक ही शेयर या कॉइन में न लगाएं। एक ट्रेड में कुल पूंजी का 1%–2% से ज्यादा जोखिम न लेना सबसे बड़ा सुरक्षा नियम है।",
            keyTakeawaysEn = listOf(
                "Keep healthy cash reserves so you aren't forced to sell during a dip.",
                "Spread exposure across unrelated sectors or asset classes.",
                "Smaller sizes keep your thinking calm and objective."
            ),
            keyTakeawaysHi = listOf(
                "हमेशा थोड़ा वर्चुअल कैश रिजर्व रखें ताकि मौका आने पर काम आए।",
                "अलग-अलग सेक्टर और एसेट्स में संतुलन बनाए रखें।",
                "छोटी पोजीशन साइज़ में दिमाग शांत और निर्णय सही रहता है।"
            ),
            quiz = PaperLessonQuiz(
                questionEn = "If your demo equity is ₹1,00,000, what is a prudent max risk per single trade?",
                questionHi = "₹1,00,000 की डेमो पूंजी पर एक ट्रेड में कितना अधिकतम नुकसान (रिस्क) लेना समझदारी है?",
                optionsEn = listOf("₹1,000 – ₹2,000 (1%–2%)", "₹50,000 (50%)", "₹1,00,000 (All-in)"),
                optionsHi = listOf("₹1,000 – ₹2,000 (1%–2%)", "₹50,000 (50%)", "₹1,00,000 (सारा पैसा एक में)"),
                correctOptionIndex = 0,
                explanationEn = "Limiting single-trade risk to 1%–2% helps you survive losing streaks easily.",
                explanationHi = "हर ट्रेड में 1%–2% जोखिम सीमा रखने से लगातार कुछ गलत ट्रेड होने पर भी खाता सुरक्षित रहता है।"
            )
        ),
        PaperLesson(
            id = "lesson_9_psychology",
            orderNumber = 9,
            titleEn = "9. Controlling FOMO & Panic",
            titleHi = "9. डर (Panic) और लालच (FOMO) पर काबू",
            summaryEn = "Chasing green candles out of FOMO (Fear Of Missing Out) or panic-selling at bottoms are the #1 mistakes beginners make. Follow your checklist, not adrenaline.",
            summaryHi = "तेजी देखकर हड़बड़ी में खरीदना (FOMO) और गिरावट देखकर घबराकर बेचना (Panic) सबसे बड़ी गलतियाँ हैं। भावनाओं के बजाय अपने प्लान का पालन करें।",
            keyTakeawaysEn = listOf(
                "If a rally already moved far above support, wait for a pullback or skip it.",
                "There is always another opportunity tomorrow.",
                "Use Limit orders and predefined Stop-Loss levels to remove impulse."
            ),
            keyTakeawaysHi = listOf(
                "तेज़ी निकल जाने पर पीछा न करें — बाज़ार में रोज़ नए मौके आते हैं।",
                "प्लान और स्टॉप-लॉस पहले से लिख लेने पर घबराहट कम होती है।",
                "लिमिट ऑर्डर भावनात्मक निर्णयों से बचाता है।"
            ),
            quiz = PaperLessonQuiz(
                questionEn = "What is the best cure for FOMO when an asset jumps +15% before you entered?",
                questionHi = "जब कोई शेयर पहले ही +15% भाग चुका हो तो FOMO से बचने का सही तरीका क्या है?",
                optionsEn = listOf("Buy immediately with all cash", "Wait patiently for a pullback or choose another setup", "Remove your Stop-Loss"),
                optionsHi = listOf("सारा पैसा लगाकर तुरंत खरीद लें", "धैर्य से सही स्तर या अगले अवसर का इंतज़ार करें", "स्टॉप-लॉस हटा दें"),
                correctOptionIndex = 1,
                explanationEn = "Patience prevents buying at temporary peaks.",
                explanationHi = "धैर्य आपको ऊँचे दाम पर फँसने से बचाता है।"
            )
        ),
        PaperLesson(
            id = "lesson_10_reviewing_trades",
            orderNumber = 10,
            titleEn = "10. Reviewing Your Trade Journal",
            titleHi = "10. अपने ट्रेड इतिहास की समीक्षा करना",
            summaryEn = "Top traders learn just as much from losing trades as winning ones. Inspect your Trade History regularly: did you follow your plan, respect Stop-Loss, and check costs?",
            summaryHi = "सफल ट्रेडर अपनी गलतियों से सीखते हैं। अपनी Trade History नियमित देखें: क्या आपने समय पर स्टॉप-लॉस माना? क्या शुल्क ज़्यादा लगा? क्या एंट्री सही थी?",
            keyTakeawaysEn = listOf(
                "Track both Realized P&L and average win vs average loss.",
                "A small loss where you followed your Stop-Loss is a well-executed trade.",
                "Resetting virtual cash is for practicing a fresh plan, not hiding mistakes."
            ),
            keyTakeawaysHi = listOf(
                "केवल मुनाफा नहीं, बल्कि यह देखें कि आपने नियमों का कितना पालन किया।",
                "नियम के मुताबिक लिया गया छोटा स्टॉप-लॉस भी एक अच्छा अनुशासन है।",
                "ट्रेड हिस्ट्री देखकर अपनी कमजोरियों को सुधारें।"
            ),
            quiz = PaperLessonQuiz(
                questionEn = "Why is reviewing a losing demo trade valuable?",
                questionHi = "नुकसान वाले डेमो ट्रेड को दोबारा देखना क्यों ज़रूरी है?",
                optionsEn = listOf("It spots repeated mistakes before real money is ever involved", "It automatically refunds fees", "It guarantees profits next time"),
                optionsHi = listOf("इससे असली पैसे से पहले ही अपनी गलतियाँ सुधारने का मौका मिलता है", "इससे फीस वापस मिल जाती है", "इससे हर अगला ट्रेड पक्का जीतता है"),
                correctOptionIndex = 0,
                explanationEn = "Honest post-trade review is the fastest way to improve discipline.",
                explanationHi = "ईमानदारी से ट्रेड समीक्षा ही असली सुधार लाती है।"
            )
        )
    )

    val mutualFundGuides: List<MutualFundGuideTopic> = listOf(
        MutualFundGuideTopic(
            id = "mf_what",
            titleEn = "What are Mutual Funds?",
            titleHi = "म्यूचुअल फंड (Mutual Funds) क्या हैं?",
            bodyEn = "A Mutual Fund pools money from many investors and invests across dozens of stocks, bonds, or gold. A professional fund manager diversifies risk for you instead of picking just one stock.",
            bodyHi = "म्यूचुअल फंड कई निवेशकों का पैसा इकट्ठा कर दर्जनों शेयरों या बॉन्ड्स में लगाता है। एक ही शेयर का जोखिम लेने के बजाय आपका पैसा विविध जगहों में बंट जाता है।"
        ),
        MutualFundGuideTopic(
            id = "mf_types",
            titleEn = "Types: Equity, Index, Debt, Hybrid & ELSS",
            titleHi = "फंड के प्रकार: Equity, Index, Debt, Hybrid और ELSS",
            bodyEn = "Index Funds mirror NIFTY 50 or Sensex with low fees. Equity Flexi-Cap Funds aim for higher long-term growth. Debt/Liquid Funds hold safer government & corporate bonds. Hybrid balances both, and ELSS offers tax-saving lock-in concepts.",
            bodyHi = "Index फंड NIFTY 50 जैसे इंडेक्स की नकल करते हैं। Equity फंड लंबी अवधि की वृद्धि, Debt फंड स्थिरता और कम जोखिम, Hybrid दोनों का मिश्रण, और ELSS टैक्स बचत अवधारणा के लिए जाने जाते हैं।"
        ),
        MutualFundGuideTopic(
            id = "mf_sip_lumpsum",
            titleEn = "SIP vs Lump-Sum Investing",
            titleHi = "SIP बनाम एकमुश्त (Lump-Sum) निवेश",
            bodyEn = "SIP (Systematic Investment Plan) invests a fixed virtual amount monthly, buying more units when prices dip (rupee-cost averaging). Lump-sum invests one larger amount at once.",
            bodyHi = "SIP में आप हर महीने तय राशि लगाते हैं — बाजार गिरने पर ज्यादा यूनिट्स मिलती हैं (Rupee-Cost Averaging)। Lump-Sum में एक साथ पूरी राशि लगाई जाती है।"
        ),
        MutualFundGuideTopic(
            id = "mf_nav",
            titleEn = "NAV (Net Asset Value) Explained",
            titleHi = "NAV (नेट एसेट वैल्यू) क्या है?",
            bodyEn = "NAV is the per-unit price of a mutual fund calculated daily after market close: (Total Fund Assets − Expenses) ÷ Total Units. Lower NAV does NOT automatically mean a cheaper or better fund.",
            bodyHi = "NAV एक म्यूचुअल फंड यूनिट की कीमत है। कम NAV का मतलब यह नहीं कि फंड सस्ता या बेहतर है — हमेशा फंड का पोर्टफोलियो, खर्च और जोखिम देखें।"
        ),
        MutualFundGuideTopic(
            id = "mf_risk",
            titleEn = "Risk Levels & Illustrative Returns",
            titleHi = "जोखिम स्तर और अनुमानित रिटर्न (Illustrative)",
            bodyEn = "Equity and Index mutual funds fluctuate with stock markets (Moderate-High risk) and work best for 5+ year horizons, while Debt/Liquid funds have lower volatility. Past returns never guarantee future performance.",
            bodyHi = "इक्विटी म्यूचुअल फंड 5+ साल के नजरिए से बेहतर समझे जाते हैं क्योंकि शॉर्ट-टर्म में उतार-चढ़ाव रहता है। डेमो में दिखाए गए रिटर्न केवल शैक्षिक उदाहरण हैं, गारंटी नहीं।"
        )
    )
}
