package com.heckmannch.birthdaybuddy.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import com.heckmannch.birthdaybuddy.MainActivity
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.repository.NotificationRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.util.NotificationKeyUtils
import com.heckmannch.birthdaybuddy.util.IntentExtras
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds, posts, and synchronizes birthday and event notifications via Android's [NotificationManager].
 *
 * Manages channel creation, per-notification disjoint [PendingIntent] request codes, persistent
 * notification flags, and the shared [GROUP_KEY_BIRTHDAY_EVENTS] group summary ([SUMMARY_NOTIFICATION_ID]).
 */
@Singleton
class NotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val notificationRepository: NotificationRepository,
    private val settingsRepository: SettingsRepository,
    private val notificationTextFormatter: NotificationTextFormatter
) {

    companion object {
        const val CHANNEL_ID = NotificationActions.CHANNEL_ID
        /** Shared notification group key so multiple events on the same day bundle cleanly with a summary. */
        const val GROUP_KEY_BIRTHDAY_EVENTS = "com.heckmannch.birthdaybuddy.GROUP_BIRTHDAY_EVENTS"
        /** Reserved notification ID for the group summary card (strictly disjoint from DB IDs >= 1). */
        const val SUMMARY_NOTIFICATION_ID = 0
        /** Request-code offset (mod 10) for the notification content [PendingIntent]. */
        const val OFFSET_CONTENT = 0
        const val OFFSET_SNOOZE = 1
        const val OFFSET_DONE = 2
        const val OFFSET_DISMISSED = 3
        const val OFFSET_SETTINGS = 4
        const val FALLBACK_NOTIFICATION_ID_BASE = 200
    }

    /**
     * Builds and posts a birthday/event notification with distinct [PendingIntent] request codes
     * (`notificationId * 10 + OFFSET_*`) so content, action, and delete intents never collide across IDs.
     *
     * Every posted notification is assigned to [GROUP_KEY_BIRTHDAY_EVENTS] with a deterministic sort key.
     * When two or more child notifications are active simultaneously, an expandable `InboxStyle` group
     * summary ([SUMMARY_NOTIFICATION_ID]) is published so all concurrent events remain clearly visible.
     * Once active, the summary is kept updated (even down to a single remaining child) and is only
     * cancelled when zero children remain, avoiding the Android platform quirk where
     * `NotificationManager.cancel(SUMMARY_NOTIFICATION_ID)` cascades to all remaining group children.
     *
     * @return `true` if [NotificationManager.notify] was invoked, or `false` if the
     * [NotificationManager] service is unavailable or system notifications are disabled.
     */
    suspend fun showBirthdayNotification(
        contacts: List<Contact>,
        daysBefore: Int,
        pendingId: Int = -1,
        eventType: EventType = EventType.BIRTHDAY,
        customEventKey: String? = null,
        today: LocalDate = LocalDate.now(),
    ): Boolean {
        val settings = settingsRepository.settings.first()
        val isPersistent = settings.persistentNotifications

        // Wisch-Zähler prüfen für Hilfetext
        val pendingNotification =
            if (pendingId > 0) notificationRepository.getPendingNotificationById(pendingId) else null
        val dismissCount = pendingNotification?.dismissCount ?: 0
        val showHint = isPersistent && dismissCount >= 3

        val notificationManager =
            context.getSystemService<NotificationManager>() ?: return false

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_HIGH // Höhere Wichtigkeit für persistente Erinnnerungen
        ).apply {
            description = context.getString(R.string.notif_channel_desc)
        }
        notificationManager.createNotificationChannel(channel)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        // Wir nutzen die Datenbank-ID (pendingId > 0) als eindeutige System-Notification-ID.
        // Falls keine gültige pendingId da ist (Snooze-Fallback / <= 0), nutzen wir die Fallback-Basis,
        // damit niemals eine Kollision mit SUMMARY_NOTIFICATION_ID (0) auftritt.
        val notificationId = if (pendingId > 0) pendingId else (FALLBACK_NOTIFICATION_ID_BASE + daysBefore)

        // Jeder PendingIntent-Typ belegt eine eigene Restklasse modulo 10 (OFFSET_CONTENT = 0..OFFSET_SETTINGS = 4),
        // sodass z. B. pendingId = 14 (140) nicht mit pendingId = 1 Settings-Intent (14) kollidiert.
        val pendingIntent = PendingIntent.getActivity(
            context, notificationId * 10 + OFFSET_CONTENT, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action-Intent: Erledigt
        val doneIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActions.ACTION_DONE
            putExtra(NotificationActions.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationActions.EXTRA_PENDING_ID, pendingId)
        }
        val donePendingIntent = PendingIntent.getBroadcast(
            context, notificationId * 10 + OFFSET_DONE, doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dbKeys = contacts.map { contact ->
            NotificationKeyUtils.encodeKey(contact.lookupKey, eventType, customEventKey)
        }.toTypedArray()

        // Action-Intent: Später erinnern (Snooze)
        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActions.ACTION_SNOOZE
            putExtra(NotificationActions.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationActions.EXTRA_PENDING_ID, pendingId)
            putExtra(NotificationActions.EXTRA_DAYS_BEFORE, daysBefore)
            putExtra(NotificationActions.EXTRA_LOOKUP_KEYS, dbKeys)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context, notificationId * 10 + OFFSET_SNOOZE, snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action-Intent: Einstellungen öffnen
        val settingsIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(IntentExtras.NAVIGATE_TO_NOTIFICATIONS, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val settingsPendingIntent = PendingIntent.getActivity(
            context, notificationId * 10 + OFFSET_SETTINGS, settingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Delete-Intent: Falls weggeschoben wird -> Re-post (für echte Persistenz)
        val deleteIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActions.ACTION_DISMISSED
            putExtra(NotificationActions.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationActions.EXTRA_PENDING_ID, pendingId)
            putExtra(NotificationActions.EXTRA_DAYS_BEFORE, daysBefore)
            putExtra(NotificationActions.EXTRA_LOOKUP_KEYS, dbKeys)
        }
        val deletePendingIntent = PendingIntent.getBroadcast(
            context, notificationId * 10 + OFFSET_DISMISSED, deleteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = notificationTextFormatter.buildTitle(
            contacts = contacts,
            daysBefore = daysBefore,
            eventType = eventType,
            today = today,
            customEventKey = customEventKey,
        )

        val contentText = notificationTextFormatter.buildContentText(
            contacts = contacts,
            eventType = eventType,
            showHint = showHint,
            customEventKey = customEventKey,
        )

        val sortKey = String.format(Locale.ROOT, "%03d_%08d", daysBefore.coerceAtLeast(0), notificationId)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setGroup(GROUP_KEY_BIRTHDAY_EVENTS)
            .setSortKey(sortKey)
            .setOngoing(isPersistent) // Bedingt persistent!
            .apply {
                if (isPersistent) {
                    setDeleteIntent(deletePendingIntent)
                    addAction(0, context.getString(R.string.notif_action_done), donePendingIntent)
                }
                if (showHint) {
                    addAction(
                        0,
                        context.getString(R.string.notif_action_settings),
                        settingsPendingIntent
                    )
                }
            }
            .addAction(0, context.getString(R.string.notif_action_snooze), snoozePendingIntent)
            .setAutoCancel(!isPersistent)
            .build()

        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        notificationManager.notify(notificationId, notification)

        syncGroupSummary(
            notificationManager = notificationManager,
            isPersistent = isPersistent,
            justPostedId = notificationId,
            justPostedTitle = title,
        )
        return true
    }

    /**
     * Synchronizes or cancels the group summary notification after an individual event notification
     * was cancelled (e.g., via Done or Snooze actions).
     *
     * While at least one child notification remains active (including the 2 → 1 transition), an
     * already-active summary is updated in place rather than cancelled. Cancelling
     * [SUMMARY_NOTIFICATION_ID] is intentionally deferred until zero children remain because
     * `NotificationManager.cancel(SUMMARY_NOTIFICATION_ID)` cascades in Android's
     * `NotificationManagerService` (`cancelGroupChildrenLocked` for `FLAG_GROUP_SUMMARY`) and would
     * silently remove the last remaining child notification as well.
     */
    fun syncGroupSummaryAfterCancel(cancelledNotificationId: Int) {
        val notificationManager = context.getSystemService<NotificationManager>() ?: return
        syncGroupSummary(
            notificationManager = notificationManager,
            isPersistent = null,
            justCancelledId = cancelledNotificationId,
        )
    }

    /**
     * Maintains the [SUMMARY_NOTIFICATION_ID] `InboxStyle` group summary for
     * [GROUP_KEY_BIRTHDAY_EVENTS] across posting and cancellation transitions:
     * - `remainingChildCount == 0`: cancels [SUMMARY_NOTIFICATION_ID] if active so no orphaned
     *   summary stays behind.
     * - `remainingChildCount == 1` and no summary is currently active: returns without posting a
     *   summary so a single standalone notification is not unnecessarily wrapped.
     * - `remainingChildCount == 1` and a summary IS active (2 → 1 transition): updates
     *   [SUMMARY_NOTIFICATION_ID] in place with the single remaining child instead of cancelling it.
     * - `remainingChildCount >= 2`: posts or updates [SUMMARY_NOTIFICATION_ID] with all active
     *   children.
     *
     * **Android API Quirk:** Calling `NotificationManager.cancel(SUMMARY_NOTIFICATION_ID)` on a
     * notification carrying [Notification.FLAG_GROUP_SUMMARY] triggers
     * `NotificationManagerService.cancelGroupChildrenLocked`, which cascade-cancels every remaining
     * child notification in [GROUP_KEY_BIRTHDAY_EVENTS] (including ongoing/persistent ones, without
     * firing their `deleteIntent`). Therefore, cancelling the summary is strictly restricted to
     * `remainingChildCount == 0 && hasActiveSummary`.
     *
     * Remaining child count is tracked via a dedicated ID set ([activeChildIds]) independently of
     * displayable titles so a child with a blank title is never miscounted as zero children.
     * Explicitly incorporates [justPostedId]/[justPostedTitle] and excludes [justCancelledId] so
     * asynchronous Binder IPC latency in [NotificationManager.getActiveNotifications] cannot cause
     * a missing or stale summary.
     */
    private fun syncGroupSummary(
        notificationManager: NotificationManager,
        isPersistent: Boolean?,
        justPostedId: Int? = null,
        justPostedTitle: String? = null,
        justCancelledId: Int? = null,
    ) {
        val activeNotifications = runCatching { notificationManager.activeNotifications }
            .getOrNull()
            .orEmpty()

        val hasActiveSummary = activeNotifications.any { it.id == SUMMARY_NOTIFICATION_ID }
        val activeChildIds = LinkedHashSet<Int>()
        val childEntries = LinkedHashMap<Int, String>()
        var anyOngoingChild = false

        activeNotifications
            .asSequence()
            .filter { sbn ->
                sbn.id != SUMMARY_NOTIFICATION_ID &&
                    sbn.id != justCancelledId &&
                    sbn.notification.group == GROUP_KEY_BIRTHDAY_EVENTS
            }
            .sortedBy { it.notification.sortKey ?: it.id.toString().padStart(8, '0') }
            .forEach { sbn ->
                activeChildIds.add(sbn.id)
                val childTitle = sbn.notification.extras
                    ?.getCharSequence(Notification.EXTRA_TITLE)
                    ?.toString()
                    .orEmpty()
                if (childTitle.isNotBlank()) {
                    childEntries[sbn.id] = childTitle
                }
                if ((sbn.notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) {
                    anyOngoingChild = true
                }
            }

        if (justPostedId != null && justPostedId != SUMMARY_NOTIFICATION_ID) {
            activeChildIds.add(justPostedId)
            if (!justPostedTitle.isNullOrBlank()) {
                childEntries[justPostedId] = justPostedTitle
            }
        }

        val remainingChildCount = activeChildIds.size
        if (remainingChildCount == 0) {
            if (hasActiveSummary) {
                notificationManager.cancel(SUMMARY_NOTIFICATION_ID)
            }
            return
        }

        if (remainingChildCount == 1 && !hasActiveSummary) {
            return
        }

        val summaryOngoing = isPersistent ?: anyOngoingChild
        val summaryTitle = context.resources.getQuantityString(
            R.plurals.notif_group_summary_title,
            remainingChildCount,
            remainingChildCount,
        )
        val inboxStyle = NotificationCompat.InboxStyle().setBigContentTitle(summaryTitle)
        childEntries.values.forEach { line -> inboxStyle.addLine(line) }

        val summaryIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val summaryPendingIntent = PendingIntent.getActivity(
            context,
            SUMMARY_NOTIFICATION_ID * 10 + OFFSET_CONTENT,
            summaryIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val summaryNotification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(summaryTitle)
            .setContentText(childEntries.values.joinToString(" · "))
            .setStyle(inboxStyle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(summaryPendingIntent)
            .setGroup(GROUP_KEY_BIRTHDAY_EVENTS)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setOngoing(summaryOngoing)
            .setAutoCancel(!summaryOngoing)
            .build()

        notificationManager.notify(SUMMARY_NOTIFICATION_ID, summaryNotification)
    }
}
