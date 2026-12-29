package com.heckmannch.birthdaybuddy.domain.permission

/**
 * Interface for checking Android system permissions.
 *
 * Design: Decouples ViewModels and other domain logic from direct Android platform API calls
 * (such as `ContextCompat.checkSelfPermission`), improving testability and adhering to
 * Clean Architecture principles.
 */
interface PermissionChecker {
    /**
     * Checks if the app has permission to read contacts.
     *
     * Intentionally checks only `READ_CONTACTS` so read-only contact synchronization
     * continues to work even if write access has not been granted.
     *
     * @return true if the read contacts permission is granted, false otherwise.
     */
    fun hasContactsPermission(): Boolean

    /**
     * Checks if the app has permission to write contacts.
     *
     * @return true if the write contacts permission is granted, false otherwise.
     */
    fun hasWriteContactsPermission(): Boolean

    /**
     * Checks if the app has permission to post notifications.
     *
     * @return true if notification permission is granted, false otherwise.
     */
    fun hasNotificationPermission(): Boolean

    /**
     * Checks if the app has permission to read and write calendars.
     *
     * @return true if calendar permissions are granted, false otherwise.
     */
    fun hasCalendarPermission(): Boolean

    /**
     * Checks if the app is permitted to schedule exact alarms (`SCHEDULE_EXACT_ALARM`).
     *
     * On Android 12 (API 31) and higher, verifies [android.app.AlarmManager.canScheduleExactAlarms].
     * On earlier versions, exact alarms do not require special access and this returns `true`.
     *
     * @return true if exact alarms can be scheduled, false otherwise.
     */
    fun canScheduleExactAlarms(): Boolean
}
