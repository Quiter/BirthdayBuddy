package com.heckmannch.birthdaybuddy.ui.navigation

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.window.core.layout.WindowSizeClass
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.ui.components.layout.LocalWindowSizeClass
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * UI and navigation tests for [MainPagerScaffold] and [MainPage.visiblePages],
 * verifying that disabling label management hides the Labels tab and preserves the active page
 * across runtime toggles.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun visiblePages_includesLabelsWhenEnabledAndOmitsWhenDisabled() {
        assertThat(MainPage.visiblePages(labelsEnabled = true))
            .containsExactly(MainPage.LABELS, MainPage.HOME, MainPage.SETTINGS)
            .inOrder()

        assertThat(MainPage.visiblePages(labelsEnabled = false))
            .containsExactly(MainPage.HOME, MainPage.SETTINGS)
            .inOrder()
    }

    @Test
    fun pillBar_showsLabelsTabWhenEnabledAndHidesWhenDisabled() {
        val context = RuntimeEnvironment.getApplication()
        val labelsTab = context.getString(R.string.nav_tab_labels)
        val homeTab = context.getString(R.string.nav_tab_home)
        val settingsTab = context.getString(R.string.nav_tab_settings)

        var labelsEnabled by mutableStateOf(true)

        composeRule.setContent {
            CompositionLocalProvider(LocalWindowSizeClass provides WindowSizeClass(360, 800)) {
                BirthdayBuddyTheme {
                    val pages = remember(labelsEnabled) { MainPage.visiblePages(labelsEnabled) }
                    val pagerState = rememberPagerState(
                        initialPage = pages.indexOf(MainPage.HOME),
                    ) { pages.size }

                    MainPagerScaffold(
                        pagerState = pagerState,
                        pages = pages,
                    ) { page, _ ->
                        Text("Page:${page.name}")
                    }
                }
            }
        }

        composeRule.onNodeWithContentDescription(labelsTab).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(homeTab).assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithContentDescription(settingsTab).assertIsDisplayed()

        // Disable label management -> Labels tab disappears, Home stays selected
        labelsEnabled = false
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription(labelsTab).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(homeTab).assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithContentDescription(settingsTab).assertIsDisplayed()
        composeRule.onNodeWithText("Page:HOME").assertIsDisplayed()

        // Re-enable label management -> Labels tab returns, Home stays selected
        labelsEnabled = true
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription(labelsTab).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(homeTab).assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithText("Page:HOME").assertIsDisplayed()
    }

    @Test
    fun togglingLabelsEnabledOnSettingsPage_preservesSettingsPageWithoutCrash() {
        val context = RuntimeEnvironment.getApplication()
        val labelsTab = context.getString(R.string.nav_tab_labels)
        val settingsTab = context.getString(R.string.nav_tab_settings)

        var labelsEnabled by mutableStateOf(true)
        lateinit var capturedPagerState: PagerState

        composeRule.setContent {
            CompositionLocalProvider(LocalWindowSizeClass provides WindowSizeClass(360, 800)) {
                BirthdayBuddyTheme {
                    val pages = remember(labelsEnabled) { MainPage.visiblePages(labelsEnabled) }
                    val pagerState = rememberPagerState(
                        initialPage = pages.indexOf(MainPage.HOME),
                    ) { pages.size }
                    capturedPagerState = pagerState

                    MainPagerScaffold(
                        pagerState = pagerState,
                        pages = pages,
                    ) { page, _ ->
                        Text("Page:${page.name}")
                    }
                }
            }
        }

        // Navigate to Settings (index 2 when 3 pages exist)
        composeRule.onNodeWithContentDescription(settingsTab).performClick()
        composeRule.waitForIdle()
        assertThat(capturedPagerState.currentPage).isEqualTo(2)
        composeRule.onNodeWithText("Page:SETTINGS").assertIsDisplayed()

        // Disable Labels while on Settings -> pager shrinks to [HOME, SETTINGS] and stays on SETTINGS (index 1)
        labelsEnabled = false
        composeRule.waitForIdle()

        assertThat(capturedPagerState.currentPage).isEqualTo(1)
        composeRule.onNodeWithContentDescription(labelsTab).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(settingsTab).assertIsSelected()
        composeRule.onNodeWithText("Page:SETTINGS").assertIsDisplayed()

        // Re-enable Labels while on Settings -> pager grows to [LABELS, HOME, SETTINGS] and stays on SETTINGS (index 2)
        labelsEnabled = true
        composeRule.waitForIdle()

        assertThat(capturedPagerState.currentPage).isEqualTo(2)
        composeRule.onNodeWithContentDescription(labelsTab).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(settingsTab).assertIsSelected()
        composeRule.onNodeWithText("Page:SETTINGS").assertIsDisplayed()
    }

    @Test
    fun landscapeSidebar_hidesLabelsTabWhenDisabled() {
        val context = RuntimeEnvironment.getApplication()
        val labelsTab = context.getString(R.string.nav_tab_labels)
        val homeTab = context.getString(R.string.nav_tab_home)
        val settingsTab = context.getString(R.string.nav_tab_settings)

        composeRule.setContent {
            // Non-compact width + compact height triggers MainNavigationSidebar
            CompositionLocalProvider(LocalWindowSizeClass provides WindowSizeClass(840, 400)) {
                BirthdayBuddyTheme {
                    val pages = MainPage.visiblePages(labelsEnabled = false)
                    val pagerState = rememberPagerState(
                        initialPage = pages.indexOf(MainPage.HOME),
                    ) { pages.size }

                    MainPagerScaffold(
                        pagerState = pagerState,
                        pages = pages,
                    ) { page, _ ->
                        Text("Page:${page.name}")
                    }
                }
            }
        }

        composeRule.onNodeWithText(labelsTab).assertDoesNotExist()
        composeRule.onNodeWithText(homeTab).assertIsDisplayed()
        composeRule.onNodeWithText(settingsTab).assertIsDisplayed()
    }
}
