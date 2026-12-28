package com.heckmannch.birthdaybuddy.screenshot.settings

import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.screenshot.BaseScreenshotTest
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.otherevents.DetectedOtherEventUiModel
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.otherevents.OtherEventsSettingsScreenContent
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.otherevents.OtherEventsUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot tests for [OtherEventsSettingsScreenContent].
 *
 * Covers:
 * - Disabled state
 * - Enabled state with detected non-birthday events & color swatches (Light + Dark mode)
 * - Tablet layout
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OtherEventsSettingsScreenshotTest : BaseScreenshotTest() {

    private val sampleDetectedEvents = listOf(
        DetectedOtherEventUiModel(
            eventKey = ContactLabels.LABEL_ANNIVERSARY,
            contactCount = 4,
            isEnabled = true,
            color = AppSettings.DEFAULT_ANNIVERSARY_CALENDAR_COLOR,
        ),
        DetectedOtherEventUiModel(
            eventKey = ContactLabels.LABEL_NAME_DAY,
            contactCount = 2,
            isEnabled = true,
            color = AppSettings.DEFAULT_NAMEDAY_CALENDAR_COLOR,
        ),
        DetectedOtherEventUiModel(
            eventKey = ContactLabels.customEventLabel("Jahrestag"),
            contactCount = 1,
            isEnabled = false,
            color = 0xFF4CAF50.toInt(),
        ),
        DetectedOtherEventUiModel(
            eventKey = ContactLabels.LABEL_OTHER_EVENT,
            contactCount = 3,
            isEnabled = true,
            color = AppSettings.DEFAULT_CUSTOM_EVENT_CALENDAR_COLOR,
        ),
    )

    // --- Disabled state ---

    @Test
    fun otherEventsSettings_disabled_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            OtherEventsSettingsScreenContent(
                uiState = OtherEventsUiState(
                    otherEventsEnabled = false,
                    showOtherEventsInHomeList = false,
                    detectedEvents = emptyList(),
                ),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    // --- Enabled with detected events ---

    @Test
    fun otherEventsSettings_enabled_withDetectedEvents_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            OtherEventsSettingsScreenContent(
                uiState = OtherEventsUiState(
                    otherEventsEnabled = true,
                    showOtherEventsInHomeList = true,
                    detectedEvents = sampleDetectedEvents,
                ),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    @Test
    fun otherEventsSettings_enabled_withDetectedEvents_darkMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = true) {
            OtherEventsSettingsScreenContent(
                uiState = OtherEventsUiState(
                    otherEventsEnabled = true,
                    showOtherEventsInHomeList = true,
                    detectedEvents = sampleDetectedEvents,
                ),
                showBackButton = true,
            )
        }
        captureScreenshot()
    }

    // --- Tablet layout ---

    @Test
    fun otherEventsSettings_tablet_enabled_withDetectedEvents_lightMode() {
        setScreenshotContent(windowSizeClass = tabletSize, darkTheme = false) {
            OtherEventsSettingsScreenContent(
                uiState = OtherEventsUiState(
                    otherEventsEnabled = true,
                    showOtherEventsInHomeList = true,
                    detectedEvents = sampleDetectedEvents,
                ),
                showBackButton = false,
            )
        }
        captureScreenshot()
    }
}
