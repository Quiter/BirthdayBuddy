package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.labels

import androidx.annotation.VisibleForTesting
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.ui.components.settings.FoldingVisibility
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsFooter
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsGroup
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSection
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSubpageScaffold
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSwitchItem
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme

/**
 * Entry point for the "Manage Labels" settings subpage.
 */
@Composable
fun LabelSettingsScreen(
    viewModel: LabelViewModel,
    showBackButton: Boolean = true,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LabelSettingsScreenContent(
        uiState = uiState,
        showBackButton = showBackButton,
        onLabelsEnabledChanged = { enabled ->
            viewModel.onIntent(LabelIntent.SetLabelsEnabled(enabled))
        },
        onHideEmptyLabelsChanged = { hide ->
            viewModel.onIntent(LabelIntent.SetHideEmptyLabels(hide))
        },
        onNavigateBack = onNavigateBack,
    )
}

/**
 * Stateless UI content for the "Manage Labels" settings subpage.
 *
 * Displays the global enable/disable toggle for label management and, when enabled,
 * an option to hide empty labels (labels with 0 assigned contacts) on the Labels screen.
 */
@VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
@Composable
internal fun LabelSettingsScreenContent(
    uiState: LabelUiState,
    showBackButton: Boolean = true,
    onLabelsEnabledChanged: (Boolean) -> Unit = {},
    onHideEmptyLabelsChanged: (Boolean) -> Unit = {},
    onNavigateBack: () -> Unit = {},
) {
    SettingsSubpageScaffold(
        title = stringResource(R.string.settings_labels_title),
        showBackButton = showBackButton,
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSection(title = stringResource(R.string.settings_section_general)) {
            SettingsGroup {
                SettingsSwitchItem(
                    title = stringResource(R.string.labels_enable),
                    icon = Icons.AutoMirrored.Rounded.Label,
                    checked = uiState.labelsEnabled,
                    onCheckedChange = onLabelsEnabledChanged,
                )
                FoldingVisibility(visible = uiState.labelsEnabled) {
                    SettingsSwitchItem(
                        title = stringResource(R.string.labels_hide_empty),
                        subtitle = stringResource(R.string.labels_hide_empty_desc),
                        icon = Icons.Rounded.VisibilityOff,
                        checked = uiState.hideEmptyLabels,
                        onCheckedChange = onHideEmptyLabelsChanged,
                    )
                }
            }
            SettingsFooter(text = stringResource(R.string.labels_enable_desc))
        }
    }
}

@Preview(name = "Enabled - Default", showBackground = true)
@Composable
private fun LabelSettingsEnabledPreview() {
    BirthdayBuddyTheme {
        LabelSettingsScreenContent(
            uiState = LabelUiState(
                labelsEnabled = true,
                hideEmptyLabels = false,
            ),
        )
    }
}

@Preview(name = "Enabled - Hide Empty Labels", showBackground = true)
@Composable
private fun LabelSettingsHideEmptyPreview() {
    BirthdayBuddyTheme {
        LabelSettingsScreenContent(
            uiState = LabelUiState(
                labelsEnabled = true,
                hideEmptyLabels = true,
            ),
        )
    }
}

@Preview(name = "Disabled", showBackground = true)
@Composable
private fun LabelSettingsDisabledPreview() {
    BirthdayBuddyTheme {
        LabelSettingsScreenContent(
            uiState = LabelUiState(
                labelsEnabled = false,
                hideEmptyLabels = false,
            ),
        )
    }
}
