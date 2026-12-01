package com.heckmannch.birthdaybuddy.data.repository

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.NotificationRule
import com.heckmannch.birthdaybuddy.domain.repository.NotificationScheduler
import com.heckmannch.birthdaybuddy.domain.util.NotificationKeyUtils
import com.heckmannch.birthdaybuddy.notification.NotificationActions
import com.heckmannch.birthdaybuddy.notification.SnoozeWorker
import com.heckmannch.birthdaybuddy.util.AlarmScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Android implementation of [NotificationScheduler] backed by [AlarmScheduler] and [WorkManager].
 *
 * Snoozed and re-shown notifications are enqueued as unique work keyed by
 * [NotificationActions.snoozeWorkName] with [ExistingWorkPolicy.REPLACE] so repeated snooze or
 * dismiss interactions deduplicate cleanly and can be cancelled individually when a notification
 * is marked as done.
 */
class NotificationSchedulerImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val alarmScheduler: AlarmScheduler,
) : NotificationScheduler {
    override fun scheduleNext(rules: List<NotificationRule>) {
        alarmScheduler.scheduleNextNotificationAlarm(rules)
    }

    override fun cancelNotification() {
        alarmScheduler.cancelNotificationAlarm()
        cancelAllSnoozedNotifications()
    }

    /**
     * Cancels all pending WorkManager jobs tagged with [NotificationActions.WORK_TAG_SNOOZE].
     */
    override fun cancelAllSnoozedNotifications() {
        WorkManager.getInstance(context).cancelAllWorkByTag(NotificationActions.WORK_TAG_SNOOZE)
    }

    /**
     * Cancels any pending snooze or re-show WorkManager job for [pendingId].
     */
    override fun cancelSnoozedNotification(pendingId: Int) {
        WorkManager.getInstance(context).cancelUniqueWork(NotificationActions.snoozeWorkName(pendingId))
    }

    override fun snoozeNotification(pendingId: Int, daysBefore: Int, lookupKeys: List<String>) {
        val firstKey = lookupKeys.firstOrNull() ?: ""
        val eventType = NotificationKeyUtils.extractEventType(firstKey)
        val data = createSnoozeWorkData(pendingId, daysBefore, lookupKeys, eventType)

        val snoozeRequest = OneTimeWorkRequestBuilder<SnoozeWorker>()
            .setInitialDelay(2, TimeUnit.HOURS)
            .setInputData(data)
            .addTag(NotificationActions.WORK_TAG_SNOOZE)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            NotificationActions.snoozeWorkName(pendingId),
            ExistingWorkPolicy.REPLACE,
            snoozeRequest,
        )
    }

    override fun reshowNotification(
        pendingId: Int,
        daysBefore: Int,
        lookupKeys: List<String>,
        eventType: EventType,
        delayMillis: Long
    ) {
        val data = createSnoozeWorkData(pendingId, daysBefore, lookupKeys, eventType)

        val reShowRequest = OneTimeWorkRequestBuilder<SnoozeWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(NotificationActions.WORK_TAG_SNOOZE)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            NotificationActions.snoozeWorkName(pendingId),
            ExistingWorkPolicy.REPLACE,
            reShowRequest,
        )
    }

    /**
     * Builds compact [Data] for [SnoozeWorker].
     *
     * When [pendingId] is positive (persisted in Room), `contactLookupKeys` are omitted from
     * WorkManager [Data] because [SnoozeWorker] loads them directly from `PendingNotificationEntity`,
     * preventing large contact groups from ever hitting WorkManager's hard 10 KB [Data] limit.
     * For fallback calls without a valid database ID (`pendingId <= 0`), lookup keys are included
     * only up to [MAX_FALLBACK_LOOKUP_KEYS_BYTES].
     */
    private fun createSnoozeWorkData(
        pendingId: Int,
        daysBefore: Int,
        lookupKeys: List<String>,
        eventType: EventType
    ): Data {
        val builder = Data.Builder()
            .putInt(NotificationActions.EXTRA_DAYS_BEFORE, daysBefore)
            .putInt(NotificationActions.EXTRA_PENDING_ID, pendingId)
            .putString(NotificationActions.EXTRA_EVENT_TYPE, eventType.name)

        if (pendingId <= 0 && lookupKeys.isNotEmpty()) {
            val boundedKeys = truncateLookupKeysForWorkData(lookupKeys)
            if (boundedKeys.isNotEmpty()) {
                builder.putStringArray(NotificationActions.EXTRA_LOOKUP_KEYS, boundedKeys.toTypedArray())
            }
        }

        return builder.build()
    }

    private fun truncateLookupKeysForWorkData(lookupKeys: List<String>): List<String> {
        val result = ArrayList<String>(lookupKeys.size)
        var usedBytes = 0
        for (key in lookupKeys) {
            val entryBytes = key.toByteArray(Charsets.UTF_8).size + WORK_DATA_STRING_OVERHEAD_BYTES
            if (usedBytes + entryBytes > MAX_FALLBACK_LOOKUP_KEYS_BYTES) {
                break
            }
            result.add(key)
            usedBytes += entryBytes
        }
        return result
    }

    private companion object {
        /** Conservative byte budget for fallback lookup keys so WorkManager Data stays well under 10 KB. */
        private const val MAX_FALLBACK_LOOKUP_KEYS_BYTES = 6 * 1024
        private const val WORK_DATA_STRING_OVERHEAD_BYTES = 8
    }
}
