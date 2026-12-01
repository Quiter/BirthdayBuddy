package com.heckmannch.birthdaybuddy.data.repository

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.NotificationRule
import com.heckmannch.birthdaybuddy.domain.util.NotificationKeyUtils
import com.heckmannch.birthdaybuddy.notification.NotificationActions
import com.heckmannch.birthdaybuddy.util.AlarmScheduler
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/**
 * Unit tests for [NotificationSchedulerImpl] verifying:
 * - [NotificationSchedulerImpl.scheduleNext]: delegates to [AlarmScheduler.scheduleNextNotificationAlarm].
 * - [NotificationSchedulerImpl.cancelNotification]: delegates to [AlarmScheduler.cancelNotificationAlarm]
 *   and cancels all snoozed work.
 * - [NotificationSchedulerImpl.cancelSnoozedNotification]: cancels unique work `"snooze_<pendingId>"`.
 * - [NotificationSchedulerImpl.snoozeNotification]: enqueues unique work `"snooze_<pendingId>"` with
 *   [ExistingWorkPolicy.REPLACE], 2-hour delay, `WORK_TAG_SNOOZE`, and compact WorkData (omitting
 *   unbounded `EXTRA_LOOKUP_KEYS` when `pendingId > 0`).
 * - [NotificationSchedulerImpl.reshowNotification]: enqueues unique work `"snooze_<pendingId>"` with
 *   [ExistingWorkPolicy.REPLACE] and the specified delay (or default 500ms).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationSchedulerImplTest {

    private val context: Context = mockk(relaxed = true)
    private val alarmScheduler: AlarmScheduler = mockk(relaxed = true)
    private val workManager: WorkManager = mockk(relaxed = true)

    private lateinit var scheduler: NotificationSchedulerImpl

    @Before
    fun setUp() {
        mockkObject(WorkManager.Companion)
        every { WorkManager.getInstance(any()) } returns workManager

        scheduler = NotificationSchedulerImpl(
            context = context,
            alarmScheduler = alarmScheduler,
        )
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    // =========================================================================
    // scheduleNext & cancelNotification / cancelSnoozedNotification
    // =========================================================================

    @Test
    fun `scheduleNext - delegates to AlarmScheduler scheduleNextNotificationAlarm with rules`() {
        val rules = listOf(
            NotificationRule(
                daysBefore = 0,
                hour = 9,
                minute = 0
            ),
            NotificationRule(
                daysBefore = 3,
                hour = 18,
                minute = 30
            )
        )

        scheduler.scheduleNext(rules)

        verify(exactly = 1) { alarmScheduler.scheduleNextNotificationAlarm(rules) }
    }

    @Test
    fun `cancelNotification - delegates to AlarmScheduler cancelNotificationAlarm and cancels snoozed work`() {
        scheduler.cancelNotification()

        verify(exactly = 1) { alarmScheduler.cancelNotificationAlarm() }
        verify(exactly = 1) { workManager.cancelAllWorkByTag(NotificationActions.WORK_TAG_SNOOZE) }
    }

    @Test
    fun `cancelAllSnoozedNotifications - cancels all WorkManager jobs with WORK_TAG_SNOOZE`() {
        scheduler.cancelAllSnoozedNotifications()

        verify(exactly = 1) { workManager.cancelAllWorkByTag(NotificationActions.WORK_TAG_SNOOZE) }
    }

    @Test
    fun `cancelSnoozedNotification - cancels unique work for pendingId`() {
        scheduler.cancelSnoozedNotification(pendingId = 42)

        verify(exactly = 1) { workManager.cancelUniqueWork("snooze_42") }
    }

    // =========================================================================
    // snoozeNotification Tests
    // =========================================================================

    @Test
    fun `snoozeNotification - enqueues unique work with REPLACE, WORK_TAG_SNOOZE, 2 hours delay, and compact data`() {
        val workRequestSlot = slot<OneTimeWorkRequest>()
        every {
            workManager.enqueueUniqueWork("snooze_101", ExistingWorkPolicy.REPLACE, capture(workRequestSlot))
        } returns mockk(relaxed = true)

        val pendingId = 101
        val daysBefore = 1
        val lookupKeys = listOf("contact_lookup_key_alpha")

        scheduler.snoozeNotification(
            pendingId = pendingId,
            daysBefore = daysBefore,
            lookupKeys = lookupKeys
        )

        verify(exactly = 1) {
            workManager.enqueueUniqueWork(
                "snooze_101",
                ExistingWorkPolicy.REPLACE,
                any<OneTimeWorkRequest>(),
            )
        }

        val captured = workRequestSlot.captured
        assertThat(captured.tags).contains(NotificationActions.WORK_TAG_SNOOZE)
        assertThat(captured.workSpec.initialDelay).isEqualTo(TimeUnit.HOURS.toMillis(2))

        val inputData = captured.workSpec.input
        assertThat(inputData.getInt(NotificationActions.EXTRA_PENDING_ID, -1)).isEqualTo(101)
        assertThat(inputData.getInt(NotificationActions.EXTRA_DAYS_BEFORE, -1)).isEqualTo(1)
        assertThat(inputData.getNullableStringArray(NotificationActions.EXTRA_LOOKUP_KEYS)).isNull()
        assertThat(inputData.getString(NotificationActions.EXTRA_EVENT_TYPE)).isEqualTo(EventType.BIRTHDAY.name)
    }

    @Test
    fun `snoozeNotification - with anniversary key - extracts ANNIVERSARY event type in work data`() {
        val workRequestSlot = slot<OneTimeWorkRequest>()
        every {
            workManager.enqueueUniqueWork("snooze_202", ExistingWorkPolicy.REPLACE, capture(workRequestSlot))
        } returns mockk(relaxed = true)

        val anniversaryKey = NotificationKeyUtils.encodeKey("raw_key_anniv", EventType.ANNIVERSARY)
        val lookupKeys = listOf(anniversaryKey)

        scheduler.snoozeNotification(
            pendingId = 202,
            daysBefore = 0,
            lookupKeys = lookupKeys
        )

        verify(exactly = 1) {
            workManager.enqueueUniqueWork(
                "snooze_202",
                ExistingWorkPolicy.REPLACE,
                any<OneTimeWorkRequest>(),
            )
        }

        val captured = workRequestSlot.captured
        val inputData = captured.workSpec.input
        assertThat(inputData.getString(NotificationActions.EXTRA_EVENT_TYPE)).isEqualTo(EventType.ANNIVERSARY.name)
        assertThat(inputData.getNullableStringArray(NotificationActions.EXTRA_LOOKUP_KEYS)).isNull()
    }

    @Test
    fun `snoozeNotification - with name day key - extracts NAMEDAY event type in work data`() {
        val workRequestSlot = slot<OneTimeWorkRequest>()
        every {
            workManager.enqueueUniqueWork("snooze_303", ExistingWorkPolicy.REPLACE, capture(workRequestSlot))
        } returns mockk(relaxed = true)

        val nameDayKey = NotificationKeyUtils.encodeKey("raw_key_nameday", EventType.NAME_DAY)
        val lookupKeys = listOf(nameDayKey)

        scheduler.snoozeNotification(
            pendingId = 303,
            daysBefore = 2,
            lookupKeys = lookupKeys
        )

        verify(exactly = 1) {
            workManager.enqueueUniqueWork(
                "snooze_303",
                ExistingWorkPolicy.REPLACE,
                any<OneTimeWorkRequest>(),
            )
        }

        val captured = workRequestSlot.captured
        val inputData = captured.workSpec.input
        assertThat(inputData.getString(NotificationActions.EXTRA_EVENT_TYPE)).isEqualTo(EventType.NAME_DAY.name)
    }

    @Test
    fun `snoozeNotification - with empty lookupKeys list - uses BIRTHDAY as default event type`() {
        val workRequestSlot = slot<OneTimeWorkRequest>()
        every {
            workManager.enqueueUniqueWork("snooze_404", ExistingWorkPolicy.REPLACE, capture(workRequestSlot))
        } returns mockk(relaxed = true)

        scheduler.snoozeNotification(
            pendingId = 404,
            daysBefore = 0,
            lookupKeys = emptyList()
        )

        verify(exactly = 1) {
            workManager.enqueueUniqueWork(
                "snooze_404",
                ExistingWorkPolicy.REPLACE,
                any<OneTimeWorkRequest>(),
            )
        }

        val captured = workRequestSlot.captured
        val inputData = captured.workSpec.input
        assertThat(inputData.getString(NotificationActions.EXTRA_EVENT_TYPE)).isEqualTo(EventType.BIRTHDAY.name)
        assertThat(inputData.getNullableStringArray(NotificationActions.EXTRA_LOOKUP_KEYS)).isNull()
    }

    @Test
    fun `snoozeNotification - with large lookupKeys group exceeding 10 KB - succeeds without putting lookupKeys in Data`() {
        val workRequestSlot = slot<OneTimeWorkRequest>()
        every {
            workManager.enqueueUniqueWork("snooze_777", ExistingWorkPolicy.REPLACE, capture(workRequestSlot))
        } returns mockk(relaxed = true)

        // 500 keys * ~60 bytes = ~30 KB, which would crash WorkManager Data.Builder (10 KB limit) if serialized
        val largeLookupKeys = (1..500).map { idx ->
            "very_long_android_contact_lookup_key_${idx}_" + "x".repeat(24)
        }

        scheduler.snoozeNotification(
            pendingId = 777,
            daysBefore = 0,
            lookupKeys = largeLookupKeys,
        )

        verify(exactly = 1) {
            workManager.enqueueUniqueWork(
                "snooze_777",
                ExistingWorkPolicy.REPLACE,
                any<OneTimeWorkRequest>(),
            )
        }

        val inputData = workRequestSlot.captured.workSpec.input
        assertThat(inputData.getInt(NotificationActions.EXTRA_PENDING_ID, -1)).isEqualTo(777)
        assertThat(inputData.getNullableStringArray(NotificationActions.EXTRA_LOOKUP_KEYS)).isNull()
    }

    @Test
    fun `snoozeNotification - with invalid pendingId fallback and huge lookupKeys - bounds Data under 10 KB`() {
        val workRequestSlot = slot<OneTimeWorkRequest>()
        every {
            workManager.enqueueUniqueWork("snooze_-1", ExistingWorkPolicy.REPLACE, capture(workRequestSlot))
        } returns mockk(relaxed = true)

        val largeLookupKeys = (1..500).map { idx ->
            "fallback_contact_lookup_key_${idx}_" + "y".repeat(30)
        }

        scheduler.snoozeNotification(
            pendingId = -1,
            daysBefore = 0,
            lookupKeys = largeLookupKeys,
        )

        verify(exactly = 1) {
            workManager.enqueueUniqueWork(
                "snooze_-1",
                ExistingWorkPolicy.REPLACE,
                any<OneTimeWorkRequest>(),
            )
        }

        val storedKeys = workRequestSlot.captured.workSpec.input
            .getNullableStringArray(NotificationActions.EXTRA_LOOKUP_KEYS)
        assertThat(storedKeys).isNotNull()
        assertThat(storedKeys!!.size).isGreaterThan(0)
        assertThat(storedKeys.size).isLessThan(largeLookupKeys.size)
    }

    // =========================================================================
    // reshowNotification Tests
    // =========================================================================

    @Test
    fun `reshowNotification - with custom delay - enqueues unique work with REPLACE, specified delay, and compact data`() {
        val workRequestSlot = slot<OneTimeWorkRequest>()
        every {
            workManager.enqueueUniqueWork("snooze_505", ExistingWorkPolicy.REPLACE, capture(workRequestSlot))
        } returns mockk(relaxed = true)

        val pendingId = 505
        val daysBefore = 3
        val lookupKeys = listOf("key_reshow_1", "key_reshow_2")
        val delayMillis = 2500L

        scheduler.reshowNotification(
            pendingId = pendingId,
            daysBefore = daysBefore,
            lookupKeys = lookupKeys,
            eventType = EventType.ANNIVERSARY,
            delayMillis = delayMillis
        )

        verify(exactly = 1) {
            workManager.enqueueUniqueWork(
                "snooze_505",
                ExistingWorkPolicy.REPLACE,
                any<OneTimeWorkRequest>(),
            )
        }

        val captured = workRequestSlot.captured
        assertThat(captured.tags).contains(NotificationActions.WORK_TAG_SNOOZE)
        assertThat(captured.workSpec.initialDelay).isEqualTo(2500L)

        val inputData = captured.workSpec.input
        assertThat(inputData.getInt(NotificationActions.EXTRA_PENDING_ID, -1)).isEqualTo(505)
        assertThat(inputData.getInt(NotificationActions.EXTRA_DAYS_BEFORE, -1)).isEqualTo(3)
        assertThat(inputData.getNullableStringArray(NotificationActions.EXTRA_LOOKUP_KEYS)).isNull()
        assertThat(inputData.getString(NotificationActions.EXTRA_EVENT_TYPE)).isEqualTo(EventType.ANNIVERSARY.name)
    }

    @Test
    fun `reshowNotification - with default delayMillis parameter - enqueues unique work with 500ms delay`() {
        val workRequestSlot = slot<OneTimeWorkRequest>()
        every {
            workManager.enqueueUniqueWork("snooze_606", ExistingWorkPolicy.REPLACE, capture(workRequestSlot))
        } returns mockk(relaxed = true)

        scheduler.reshowNotification(
            pendingId = 606,
            daysBefore = 0,
            lookupKeys = listOf("key_default_delay"),
            eventType = EventType.BIRTHDAY
        )

        verify(exactly = 1) {
            workManager.enqueueUniqueWork(
                "snooze_606",
                ExistingWorkPolicy.REPLACE,
                any<OneTimeWorkRequest>(),
            )
        }

        val captured = workRequestSlot.captured
        assertThat(captured.workSpec.initialDelay).isEqualTo(500L)

        val inputData = captured.workSpec.input
        assertThat(inputData.getInt(NotificationActions.EXTRA_PENDING_ID, -1)).isEqualTo(606)
        assertThat(inputData.getString(NotificationActions.EXTRA_EVENT_TYPE)).isEqualTo(EventType.BIRTHDAY.name)
    }

    @Test
    fun `snooze and reshow for same pendingId - share unique work name with REPLACE policy`() {
        scheduler.reshowNotification(
            pendingId = 808,
            daysBefore = 0,
            lookupKeys = listOf("key_a"),
            eventType = EventType.BIRTHDAY,
        )
        scheduler.snoozeNotification(
            pendingId = 808,
            daysBefore = 0,
            lookupKeys = listOf("key_a"),
        )

        verify(exactly = 2) {
            workManager.enqueueUniqueWork(
                "snooze_808",
                ExistingWorkPolicy.REPLACE,
                any<OneTimeWorkRequest>(),
            )
        }
    }
}
