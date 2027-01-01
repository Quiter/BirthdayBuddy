package com.heckmannch.birthdaybuddy.screenshot.settings

import com.heckmannch.birthdaybuddy.screenshot.BaseScreenshotTest
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.sync.SyncSettingsScreenContent
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.sync.SyncUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot tests for [SyncSettingsScreenContent].
 *
 * Covers:
 * - Idle state (Light + Dark mode)
 * - Syncing state (isSyncing = true, Light + Dark mode)
 * - Tablet layout
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SyncSettingsScreenshotTest : BaseScreenshotTest() {

    // --- Idle State ---

    @Test
    fun syncSettings_idle_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            SyncSettingsScreenContent(
                uiState = SyncUiState(isSyncing = false),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    @Test
    fun syncSettings_idle_darkMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = true) {
            SyncSettingsScreenContent(
                uiState = SyncUiState(isSyncing = false),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    // --- Syncing State (isSyncing = true) ---

    @Test
    fun syncSettings_syncing_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            SyncSettingsScreenContent(
                uiState = SyncUiState(isSyncing = true),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    @Test
    fun syncSettings_syncing_darkMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = true) {
            SyncSettingsScreenContent(
                uiState = SyncUiState(isSyncing = true),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    // --- Tablet Layout ---

    @Test
    fun syncSettings_tablet_idle_lightMode() {
        setScreenshotContent(windowSizeClass = tabletSize, darkTheme = false) {
            SyncSettingsScreenContent(
                uiState = SyncUiState(isSyncing = false),
                showBackButton = false,
            )
        }
        captureScreenshot()
    }

    // --- With Suggested & Linked Couples ---

    @Test
    fun syncSettings_withCouples_lightMode() {
        setScreenshotContent(windowSizeClass = phoneTallSize, darkTheme = false) {
            SyncSettingsScreenContent(
                uiState = SyncUiState(
                    autoCoupleCheckEnabled = true,
                    suggestedCouples = listOf(
                        com.heckmannch.birthdaybuddy.ui.model.CoupleSuggestionUiModel(
                            firstLookupKey = "k1",
                            firstName = "Max Mustermann",
                            firstImageUri = null,
                            firstInitials = "MM",
                            secondLookupKey = "k2",
                            secondName = "Erika Mustermann",
                            secondImageUri = null,
                            secondInitials = "EM",
                        )
                    ),
                    linkedCouples = listOf(
                        com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.sync.LinkedCoupleUiModel(
                            firstLookupKey = "k3",
                            firstName = "Anna Schmidt",
                            firstImageUri = null,
                            firstInitials = "AS",
                            secondLookupKey = "k4",
                            secondName = "Tom Schmidt",
                            secondImageUri = null,
                            secondInitials = "TS",
                            mergedName = "Anna & Tom Schmidt",
                            anniversaryDateText = "12.08.2018",
                        )
                    ),
                ),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }
}

