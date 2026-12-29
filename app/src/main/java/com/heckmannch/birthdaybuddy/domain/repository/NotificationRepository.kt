package com.heckmannch.birthdaybuddy.domain.repository

import com.heckmannch.birthdaybuddy.domain.model.NotificationRule
import com.heckmannch.birthdaybuddy.domain.model.PendingNotification
import kotlinx.coroutines.flow.Flow

/**
 * Domain repository interface for managing notifications, rules, and schedules.
 */
interface NotificationRepository {
    val allRules: Flow<List<NotificationRule>>

    suspend fun syncScheduling()

    suspend fun getAllRulesImmediate(): List<NotificationRule>
    suspend fun insertRule(rule: NotificationRule)
    suspend fun updateRule(rule: NotificationRule)
    suspend fun deleteRule(rule: NotificationRule)

    // Pending Notifications
    suspend fun getActiveNotificationsImmediate(): List<PendingNotification>

    /**
     * Atomically inserts or updates a pending notification and returns its generated row ID.
     * Passing a [PendingNotification] with `id = 0` allocates a collision-free auto-generated ID.
     */
    suspend fun insertPendingNotification(notification: PendingNotification): Long

    /**
     * Deletes a pending notification entry by its unique [id], e.g. to roll back a reserved
     * record if posting the system notification fails or is suppressed.
     */
    suspend fun deletePendingNotificationById(id: Int)

    suspend fun getPendingNotificationById(id: Int): PendingNotification?

    /**
     * Retrieves all contact lookup keys (including prefixed keys such as "anniversary:..." or "nameday:...")
     * for notifications that have already been scheduled for the specified year and days-before lead time.
     *
     * @param year The calendar year of the notification event.
     * @param daysBefore The lead time in days.
     * @return A set of already scheduled contact lookup keys for fast in-memory lookups.
     */
    suspend fun getScheduledContactLookupKeys(year: Int, daysBefore: Int): Set<String>

    suspend fun incrementDismissCount(id: Int)
    suspend fun markAsDone(id: Int)
    suspend fun deleteOldNotifications(currentYear: Int)
}
