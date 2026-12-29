package com.heckmannch.birthdaybuddy.data.permission

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Android implementation of [PermissionChecker] using the application context
 * to check permission statuses against Android APIs.
 *
 * Design: Decouples the UI and domain layers from platform-specific APIs. Note that this implementation
 * class does NOT have `@Singleton` annotation on it directly (as per guideline 254), because it is
 * provided with `@Singleton` scope in the Hilt bindings module.
 *
 * @property context The application context injected via Hilt.
 */
class AndroidPermissionChecker @Inject constructor(
    @param:ApplicationContext private val context: Context
) : PermissionChecker {

    override fun hasContactsPermission(): Boolean =
        isGranted(Manifest.permission.READ_CONTACTS)

    override fun hasWriteContactsPermission(): Boolean =
        isGranted(Manifest.permission.WRITE_CONTACTS)

    override fun hasNotificationPermission(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    override fun hasCalendarPermission(): Boolean =
        isGranted(Manifest.permission.READ_CALENDAR) &&
            isGranted(Manifest.permission.WRITE_CALENDAR)

    override fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService<AlarmManager>()?.canScheduleExactAlarms() == true

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            permission
        ) == PackageManager.PERMISSION_GRANTED
}
