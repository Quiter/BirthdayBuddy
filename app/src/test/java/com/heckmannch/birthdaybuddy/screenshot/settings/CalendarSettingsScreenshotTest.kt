package com.heckmannch.birthdaybuddy.screenshot.settings

import com.heckmannch.birthdaybuddy.screenshot.BaseScreenshotTest
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.calendar.CalendarSettingsScreenContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot tests for [CalendarSettingsScreenContent].
 *
 * Covers:
 * - Synced calendar with custom birthday calendar color (Light + Dark mode)
 * - Calendar sync disabled
 * - No calendar permission state
 * - Tablet layout
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalendarSettingsScreenshotTest : BaseScreenshotTest() {

    private val customBirthdayColor = 0xFFE91E63.toInt()

    // --- Synced calendar with custom color ---

    @Test
    fun calendarSettings_synced_customColors_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            CalendarSettingsScreenContent(
                calendarSyncEnabled = true,
                hasPermission = true,
                birthdayColor = customBirthdayColor,
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    @Test
    fun calendarSettings_synced_customColors_darkMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = true) {
            CalendarSettingsScreenContent(
                calendarSyncEnabled = true,
                hasPermission = true,
                birthdayColor = customBirthdayColor,
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    // --- Calendar sync disabled ---

    @Test
    fun calendarSettings_disabled_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            CalendarSettingsScreenContent(
                calendarSyncEnabled = false,
                hasPermission = true,
                birthdayColor = customBirthdayColor,
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    // --- No permission state ---

    @Test
    fun calendarSettings_noPermission_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            CalendarSettingsScreenContent(
                calendarSyncEnabled = false,
                hasPermission = false,
                birthdayColor = customBirthdayColor,
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    // --- Tablet layout ---

    @Test
    fun calendarSettings_tablet_synced_customColors_lightMode() {
        setScreenshotContent(windowSizeClass = tabletSize, darkTheme = false) {
            CalendarSettingsScreenContent(
                calendarSyncEnabled = true,
                hasPermission = true,
                birthdayColor = customBirthdayColor,
                showBackButton = false,
            )
        }
        captureScreenshot()
    }
}

