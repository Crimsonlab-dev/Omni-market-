package com.example.omnimarket

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OmniMarketUiNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `bottom navigation switches across all five top-level screens`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_markets").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("markets_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_watchlist").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("watchlist_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_discover").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("discover_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
    }

    @Test
    fun `home quick tools navigate to News, Currency Converter, and Omni AI screens`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_open_news"))
        composeRule.onNodeWithTag("home_open_news").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("news_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("news_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_open_converter"))
        composeRule.onNodeWithTag("home_open_converter").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("converter_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("converter_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_open_ai"))
        composeRule.onNodeWithTag("home_open_ai").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
    }

    @Test
    fun `markets screen shows country and exchange selectors including India NSE and BSE`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_markets").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("country_chip_in").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("exchange_chip_nse").assertIsDisplayed()
        composeRule.onNodeWithTag("exchange_chip_bse").assertIsDisplayed()
    }

    @Test
    fun `home screen opens customize dashboard sheet and shows new country shortcuts`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_country_shortcuts_row"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_country_shortcuts_row")
            .performScrollToNode(hasTestTag("country_shortcut_ca"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("country_shortcut_ca").assertIsDisplayed()

        composeRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_customize_button"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_customize_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_customize_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("home_section_switch_top_movers")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `omni ai screen displays live connection status indicator`() {
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("home_hero_chart")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_open_ai"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_open_ai").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_status_indicator").assertIsDisplayed()
    }

    @Test
    fun `discover screen renders circular country flag chips including France and South Korea and indices filter`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_discover").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("discover_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("discover_indices_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("discover_country_fr").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasTestTag("flag_icon_fr") and hasAnyAncestor(hasTestTag("discover_country_fr")),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("discover_country_kr").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasTestTag("flag_icon_kr") and hasAnyAncestor(hasTestTag("discover_country_kr")),
            useUnmergedTree = true
        ).assertIsDisplayed()
    }

    @Test
    fun `settings screen renders 5 sections with classic pro chart toggles and ai provider options`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("section_appearance"))
        composeRule.onNodeWithTag("chart_style_classic").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("chart_style_pro").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("settings_ticker_enabled_switch"))
        composeRule.onNodeWithTag("settings_ticker_enabled_switch").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("ai_provider_openai"))
        composeRule.onNodeWithTag("ai_provider_openai").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("settings_clear_cache_button"))
        composeRule.onNodeWithTag("section_performance").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_clear_cache_button").assertIsDisplayed()
    }

    @Test
    fun `news screen renders breaking, videos, and saved filter chips cleanly`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_open_news"))
        composeRule.onNodeWithTag("home_open_news").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("news_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("news_cat_saved").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("news_cat_breaking").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("news_cat_videos").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `home quick tool navigates to OmniTrade Demo with beginner subtitle, today pnl, mode toggle, and 5 tabs including Funds`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_open_paper_trading"))
        composeRule.onNodeWithTag("home_open_paper_trading").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("paper_trading_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("demo_mode_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("paper_mode_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("paper_today_pnl").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("paper_tab_trade").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("paper_submit_order_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("paper_tab_learn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learn_trading_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("paper_tab_funds").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("paper_mutual_funds_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("paper_mf_sip_calculator").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("paper_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
    }

    @Test
    fun `news screen shows video sub-filter chips when Videos category is selected`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_open_news"))
        composeRule.onNodeWithTag("home_open_news").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("news_cat_videos").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("news_video_filter_all").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("news_video_filter_market_recap").performScrollTo().assertIsDisplayed()
    }
}
