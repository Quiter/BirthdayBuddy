package com.heckmannch.birthdaybuddy.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.Settings
import android.util.Log

private const val TAG = "ContextExtensions"

/**
 * Recursively unwraps this [Context] to locate the underlying [Activity], if any.
 * Useful in Compose and Hilt environments where contexts are often wrapped in [ContextWrapper]s.
 */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Safely opens the system application details settings screen for this app.
 *
 * Adds [Intent.FLAG_ACTIVITY_NEW_TASK] when this context does not wrap an [Activity], and logs
 * a warning without crashing if no handler is available or permission is denied.
 */
fun Context.openAppSettings() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        if (findActivity() == null) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "Unable to open application details settings.", e)
    } catch (e: SecurityException) {
        Log.w(TAG, "Security error while opening application details settings.", e)
    }
}

/**
 * Opens the default calendar application at the current time, falling back to
 * [Intent.CATEGORY_APP_CALENDAR] if the calendar time-view URI cannot be handled.
 */
fun Context.openDefaultCalendarApp() {
    try {
        val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
        ContentUris.appendId(builder, System.currentTimeMillis())
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = builder.build()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    } catch (e: Exception) {
        Log.w(TAG, "Unable to open default calendar time view, trying fallback category.", e)
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALENDAR)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e2: Exception) {
            Log.e(TAG, "Could not open calendar app", e2)
        }
    }
}
