package com.heckmannch.birthdaybuddy.screenshot.labels

import com.heckmannch.birthdaybuddy.screenshot.BaseScreenshotTest
import com.heckmannch.birthdaybuddy.ui.model.HomeUiState
import com.heckmannch.birthdaybuddy.ui.model.LabelManagementModel
import com.heckmannch.birthdaybuddy.ui.screens.home.HomeActions
import com.heckmannch.birthdaybuddy.ui.screens.labels.LabelsScreenContent
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.labels.LabelItemUiModel
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.labels.LabelUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot tests for [LabelsScreenContent].
 *
 * Covers:
 * - Categorized labels with active, hidden, and ignored labels (Light + Dark mode)
 * - Empty state without configured or discovered labels
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LabelsScreenScreenshotTest : BaseScreenshotTest() {

    private val defaultHomeUiState = HomeUiState(
        contacts = emptyList(),
        hasContactPermission = true,
    )

    private val categorizedLabelUiState = LabelUiState(
        activeLabels = listOf(
            LabelItemUiModel(
                label = LabelManagementModel(
                    name = "Familie",
                    isHiddenFromFilter = false,
                    isIgnored = false,
                    isSystem = true,
                    notificationsEnabled = true,
                    showInWidget = true,
                ),
                contactsCount = 3,
            ),
        ),
        hiddenLabels = listOf(
            LabelItemUiModel(
                label = LabelManagementModel(
                    name = "Arbeit",
                    isHiddenFromFilter = true,
                    isIgnored = false,
                    isSystem = false,
                    notificationsEnabled = false,
                    showInWidget = false,
                ),
                contactsCount = 1,
            ),
        ),
        ignoredLabels = listOf(
            LabelItemUiModel(
                label = LabelManagementModel(
                    name = "Spam",
                    isHiddenFromFilter = false,
                    isIgnored = true,
                    isSystem = false,
                    notificationsEnabled = false,
                    showInWidget = false,
                ),
                contactsCount = 0,
            ),
        ),
        allLabeledContactsCount = 4,
    )

    // --- Categorized labels (active, hidden, ignored) ---

    @Test
    fun labelsScreen_withCategorizedLabels_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            LabelsScreenContent(
                uiState = defaultHomeUiState,
                labelUiState = categorizedLabelUiState,
                actions = HomeActions.previewDefaults(),
            )
        }
        captureScreenshot()
    }

    @Test
    fun labelsScreen_withCategorizedLabels_darkMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = true) {
            LabelsScreenContent(
                uiState = defaultHomeUiState,
                labelUiState = categorizedLabelUiState,
                actions = HomeActions.previewDefaults(),
            )
        }
        captureScreenshot()
    }

    // --- Empty state ---

    @Test
    fun labelsScreen_emptyState_lightMode() {
        setScreenshotContent(windowSizeClass = phoneSize, darkTheme = false) {
            LabelsScreenContent(
                uiState = defaultHomeUiState,
                labelUiState = LabelUiState(
                    activeLabels = emptyList(),
                    otherEventLabels = emptyList(),
                    hiddenLabels = emptyList(),
                    ignoredLabels = emptyList(),
                    allLabeledContactsCount = 0,
                ),
                actions = HomeActions.previewDefaults(),
            )
        }
        captureScreenshot()
    }
}
