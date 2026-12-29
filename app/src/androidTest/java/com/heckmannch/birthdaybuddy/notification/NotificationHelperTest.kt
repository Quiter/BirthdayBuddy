package com.heckmannch.birthdaybuddy.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.repository.NotificationRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class NotificationHelperTest {

    @get:Rule
    val grantPermissionRule: GrantPermissionRule = GrantPermissionRule.grant(
        "android.permission.POST_NOTIFICATIONS"
    )

    private lateinit var context: Context
    private val notificationRepository: NotificationRepository = mock()
    private val settingsRepository: SettingsRepository = mock()
    private lateinit var notificationHelper: NotificationHelper
    private lateinit var notificationManager: NotificationManager

    private val settingsFlow = MutableStateFlow(
        AppSettings(
            notificationsEnabled = true,
            persistentNotifications = false
        )
    )

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Clear any active notifications first
        notificationManager.cancelAll()

        whenever(settingsRepository.settings).doReturn(settingsFlow)
        whenever(notificationRepository.getPendingNotificationById(any())).doReturn(null)

        val textFormatter = NotificationTextFormatter(context)
        notificationHelper = NotificationHelper(context, notificationRepository, settingsRepository, textFormatter)
    }

    @After
    fun tearDown() {
        notificationManager.cancelAll()
    }

    @Test
    fun showBirthdayNotification_singleContact_postsActiveNotification() = runTest {
        val contact = Contact(
            contactId = "1",
            lookupKey = "key1",
            fullName = "Max Mustermann",
            birthday = LocalDate.of(1990, 5, 24)
        )

        val posted = notificationHelper.showBirthdayNotification(
            contacts = listOf(contact),
            daysBefore = 0,
            pendingId = 456
        )

        assertThat(posted).isTrue()
        // Query active notifications with real wall-clock polling to prevent system IPC latency race conditions.
        // Thread.sleep is used because runTest virtualizes delay() instantly.
        val birthdayNotification = pollActiveNotification(456)

        assertThat(birthdayNotification).isNotNull()
        assertThat(birthdayNotification?.notification?.channelId).isEqualTo(NotificationHelper.CHANNEL_ID)
    }

    @Test
    fun showBirthdayNotification_multipleContacts_postsActiveNotification() = runTest {
        val contact1 = Contact(
            contactId = "1",
            lookupKey = "key1",
            fullName = "Max Mustermann",
            birthday = LocalDate.of(1990, 5, 24)
        )
        val contact2 = Contact(
            contactId = "2",
            lookupKey = "key2",
            fullName = "Erika Mustermann",
            birthday = LocalDate.of(1992, 8, 15)
        )

        val posted = notificationHelper.showBirthdayNotification(
            contacts = listOf(contact1, contact2),
            daysBefore = 1,
            pendingId = 789
        )

        assertThat(posted).isTrue()
        val notification = pollActiveNotification(789)

        assertThat(notification).isNotNull()
        assertThat(notification?.notification?.channelId).isEqualTo(NotificationHelper.CHANNEL_ID)
    }

    @Test
    fun showBirthdayNotification_persistentSetting_setsOngoingFlag() = runTest {
        settingsFlow.value = AppSettings(
            notificationsEnabled = true,
            persistentNotifications = true
        )

        val contact = Contact(
            contactId = "1",
            lookupKey = "key1",
            fullName = "Max Mustermann",
            birthday = LocalDate.of(1990, 5, 24)
        )

        val posted = notificationHelper.showBirthdayNotification(
            contacts = listOf(contact),
            daysBefore = 0,
            pendingId = 555
        )

        assertThat(posted).isTrue()
        val notification = pollActiveNotification(555)

        assertThat(notification).isNotNull()
        val isOngoing =
            (notification?.notification?.flags?.and(android.app.Notification.FLAG_ONGOING_EVENT)) != 0
        assertThat(isOngoing).isTrue()
    }

    @Test
    fun showBirthdayNotification_anniversary_postsActiveNotification() = runTest {
        val contact = Contact(
            contactId = "1",
            lookupKey = "key1",
            fullName = "Max Mustermann",
            anniversary = LocalDate.of(2015, 6, 12)
        )

        val posted = notificationHelper.showBirthdayNotification(
            contacts = listOf(contact),
            daysBefore = 0,
            pendingId = 666,
            eventType = EventType.ANNIVERSARY
        )

        assertThat(posted).isTrue()
        val notification = pollActiveNotification(666)

        assertThat(notification).isNotNull()
        assertThat(notification?.notification?.channelId).isEqualTo(NotificationHelper.CHANNEL_ID)
    }

    @Test
    fun groupSummaryLifecycle_threeToZeroWithPersistentNotifications_preservesLastChildAndCleansUpAtZero() = runTest {
        settingsFlow.value = AppSettings(
            notificationsEnabled = true,
            persistentNotifications = true,
        )
        // Wait for any previous test cancellations to settle in NotificationManagerService
        pollActiveNotifications { it.isEmpty() }

        val today = LocalDate.of(2026, 5, 15)
        val alice = Contact("1", "key_alice", "Alice", birthday = LocalDate.of(1990, 5, 15))
        val bob = Contact("2", "key_bob", "Bob", birthday = LocalDate.of(1991, 5, 15))
        val charlie = Contact("3", "key_charlie", "Charlie", birthday = LocalDate.of(1992, 5, 15))

        // 0 -> 1: Single notification posts without a group summary
        assertThat(
            notificationHelper.showBirthdayNotification(
                contacts = listOf(alice),
                daysBefore = 0,
                pendingId = 101,
                today = today,
            )
        ).isTrue()
        val activeAfterOne = pollActiveNotifications { active -> active.any { it.id == 101 } }
        assertThat(activeAfterOne.map { it.id }).containsExactly(101)

        // 1 -> 2 -> 3: Group summary is created and lists all 3 active events
        assertThat(
            notificationHelper.showBirthdayNotification(
                contacts = listOf(bob),
                daysBefore = 0,
                pendingId = 102,
                today = today,
            )
        ).isTrue()
        pollActiveNotifications { active ->
            val ids = active.map { it.id }
            ids.containsAll(listOf(101, 102, NotificationHelper.SUMMARY_NOTIFICATION_ID))
        }

        assertThat(
            notificationHelper.showBirthdayNotification(
                contacts = listOf(charlie),
                daysBefore = 0,
                pendingId = 103,
                today = today,
            )
        ).isTrue()
        val activeAtThree = pollActiveNotifications { active ->
            val summaryLines = active
                .firstOrNull { it.id == NotificationHelper.SUMMARY_NOTIFICATION_ID }
                ?.notification?.extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            active.map { it.id }.containsAll(
                listOf(101, 102, 103, NotificationHelper.SUMMARY_NOTIFICATION_ID)
            ) && summaryLines?.size == 3
        }
        assertThat(activeAtThree.map { it.id })
            .containsExactly(101, 102, 103, NotificationHelper.SUMMARY_NOTIFICATION_ID)

        // 3 -> 2: Cancelling 101 keeps 102, 103, and updates summary to 2 entries
        notificationManager.cancel(101)
        notificationHelper.syncGroupSummaryAfterCancel(cancelledNotificationId = 101)
        val activeAtTwo = pollActiveNotifications { active ->
            val ids = active.map { it.id }
            val summaryLines = active
                .firstOrNull { it.id == NotificationHelper.SUMMARY_NOTIFICATION_ID }
                ?.notification?.extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            !ids.contains(101) &&
                ids.containsAll(listOf(102, 103, NotificationHelper.SUMMARY_NOTIFICATION_ID)) &&
                summaryLines?.size == 2
        }
        assertThat(activeAtTwo.map { it.id })
            .containsExactly(102, 103, NotificationHelper.SUMMARY_NOTIFICATION_ID)

        // 2 -> 1: Regression check — cancelling 102 MUST keep 103 alive on real Android
        // (no NotificationManager.cancel(SUMMARY_NOTIFICATION_ID) cascade) and update summary to 1 entry.
        notificationManager.cancel(102)
        notificationHelper.syncGroupSummaryAfterCancel(cancelledNotificationId = 102)
        pollActiveNotifications { active ->
            val ids = active.map { it.id }
            val summaryLines = active
                .firstOrNull { it.id == NotificationHelper.SUMMARY_NOTIFICATION_ID }
                ?.notification?.extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            !ids.contains(102) &&
                ids.contains(103) &&
                summaryLines?.size == 1
        }
        // Give NotificationManagerService a short settle window to ensure no delayed cascade-cancel removes 103
        Thread.sleep(250)
        val activeAtOne = notificationManager.activeNotifications.toList()
        assertThat(activeAtOne.map { it.id })
            .containsExactly(103, NotificationHelper.SUMMARY_NOTIFICATION_ID)

        val remainingChild = activeAtOne.first { it.id == 103 }.notification
        assertThat((remainingChild.flags and Notification.FLAG_ONGOING_EVENT) != 0).isTrue()
        assertThat(remainingChild.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            .contains("Charlie")

        val summaryAtOne = activeAtOne
            .first { it.id == NotificationHelper.SUMMARY_NOTIFICATION_ID }.notification
        assertThat(summaryAtOne.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            .isEqualTo(context.resources.getQuantityString(R.plurals.notif_group_summary_title, 1, 1))
        val summaryAtOneLines = summaryAtOne.extras
            .getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.map { it.toString() }
            .orEmpty()
        assertThat(summaryAtOneLines).hasSize(1)
        assertThat(summaryAtOneLines.single()).contains("Charlie")
        assertThat((summaryAtOne.flags and Notification.FLAG_ONGOING_EVENT) != 0).isTrue()

        // 1 -> 0: Cancelling the final child 103 removes both child and summary (no orphaned summary)
        notificationManager.cancel(103)
        notificationHelper.syncGroupSummaryAfterCancel(cancelledNotificationId = 103)
        val activeAtZero = pollActiveNotifications { active ->
            active.none {
                it.id == 103 ||
                    it.id == NotificationHelper.SUMMARY_NOTIFICATION_ID ||
                    it.notification.group == NotificationHelper.GROUP_KEY_BIRTHDAY_EVENTS
            }
        }
        assertThat(activeAtZero.filter {
            it.id == NotificationHelper.SUMMARY_NOTIFICATION_ID ||
                it.notification.group == NotificationHelper.GROUP_KEY_BIRTHDAY_EVENTS
        }).isEmpty()
    }

    private fun pollActiveNotification(
        id: Int,
        maxAttempts: Int = 20,
        sleepMs: Long = 50
    ): StatusBarNotification? {
        for (i in 1..maxAttempts) {
            val activeNotifications = notificationManager.activeNotifications
            val notification = activeNotifications.find { it.id == id }
            if (notification != null) return notification
            try {
                Thread.sleep(sleepMs)
            } catch (_: InterruptedException) {
                // ignore
            }
        }
        return null
    }

    private fun pollActiveNotifications(
        maxAttempts: Int = 40,
        sleepMs: Long = 50,
        predicate: (List<StatusBarNotification>) -> Boolean,
    ): List<StatusBarNotification> {
        var latest = emptyList<StatusBarNotification>()
        for (i in 1..maxAttempts) {
            latest = notificationManager.activeNotifications.toList()
            if (predicate(latest)) return latest
            try {
                Thread.sleep(sleepMs)
            } catch (_: InterruptedException) {
                // ignore
            }
        }
        return latest
    }
}
