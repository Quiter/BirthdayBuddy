package com.heckmannch.birthdaybuddy.screenshot.playstore

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.rememberNavBackStack
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.domain.model.ThemeAccent
import com.heckmannch.birthdaybuddy.domain.model.ThemeMode
import com.heckmannch.birthdaybuddy.ui.navigation.MainPage
import com.heckmannch.birthdaybuddy.ui.navigation.MainPagerScaffold
import com.heckmannch.birthdaybuddy.ui.screens.home.HomeContent
import com.heckmannch.birthdaybuddy.ui.screens.home.HomeNavKey
import com.heckmannch.birthdaybuddy.ui.screens.home.rememberHomeState
import com.heckmannch.birthdaybuddy.ui.screens.labels.LabelsScreenContent
import com.heckmannch.birthdaybuddy.ui.screens.settings.SettingsContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Generates reproducible English Play Store 10-inch tablet screenshots (1920 x 1200 px) in both:
 * - `playstore-screenshots/tablet_framed/` (with marketing header + tablet bezel)
 * - `playstore-screenshots/tablet_raw/` (clean adaptive tablet UI without bezel)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w960dp-h600dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayStoreTabletScreenshotsTest : BasePlayStoreScreenshotTest() {

    // =========================================================================
    // 1. FRAMED TABLET MARKETING SCREENSHOTS (1920 x 1200 px, 16:10)
    // =========================================================================

    @Test
    fun tabletFramed_01_split_home_detail() {
        setPlayStoreContent(
            windowSizeClass = tabletFramedInnerWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            PlayStoreTabletMarketingFrame(
                eyebrow = "Adaptive Tablet Layout",
                headline = "Birthdays & Gift Ideas Side by Side",
                subtitle = "Two-pane master-detail view built for large screens and foldables",
                darkScreen = false,
                backdropStyle = MarketingBackdropStyle.GOLD_CELEBRATION,
            ) {
                TabletHomeWithDetailContent()
            }
        }
        capturePlayStoreScreenshot("tablet_framed", "01_tablet_split_home_detail")
    }

    @Test
    fun tabletFramed_02_labels_management() {
        setPlayStoreContent(
            windowSizeClass = tabletFramedInnerWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            PlayStoreTabletMarketingFrame(
                eyebrow = "Smart Labels",
                headline = "Manage Groups & Custom Events",
                subtitle = "Keep family, friends, work, and anniversaries neatly organized",
                darkScreen = false,
            ) {
                TabletLabelsContent()
            }
        }
        capturePlayStoreScreenshot("tablet_framed", "02_tablet_labels_management")
    }

    @Test
    fun tabletFramed_03_settings_split() {
        setPlayStoreContent(
            windowSizeClass = tabletFramedInnerWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            PlayStoreTabletMarketingFrame(
                eyebrow = "Full Control",
                headline = "Sync, Reminders & Themes",
                subtitle = "Responsive two-pane settings for effortless customization",
                darkScreen = false,
            ) {
                TabletSettingsContent()
            }
        }
        capturePlayStoreScreenshot("tablet_framed", "03_tablet_settings_split")
    }

    @Test
    @Config(qualifiers = "en-w960dp-h600dp-night-xhdpi")
    fun tabletFramed_04_split_dark_mode() {
        setPlayStoreContent(
            windowSizeClass = tabletFramedInnerWindowSize,
            themeMode = ThemeMode.DARK,
            themeAccent = ThemeAccent.PURPLE,
        ) {
            PlayStoreTabletMarketingFrame(
                eyebrow = "Dark Mode",
                headline = "Designed for Comfort Day & Night",
                subtitle = "Adaptive two-pane layout with Material 3 dark surface depth",
                darkScreen = true,
            ) {
                TabletHomeWithDetailContent()
            }
        }
        capturePlayStoreScreenshot("tablet_framed", "04_tablet_split_dark_mode")
    }

    // =========================================================================
    // 2. RAW TABLET SCREENSHOTS (1920 x 1200 px, clean adaptive tablet UI)
    // =========================================================================

    @Test
    fun tabletRaw_01_split_home_detail() {
        setPlayStoreContent(
            windowSizeClass = tabletWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            TabletHomeWithDetailContent()
        }
        capturePlayStoreScreenshot("tablet_raw", "01_tablet_split_home_detail")
    }

    @Test
    fun tabletRaw_02_labels_management() {
        setPlayStoreContent(
            windowSizeClass = tabletWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            TabletLabelsContent()
        }
        capturePlayStoreScreenshot("tablet_raw", "02_tablet_labels_management")
    }

    @Test
    fun tabletRaw_03_settings_split() {
        setPlayStoreContent(
            windowSizeClass = tabletWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            TabletSettingsContent()
        }
        capturePlayStoreScreenshot("tablet_raw", "03_tablet_settings_split")
    }

    @Test
    @Config(qualifiers = "en-w960dp-h600dp-night-xhdpi")
    fun tabletRaw_04_split_dark_mode() {
        setPlayStoreContent(
            windowSizeClass = tabletWindowSize,
            themeMode = ThemeMode.DARK,
            themeAccent = ThemeAccent.PURPLE,
        ) {
            TabletHomeWithDetailContent()
        }
        capturePlayStoreScreenshot("tablet_raw", "04_tablet_split_dark_mode")
    }

    // =========================================================================
    // Shared Tablet Compositions
    // =========================================================================

    @Composable
    private fun TabletHomeWithDetailContent() {
        val pages = MainPage.entries
        val pagerState = rememberPagerState(initialPage = pages.indexOf(MainPage.HOME)) { pages.size }
        val homeState = rememberHomeState(
            backStack = rememberNavBackStack(
                HomeNavKey.ContactList,
                HomeNavKey.ContactDetail(PlayStoreSampleData.oliviaHarper.id),
            ),
        ).apply {
            animatedPlaceholder = stringResource(R.string.home_placeholder_search)
        }

        MainPagerScaffold(
            pagerState = pagerState,
            pages = pages,
        ) { page, bottomBarHeight ->
            when (page) {
                MainPage.HOME -> HomeContent(
                    uiState = PlayStoreSampleData.homeUiState,
                    homeState = homeState,
                    actions = PlayStoreSampleData.noOpActions,
                    bottomBarHeight = bottomBarHeight,
                )
                else -> Unit
            }
        }
    }

    @Composable
    private fun TabletLabelsContent() {
        val pages = MainPage.entries
        val pagerState = rememberPagerState(initialPage = pages.indexOf(MainPage.LABELS)) { pages.size }

        MainPagerScaffold(
            pagerState = pagerState,
            pages = pages,
        ) { page, bottomBarHeight ->
            when (page) {
                MainPage.LABELS -> LabelsScreenContent(
                    uiState = PlayStoreSampleData.homeUiState,
                    labelUiState = PlayStoreSampleData.labelUiState,
                    actions = PlayStoreSampleData.noOpActions,
                    bottomBarHeight = bottomBarHeight,
                )
                else -> Unit
            }
        }
    }

    @Composable
    private fun TabletSettingsContent() {
        val pages = MainPage.entries
        val pagerState = rememberPagerState(initialPage = pages.indexOf(MainPage.SETTINGS)) { pages.size }

        MainPagerScaffold(
            pagerState = pagerState,
            pages = pages,
        ) { page, bottomBarHeight ->
            when (page) {
                MainPage.SETTINGS -> SettingsContent(
                    initialTab = null,
                    showBackButton = false,
                    bottomBarHeight = bottomBarHeight,
                )
                else -> Unit
            }
        }
    }
}
