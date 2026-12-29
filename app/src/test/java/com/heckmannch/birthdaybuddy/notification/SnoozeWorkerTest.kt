package com.heckmannch.birthdaybuddy.notification

import android.content.Context
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.PendingNotification
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.NotificationRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.util.NotificationKeyUtils
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

class SnoozeWorkerTest {

    private val context = mockk<Context>(relaxed = true)
    private val workerParams = mockk<WorkerParameters>(relaxed = true)
    private val contactRepository = mockk<ContactRepository>(relaxed = true)
    private val notificationRepository = mockk<NotificationRepository>(relaxed = true)
    private val settingsRepository = mockk<SettingsRepository>(relaxed = true)
    private val notificationHelper = mockk<NotificationHelper>(relaxed = true)

    @Before
    fun setUp() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.w(any(), any<String>()) } returns 0
        coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = true)
        coEvery { notificationRepository.getPendingNotificationById(any()) } returns null
        coEvery {
            notificationHelper.showBirthdayNotification(any(), any(), any(), any(), any())
        } returns true
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun createWorker() = SnoozeWorker(
        context = context,
        workerParameters = workerParams,
        contactRepository = contactRepository,
        notificationRepository = notificationRepository,
        settingsRepository = settingsRepository,
        notificationHelper = notificationHelper,
    )

    @Test
    fun `doWork - returns success without showing notification when notifications are disabled`() =
        runTest {
            // Arrange
            coEvery { settingsRepository.getSettingsImmediate() } returns AppSettings(notificationsEnabled = false)
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 0)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 100)
                .putStringArray(NotificationActions.EXTRA_LOOKUP_KEYS, arrayOf("contact_a"))
                .build()
            every { workerParams.inputData } returns inputData

            val worker = createWorker()

            // Act
            val result = worker.doWork()

            // Assert
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 0) { notificationRepository.getPendingNotificationById(any()) }
            coVerify(exactly = 0) { contactRepository.getAllContactsImmediate() }
            coVerify(exactly = 0) {
                notificationHelper.showBirthdayNotification(any(), any(), any(), any(), any())
            }
        }

    @Test
    fun `doWork - returns success without showing notification when pending notification is already done`() =
        runTest {
            // Arrange
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 0)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 101)
                .putStringArray(NotificationActions.EXTRA_LOOKUP_KEYS, arrayOf("contact_a"))
                .build()
            every { workerParams.inputData } returns inputData

            coEvery { notificationRepository.getPendingNotificationById(101) } returns PendingNotification(
                contactLookupKeys = listOf("contact_a"),
                daysBefore = 0,
                year = 2026,
                isDone = true,
                id = 101,
            )

            val worker = createWorker()

            // Act
            val result = worker.doWork()

            // Assert
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 1) { notificationRepository.getPendingNotificationById(101) }
            coVerify(exactly = 0) { contactRepository.getAllContactsImmediate() }
            coVerify(exactly = 0) {
                notificationHelper.showBirthdayNotification(any(), any(), any(), any(), any())
            }
        }

    @Test
    fun `doWork - shows notification when pending notification exists and is not done`() =
        runTest {
            // Arrange
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 0)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 101)
                .putStringArray(NotificationActions.EXTRA_LOOKUP_KEYS, arrayOf("contact_a"))
                .build()
            every { workerParams.inputData } returns inputData

            coEvery { notificationRepository.getPendingNotificationById(101) } returns PendingNotification(
                contactLookupKeys = listOf("contact_a"),
                daysBefore = 0,
                year = 2026,
                isDone = false,
                id = 101,
            )
            val contacts = listOf(Contact(contactId = "1", lookupKey = "contact_a", fullName = "Alice"))
            coEvery { contactRepository.getAllContactsImmediate() } returns contacts

            val worker = createWorker()

            // Act
            val result = worker.doWork()

            // Assert
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 1) { contactRepository.getAllContactsImmediate() }
            coVerify(exactly = 1) {
                notificationHelper.showBirthdayNotification(
                    contacts = contacts,
                    daysBefore = 0,
                    pendingId = 101,
                    eventType = EventType.BIRTHDAY,
                )
            }
        }

    @Test
    fun `doWork - returns failure when LOOKUP_KEYS is missing`() = runTest {
        // Arrange
        val inputData = Data.Builder().build()
        every { workerParams.inputData } returns inputData

        val worker = createWorker()

        // Act
        val result = worker.doWork()

        // Assert
        assertThat(result).isEqualTo(ListenableWorker.Result.failure())
    }

    @Test
    fun `doWork - processes lookup keys and triggers notification with correct event type`() =
        runTest {
            // Arrange
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 2)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 101)
                .putStringArray(
                    NotificationActions.EXTRA_LOOKUP_KEYS,
                    arrayOf("anniversary:contact_a", "nameday:contact_b"),
                )
                .build()
            every { workerParams.inputData } returns inputData

            val contacts = listOf(
                Contact(contactId = "1", lookupKey = "contact_a", fullName = "Alice"),
                Contact(contactId = "2", lookupKey = "contact_b", fullName = "Bob"),
                Contact(contactId = "3", lookupKey = "contact_c", fullName = "Charlie")
            )
            coEvery { contactRepository.getAllContactsImmediate() } returns contacts

            val worker = createWorker()

            // Act
            val result = worker.doWork()

            // Assert
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 1) { contactRepository.getAllContactsImmediate() }
            coVerify {
                notificationHelper.showBirthdayNotification(
                    contacts = listOf(contacts[0], contacts[1]),
                    daysBefore = 2,
                    pendingId = 101,
                    eventType = EventType.ANNIVERSARY
                )
            }
        }

    @Test
    fun `doWork - infers nameday event type from prefix`() = runTest {
        // Arrange
        val inputData = Data.Builder()
            .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 0)
            .putInt(NotificationActions.EXTRA_PENDING_ID, 102)
            .putStringArray(NotificationActions.EXTRA_LOOKUP_KEYS, arrayOf("nameday:contact_b"))
            .build()
        every { workerParams.inputData } returns inputData

        val contacts = listOf(
            Contact(contactId = "2", lookupKey = "contact_b", fullName = "Bob")
        )
        coEvery { contactRepository.getAllContactsImmediate() } returns contacts

        val worker = createWorker()

        // Act
        val result = worker.doWork()

        // Assert
        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        coVerify {
            notificationHelper.showBirthdayNotification(
                contacts = contacts,
                daysBefore = 0,
                pendingId = 102,
                eventType = EventType.NAME_DAY
            )
        }
    }

    @Test
    fun `doWork - uses specified event type from inputData`() = runTest {
        // Arrange
        val inputData = Data.Builder()
            .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 1)
            .putInt(NotificationActions.EXTRA_PENDING_ID, 103)
            .putStringArray(NotificationActions.EXTRA_LOOKUP_KEYS, arrayOf("anniversary:contact_a"))
            .putString(NotificationActions.EXTRA_EVENT_TYPE, "NAME_DAY")
            .build()
        every { workerParams.inputData } returns inputData

        val contacts = listOf(
            Contact(contactId = "1", lookupKey = "contact_a", fullName = "Alice")
        )
        coEvery { contactRepository.getAllContactsImmediate() } returns contacts

        val worker = createWorker()

        // Act
        val result = worker.doWork()

        // Assert
        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        coVerify {
            notificationHelper.showBirthdayNotification(
                contacts = contacts,
                daysBefore = 1,
                pendingId = 103,
                eventType = EventType.NAME_DAY
            )
        }
    }

    @Test
    fun `doWork - falls back to birthday event type when invalid event type string is provided`() =
        runTest {
            // Arrange
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 1)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 104)
                .putStringArray(NotificationActions.EXTRA_LOOKUP_KEYS, arrayOf("anniversary:contact_a"))
                .putString(NotificationActions.EXTRA_EVENT_TYPE, "INVALID_TYPE")
                .build()
            every { workerParams.inputData } returns inputData

            val contacts = listOf(
                Contact(contactId = "1", lookupKey = "contact_a", fullName = "Alice")
            )
            coEvery { contactRepository.getAllContactsImmediate() } returns contacts

            val worker = createWorker()

            // Act
            val result = worker.doWork()

            // Assert
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify {
                notificationHelper.showBirthdayNotification(
                    contacts = contacts,
                    daysBefore = 1,
                    pendingId = 104,
                    eventType = EventType.BIRTHDAY
                )
            }
        }

    @Test
    fun `doWork - returns success but shows no notification when target contacts are empty`() =
        runTest {
            // Arrange
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 1)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 105)
                .putStringArray(
                    NotificationActions.EXTRA_LOOKUP_KEYS,
                    arrayOf("contact_non_existent")
                )
                .build()
            every { workerParams.inputData } returns inputData

            val contacts = listOf(
                Contact(contactId = "1", lookupKey = "contact_a", fullName = "Alice")
            )
            coEvery { contactRepository.getAllContactsImmediate() } returns contacts

            val worker = createWorker()

            // Act
            val result = worker.doWork()

            // Assert
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 0) {
                notificationHelper.showBirthdayNotification(any(), any(), any(), any())
            }
        }

    @Test
    fun `doWork - logs warning and returns success when showBirthdayNotification returns false`() =
        runTest {
            // Arrange
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 0)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 106)
                .putStringArray(NotificationActions.EXTRA_LOOKUP_KEYS, arrayOf("contact_a"))
                .build()
            every { workerParams.inputData } returns inputData

            val contacts = listOf(
                Contact(contactId = "1", lookupKey = "contact_a", fullName = "Alice")
            )
            coEvery { contactRepository.getAllContactsImmediate() } returns contacts
            coEvery {
                notificationHelper.showBirthdayNotification(any(), any(), any(), any(), any())
            } returns false

            val worker = createWorker()

            // Act
            val result = worker.doWork()

            // Assert
            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            verify(exactly = 1) { android.util.Log.w(any(), any<String>()) }
        }

    @Test
    fun `doWork - loads lookupKeys primarily from repository by pendingId without EXTRA_LOOKUP_KEYS in Data`() =
        runTest {
            val customEncodedKey = NotificationKeyUtils.encodeKey(
                lookupKey = "contact_custom",
                eventType = EventType.CUSTOM,
                customEventKey = "custom_event:Taufe",
            )
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_PENDING_ID, 200)
                .putString(NotificationActions.EXTRA_EVENT_TYPE, EventType.CUSTOM.name)
                .build()
            every { workerParams.inputData } returns inputData

            coEvery { notificationRepository.getPendingNotificationById(200) } returns PendingNotification(
                contactLookupKeys = listOf(customEncodedKey),
                daysBefore = 3,
                year = 2026,
                isDone = false,
                id = 200,
            )
            val contacts = listOf(
                Contact(contactId = "1", lookupKey = "contact_custom", fullName = "Clara"),
                Contact(contactId = "2", lookupKey = "contact_other", fullName = "Other"),
            )
            coEvery { contactRepository.getAllContactsImmediate() } returns contacts

            val result = createWorker().doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 1) { notificationRepository.getPendingNotificationById(200) }
            coVerify(exactly = 1) {
                notificationHelper.showBirthdayNotification(
                    contacts = listOf(contacts[0]),
                    daysBefore = 3,
                    pendingId = 200,
                    eventType = EventType.CUSTOM,
                    customEventKey = "custom_event:Taufe",
                )
            }
        }

    @Test
    fun `doWork - handles large contact group loaded from repository without EXTRA_LOOKUP_KEYS in Data`() =
        runTest {
            // 300 contacts with long keys (> 15 KB total), stored in Room rather than WorkManager Data
            val largeKeys = (1..300).map { idx ->
                "large_group_lookup_key_${idx}_" + "a".repeat(32)
            }
            val contacts = largeKeys.mapIndexed { idx, key ->
                Contact(contactId = idx.toString(), lookupKey = key, fullName = "Contact $idx")
            }

            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 0)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 201)
                .putString(NotificationActions.EXTRA_EVENT_TYPE, EventType.BIRTHDAY.name)
                .build()
            every { workerParams.inputData } returns inputData

            coEvery { notificationRepository.getPendingNotificationById(201) } returns PendingNotification(
                contactLookupKeys = largeKeys,
                daysBefore = 0,
                year = 2026,
                isDone = false,
                id = 201,
            )
            coEvery { contactRepository.getAllContactsImmediate() } returns contacts

            val result = createWorker().doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 1) {
                notificationHelper.showBirthdayNotification(
                    contacts = match { it.size == 300 },
                    daysBefore = 0,
                    pendingId = 201,
                    eventType = EventType.BIRTHDAY,
                    customEventKey = null,
                )
            }
        }

    @Test
    fun `doWork - prefers repository lookupKeys over legacy EXTRA_LOOKUP_KEYS when DB record exists`() =
        runTest {
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 1)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 202)
                .putStringArray(NotificationActions.EXTRA_LOOKUP_KEYS, arrayOf("legacy_contact"))
                .build()
            every { workerParams.inputData } returns inputData

            coEvery { notificationRepository.getPendingNotificationById(202) } returns PendingNotification(
                contactLookupKeys = listOf("db_contact"),
                daysBefore = 1,
                year = 2026,
                isDone = false,
                id = 202,
            )
            val dbContact = Contact(contactId = "1", lookupKey = "db_contact", fullName = "DB Alice")
            val legacyContact = Contact(contactId = "2", lookupKey = "legacy_contact", fullName = "Legacy Bob")
            coEvery { contactRepository.getAllContactsImmediate() } returns listOf(dbContact, legacyContact)

            val result = createWorker().doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 1) {
                notificationHelper.showBirthdayNotification(
                    contacts = listOf(dbContact),
                    daysBefore = 1,
                    pendingId = 202,
                    eventType = EventType.BIRTHDAY,
                    customEventKey = null,
                )
            }
        }

    @Test
    fun `doWork - returns failure when pendingId is not found in repository and EXTRA_LOOKUP_KEYS is absent`() =
        runTest {
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 0)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 999)
                .build()
            every { workerParams.inputData } returns inputData
            coEvery { notificationRepository.getPendingNotificationById(999) } returns null

            val result = createWorker().doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
            coVerify(exactly = 0) { contactRepository.getAllContactsImmediate() }
            coVerify(exactly = 0) {
                notificationHelper.showBirthdayNotification(any(), any(), any(), any(), any())
            }
        }

    @Test
    fun `doWork - returns success without querying contacts when repository record has empty lookupKeys`() =
        runTest {
            val inputData = Data.Builder()
                .putInt(NotificationActions.EXTRA_DAYS_BEFORE, 0)
                .putInt(NotificationActions.EXTRA_PENDING_ID, 203)
                .build()
            every { workerParams.inputData } returns inputData
            coEvery { notificationRepository.getPendingNotificationById(203) } returns PendingNotification(
                contactLookupKeys = emptyList(),
                daysBefore = 0,
                year = 2026,
                isDone = false,
                id = 203,
            )

            val result = createWorker().doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 0) { contactRepository.getAllContactsImmediate() }
            coVerify(exactly = 0) {
                notificationHelper.showBirthdayNotification(any(), any(), any(), any(), any())
            }
        }
}
