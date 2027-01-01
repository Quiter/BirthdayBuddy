package com.heckmannch.birthdaybuddy.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity representing global application settings and user preferences.
 * Only a single record with [id] = 0 is maintained in the database.
 */
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 0, // Single record with ID 0
    val notificationsEnabled: Boolean = false,
    val persistentNotifications: Boolean = true, // Notifications must be explicitly dismissed/acknowledged
    val onboardingCompleted: Boolean = false, // Flag indicating whether initial onboarding has been completed
    val lastSyncTimestamp: Long = 0L, // Timestamp of the last successful synchronization
    val calendarSyncEnabled: Boolean = false,
    val calendarId: Long? = null,
    val otherEventsEnabled: Boolean = false,
    val showOtherEventsInHomeList: Boolean = false,
    val disabledOtherEventLabels: List<String> = emptyList(),
    val ignoredCouplePairs: List<String> = emptyList(),
    val birthdayCalendarColor: Int = 0xFFE91E63.toInt(),
    val anniversaryCalendarColor: Int = 0xFFD81B60.toInt(),
    val nameDayCalendarColor: Int = 0xFF457B9D.toInt(),
    @ColumnInfo(name = "customEventCalendarColors")
    val customEventCalendarColorsJson: String = "{}",
    @ColumnInfo(name = "themeMode")
    val themeModeString: String = "SYSTEM",
    val themeAmoled: Boolean = false,
    val themeAccent: String = "SYSTEM",
    val labelsEnabled: Boolean = true,
    val hideEmptyLabels: Boolean = false,
    val autoCoupleCheckEnabled: Boolean = true,
    val lastCoupleCheckTimestamp: Long = 0L,
)
