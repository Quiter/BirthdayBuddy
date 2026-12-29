package com.heckmannch.birthdaybuddy.domain.repository

import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.NotificationRule

/**
 * Domain interface for scheduling and managing notifications.
 */
interface NotificationScheduler {
    /**
     * Schedules the next notification alarm based on the configured [rules].
     */
    fun scheduleNext(rules: List<NotificationRule>)

    /**
     * Cancels the scheduled notification alarm as well as all pending snoozed notification jobs.
     */
    fun cancelNotification()

    /**
     * Cancels all pending snoozed or re-shown notification jobs scheduled via WorkManager.
     */
    fun cancelAllSnoozedNotifications()

    /**
     * Cancels a pending snoozed or re-shown notification job for the given [pendingId].
     *
     * @param pendingId The unique database ID of the pending notification.
     */
    fun cancelSnoozedNotification(pendingId: Int)

    /**
     * Schedules a snoozed reminder for the specified notification, replacing any existing
     * snooze or re-show job queued for the same [pendingId].
     */
    fun snoozeNotification(pendingId: Int, daysBefore: Int, lookupKeys: List<String>)

    /**
     * Re-shows a dismissed persistent notification after [delayMillis], replacing any existing
     * snooze or re-show job queued for the same [pendingId].
     */
    fun reshowNotification(
        pendingId: Int,
        daysBefore: Int,
        lookupKeys: List<String>,
        eventType: EventType,
        delayMillis: Long = 500L
    )
}

