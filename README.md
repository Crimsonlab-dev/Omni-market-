# OmniMarket 3.0 — Global Financial Market Observer (Android)

OmniMarket is a native Android market observation application built with Kotlin, Jetpack Compose, Material 3, and a translucent fintech glassmorphism UI. It tracks **Global Equities & Benchmark Indices across 10 Countries & 13 Exchanges**, **Forex**, **Cryptocurrency**, **Gold**, **Silver**, **Market News**, **Currency Conversion**, and a resilient **Omni AI Assistant**.

> **Market Observation Only:** OmniMarket does not support trading, buying, selling, brokerage accounts, or payments.

---

## What's New in OmniMarket 3.0

### 1. Reliable Omni AI Assistant (Firebase AI Logic + App Check)
- Uses verified **Firebase AI Logic** models: **`gemini-3.8-flash`** (primary) with automatic failover to **`gemini-3.5-flash-lite`** (verified fallback) — zero private Gemini keys embedded in the APK.
- **Resilient Error & Retry Handling:**
  - Bounded exponential backoff (`1.0s`, `2.5s`) for transient `503` high-demand spikes before switching to fallback.
  - Separate handling for `429` quota exhaustion and `401`/`403`/`404` App Check or model configuration errors (never retries auth failures indefinitely and never fabricates answers).
  - Duplicate-tap send lock, in-flight **Stop** cancellation, clean conversation history preservation on errors, and a manual **Retry** action.
  - Live AI status indicator (`Connected`, `Processing`, `Temporarily unavailable`, `Configuration required`).
- **Bilingual English & Hindi** explanations grounded in retrieved app prices, day highs/lows, volumes, timestamps, and clickable news source URLs (`LinkAnnotation.Url`), clearly separating observed market facts from educational interpretation.

### 2. Real API-Powered Global Stock Directory (10 Countries, 13 Exchanges, 15 Benchmarks)
Expanded from static ticker lists to live directory lookup + regional trending + paginated loading (`v1/finance/search`, `v1/finance/trending/{region}`, `v8/finance/chart/{symbol}`):

| Country | Exchanges | Benchmark Indices | Native Currency |
| :--- | :--- | :--- | :--- |
| **India** | `NSE` (`.NS`), `BSE` (`.BO`) | NIFTY 50 (`^NSEI`), BSE SENSEX (`^BSESN`) | `INR` (₹) |
| **United States** | `NYSE`, `NASDAQ` | S&P 500 (`^GSPC`), NASDAQ 100 (`^NDX`), Dow Jones (`^DJI`) | `USD` ($) |
| **Japan** | `TSE` (`.T`) | Nikkei 225 (`^N225`), TOPIX (`^TOPX`) | `JPY` (¥) |
| **China** | `SSE` (`.SS`), `SZSE` (`.SZ`) | SSE Composite (`000001.SS`), SZSE Component (`399001.SZ`) | `CNY` (CN¥) |
| **Hong Kong** | `HKEX` (`.HK`) | Hang Seng Index (`^HSI`) | `HKD` (HK$) |
| **United Kingdom** | `LSE` (`.L`) | FTSE 100 (`^FTSE`) | `GBP` (£) |
| **Germany** | `XETRA` (`.DE`) | DAX (`^GDAXI`) | `EUR` (€) |
| **Canada** | `TSX` (`.TO`) | S&P/TSX Composite (`^GSPTSE`) | `CAD` (C$) |
| **Australia** | `ASX` (`.AX`) | S&P/ASX 200 (`^AXJO`) | `AUD` (A$) |
| **Singapore** | `SGX` (`.SI`) | Straits Times Index (`^STI`) | `SGD` (S$) |

- **Country Overview Cards**, honest **`UNAVAILABLE`** indicator when a benchmark feed is unreachable, live autocomplete search suggestions, **Room v3** recent searches (`MIGRATION_2_3`), and **Load More** pagination.
- Preserves each instrument's **native trading currency** (including normalizing LSE `GBp`/`GBX` pence to `GBP`) with optional conversion in Settings.

