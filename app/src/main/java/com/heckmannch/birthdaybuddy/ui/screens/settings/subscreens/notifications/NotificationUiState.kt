package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.notifications

import androidx.compose.runtime.Immutable
import com.heckmannch.birthdaybuddy.domain.model.NotificationRule

/**
 * Immutable UI state for the Notification settings screen.
 *
 * @property notificationsEnabled Whether birthday reminder notifications are enabled.
 * @property persistentNotifications Whether reminders should be shown as persistent/ongoing notifications.
 * @property notificationRules The configured reminder rules.
 * @property hasSystemNotificationPermission Whether the app is allowed to post system notifications.
 * @property canScheduleExactAlarms Whether the app is permitted to schedule exact alarms (`SCHEDULE_EXACT_ALARM`).
 */
@Immutable
data class NotificationUiState(
    val notificationsEnabled: Boolean = false,
    val persistentNotifications: Boolean = true,
    // List ist ein instabiler Typ für den Compose-Compiler. @Immutable ist dennoch sicher,
    // da diese Data Class schreibgeschützt (read-only) ist und Änderungen nur per Kopie (copy) erfolgen.
    val notificationRules: List<NotificationRule> = emptyList(),
    val hasSystemNotificationPermission: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
)

