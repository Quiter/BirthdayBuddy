package com.heckmannch.birthdaybuddy.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.data.local.AppDatabase
import com.heckmannch.birthdaybuddy.data.local.NotificationRuleDao
import com.heckmannch.birthdaybuddy.data.local.NotificationRuleEntity
import com.heckmannch.birthdaybuddy.data.mapper.NotificationRuleMapper
import com.heckmannch.birthdaybuddy.data.mapper.PendingNotificationMapper
import com.heckmannch.birthdaybuddy.data.repository.NotificationRepositoryImpl
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.NotificationScheduler
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.usecase.CleanupOldNotificationsUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.GetPendingNotificationsUseCase
import com.heckmannch.birthdaybuddy.util.AlarmScheduler
import com.heckmannch.birthdaybuddy.util.Clock
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * End-to-end integration tests for the notification dispatch pipeline wiring real Room
 * ([AppDatabase] / [com.heckmannch.birthdaybuddy.data.local.PendingNotificationDao]),
 * [NotificationRepositoryImpl], [GetPendingNotificationsUseCase], [NotificationTextFormatter],
 * [NotificationHelper], [NotificationWorker], and Robolectric's [NotificationManager].
 *
 * Verifies that whenever multiple contacts or multiple event types occur on the same day,
 * EVERY single event produces its own distinct active notification, distinct PendingIntent
 * request codes, a synchronized group summary, and its own persisted Room record without
 * overwriting or dropping any event.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationMultiEventIntegrationTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var notificationManager: NotificationManager
    private lateinit var notificationRepository: NotificationRepositoryImpl
    private lateinit var notificationHelper: NotificationHelper
    private lateinit var getPendingNotificationsUseCase: GetPendingNotificationsUseCase
    private lateinit var cleanupOldNotificationsUseCase: CleanupOldNotificationsUseCase

    private val contactRepository = mockk<ContactRepository>(relaxed = true)
    private val settingsRepository = mockk<SettingsRepository>(relaxed = true)
    private val permissionChecker = mockk<PermissionChecker>()
    private val notificationRuleDao = mockk<NotificationRuleDao>(relaxed = true)
    private val notificationScheduler = mockk<NotificationScheduler>(relaxed = true)
    private val alarmScheduler = mockk<AlarmScheduler>(relaxed = true)
    private val workerParameters = mockk<WorkerParameters>(relaxed = true)
    private val notificationManagerCompat = mockk<NotificationManagerCompat>()

    private val settingsFlow = MutableStateFlow(
        AppSettings(
            notificationsEnabled = true,
            persistentNotifications = true,
            otherEventsEnabled = true,
            labelsEnabled = false,
        )
    )

    private val fixedNow = LocalDateTime.of(2026, 5, 15, 9, 0)
    private val fakeClock = object : Clock {
        override val zone: ZoneId = ZoneId.of("Europe/Berlin")
        override fun currentTimeMillis(): Long =
            fixedNow.atZone(zone).toInstant().toEpochMilli()
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.cancelAll()

        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        mockkStatic(NotificationManagerCompat::class)
        every { NotificationManagerCompat.from(any()) } returns notificationManagerCompat
        every { notificationManagerCompat.areNotificationsEnabled() } returns true

        every { permissionChecker.hasContactsPermission() } returns true
        every { settingsRepository.settings } returns settingsFlow
        coEvery { settingsRepository.getSettingsImmediate() } answers { settingsFlow.value }
        every { contactRepository.labelsEnabled } returns flowOf(false)
        every { contactRepository.labelConfigs } returns flowOf(emptyList())
        coEvery { notificationRuleDao.getAllRulesImmediate() } returns listOf(
            NotificationRuleEntity(id = 1, daysBefore = 0, hour = 9, minute = 0)
        )

        notificationRepository = NotificationRepositoryImpl(
            notificationRuleDao = notificationRuleDao,
            pendingNotificationDao = database.pendingNotificationDao(),
            settingsRepository = settingsRepository,
            notificationScheduler = notificationScheduler,
            notificationRuleMapper = NotificationRuleMapper(),
            pendingNotificationMapper = PendingNotificationMapper(),
            ioDispatcher = mainDispatcherRule.testDispatcher,
            defaultDispatcher = mainDispatcherRule.testDispatcher,
        )

        notificationHelper = NotificationHelper(
            context = context,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            notificationTextFormatter = NotificationTextFormatter(context),
        )

        getPendingNotificationsUseCase = GetPendingNotificationsUseCase(
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            permissionChecker = permissionChecker,
        )
        cleanupOldNotificationsUseCase = CleanupOldNotificationsUseCase(notificationRepository)
    }

    @After
    fun tearDown() {
        notificationManager.cancelAll()
        database.close()
        unmockkAll()
    }

    private fun createWorker(): NotificationWorker = NotificationWorker(
        context = context,
        workerParameters = workerParameters,
        contactRepository = contactRepository,
        notificationRepository = notificationRepository,
        settingsRepository = settingsRepository,
        notificationHelper = notificationHelper,
        cleanupOldNotificationsUseCase = cleanupOldNotificationsUseCase,
        getPendingNotificationsUseCase = getPendingNotificationsUseCase,
        alarmScheduler = alarmScheduler,
        clock = fakeClock,
    )

    @Test
    fun twoBirthdaysOnSameDay_postsBothDistinctNotificationsWithGroupSummaryAndPersistsBoth() = runTest {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "lookup_anna",
                fullName = "Anna Schmidt",
                birthday = LocalDate.of(1990, 5, 15),
            ),
            Contact(
                contactId = "2",
                lookupKey = "lookup_ben",
                fullName = "Ben Weber",
                birthday = LocalDate.of(1995, 5, 15),
            ),
        )
        coEvery { contactRepository.getAllContactsImmediate() } returns contacts

        // Act: First run posts both notifications
        val result = createWorker().doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())

        val active = notificationManager.activeNotifications.toList()
        val childNotifications = active.filter { it.id != NotificationHelper.SUMMARY_NOTIFICATION_ID }
        val summaryNotification = active.firstOrNull { it.id == NotificationHelper.SUMMARY_NOTIFICATION_ID }

        // Both birthdays MUST appear as separate active notifications with distinct positive IDs
        assertThat(childNotifications).hasSize(2)
        assertThat(childNotifications.map { it.id }.distinct()).containsExactly(1, 2)

        val childTitles = childNotifications.map {
            it.notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        }
        assertThat(childTitles.any { it.contains("Anna Schmidt") }).isTrue()
        assertThat(childTitles.any { it.contains("Ben Weber") }).isTrue()

        // All PendingIntent request codes across both notifications must be pairwise disjoint
        val requestCodes = childNotifications.flatMap { sbn ->
            val n = sbn.notification
            buildList {
                add(shadowOf(n.contentIntent).requestCode)
                n.deleteIntent?.let { add(shadowOf(it).requestCode) }
                n.actions?.forEach { action -> add(shadowOf(action.actionIntent).requestCode) }
            }
        }
        assertThat(requestCodes).containsNoDuplicates()

        // Group summary MUST exist and list both titles in its InboxStyle lines
        assertThat(summaryNotification).isNotNull()
        val isSummaryFlag =
            (summaryNotification!!.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        assertThat(isSummaryFlag).isTrue()
        val summaryLines = summaryNotification.notification.extras
            .getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.map { it.toString() }
            .orEmpty()
        assertThat(summaryLines).containsExactlyElementsIn(childTitles)

        // Both events must be persisted in Room
        val persisted = database.pendingNotificationDao().getScheduledNotifications(2026, 0)
        assertThat(persisted).hasSize(2)
        assertThat(persisted.flatMap { it.contactLookupKeys })
            .containsExactly("lookup_anna", "lookup_ben")

        // Second run on the same day must NOT post duplicates or insert duplicate DB rows
        val secondRunResult = createWorker().doWork()
        assertThat(secondRunResult).isEqualTo(ListenableWorker.Result.success())
        assertThat(
            notificationManager.activeNotifications.count {
                it.id != NotificationHelper.SUMMARY_NOTIFICATION_ID
            }
        ).isEqualTo(2)
        assertThat(database.pendingNotificationDao().getScheduledNotifications(2026, 0)).hasSize(2)
    }

    @Test
    fun multipleContactsAndMixedEventTypesOnSameDay_postsNotificationForEveryEvent() = runTest {
        val customEventKey = ContactLabels.customEventLabel("Taufe")
        val contacts = listOf(
            // Contact 1 has BOTH a birthday and a custom event today -> 2 notifications
            Contact(
                contactId = "1",
                lookupKey = "lookup_c1",
                fullName = "Clara Meyer",
                birthday = LocalDate.of(1988, 5, 15),
                customEvents = mapOf(customEventKey to LocalDate.of(2020, 5, 15)),
            ),
            // Contact 2 has BOTH a birthday and a name day today -> 2 notifications
            Contact(
                contactId = "2",
                lookupKey = "lookup_c2",
                fullName = "David Klein",
                birthday = LocalDate.of(1992, 5, 15),
                nameDay = LocalDate.of(2000, 5, 15),
            ),
            // Contact 3 & Contact 4 are spouses sharing an anniversary today -> 1 joint couple notification
            Contact(
                contactId = "3",
                lookupKey = "lookup_c3",
                fullName = "Eva Bauer",
                anniversary = LocalDate.of(2015, 5, 15),
                spouseLookupKey = "lookup_c4",
            ),
            Contact(
                contactId = "4",
                lookupKey = "lookup_c4",
                fullName = "Frank Bauer",
                anniversary = LocalDate.of(2015, 5, 15),
                spouseLookupKey = "lookup_c3",
            ),
            // Contact 5 has a single anniversary today -> 1 notification
            Contact(
                contactId = "5",
                lookupKey = "lookup_c5",
                fullName = "Gabi Wolf",
                anniversary = LocalDate.of(2018, 5, 15),
            ),
            // Contact 6 has a generic other event today -> 1 notification
            Contact(
                contactId = "6",
                lookupKey = "lookup_c6",
                fullName = "Hans Richter",
                customEvents = mapOf(ContactLabels.LABEL_OTHER_EVENT to LocalDate.of(2021, 5, 15)),
            ),
        )
        coEvery { contactRepository.getAllContactsImmediate() } returns contacts

        val result = createWorker().doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())

        val active = notificationManager.activeNotifications.toList()
        val childNotifications = active.filter { it.id != NotificationHelper.SUMMARY_NOTIFICATION_ID }
        val summaryNotification = active.firstOrNull { it.id == NotificationHelper.SUMMARY_NOTIFICATION_ID }

        // Expected: 2 birthdays + 1 couple anniversary + 1 single anniversary + 1 name day + 2 custom events = 7
        assertThat(childNotifications).hasSize(7)
        assertThat(childNotifications.map { it.id }.distinct()).hasSize(7)

        val titles = childNotifications.map {
            it.notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        }
        assertThat(titles.count { it.contains("Clara Meyer") }).isEqualTo(2)
        assertThat(titles.count { it.contains("David Klein") }).isEqualTo(2)
        assertThat(titles.any { it.contains("Eva") && it.contains("Frank") }).isTrue()
        assertThat(titles.any { it.contains("Gabi Wolf") }).isTrue()
        assertThat(titles.any { it.contains("Hans Richter") }).isTrue()
        assertThat(titles.any { it.contains("Taufe") }).isTrue()

        // Summary must list all 7 events
        assertThat(summaryNotification).isNotNull()
        val summaryLines = summaryNotification!!.notification.extras
            .getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.map { it.toString() }
            .orEmpty()
        assertThat(summaryLines).hasSize(7)

        // All 7 pending notifications must be persisted in Room
        val persisted = database.pendingNotificationDao().getScheduledNotifications(2026, 0)
        assertThat(persisted).hasSize(7)
    }

    @Test
    fun largeBurstOfEightBirthdaysOnSameDay_postsAllEightNotificationsWithoutDrops() = runTest {
        val contacts = (1..8).map { idx ->
            Contact(
                contactId = idx.toString(),
                lookupKey = "lookup_burst_$idx",
                fullName = "Person $idx",
                birthday = LocalDate.of(1980 + idx, 5, 15),
            )
        }
        coEvery { contactRepository.getAllContactsImmediate() } returns contacts

        val result = createWorker().doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())

        val active = notificationManager.activeNotifications.toList()
        val childNotifications = active.filter { it.id != NotificationHelper.SUMMARY_NOTIFICATION_ID }
        assertThat(childNotifications).hasSize(8)
        assertThat(childNotifications.map { it.id }).containsExactly(1, 2, 3, 4, 5, 6, 7, 8)

        val titles = childNotifications.map {
            it.notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        }
        for (idx in 1..8) {
            assertThat(titles.any { it.contains("Person $idx") }).isTrue()
        }

        val persisted = database.pendingNotificationDao().getScheduledNotifications(2026, 0)
        assertThat(persisted).hasSize(8)
    }

    @Test
    fun completingTwoNotificationsSequentially_updatesSummaryAtOneAndCancelsAtZero() = runTest {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "lookup_first",
                fullName = "First Person",
                birthday = LocalDate.of(1990, 5, 15),
            ),
            Contact(
                contactId = "2",
                lookupKey = "lookup_second",
                fullName = "Second Person",
                birthday = LocalDate.of(1992, 5, 15),
            ),
        )
        coEvery { contactRepository.getAllContactsImmediate() } returns contacts

        createWorker().doWork()
        assertThat(notificationManager.activeNotifications).hasLength(3) // 2 children + 1 summary

        // Step 2 -> 1: Simulate user tapping "Done" on the first notification.
        // Summary must stay active and updated (not cancelled) so real Android does not cascade-cancel child 2.
        notificationManager.cancel(1)
        notificationHelper.syncGroupSummaryAfterCancel(cancelledNotificationId = 1)

        val remainingAfterFirst = notificationManager.activeNotifications.toList()
        assertThat(remainingAfterFirst.map { it.id })
            .containsExactly(2, NotificationHelper.SUMMARY_NOTIFICATION_ID)

        val remainingChild = remainingAfterFirst.first { it.id == 2 }.notification
        assertThat(remainingChild.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            .contains("Second Person")

        val updatedSummary = remainingAfterFirst
            .first { it.id == NotificationHelper.SUMMARY_NOTIFICATION_ID }.notification
        assertThat(updatedSummary.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
            .isEqualTo(context.resources.getQuantityString(R.plurals.notif_group_summary_title, 1, 1))
        val updatedSummaryLines = updatedSummary.extras
            .getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.map { it.toString() }
            .orEmpty()
        assertThat(updatedSummaryLines).hasSize(1)
        assertThat(updatedSummaryLines.single()).contains("Second Person")
        assertThat((updatedSummary.flags and Notification.FLAG_ONGOING_EVENT) != 0).isTrue()
        assertThat((updatedSummary.flags and Notification.FLAG_AUTO_CANCEL) != 0).isFalse()

        // Step 1 -> 0: Completing the second notification cancels the group summary as well.
        notificationManager.cancel(2)
        notificationHelper.syncGroupSummaryAfterCancel(cancelledNotificationId = 2)

        assertThat(notificationManager.activeNotifications).isEmpty()
    }

    @Test
    fun revokedContactsPermission_postsZeroNotificationsEvenWithCachedContacts() = runTest {
        every { permissionChecker.hasContactsPermission() } returns false
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "lookup_revoked",
                fullName = "Revoked Contact",
                birthday = LocalDate.of(1990, 5, 15),
            ),
        )
        coEvery { contactRepository.getAllContactsImmediate() } returns contacts

        val result = createWorker().doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        assertThat(notificationManager.activeNotifications).isEmpty()
        assertThat(database.pendingNotificationDao().getScheduledNotifications(2026, 0)).isEmpty()
    }
}
