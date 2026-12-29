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
import com.heckmannch.birthdaybuddy.ui.screens.home.components.list.BirthdayDetailPane
import com.heckmannch.birthdaybuddy.ui.screens.labels.LabelsScreenContent
import com.heckmannch.birthdaybuddy.ui.screens.settings.SettingsContent
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.notifications.NotificationSettingsContent
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.notifications.NotificationSettingsState
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.theme.ThemeSettingsScreenContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Generates reproducible English Play Store phone screenshots in both:
 * - `playstore-screenshots/phone_framed/` (1080x2160 px with marketing header + Pixel 10 Pro Obsidian frame)
 * - `playstore-screenshots/phone_raw/` (1080x2160 px pure app UI)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h720dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayStorePhoneScreenshotsTest : BasePlayStoreScreenshotTest() {

    // =========================================================================
    // 1. FRAMED MARKETING SCREENSHOTS (1080 x 2160 px, Pixel 10 Pro Obsidian)
    // =========================================================================

    @Test
    fun phoneFramed_01_home_birthdays() {
        setPlayStoreContent(
            windowSizeClass = phoneFramedInnerWindowSize,
            themeMode = ThemeMode.LIGHT,
            simulatedStatusBarHeight = Pixel10ProStatusBarHeight,
            simulatedNavigationBarHeight = Pixel10ProNavigationBarHeight,
        ) {
            PlayStorePhoneMarketingFrame(
                eyebrow = "Never Miss a Day",
                headline = "All Birthdays\nat a Glance",
                subtitle = "Smart countdowns, milestone highlights & couple anniversaries",
                darkScreen = false,
            ) {
                HomeTabContent()
            }
        }
        capturePlayStoreScreenshot("phone_framed", "01_home_birthdays")
    }

    @Test
    fun phoneFramed_02_contact_details_gifts() {
        setPlayStoreContent(
            windowSizeClass = phoneFramedInnerWindowSize,
            themeMode = ThemeMode.LIGHT,
            simulatedStatusBarHeight = Pixel10ProStatusBarHeight,
            simulatedNavigationBarHeight = Pixel10ProNavigationBarHeight,
        ) {
            PlayStorePhoneMarketingFrame(
                eyebrow = "Thoughtful Planning",
                headline = "Gift Ideas &\nQuick Actions",
                subtitle = "Track gift checklists and reach out via call, SMS or messenger",
                darkScreen = false,
                backdropStyle = MarketingBackdropStyle.GOLD_CELEBRATION,
            ) {
                ContactDetailScreenContent()
            }
        }
        capturePlayStoreScreenshot("phone_framed", "02_contact_details_gifts")
    }

    @Test
    fun phoneFramed_03_search_filter() {
        setPlayStoreContent(
            windowSizeClass = phoneFramedInnerWindowSize,
            themeMode = ThemeMode.LIGHT,
            simulatedStatusBarHeight = Pixel10ProStatusBarHeight,
            simulatedNavigationBarHeight = Pixel10ProNavigationBarHeight,
        ) {
            PlayStorePhoneMarketingFrame(
                eyebrow = "Instant Discovery",
                headline = "Find Anyone\nin Seconds",
                subtitle = "Lightning-fast contact search and clear monthly grouping",
                darkScreen = false,
            ) {
                SearchActiveHomeContent()
            }
        }
        capturePlayStoreScreenshot("phone_framed", "03_search_filter")
    }

    @Test
    fun phoneFramed_04_labels_management() {
        setPlayStoreContent(
            windowSizeClass = phoneFramedInnerWindowSize,
            themeMode = ThemeMode.LIGHT,
            simulatedStatusBarHeight = Pixel10ProStatusBarHeight,
            simulatedNavigationBarHeight = Pixel10ProNavigationBarHeight,
        ) {
            PlayStorePhoneMarketingFrame(
                eyebrow = "Smart Organization",
                headline = "Organize With\nCustom Labels",
                subtitle = "Group family, friends, coworkers & special events your way",
                darkScreen = false,
            ) {
                LabelsTabContent()
            }
        }
        capturePlayStoreScreenshot("phone_framed", "04_labels_management")
    }

    @Test
    fun phoneFramed_05_settings_overview() {
        setPlayStoreContent(
            windowSizeClass = phoneFramedInnerWindowSize,
            themeMode = ThemeMode.LIGHT,
            simulatedStatusBarHeight = Pixel10ProStatusBarHeight,
            simulatedNavigationBarHeight = Pixel10ProNavigationBarHeight,
        ) {
            PlayStorePhoneMarketingFrame(
                eyebrow = "Tailored to You",
                headline = "Calendar Sync,\nBackups & More",
                subtitle = "Private on-device storage with flexible sync and export",
                darkScreen = false,
            ) {
                SettingsOverviewTabContent()
            }
        }
        capturePlayStoreScreenshot("phone_framed", "05_settings_overview")
    }

    @Test
    @Config(qualifiers = "en-w360dp-h720dp-night-xxhdpi")
    fun phoneFramed_06_theme_amoled_dark() {
        setPlayStoreContent(
            windowSizeClass = phoneFramedInnerWindowSize,
            themeMode = ThemeMode.DARK,
            themeAmoled = true,
            themeAccent = ThemeAccent.BLUE,
            simulatedStatusBarHeight = Pixel10ProStatusBarHeight,
            simulatedNavigationBarHeight = Pixel10ProNavigationBarHeight,
        ) {
            PlayStorePhoneMarketingFrame(
                eyebrow = "Material You",
                headline = "AMOLED Black &\nCustom Accents",
                subtitle = "Switch effortlessly between Light, Dark, and pure OLED black",
                darkScreen = true,
            ) {
                ThemeSettingsContent()
            }
        }
        capturePlayStoreScreenshot("phone_framed", "06_theme_amoled_dark")
    }

    @Test
    @Config(qualifiers = "en-w360dp-h720dp-night-xxhdpi")
    fun phoneFramed_07_home_dark_mode() {
        setPlayStoreContent(
            windowSizeClass = phoneFramedInnerWindowSize,
            themeMode = ThemeMode.DARK,
            themeAmoled = false,
            themeAccent = ThemeAccent.PURPLE,
            simulatedStatusBarHeight = Pixel10ProStatusBarHeight,
            simulatedNavigationBarHeight = Pixel10ProNavigationBarHeight,
        ) {
            PlayStorePhoneMarketingFrame(
                eyebrow = "Easy on the Eyes",
                headline = "Crafted for\nDark Mode",
                subtitle = "Frosted glass cards and vibrant milestone highlights at night",
                darkScreen = true,
            ) {
                HomeTabContent()
            }
        }
        capturePlayStoreScreenshot("phone_framed", "07_home_dark_mode")
    }

    @Test
    fun phoneFramed_08_reminders_notifications() {
        setPlayStoreContent(
            windowSizeClass = phoneFramedInnerWindowSize,
            themeMode = ThemeMode.LIGHT,
            simulatedStatusBarHeight = Pixel10ProStatusBarHeight,
            simulatedNavigationBarHeight = Pixel10ProNavigationBarHeight,
        ) {
            PlayStorePhoneMarketingFrame(
                eyebrow = "Timely Alerts",
                headline = "Flexible\nBirthday Reminders",
                subtitle = "Schedule custom reminder rules days or weeks in advance",
                darkScreen = false,
            ) {
                NotificationSettingsPlayStoreContent()
            }
        }
        capturePlayStoreScreenshot("phone_framed", "08_reminders_notifications")
    }

    // =========================================================================
    // 2. RAW UI SCREENSHOTS (1080 x 2160 px, clean app UI without bezel)
    // =========================================================================

    @Test
    @Config(qualifiers = "en-w360dp-h720dp-xxhdpi")
    fun phoneRaw_01_home_birthdays() {
        setPlayStoreContent(
            windowSizeClass = phoneWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            HomeTabContent()
        }
        capturePlayStoreScreenshot("phone_raw", "01_home_birthdays")
    }

    @Test
    @Config(qualifiers = "en-w360dp-h720dp-xxhdpi")
    fun phoneRaw_02_contact_details_gifts() {
        setPlayStoreContent(
            windowSizeClass = phoneWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            ContactDetailScreenContent()
        }
        capturePlayStoreScreenshot("phone_raw", "02_contact_details_gifts")
    }

    @Test
    @Config(qualifiers = "en-w360dp-h720dp-xxhdpi")
    fun phoneRaw_03_search_filter() {
        setPlayStoreContent(
            windowSizeClass = phoneWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            SearchActiveHomeContent()
        }
        capturePlayStoreScreenshot("phone_raw", "03_search_filter")
    }

    @Test
    @Config(qualifiers = "en-w360dp-h720dp-xxhdpi")
    fun phoneRaw_04_labels_management() {
        setPlayStoreContent(
            windowSizeClass = phoneWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            LabelsTabContent()
        }
        capturePlayStoreScreenshot("phone_raw", "04_labels_management")
    }

    @Test
    @Config(qualifiers = "en-w360dp-h720dp-xxhdpi")
    fun phoneRaw_05_settings_overview() {
        setPlayStoreContent(
            windowSizeClass = phoneWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            SettingsOverviewTabContent()
        }
        capturePlayStoreScreenshot("phone_raw", "05_settings_overview")
    }

    @Test
    @Config(qualifiers = "en-w360dp-h720dp-night-xxhdpi")
    fun phoneRaw_06_theme_amoled_dark() {
        setPlayStoreContent(
            windowSizeClass = phoneWindowSize,
            themeMode = ThemeMode.DARK,
            themeAmoled = true,
            themeAccent = ThemeAccent.BLUE,
        ) {
            ThemeSettingsContent()
        }
        capturePlayStoreScreenshot("phone_raw", "06_theme_amoled_dark")
    }

    @Test
    @Config(qualifiers = "en-w360dp-h720dp-night-xxhdpi")
    fun phoneRaw_07_home_dark_mode() {
        setPlayStoreContent(
            windowSizeClass = phoneWindowSize,
            themeMode = ThemeMode.DARK,
            themeAmoled = false,
            themeAccent = ThemeAccent.PURPLE,
        ) {
            HomeTabContent()
        }
        capturePlayStoreScreenshot("phone_raw", "07_home_dark_mode")
    }

    @Test
    @Config(qualifiers = "en-w360dp-h720dp-xxhdpi")
    fun phoneRaw_08_reminders_notifications() {
        setPlayStoreContent(
            windowSizeClass = phoneWindowSize,
            themeMode = ThemeMode.LIGHT,
        ) {
            NotificationSettingsPlayStoreContent()
        }
        capturePlayStoreScreenshot("phone_raw", "08_reminders_notifications")
    }

    // =========================================================================
    // Shared Screen Compositions
    // =========================================================================

    @Composable
    private fun HomeTabContent() {
        val pages = MainPage.entries
        val pagerState = rememberPagerState(initialPage = pages.indexOf(MainPage.HOME)) { pages.size }
        val homeState = rememberHomeState(
            backStack = rememberNavBackStack(HomeNavKey.ContactList),
        ).apply {
            animatedPlaceholder = stringResource(R.string.home_placeholder_search)
        }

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
                MainPage.HOME -> HomeContent(
                    uiState = PlayStoreSampleData.homeUiState,
                    homeState = homeState,
                    actions = PlayStoreSampleData.noOpActions,
                    bottomBarHeight = bottomBarHeight,
                )
                MainPage.SETTINGS -> SettingsContent(
                    initialTab = null,
                    showBackButton = false,
                    bottomBarHeight = bottomBarHeight,
                )
            }
        }
    }

    @Composable
    private fun SearchActiveHomeContent() {
        val pages = MainPage.entries
        val pagerState = rememberPagerState(initialPage = pages.indexOf(MainPage.HOME)) { pages.size }
        val homeState = rememberHomeState(
            backStack = rememberNavBackStack(HomeNavKey.ContactList),
        ).apply {
            animatedPlaceholder = stringResource(R.string.home_placeholder_search)
        }

        MainPagerScaffold(
            pagerState = pagerState,
            pages = pages,
        ) { page, bottomBarHeight ->
            when (page) {
                MainPage.HOME -> HomeContent(
                    uiState = PlayStoreSampleData.searchFilteredHomeUiState,
                    homeState = homeState,
                    actions = PlayStoreSampleData.noOpActions,
                    bottomBarHeight = bottomBarHeight,
                )
                else -> Unit
            }
        }
    }

    @Composable
    private fun LabelsTabContent() {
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
    private fun SettingsOverviewTabContent() {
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

    @Composable
    private fun ContactDetailScreenContent() {
        BirthdayDetailPane(
            contact = PlayStoreSampleData.oliviaHarper,
            newlyAddedIdeaId = null,
            actions = PlayStoreSampleData.noOpActions,
            onClose = {},
        )
    }

    @Composable
    private fun ThemeSettingsContent() {
        ThemeSettingsScreenContent(
            themeMode = ThemeMode.DARK,
            themeAmoled = true,
            themeAccent = ThemeAccent.BLUE,
            showBackButton = true,
        )
    }

    @Composable
    private fun NotificationSettingsPlayStoreContent() {
        NotificationSettingsContent(
            notificationsEnabled = true,
            persistentNotifications = true,
            rules = PlayStoreSampleData.notificationRules,
            hasSystemPermission = true,
            state = NotificationSettingsState(),
            showBackButton = true,
            onToggleNotifications = {},
            onTogglePersistent = {},
            onAddRule = { _, _, _ -> },
            onUpdateRule = {},
            onReplaceRule = { _, _, _, _ -> },
            onDeleteRule = {},
            onRequestPermission = {},
            onNavigateBack = {},
        )
    }
}
