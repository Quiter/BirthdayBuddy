package com.heckmannch.birthdaybuddy.notification

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.NotificationRule
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.NotificationRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.usecase.CleanupOldNotificationsUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.GetPendingNotificationsUseCase
import com.heckmannch.birthdaybuddy.util.AlarmScheduler
import com.heckmannch.birthdaybuddy.util.Clock
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class NotificationWorkerTest {

    private val context = mockk<Context>(relaxed = true)
    private val workerParameters = mockk<WorkerParameters>(relaxed = true)
    private val contactRepository = mockk<ContactRepository>(relaxed = true)
    private val notificationRepository = mockk<NotificationRepository>(relaxed = true)
    private val settingsRepository = mockk<SettingsRepository>(relaxed = true)
    private val notificationHelper = mockk<NotificationHelper>(relaxed = true)
    private val cleanupOldNotificationsUseCase = mockk<CleanupOldNotificationsUseCase>(relaxed = true)
    private val getPendingNotificationsUseCase = mockk<GetPendingNotificationsUseCase>(relaxed = true)
    private val alarmScheduler = mockk<AlarmScheduler>(relaxed = true)
    private val clock = mockk<Clock>(relaxed = true)
    private val workManager = mockk<WorkManager>(relaxed = true)

    @Before
    fun setUp() {
        mockkObject(WorkManager.Companion)
        every { WorkManager.getInstance(any()) } returns workManager
        mockkStatic(android.util.Log::class)
        every { android.util.Log.e(any(), any(), any()) } returns 0
        every { android.util.Log.w(any(), any<String>()) } returns 0
        every { clock.nowLocalDateTime() } returns LocalDateTime.of(2026, 1, 1, 9, 0)
        coEvery {
            notificationHelper.showBirthdayNotification(any(), any(), any(), any(), any(), any())
        } returns true
    }

    @After
    fun tearDown() {
        unmockkAll()
    }


    @Test
    fun `doWork - success - cleans up, syncs, evaluates notifications, and schedules next alarm`() = runTest {
        val rules = listOf(
            NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        )
        coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = true)
        coEvery { notificationRepository.getAllRulesImmediate() } returns rules
        coEvery { getPendingNotificationsUseCase(any()) } returns emptyList()

        val worker = NotificationWorker(
            context = context,
            workerParameters = workerParameters,
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
            getPendingNotificationsUseCase = getPendingNotificationsUseCase,
            alarmScheduler = alarmScheduler,
            clock = clock,
        )

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        coVerify(exactly = 1) { cleanupOldNotificationsUseCase(any()) }
        coVerify(exactly = 1) { contactRepository.syncContacts() }
        verify(exactly = 1) { alarmScheduler.scheduleNextNotificationAlarm(rules) }
    }

    @Test
    fun `doWork - with pending events - inserts pending notifications and triggers notification helper`() = runTest {
        val currentYear = 2026
        val now = LocalDateTime.of(currentYear, 1, 1, 9, 0)
        every { clock.nowLocalDateTime() } returns now

        val testContact = Contact(
            contactId = "1",
            lookupKey = "contact_lookup_1",
            fullName = "Max Mustermann",
            birthday = LocalDate.of(1990, 1, 2)
        )
        val pendingEvent = GetPendingNotificationsUseCase.PendingNotificationEvent(
            contacts = listOf(testContact),
            eventType = EventType.BIRTHDAY,
            dbKeys = listOf("contact_lookup_1#BIRTHDAY"),
            daysBefore = 1
        )
        val rules = listOf(
            NotificationRule(daysBefore = 1, hour = 9, minute = 0)
        )

        coEvery { getPendingNotificationsUseCase(now) } returns listOf(pendingEvent)
        coEvery { notificationRepository.getNextPendingNotificationId() } returns 42
        coEvery { notificationRepository.insertPendingNotification(any()) } returns 42L
        coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = true)
        coEvery { notificationRepository.getAllRulesImmediate() } returns rules

        val worker = NotificationWorker(
            context = context,
            workerParameters = workerParameters,
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
            getPendingNotificationsUseCase = getPendingNotificationsUseCase,
            alarmScheduler = alarmScheduler,
            clock = clock,
        )

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        verify(exactly = 1) { clock.nowLocalDateTime(any()) }
        verify(exactly = 0) { clock.nowLocalDate(any()) }
        coVerify(exactly = 1) { cleanupOldNotificationsUseCase(currentYear) }
        coVerify(exactly = 1) { getPendingNotificationsUseCase(now) }
        coVerifyOrder {
            notificationHelper.showBirthdayNotification(
                contacts = listOf(testContact),
                daysBefore = 1,
                pendingId = 42,
                eventType = EventType.BIRTHDAY,
                customEventKey = null,
                today = now.toLocalDate(),
            )
            notificationRepository.insertPendingNotification(
                match { (it.id == 42) && (it.daysBefore == 1) && (it.year == currentYear) }
            )
        }
    }

    @Test
    fun `doWork - when showBirthdayNotification returns false - does not persist pending notification and logs warning`() = runTest {
        val currentYear = 2026
        val now = LocalDateTime.of(currentYear, 1, 1, 9, 0)
        every { clock.nowLocalDateTime() } returns now

        val testContact = Contact(
            contactId = "1",
            lookupKey = "contact_lookup_1",
            fullName = "Max Mustermann",
            birthday = LocalDate.of(1990, 1, 2)
        )
        val pendingEvent = GetPendingNotificationsUseCase.PendingNotificationEvent(
            contacts = listOf(testContact),
            eventType = EventType.BIRTHDAY,
            dbKeys = listOf("contact_lookup_1#BIRTHDAY"),
            daysBefore = 1
        )
        val rules = listOf(NotificationRule(daysBefore = 1, hour = 9, minute = 0))

        coEvery { getPendingNotificationsUseCase(now) } returns listOf(pendingEvent)
        coEvery { notificationRepository.getNextPendingNotificationId() } returns 42
        coEvery {
            notificationHelper.showBirthdayNotification(any(), any(), any(), any(), any(), any())
        } returns false
        coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = true)
        coEvery { notificationRepository.getAllRulesImmediate() } returns rules

        val worker = NotificationWorker(
            context = context,
            workerParameters = workerParameters,
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
            getPendingNotificationsUseCase = getPendingNotificationsUseCase,
            alarmScheduler = alarmScheduler,
            clock = clock,
        )

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        coVerify(exactly = 1) {
            notificationHelper.showBirthdayNotification(
                contacts = listOf(testContact),
                daysBefore = 1,
                pendingId = 42,
                eventType = EventType.BIRTHDAY,
                customEventKey = null,
                today = now.toLocalDate(),
            )
        }
        coVerify(exactly = 0) { notificationRepository.insertPendingNotification(any()) }
        verify(exactly = 1) { android.util.Log.w(any(), any<String>()) }
        verify(exactly = 1) { alarmScheduler.scheduleNextNotificationAlarm(rules) }
    }

    @Test
    fun `doWork - when showBirthdayNotification fails - does not persist pending notification and returns retry`() = runTest {
        val currentYear = 2026
        every { clock.nowLocalDateTime() } returns LocalDateTime.of(currentYear, 1, 1, 9, 0)

        val testContact = Contact(
            contactId = "1",
            lookupKey = "contact_lookup_1",
            fullName = "Max Mustermann",
            birthday = LocalDate.of(1990, 1, 2)
        )
        val pendingEvent = GetPendingNotificationsUseCase.PendingNotificationEvent(
            contacts = listOf(testContact),
            eventType = EventType.BIRTHDAY,
            dbKeys = listOf("contact_lookup_1#BIRTHDAY"),
            daysBefore = 1
        )
        val rules = listOf(NotificationRule(daysBefore = 1, hour = 9, minute = 0))

        coEvery { getPendingNotificationsUseCase(any()) } returns listOf(pendingEvent)
        coEvery { notificationRepository.getNextPendingNotificationId() } returns 42
        coEvery {
            notificationHelper.showBirthdayNotification(any(), any(), any(), any(), any(), any())
        } throws RuntimeException("NotificationManager failure")
        coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = true)
        coEvery { notificationRepository.getAllRulesImmediate() } returns rules

        val worker = NotificationWorker(
            context = context,
            workerParameters = workerParameters,
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
            getPendingNotificationsUseCase = getPendingNotificationsUseCase,
            alarmScheduler = alarmScheduler,
            clock = clock,
        )

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.retry())
        coVerify(exactly = 0) { notificationRepository.insertPendingNotification(any()) }
    }

    @Test
    fun `doWork - notifications disabled - cancels unique work and does not schedule next`() = runTest {
        coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = false)
        coEvery { getPendingNotificationsUseCase(any()) } returns emptyList()

        val worker = NotificationWorker(
            context = context,
            workerParameters = workerParameters,
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
            getPendingNotificationsUseCase = getPendingNotificationsUseCase,
            alarmScheduler = alarmScheduler,
            clock = clock,
        )

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        verify(exactly = 1) { workManager.cancelUniqueWork(NotificationActions.WORK_NAME_NOTIFICATION_UPDATE) }
        verify(exactly = 1) { workManager.cancelAllWorkByTag(NotificationActions.WORK_TAG_SNOOZE) }
        verify(exactly = 1) { alarmScheduler.cancelNotificationAlarm() }
        verify(exactly = 0) {
            workManager.enqueueUniqueWork(
                any(),
                any(),
                any<OneTimeWorkRequest>()
            )
        }
    }

    @Test
    fun `enqueueImmediateWork - uses APPEND_OR_REPLACE to avoid aborting an active run`() {
        NotificationWorker.enqueueImmediateWork(context)

        verify(exactly = 1) {
            workManager.enqueueUniqueWork(
                NotificationActions.WORK_NAME_NOTIFICATION_UPDATE,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                any<OneTimeWorkRequest>(),
            )
        }
    }

    @Test
    fun `doWork - cancellation exception - rethrows CancellationException`() = runTest {
        coEvery { contactRepository.syncContacts() } throws CancellationException("Sync cancelled")
        val worker = NotificationWorker(
            context = context,
            workerParameters = workerParameters,
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
            getPendingNotificationsUseCase = getPendingNotificationsUseCase,
            alarmScheduler = alarmScheduler,
            clock = clock,
        )

        var thrown: CancellationException? = null
        try {
            worker.doWork()
        } catch (e: CancellationException) {
            thrown = e
        }
        assertThat(thrown).isNotNull()
        assertThat(thrown).hasMessageThat().contains("Sync cancelled")
    }

    @Test
    fun `doWork - exception in syncContacts - schedules next run and returns retry`() = runTest {
        val rules = listOf(
            NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        )
        coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = true)
        coEvery { notificationRepository.getAllRulesImmediate() } returns rules
        coEvery { contactRepository.syncContacts() } throws RuntimeException("Network/DB error during contact sync")

        val worker = NotificationWorker(
            context = context,
            workerParameters = workerParameters,
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
            getPendingNotificationsUseCase = getPendingNotificationsUseCase,
            alarmScheduler = alarmScheduler,
            clock = clock,
        )

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.retry())
        verify(exactly = 1) { alarmScheduler.scheduleNextNotificationAlarm(rules) }
    }

    @Test
    fun `doWork - exception in deleteOldNotifications - schedules next run and returns retry`() = runTest {
        val rules = listOf(
            NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        )
        coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = true)
        coEvery { notificationRepository.getAllRulesImmediate() } returns rules
        coEvery { cleanupOldNotificationsUseCase(any()) } throws RuntimeException("Database error")

        val worker = NotificationWorker(
            context = context,
            workerParameters = workerParameters,
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
            getPendingNotificationsUseCase = getPendingNotificationsUseCase,
            alarmScheduler = alarmScheduler,
            clock = clock,
        )

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.retry())
        verify(exactly = 1) { alarmScheduler.scheduleNextNotificationAlarm(rules) }
    }

    @Test
    fun `doWork - exception in getPendingNotificationsUseCase - schedules next run and returns retry`() = runTest {
        val rules = listOf(
            NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        )
        coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = true)
        coEvery { notificationRepository.getAllRulesImmediate() } returns rules
        coEvery { getPendingNotificationsUseCase(any()) } throws RuntimeException("UseCase error")

        val worker = NotificationWorker(
            context = context,
            workerParameters = workerParameters,
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
            getPendingNotificationsUseCase = getPendingNotificationsUseCase,
            alarmScheduler = alarmScheduler,
            clock = clock,
        )

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.retry())
        verify(exactly = 1) { alarmScheduler.scheduleNextNotificationAlarm(rules) }
    }

    @Test
    fun `doWork - exception and rescheduling fails - returns retry without throwing`() = runTest {
        coEvery { contactRepository.syncContacts() } throws RuntimeException("Initial failure")
        coEvery { settingsRepository.getSettingsImmediate() } throws RuntimeException("DB offline")

        val worker = NotificationWorker(
            context = context,
            workerParameters = workerParameters,
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationHelper = notificationHelper,
            cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
            getPendingNotificationsUseCase = getPendingNotificationsUseCase,
            alarmScheduler = alarmScheduler,
            clock = clock,
        )

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.retry())
    }

    @Test
    fun `doWork - multiple pending events on same day - posts all notifications with distinct ids and persists all`() =
        runTest {
            val currentYear = 2026
            val now = LocalDateTime.of(currentYear, 5, 15, 9, 0)
            every { clock.nowLocalDateTime() } returns now

            val contact1 = Contact(
                contactId = "1",
                lookupKey = "key_1",
                fullName = "Alice",
                birthday = LocalDate.of(1990, 5, 15),
            )
            val contact2 = Contact(
                contactId = "2",
                lookupKey = "key_2",
                fullName = "Bob",
                birthday = LocalDate.of(1992, 5, 15),
            )
            val contact3 = Contact(
                contactId = "3",
                lookupKey = "key_3",
                fullName = "Clara",
                anniversary = LocalDate.of(2018, 5, 15),
            )
            val events = listOf(
                GetPendingNotificationsUseCase.PendingNotificationEvent(
                    contacts = listOf(contact1),
                    eventType = EventType.BIRTHDAY,
                    dbKeys = listOf("key_1"),
                    daysBefore = 0,
                ),
                GetPendingNotificationsUseCase.PendingNotificationEvent(
                    contacts = listOf(contact2),
                    eventType = EventType.BIRTHDAY,
                    dbKeys = listOf("key_2"),
                    daysBefore = 0,
                ),
                GetPendingNotificationsUseCase.PendingNotificationEvent(
                    contacts = listOf(contact3),
                    eventType = EventType.ANNIVERSARY,
                    dbKeys = listOf("anniversary:key_3"),
                    daysBefore = 0,
                ),
            )
            val rules = listOf(NotificationRule(daysBefore = 0, hour = 9, minute = 0))

            coEvery { getPendingNotificationsUseCase(now) } returns events
            coEvery { notificationRepository.getNextPendingNotificationId() } returnsMany listOf(1, 2, 3)
            coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = true)
            coEvery { notificationRepository.getAllRulesImmediate() } returns rules

            val worker = NotificationWorker(
                context = context,
                workerParameters = workerParameters,
                contactRepository = contactRepository,
                notificationRepository = notificationRepository,
                settingsRepository = settingsRepository,
                notificationHelper = notificationHelper,
                cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
                getPendingNotificationsUseCase = getPendingNotificationsUseCase,
                alarmScheduler = alarmScheduler,
                clock = clock,
            )

            val result = worker.doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 1) {
                notificationHelper.showBirthdayNotification(
                    contacts = listOf(contact1),
                    daysBefore = 0,
                    pendingId = 1,
                    eventType = EventType.BIRTHDAY,
                    customEventKey = null,
                    today = now.toLocalDate(),
                )
            }
            coVerify(exactly = 1) {
                notificationHelper.showBirthdayNotification(
                    contacts = listOf(contact2),
                    daysBefore = 0,
                    pendingId = 2,
                    eventType = EventType.BIRTHDAY,
                    customEventKey = null,
                    today = now.toLocalDate(),
                )
            }
            coVerify(exactly = 1) {
                notificationHelper.showBirthdayNotification(
                    contacts = listOf(contact3),
                    daysBefore = 0,
                    pendingId = 3,
                    eventType = EventType.ANNIVERSARY,
                    customEventKey = null,
                    today = now.toLocalDate(),
                )
            }
            coVerify(exactly = 3) { notificationRepository.insertPendingNotification(any()) }
        }

    @Test
    fun `doWork - when one event fails in batch - still posts remaining events with distinct ids and returns retry`() =
        runTest {
            val currentYear = 2026
            val now = LocalDateTime.of(currentYear, 5, 15, 9, 0)
            every { clock.nowLocalDateTime() } returns now

            val contact1 = Contact(contactId = "1", lookupKey = "key_1", fullName = "Alice")
            val contact2 = Contact(contactId = "2", lookupKey = "key_2", fullName = "Bob")
            val contact3 = Contact(contactId = "3", lookupKey = "key_3", fullName = "Clara")
            val events = listOf(
                GetPendingNotificationsUseCase.PendingNotificationEvent(
                    contacts = listOf(contact1),
                    eventType = EventType.BIRTHDAY,
                    dbKeys = listOf("key_1"),
                    daysBefore = 0,
                ),
                GetPendingNotificationsUseCase.PendingNotificationEvent(
                    contacts = listOf(contact2),
                    eventType = EventType.BIRTHDAY,
                    dbKeys = listOf("key_2"),
                    daysBefore = 0,
                ),
                GetPendingNotificationsUseCase.PendingNotificationEvent(
                    contacts = listOf(contact3),
                    eventType = EventType.BIRTHDAY,
                    dbKeys = listOf("key_3"),
                    daysBefore = 0,
                ),
            )
            val rules = listOf(NotificationRule(daysBefore = 0, hour = 9, minute = 0))

            coEvery { getPendingNotificationsUseCase(now) } returns events
            // Even if DB still returns 1 after failure, monotonic guard must assign unique IDs 1, 2, 3
            coEvery { notificationRepository.getNextPendingNotificationId() } returns 1
            coEvery {
                notificationHelper.showBirthdayNotification(
                    contacts = listOf(contact2),
                    daysBefore = any(),
                    pendingId = any(),
                    eventType = any(),
                    customEventKey = any(),
                    today = any(),
                )
            } throws RuntimeException("Transient failure on second event")
            coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = true)
            coEvery { notificationRepository.getAllRulesImmediate() } returns rules

            val worker = NotificationWorker(
                context = context,
                workerParameters = workerParameters,
                contactRepository = contactRepository,
                notificationRepository = notificationRepository,
                settingsRepository = settingsRepository,
                notificationHelper = notificationHelper,
                cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
                getPendingNotificationsUseCase = getPendingNotificationsUseCase,
                alarmScheduler = alarmScheduler,
                clock = clock,
            )

            val result = worker.doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.retry())
            coVerify(exactly = 1) {
                notificationHelper.showBirthdayNotification(
                    contacts = listOf(contact1),
                    daysBefore = 0,
                    pendingId = 1,
                    eventType = EventType.BIRTHDAY,
                    customEventKey = null,
                    today = now.toLocalDate(),
                )
            }
            coVerify(exactly = 1) {
                notificationHelper.showBirthdayNotification(
                    contacts = listOf(contact3),
                    daysBefore = 0,
                    pendingId = 3,
                    eventType = EventType.BIRTHDAY,
                    customEventKey = null,
                    today = now.toLocalDate(),
                )
            }
            coVerify(exactly = 1) { notificationRepository.insertPendingNotification(match { it.id == 1 }) }
            coVerify(exactly = 0) { notificationRepository.insertPendingNotification(match { it.id == 2 }) }
            coVerify(exactly = 1) { notificationRepository.insertPendingNotification(match { it.id == 3 }) }
            verify(exactly = 1) { alarmScheduler.scheduleNextNotificationAlarm(rules) }
        }
}
