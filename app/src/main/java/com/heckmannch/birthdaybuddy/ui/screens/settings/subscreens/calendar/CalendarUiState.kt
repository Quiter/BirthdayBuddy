package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.calendar

import androidx.compose.runtime.Immutable
import com.heckmannch.birthdaybuddy.domain.model.AppSettings

/**
 * Coherent UI state for the Calendar Synchronization settings subpage.
 *
 * Non-birthday event colors (anniversaries, name days, and custom events) are configured
 * under "Other Events" and shared between in-app cards and calendar synchronization.
 */
@Immutable
data class CalendarUiState(
    val calendarSyncEnabled: Boolean = false,
    val birthdayCalendarColor: Int = AppSettings.DEFAULT_BIRTHDAY_CALENDAR_COLOR,
    val hasCalendarPermission: Boolean = false,
)
