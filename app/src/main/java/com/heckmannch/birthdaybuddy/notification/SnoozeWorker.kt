package com.heckmannch.birthdaybuddy.notification

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.NotificationRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.util.NotificationKeyUtils
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Worker responsible for re-posting snoozed or dismissed birthday/event notifications.
 *
 * Verifies global notification settings and the pending notification's completion state
 * before querying contacts or displaying a notification. Contact lookup keys are loaded
 * primarily from [NotificationRepository] using `pendingId` so large contact groups never
 * exceed WorkManager's 10 KB `Data` limit, with backward-compatible fallback to
 * [NotificationActions.EXTRA_LOOKUP_KEYS] for previously enqueued or unpersisted jobs.
 */
@HiltWorker
class SnoozeWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted workerParameters: WorkerParameters,
    private val contactRepository: ContactRepository,
    private val notificationRepository: NotificationRepository,
    private val settingsRepository: SettingsRepository,
    private val notificationHelper: NotificationHelper,
) : CoroutineWorker(context, workerParameters) {

    override suspend fun doWork(): Result {
        val settings = settingsRepository.getSettingsImmediate()
        if (!settings.notificationsEnabled) {
            return Result.success()
        }

        val pendingId = inputData.getInt(NotificationActions.EXTRA_PENDING_ID, -1)
        val pendingNotification = if (pendingId > 0) {
            notificationRepository.getPendingNotificationById(pendingId)
        } else {
            null
        }

        if (pendingNotification?.isDone == true) {
            return Result.success()
        }

        val daysBefore = if (inputData.keyValueMap.containsKey(NotificationActions.EXTRA_DAYS_BEFORE)) {
            inputData.getInt(NotificationActions.EXTRA_DAYS_BEFORE, 0)
        } else {
            pendingNotification?.daysBefore ?: 0
        }

        // Primary source: Room PendingNotificationEntity (unbounded size).
        // Fallback: legacy EXTRA_LOOKUP_KEYS in WorkManager Data for already-enqueued jobs
        // or fallback notifications without a persisted database row.
        val legacyLookupKeys = inputData.getNullableStringArray(NotificationActions.EXTRA_LOOKUP_KEYS)
            ?.filterNotNull()

        val lookupKeys = when {
            pendingNotification != null -> pendingNotification.contactLookupKeys
            legacyLookupKeys != null -> legacyLookupKeys
            else -> return Result.failure()
        }

        if (lookupKeys.isEmpty()) {
            return Result.success()
        }

        val rawKeys = lookupKeys.map { NotificationKeyUtils.extractRawKey(it) }.toSet()
        val allContacts = contactRepository.getAllContactsImmediate()
        val targetContacts = allContacts.filter { it.lookupKey in rawKeys }

        if (targetContacts.isNotEmpty()) {
            val firstKey = lookupKeys.firstOrNull() ?: ""
            val eventTypeStr = inputData.getString(NotificationActions.EXTRA_EVENT_TYPE)
            val eventType = if (eventTypeStr != null) {
                try {
                    EventType.valueOf(eventTypeStr)
                } catch (_: IllegalArgumentException) {
                    EventType.BIRTHDAY
                }
            } else {
                NotificationKeyUtils.extractEventType(firstKey)
            }
            val customEventKey = NotificationKeyUtils.extractCustomEventKey(firstKey)
            val posted = notificationHelper.showBirthdayNotification(
                contacts = targetContacts,
                daysBefore = daysBefore,
                pendingId = pendingId,
                eventType = eventType,
                customEventKey = customEventKey,
            )
            if (!posted) {
                Log.w(
                    TAG,
                    "Could not post snoozed notification (pendingId=$pendingId, eventType=$eventType, daysBefore=$daysBefore)",
                )
            }
        }

        return Result.success()
    }

    private companion object {
        private const val TAG = "SnoozeWorker"
    }
}
