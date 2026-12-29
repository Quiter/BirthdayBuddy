package com.heckmannch.birthdaybuddy.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.heckmannch.birthdaybuddy.util.AlarmScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * BroadcastReceiver and entry point for the Android AppWidget system.
 *
 * Connects the system widget lifecycle to Glance by binding [BirthdayWidget]
 * via [GlanceAppWidgetReceiver]. Also manages daily widget update scheduling:
 * - [onEnabled]: Activates the daily midnight alarm when the first widget instance is placed.
 * - [onDisabled]: Cancels the midnight alarm and any pending [BirthdayWidgetWorker] unique work
 *   when the last widget instance is removed from the homescreen.
 */
class BirthdayWidgetReceiver : GlanceAppWidgetReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BirthdayWidgetReceiverEntryPoint {
        fun alarmScheduler(): AlarmScheduler
    }

    override val glanceAppWidget: GlanceAppWidget = BirthdayWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val entryPoint = resolveEntryPoint(context) ?: return
        try {
            entryPoint.alarmScheduler().scheduleNextWidgetUpdateAlarmOnWidgetEnabled()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule widget update alarm in onEnabled", e)
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        try {
            BirthdayWidgetWorker.cancelScheduledWork(context)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cancel widget worker in onDisabled", e)
        }
        val entryPoint = resolveEntryPoint(context) ?: return
        try {
            entryPoint.alarmScheduler().cancelWidgetUpdateAlarm()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cancel widget update alarm in onDisabled", e)
        }
    }

    private fun resolveEntryPoint(context: Context): BirthdayWidgetReceiverEntryPoint? =
        try {
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                BirthdayWidgetReceiverEntryPoint::class.java,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to resolve Hilt EntryPoint dependencies", e)
            null
        }

    companion object {
        private const val TAG = "BirthdayWidgetReceiver"

        /**
         * Returns `true` if at least one [BirthdayWidgetReceiver] instance is currently placed
         * on the homescreen according to [AppWidgetManager].
         */
        @JvmStatic
        fun hasPlacedWidgets(context: Context): Boolean {
            val appWidgetManager = AppWidgetManager.getInstance(context) ?: return false
            val componentName = ComponentName(context, BirthdayWidgetReceiver::class.java)
            return appWidgetManager.getAppWidgetIds(componentName)?.isNotEmpty() == true
        }
    }
}
