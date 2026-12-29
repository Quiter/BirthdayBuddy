package com.heckmannch.birthdaybuddy.screenshot.playstore

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.rememberNavBackStack
import com.heckmannch.birthdaybuddy.R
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
 * Generates the reproducible Google Play Store Feature Graphic ("Vorstellungsgrafik")
 * at exact `1024 x 500 px` (`512 x 250 dp` @ `xhdpi`) in:
 * `playstore-screenshots/feature_graphic/feature_graphic.png`
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w512dp-h250dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayStoreFeatureGraphicTest : BasePlayStoreScreenshotTest() {

    @Test
    fun featureGraphic_1024x500() {
        setPlayStoreContent(
            windowSizeClass = phoneFramedInnerWindowSize,
            themeMode = ThemeMode.LIGHT,
            simulatedStatusBarHeight = Pixel10ProStatusBarHeight,
            simulatedNavigationBarHeight = Pixel10ProNavigationBarHeight,
        ) {
            PlayStoreFeatureGraphic {
                FeaturePhoneHomeContent()
            }
        }
        capturePlayStoreScreenshot("feature_graphic", "feature_graphic")
    }

    @Composable
    private fun FeaturePhoneHomeContent() {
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
}