### 3. Premium Visual Design, Consistent Icons & Adaptive Launcher Icon
- Abstract dark-navy fintech wallpaper with readability scrim and frosted-border **Glassmorphism** cards.
- Unified custom geometric vector icon set (`OmniIcons`) across navigation, search, refresh, Stocks, Forex, Crypto, Gold, Silver, News, Converter, and Omni AI.
- Custom adaptive launcher icon (glowing fintech globe & upward chart glyph on `#081325` background) rendered across all 5 `mipmap` densities.

### 4. Smooth UI Performance & Customizable Home Dashboard
- `ThreadLocal`-cached number and timestamp formatters, animated shimmer skeleton cards while loading, and smooth cross-fade `NavHost` route transitions.
- **Customize Dashboard** sheet (`ModalBottomSheet`) persisted via DataStore, letting users toggle Home sections (`Countries & Exchanges`, `Major Global Indices`, `Category Overviews`, `Market News`, `Favourites`, `Top Movers`, `Recently Viewed`) or reset to defaults.

---

## Architecture & Project Structure

Package root: `com.example.omnimarket` (`applicationId`: `com.omnimarket.app`)

```text
app/src/main/java/com/example/
├── MainActivity.kt               # Edge-to-edge UI, AppCheckInitializer, wallpaper scrim
├── OmniMarketApplication.kt
├── ui/theme/                     # Glassmorphism Color, Typography, Theme
└── omnimarket/
    ├── core/
    │   ├── common/               # ThreadLocal MarketFormatters, ConnectivityObserver
    │   ├── network/              # HttpClientFactory (OkHttp + Retrofit + Kotlinx Serialization)
    │   └── security/             # AppCheckInitializer (Debug + Release reCAPTCHA)
    ├── data/
    │   ├── local/                # Room v3 DB (MIGRATION_1_2, MIGRATION_2_3) & DataStore prefs
    │   ├── model/                # Kotlinx Serialization API DTOs (chart, search, trending, FX)
    │   ├── remote/               # YahooStocksProvider, CoinGecko, Frankfurter, OpenExchange, Gold-API, RssNewsProvider, OmniAiAssistant
    │   └── repository/           # MarketDataRepositoryImpl (directory paging, cache + offline orchestration)
    ├── di/                       # OmniMarketContainer
    ├── domain/
    │   ├── model/                # GlobalMarketRegistry, MarketAsset, DirectoryPageResult, OmniAiStatus, HomeDashboardSection
    │   └── repository/           # MarketDataRepository interface
    ├── navigation/               # Type-safe @Serializable Navigation Compose routes & fade transitions
    └── ui/
        ├── ai/                   # OmniAiScreen & OmniAiViewModel
        ├── assetdetails/         # AssetDetailsScreen & AssetDetailsViewModel
        ├── components/           # OmniIcons, GlassComponents, Shimmer Skeletons, MarketCards, MarketChart
        ├── converter/            # CurrencyConverterScreen & CurrencyConverterViewModel
        ├── discover/             # DiscoverScreen & DiscoverViewModel
        ├── home/                 # HomeScreen (13-element dashboard + Customize sheet) & HomeViewModel
        ├── markets/              # MarketsScreen & MarketsViewModel
        ├── news/                 # NewsScreen & NewsViewModel
        ├── settings/             # SettingsScreen & SettingsViewModel
        └── watchlist/            # WatchlistScreen & WatchlistViewModel
```

---

## Building, Running & Testing

### Run Unit, Robolectric & Compose UI Tests
```bash
gradle :app:testDebugUnitTest
```

### Build Debug APK
```bash
gradle assembleDebug
```
Output APK location:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Open in Android Studio
1. Open Android Studio (**Ladybug / Meerkat** or newer).
2. Choose **File -> Open** and select the project root directory.
3. Wait for Gradle Sync to complete.
4. Select an Android Emulator or physical device (Android 7.0 / API 24+) and click **Run**.
