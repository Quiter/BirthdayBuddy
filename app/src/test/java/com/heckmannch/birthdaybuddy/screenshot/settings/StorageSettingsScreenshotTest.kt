package com.heckmannch.birthdaybuddy.screenshot.settings

import com.heckmannch.birthdaybuddy.screenshot.BaseScreenshotTest
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.storage.StorageSettingsContent
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.storage.StorageUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot tests for [StorageSettingsContent].
 *
 * Covers:
 * - Idle state with database and cache usage (Light + Dark mode)
 * - Clearing-cache loading state
 * - Tablet layout
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StorageSettingsScreenshotTest : BaseScreenshotTest() {

    private val idleUiState = StorageUiState(
        databaseBytes = 245_760L,
        cacheBytes = 1_572_864L,
        isLoading = false,
        isClearingCache = false,
    )

    // --- Normal / Idle state ---

    @Test
    fun storageSettings_idle_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            StorageSettingsContent(
                uiState = idleUiState,
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    @Test
    fun storageSettings_idle_darkMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = true) {
            StorageSettingsContent(
                uiState = idleUiState,
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    // --- Clearing Cache state ---

    @Test
    fun storageSettings_clearingCache_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            StorageSettingsContent(
                uiState = idleUiState.copy(isClearingCache = true),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    // --- Tablet layout ---

    @Test
    fun storageSettings_tablet_idle_lightMode() {
        setScreenshotContent(windowSizeClass = tabletSize, darkTheme = false) {
            StorageSettingsContent(
                uiState = idleUiState,
                showBackButton = false,
            )
        }
        captureScreenshot()
    }
}
