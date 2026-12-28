package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.otherevents

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.ui.components.colorpicker.ColorPickerDialog
import com.heckmannch.birthdaybuddy.ui.components.settings.FoldingVisibility
import com.heckmannch.birthdaybuddy.ui.components.settings.IconTextRow
import com.heckmannch.birthdaybuddy.ui.components.settings.SearchableSetting
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsFooter
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsGroup
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsNotice
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSection
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSemanticTone
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSubpageScaffold
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSwitchItem
import com.heckmannch.birthdaybuddy.ui.components.settings.SurfaceCard
import com.heckmannch.birthdaybuddy.ui.components.settings.ThemedIcon
import com.heckmannch.birthdaybuddy.ui.components.settings.ToggleSwitch
import com.heckmannch.birthdaybuddy.ui.screens.home.components.labels.toDisplayLabel
import com.heckmannch.birthdaybuddy.ui.theme.AlphaEmphasisDisabled
import com.heckmannch.birthdaybuddy.ui.theme.AlphaEmphasisHigh
import com.heckmannch.birthdaybuddy.ui.theme.AlphaSettingsOutlineMuted
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import com.heckmannch.birthdaybuddy.ui.theme.BorderWidthThin
import com.heckmannch.birthdaybuddy.ui.theme.CalendarPresetColors
import com.heckmannch.birthdaybuddy.ui.theme.IconSizeNormal
import com.heckmannch.birthdaybuddy.ui.theme.SettingsHeaderControlSize
import com.heckmannch.birthdaybuddy.ui.theme.SpacingSmall

/**
 * Entry point for the "Other Events" settings subpage.
 */
@Composable
fun OtherEventsSettingsScreen(
    viewModel: OtherEventsViewModel,
    showBackButton: Boolean = true,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var activeColorPickerEventKey by remember { mutableStateOf<String?>(null) }
    var activeColorPickerInitialColor by remember { mutableStateOf(Color.Unspecified) }

    OtherEventsSettingsScreenContent(
        uiState = uiState,
        showBackButton = showBackButton,
        onOtherEventsEnabledChanged = { enabled ->
            viewModel.onIntent(OtherEventsIntent.SetOtherEventsEnabled(enabled))
        },
        onShowOtherEventsInHomeListChanged = { enabled ->
            viewModel.onIntent(OtherEventsIntent.SetShowOtherEventsInHomeList(enabled))
        },
        onEventLabelEnabledChanged = { eventKey, enabled ->
            viewModel.onIntent(OtherEventsIntent.SetEventLabelEnabled(eventKey, enabled))
        },
        onEventColorClick = { eventKey, currentColor ->
            activeColorPickerEventKey = eventKey
            activeColorPickerInitialColor = currentColor
        },
        onNavigateBack = onNavigateBack,
    )

    activeColorPickerEventKey?.let { eventKey ->
        val presets = remember { CalendarPresetColors }
        ColorPickerDialog(
            initialColor = activeColorPickerInitialColor,
            title = stringResource(R.string.other_events_color_picker_title),
            onDismissRequest = { activeColorPickerEventKey = null },
            onColorSelected = { selectedColor ->
                viewModel.onIntent(
                    OtherEventsIntent.UpdateEventColor(eventKey, selectedColor.toArgb())
                )
                activeColorPickerEventKey = null
            },
            presets = presets,
        )
    }
}

/**
 * Stateless UI content for the "Other Events" settings subpage.
 *
 * Displays a global enable/disable toggle and an optional toggle to sort enabled non-birthday
 * events chronologically into the home screen list, followed by individual toggles and unified
 * color selectors (used for both in-app cards and calendar synchronization) for every non-birthday
 * date-field label discovered across the user's contacts.
 */
@VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
@Composable
internal fun OtherEventsSettingsScreenContent(
    uiState: OtherEventsUiState,
    showBackButton: Boolean = true,
    onOtherEventsEnabledChanged: (Boolean) -> Unit = {},
    onShowOtherEventsInHomeListChanged: (Boolean) -> Unit = {},
    onEventLabelEnabledChanged: (eventKey: String, enabled: Boolean) -> Unit = { _, _ -> },
    onEventColorClick: (eventKey: String, currentColor: Color) -> Unit = { _, _ -> },
    onNavigateBack: () -> Unit = {},
) {
    SettingsSubpageScaffold(
        title = stringResource(R.string.settings_other_events_title),
        showBackButton = showBackButton,
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSection(title = stringResource(R.string.settings_section_general)) {
            SettingsGroup {
                SettingsSwitchItem(
                    title = stringResource(R.string.other_events_enable),
                    icon = Icons.Rounded.Star,
                    checked = uiState.otherEventsEnabled,
                    onCheckedChange = onOtherEventsEnabledChanged,
                )
                FoldingVisibility(visible = uiState.otherEventsEnabled) {
                    SettingsSwitchItem(
                        title = stringResource(R.string.other_events_show_in_home_list),
                        subtitle = stringResource(R.string.other_events_show_in_home_list_desc),
                        icon = Icons.AutoMirrored.Rounded.ViewList,
                        checked = uiState.showOtherEventsInHomeList,
                        onCheckedChange = onShowOtherEventsInHomeListChanged,
                    )
                }
            }
            SettingsFooter(text = stringResource(R.string.other_events_desc))
        }

        FoldingVisibility(visible = uiState.otherEventsEnabled) {
            if (uiState.detectedEvents.isEmpty()) {
                SettingsNotice(
                    title = stringResource(R.string.other_events_empty_title),
                    message = stringResource(R.string.other_events_empty_desc),
                    icon = Icons.AutoMirrored.Rounded.EventNote,
                    tone = SettingsSemanticTone.Neutral,
                )
            } else {
                SettingsSection(title = stringResource(R.string.other_events_section_detected)) {
                    SettingsGroup {
                        uiState.detectedEvents.forEach { event ->
                            OtherEventSettingRow(
                                event = event,
                                onEnabledChanged = { enabled ->
                                    onEventLabelEnabledChanged(event.eventKey, enabled)
                                },
                                onColorClick = {
                                    onEventColorClick(event.eventKey, Color(event.color))
                                },
                            )
                        }
                    }
                    SettingsFooter(text = stringResource(R.string.other_events_colors_footer))
                }
            }
        }
    }
}

@Composable
private fun OtherEventSettingRow(
    event: DetectedOtherEventUiModel,
    onEnabledChanged: (Boolean) -> Unit,
    onColorClick: () -> Unit,
) {
    val displayName = event.eventKey.toDisplayLabel()
    val subtitle = pluralStringResource(
        R.plurals.labels_count_contacts,
        event.contactCount,
        event.contactCount,
    )
    val colorPickerDesc = stringResource(R.string.other_events_change_color_desc, displayName)
    val eventColor = Color(event.color)

    SearchableSetting(displayName, subtitle) {
        SurfaceCard(
            onClick = { onEnabledChanged(!event.isEnabled) },
        ) {
            IconTextRow(
                leadingContent = { ThemedIcon(icon = eventIconForKey(event.eventKey)) },
                title = displayName,
                description = subtitle,
                trailingContent = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(SpacingSmall),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onColorClick,
                            enabled = event.isEnabled,
                            modifier = Modifier
                                .size(SettingsHeaderControlSize)
                                .semantics { contentDescription = colorPickerDesc },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(IconSizeNormal)
                                    .alpha(if (event.isEnabled) AlphaEmphasisHigh else AlphaEmphasisDisabled)
                                    .background(color = eventColor, shape = CircleShape)
                                    .border(
                                        width = BorderWidthThin,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(
                                            alpha = AlphaSettingsOutlineMuted,
                                        ),
                                        shape = CircleShape,
                                    ),
                            )
                        }
                        ToggleSwitch(
                            checked = event.isEnabled,
                            onCheckedChange = onEnabledChanged,
                        )
                    }
                },
            )
        }
    }
}

private fun eventIconForKey(eventKey: String): ImageVector = when (eventKey) {
    ContactLabels.LABEL_ANNIVERSARY -> Icons.Rounded.Favorite
    ContactLabels.LABEL_NAME_DAY -> Icons.Rounded.Celebration
    else -> Icons.Rounded.Event
}

@Preview(name = "Enabled with Detected Events", showBackground = true)
@Composable
private fun OtherEventsSettingsEnabledPreview() {
    BirthdayBuddyTheme {
        OtherEventsSettingsScreenContent(
            uiState = OtherEventsUiState(
                otherEventsEnabled = true,
                showOtherEventsInHomeList = true,
                detectedEvents = listOf(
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
                        color = AppSettings.DEFAULT_CUSTOM_EVENT_CALENDAR_COLOR,
                    ),
                    DetectedOtherEventUiModel(
                        eventKey = ContactLabels.LABEL_OTHER_EVENT,
                        contactCount = 3,
                        isEnabled = true,
                        color = AppSettings.DEFAULT_CUSTOM_EVENT_CALENDAR_COLOR,
                    ),
                ),
            ),
        )
    }
}

@Preview(name = "Enabled Empty State", showBackground = true)
@Composable
private fun OtherEventsSettingsEmptyPreview() {
    BirthdayBuddyTheme {
        OtherEventsSettingsScreenContent(
            uiState = OtherEventsUiState(
                otherEventsEnabled = true,
                detectedEvents = emptyList(),
            ),
        )
    }
}

@Preview(name = "Disabled", showBackground = true)
@Composable
private fun OtherEventsSettingsDisabledPreview() {
    BirthdayBuddyTheme {
        OtherEventsSettingsScreenContent(
            uiState = OtherEventsUiState(
                otherEventsEnabled = false,
                detectedEvents = emptyList(),
            ),
        )
    }
}
