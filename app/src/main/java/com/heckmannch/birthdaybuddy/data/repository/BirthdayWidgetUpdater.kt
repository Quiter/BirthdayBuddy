package com.heckmannch.birthdaybuddy.data.repository

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.heckmannch.birthdaybuddy.di.IoDispatcher
import com.heckmannch.birthdaybuddy.domain.repository.WidgetUpdater
import com.heckmannch.birthdaybuddy.util.AlarmScheduler
import com.heckmannch.birthdaybuddy.widget.BirthdayWidget
import com.heckmannch.birthdaybuddy.widget.BirthdayWidgetReceiver
import com.heckmannch.birthdaybuddy.widget.BirthdayWidgetWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Implementation of [WidgetUpdater] that coordinates Glance widget updates and exact midnight alarms.
 *
 * Widget-Update-Strategie (Single-Path):
 * - [updateWidget]: Führt eine direkte, unmittelbare Aktualisierung aller [BirthdayWidget]-Instanzen
 *   durch ([androidx.glance.appwidget.updateAll]).
 * - [scheduleDailyUpdate]: Prüft zunächst über [BirthdayWidgetReceiver.hasPlacedWidgets], ob mindestens
 *   ein Widget auf dem Homescreen platziert ist. Nur dann wird [AlarmScheduler.scheduleNextWidgetUpdateAlarm]
 *   für 00:01 Uhr beauftragt; anderenfalls werden bestehende Widget-Alarme und geplante
 *   [BirthdayWidgetWorker]-Jobs sauber storniert.
 * - WorkManager wird nicht zur Vorab-Planung verwendet, sondern kommt erst bei Auslösen des Alarms
 *   als robuster Execution- und Retry-Runner zum Einsatz.
 */
class BirthdayWidgetUpdater @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val alarmScheduler: AlarmScheduler,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : WidgetUpdater {
    override suspend fun updateWidget(): Unit = withContext(ioDispatcher) {
        try {
            BirthdayWidget().updateAll(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Widget update failed", e)
            throw e
        }
    }

    override fun scheduleDailyUpdate() {
        try {
            if (!BirthdayWidgetReceiver.hasPlacedWidgets(context)) {
                alarmScheduler.cancelWidgetUpdateAlarm()
                BirthdayWidgetWorker.cancelScheduledWork(context)
                return
            }
            alarmScheduler.scheduleNextWidgetUpdateAlarm()
        } catch (e: Exception) {
            Log.e(TAG, "Widget scheduling failed", e)
        }
    }

    private companion object {
        private const val TAG = "BirthdayWidgetUpdater"
    }
}
