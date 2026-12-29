package com.heckmannch.birthdaybuddy.notification

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.WorkerParameters
import com.heckmannch.birthdaybuddy.domain.model.PendingNotification
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.NotificationRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.usecase.CleanupOldNotificationsUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.GetPendingNotificationsUseCase
import com.heckmannch.birthdaybuddy.util.AlarmScheduler
import com.heckmannch.birthdaybuddy.util.Clock
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds

/**
 * Worker to evaluate rules and post notifications for upcoming birthdays and events.
 *
 * Each due event atomically reserves a collision-free `pendingId` via SQLite `AUTOINCREMENT`
 * (`insertPendingNotification` with `id = 0`) before posting the system notification, and rolls
 * back the reserved row via `deletePendingNotificationById` if posting is suppressed or fails.
 */
@HiltWorker
class NotificationWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted workerParameters: WorkerParameters,
    private val contactRepository: ContactRepository,
    private val notificationRepository: NotificationRepository,
    private val settingsRepository: SettingsRepository,
    private val notificationHelper: NotificationHelper,
    private val cleanupOldNotificationsUseCase: CleanupOldNotificationsUseCase,
    private val getPendingNotificationsUseCase: GetPendingNotificationsUseCase,
    private val alarmScheduler: AlarmScheduler,
    private val clock: Clock,
) : CoroutineWorker(context, workerParameters) {

    override suspend fun doWork(): Result {
        return try {
            // Vorjahres-Einträge bereinigen, damit die Tabelle nicht unbegrenzt wächst.
            val now = clock.nowLocalDateTime()
            val currentYear = now.year
            cleanupOldNotificationsUseCase(currentYear)

            // Sync contacts before evaluating rules to make sure we work with the latest data
            contactRepository.syncContacts()

            // Evaluieren der fälligen Benachrichtigungen via Use Case
            val pendingEvents = getPendingNotificationsUseCase(now)

            // Für jedes fällige Event isoliert erst atomar eine eindeutige autoGenerate-pendingId in Room
            // reservieren und anschließend die Benachrichtigung anzeigen. Falls das Posten scheitert oder
            // abgelehnt wird, wird der reservierte Eintrag sauber zurückgerollt. Durch die per-Event-
            // Fehlerisolation blockiert ein Fehler niemals die übrigen Benachrichtigungen desselben Tages.
            val today = now.toLocalDate()
            var hasEventFailures = false

            pendingEvents.forEachIndexed { index, event ->
                if (index > 0) {
                    // Kurze Taktung verhindert, dass Androids NotificationManager-Rate-Limit (5/Sek.)
                    // bei vielen Ereignissen am selben Tag Benachrichtigungen stillschweigend verwirft.
                    delay(INTER_NOTIFICATION_DELAY)
                }

                var reservedPendingId: Int? = null
                try {
                    val pending = PendingNotification(
                        contactLookupKeys = event.dbKeys,
                        daysBefore = event.daysBefore,
                        year = currentYear,
                    )

                    val rowId = notificationRepository.insertPendingNotification(pending)
                    require(rowId in 1L..Int.MAX_VALUE) {
                        "Invalid auto-generated pending notification rowId: $rowId"
                    }
                    val pendingId = rowId.toInt()
                    reservedPendingId = pendingId

                    val posted = notificationHelper.showBirthdayNotification(
                        contacts = event.contacts,
                        daysBefore = event.daysBefore,
                        pendingId = pendingId,
                        eventType = event.eventType,
                        customEventKey = event.customEventKey,
                        today = today,
                    )

                    if (posted) {
                        reservedPendingId = null
                    } else {
                        notificationRepository.deletePendingNotificationById(pendingId)
                        reservedPendingId = null
                        Log.w(
                            TAG,
                            "Removed pending notification (id=$pendingId, eventType=${event.eventType}, daysBefore=${event.daysBefore}) because notification could not be posted",
                        )
                    }
                } catch (e: CancellationException) {
                    reservedPendingId?.let { rollbackId ->
                        withContext(NonCancellable) {
                            try {
                                notificationRepository.deletePendingNotificationById(rollbackId)
                            } catch (rollbackEx: Exception) {
                                Log.e(
                                    TAG,
                                    "Failed to roll back pending notification on cancellation (id=$rollbackId)",
                                    rollbackEx,
                                )
                            }
                        }
                    }
                    throw e
                } catch (e: Exception) {
                    hasEventFailures = true
                    reservedPendingId?.let { rollbackId ->
                        try {
                            notificationRepository.deletePendingNotificationById(rollbackId)
                        } catch (rollbackEx: CancellationException) {
                            throw rollbackEx
                        } catch (rollbackEx: Exception) {
                            Log.e(
                                TAG,
                                "Failed to roll back pending notification (id=$rollbackId)",
                                rollbackEx,
                            )
                        }
                    }
                    Log.e(
                        TAG,
                        "Failed to dispatch notification (eventType=${event.eventType}, daysBefore=${event.daysBefore})",
                        e,
                    )
                }
            }

            // Plane den nächsten Lauf sauber und deterministisch über APPEND_OR_REPLACE.
            // Dadurch verkettet WorkManager die nächste Ausführung, ohne den aktuell laufenden Worker
            // abzubrechen oder auf einen in-memory Delay im applicationScope angewiesen zu sein,
            // der bei einem Prozess-Kill verloren gehen könnte.
            scheduleNextRun()

            if (hasEventFailures) Result.retry() else Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to evaluate notifications in NotificationWorker", e)
            try {
                scheduleNextRun()
            } catch (scheduleEx: CancellationException) {
                throw scheduleEx
            } catch (scheduleEx: Exception) {
                Log.e(TAG, "Failed to schedule next notification worker run", scheduleEx)
            }
            Result.retry()
        }
    }

    private suspend fun scheduleNextRun() {
        val settings = settingsRepository.getSettingsImmediate()
        if (!settings.notificationsEnabled) {
            val workManager = WorkManager.getInstance(applicationContext)
            workManager.cancelUniqueWork(WORK_NAME)
            workManager.cancelAllWorkByTag(NotificationActions.WORK_TAG_SNOOZE)
            alarmScheduler.cancelNotificationAlarm()
            return
        }

        val rules = notificationRepository.getAllRulesImmediate()
        alarmScheduler.scheduleNextNotificationAlarm(rules)
    }

    companion object {
        private const val TAG = "NotificationWorker"
        private const val WORK_NAME = NotificationActions.WORK_NAME_NOTIFICATION_UPDATE
        /** Pacing delay between consecutive notifications to stay safely under Android's 5/s enqueue limit. */
        internal val INTER_NOTIFICATION_DELAY = 250.milliseconds

        /**
         * Reiht den Worker sofort zur Ausführung ein (wird vom [NotificationAlarmReceiver] aufgerufen).
         */
        @JvmStatic
        fun enqueueImmediateWork(context: Context) {
            val request = OneTimeWorkRequestBuilder<NotificationWorker>()
                // Linearer Backoff (10s), um zeitkritische Benachrichtigungen bei temporären Fehlern rasch zu wiederholen
                .setBackoffCriteria(BackoffPolicy.LINEAR, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
                .addTag(NotificationActions.WORK_TAG_NOTIFICATION)
                .build()

            // APPEND_OR_REPLACE verhindert, dass zeitnahe Auslöser einen laufenden syncContacts()- oder
            // Notification-Dispatch-Lauf mitten in der Ausführung abbrechen, und ersetzt dennoch fehlgeschlagene Ketten.
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request,
            )
        }
    }
}
