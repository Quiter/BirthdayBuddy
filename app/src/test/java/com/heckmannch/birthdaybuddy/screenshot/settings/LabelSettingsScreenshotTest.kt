package com.heckmannch.birthdaybuddy.screenshot.settings

import com.heckmannch.birthdaybuddy.screenshot.BaseScreenshotTest
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.labels.LabelSettingsScreenContent
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.labels.LabelUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot tests for [LabelSettingsScreenContent].
 *
 * Covers:
 * - Enabled default state (Light + Dark mode)
 * - Enabled with "Hide empty labels" active (Light mode)
 * - Disabled state (Light + Dark mode)
 * - Tablet layout
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LabelSettingsScreenshotTest : BaseScreenshotTest() {

    @Test
    fun labelSettings_enabled_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            LabelSettingsScreenContent(
                uiState = LabelUiState(
                    labelsEnabled = true,
                    hideEmptyLabels = false,
                ),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    @Test
    fun labelSettings_enabled_darkMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = true) {
            LabelSettingsScreenContent(
                uiState = LabelUiState(
                    labelsEnabled = true,
                    hideEmptyLabels = false,
                ),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    @Test
    fun labelSettings_hideEmptyEnabled_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            LabelSettingsScreenContent(
                uiState = LabelUiState(
                    labelsEnabled = true,
                    hideEmptyLabels = true,
                ),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    @Test
    fun labelSettings_disabled_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            LabelSettingsScreenContent(
                uiState = LabelUiState(
                    labelsEnabled = false,
                    hideEmptyLabels = false,
                ),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    @Test
    fun labelSettings_disabled_darkMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = true) {
            LabelSettingsScreenContent(
                uiState = LabelUiState(
                    labelsEnabled = false,
                    hideEmptyLabels = false,
                ),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    @Test
    fun labelSettings_tablet_enabled_lightMode() {
        setScreenshotContent(windowSizeClass = tabletSize, darkTheme = false) {
            LabelSettingsScreenContent(
                uiState = LabelUiState(
                    labelsEnabled = true,
                    hideEmptyLabels = true,
                ),
                showBackButton = false,
            )
        }
        captureScreenshot()
    }
}
