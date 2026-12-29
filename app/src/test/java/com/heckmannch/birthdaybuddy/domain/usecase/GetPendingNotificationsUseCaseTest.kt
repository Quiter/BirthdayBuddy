package com.heckmannch.birthdaybuddy.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.LabelConfig
import com.heckmannch.birthdaybuddy.domain.model.NotificationRule
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.NotificationRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.whenever
import java.time.LocalDate
import java.time.LocalDateTime

class GetPendingNotificationsUseCaseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val contactRepository: ContactRepository = mock()
    private val notificationRepository: NotificationRepository = mock()
    private val settingsRepository: SettingsRepository = mock()
    private val permissionChecker: PermissionChecker = mock()

    private lateinit var useCase: GetPendingNotificationsUseCase

    private val baseTime = LocalDateTime.of(2024, 5, 15, 9, 0) // May 15, 2024, 09:00

    @Before
    fun setUp() = runTest {
        whenever(permissionChecker.hasContactsPermission()).thenReturn(true)
        whenever(contactRepository.labelsEnabled).thenReturn(flowOf(false))
        whenever(contactRepository.labelConfigs).thenReturn(flowOf(emptyList()))
        whenever(notificationRepository.getScheduledContactLookupKeys(any(), any())).thenReturn(emptySet())
        useCase = GetPendingNotificationsUseCase(
            contactRepository = contactRepository,
            notificationRepository = notificationRepository,
            settingsRepository = settingsRepository,
            permissionChecker = permissionChecker,
        )
    }

    @Test
    fun `when notifications are disabled, returns empty list`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = false)
        whenever(settingsRepository.settings).thenReturn(flowOf(settings))

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `when rules are empty, returns empty list`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true)
        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(emptyList())

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `when rules are present but in the future today, returns empty list`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true)
        val rule =
            NotificationRule(daysBefore = 0, hour = 10, minute = 0) // 10:00 (base is 9:00)
        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `when rules are present and due, but no contacts match event date, returns empty list`() =
        runTest {
            // Arrange
            val settings = AppSettings(notificationsEnabled = true)
            val rule =
                NotificationRule(daysBefore = 0, hour = 9, minute = 0) // 09:00 (active)
            val contacts = listOf(
                Contact(
                    contactId = "1",
                    lookupKey = "key1",
                    fullName = "John Doe",
                    birthday = LocalDate.of(1990, 6, 20) // Different date
                )
            )
            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(contacts)

            // Act
            val result = useCase(baseTime)

            // Assert
            assertThat(result).isEmpty()
        }

    @Test
    fun `when rule is due, and contact matches birthday, returns birthday event`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true)
        val rule = NotificationRule(
            daysBefore = 1,
            hour = 9,
            minute = 0
        ) // 09:00 (active, 1 day before)
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "John Doe",
                birthday = LocalDate.of(1990, 5, 16) // May 16 (tomorrow)
            )
        )
        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(contacts)

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).hasSize(1)
        val event = result[0]
        assertThat(event.eventType).isEqualTo(EventType.BIRTHDAY)
        assertThat(event.contacts).containsExactly(contacts[0])
        assertThat(event.daysBefore).isEqualTo(1)
        assertThat(event.dbKeys).containsExactly("key1")
    }

    @Test
    fun `when birthday was already scheduled, returns empty list`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true)
        val rule = NotificationRule(daysBefore = 1, hour = 9, minute = 0)
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "John Doe",
                birthday = LocalDate.of(1990, 5, 16)
            )
        )
        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(contacts)
        whenever(notificationRepository.getScheduledContactLookupKeys(eq(2024), eq(1)))
            .thenReturn(setOf("key1"))

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `when other events are disabled, skips name days and anniversaries`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true, otherEventsEnabled = false)
        val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "John Doe",
                anniversary = LocalDate.of(2010, 5, 15),
                nameDay = LocalDate.of(2000, 5, 15)
            )
        )
        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(contacts)

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `when other events are enabled, returns name day event`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true, otherEventsEnabled = true)
        val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "John Doe",
                nameDay = LocalDate.of(2000, 5, 15)
            )
        )
        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(contacts)

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).hasSize(1)
        val event = result[0]
        assertThat(event.eventType).isEqualTo(EventType.NAME_DAY)
        assertThat(event.dbKeys).containsExactly("nameday:key1")
    }

    @Test
    fun `when other events are enabled and spouse couples match, returns joint anniversary event`() =
        runTest {
            // Arrange
            val settings = AppSettings(notificationsEnabled = true, otherEventsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val contacts = listOf(
                Contact(
                    contactId = "1",
                    lookupKey = "key1",
                    fullName = "John Doe",
                    anniversary = LocalDate.of(2015, 5, 15),
                    spouseLookupKey = "key2"
                ),
                Contact(
                    contactId = "2",
                    lookupKey = "key2",
                    fullName = "Jane Doe",
                    anniversary = LocalDate.of(2015, 5, 15),
                    spouseLookupKey = "key1"
                )
            )
            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(contacts)

            // Act
            val result = useCase(baseTime)

            // Assert
            assertThat(result).hasSize(1)
            val event = result[0]
            assertThat(event.eventType).isEqualTo(EventType.ANNIVERSARY)
            assertThat(event.contacts).containsExactly(contacts[0], contacts[1])
            assertThat(event.dbKeys).containsExactly("anniversary:key1", "anniversary:key2")
        }

    @Test
    fun `when other events are enabled but spouse couples anniversary was already scheduled, returns empty list`() =
        runTest {
            // Arrange
            val settings = AppSettings(notificationsEnabled = true, otherEventsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val contacts = listOf(
                Contact(
                    contactId = "1",
                    lookupKey = "key1",
                    fullName = "John Doe",
                    anniversary = LocalDate.of(2015, 5, 15),
                    spouseLookupKey = "key2"
                ),
                Contact(
                    contactId = "2",
                    lookupKey = "key2",
                    fullName = "Jane Doe",
                    anniversary = LocalDate.of(2015, 5, 15),
                    spouseLookupKey = "key1"
                )
            )
            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(contacts)
            // Simulate that one of the spouses' anniversaries was already scheduled
            whenever(notificationRepository.getScheduledContactLookupKeys(eq(2024), eq(0)))
                .thenReturn(setOf("anniversary:key1"))

            // Act
            val result = useCase(baseTime)

            // Assert
            assertThat(result).isEmpty()
        }

    @Test
    fun `when label notifications are disabled, skips contacts with that label`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true)
        val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        val contactWithDisabledLabel = Contact(
            contactId = "1",
            lookupKey = "key1",
            fullName = "Work Colleague",
            birthday = LocalDate.of(1990, 5, 15),
            labels = listOf("Work")
        )
        val labelConfigs = listOf(
            LabelConfig(name = "Work", notificationsEnabled = false)
        )

        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contactWithDisabledLabel))
        whenever(contactRepository.labelsEnabled).thenReturn(flowOf(true))
        whenever(contactRepository.labelConfigs).thenReturn(flowOf(labelConfigs))

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `when contact has leap day birthday in leap year 2028 on Feb 29, returns birthday event`() =
        runTest {
            // Arrange
            val leapYearTime = LocalDateTime.of(2028, 2, 29, 9, 0)
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val leapDayContact = Contact(
                contactId = "1",
                lookupKey = "leap_key",
                fullName = "Leap Year Baby",
                birthday = LocalDate.of(2000, 2, 29)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(leapDayContact))

            // Act
            val result = useCase(leapYearTime)

            // Assert
            assertThat(result).hasSize(1)
            val event = result[0]
            assertThat(event.eventType).isEqualTo(EventType.BIRTHDAY)
            assertThat(event.contacts).containsExactly(leapDayContact)
            assertThat(event.daysBefore).isEqualTo(0)
        }

    @Test
    fun `when contact has leap day birthday in leap year 2028 on Feb 28 with daysBefore 0, returns empty list`() =
        runTest {
            // Arrange
            val leapYearEve = LocalDateTime.of(2028, 2, 28, 9, 0)
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val leapDayContact = Contact(
                contactId = "1",
                lookupKey = "leap_key",
                fullName = "Leap Year Baby",
                birthday = LocalDate.of(2000, 2, 29)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(leapDayContact))

            // Act
            val result = useCase(leapYearEve)

            // Assert
            assertThat(result).isEmpty()
        }

    @Test
    fun `when contact has leap day birthday in leap year 2028 on Feb 28 with daysBefore 1, returns birthday event`() =
        runTest {
            // Arrange
            val leapYearEve = LocalDateTime.of(2028, 2, 28, 9, 0)
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 1, hour = 9, minute = 0)
            val leapDayContact = Contact(
                contactId = "1",
                lookupKey = "leap_key",
                fullName = "Leap Year Baby",
                birthday = LocalDate.of(2000, 2, 29)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(leapDayContact))

            // Act
            val result = useCase(leapYearEve)

            // Assert
            assertThat(result).hasSize(1)
            val event = result[0]
            assertThat(event.eventType).isEqualTo(EventType.BIRTHDAY)
            assertThat(event.contacts).containsExactly(leapDayContact)
            assertThat(event.daysBefore).isEqualTo(1)
        }

    @Test
    fun `when contact has leap day birthday in non-leap year 2027 on Feb 28 with daysBefore 0, returns birthday event`() =
        runTest {
            // Arrange
            val nonLeapYearDate = LocalDateTime.of(2027, 2, 28, 9, 0)
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val leapDayContact = Contact(
                contactId = "1",
                lookupKey = "leap_key",
                fullName = "Leap Year Baby",
                birthday = LocalDate.of(2000, 2, 29)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(leapDayContact))

            // Act
            val result = useCase(nonLeapYearDate)

            // Assert
            assertThat(result).hasSize(1)
            val event = result[0]
            assertThat(event.eventType).isEqualTo(EventType.BIRTHDAY)
            assertThat(event.contacts).containsExactly(leapDayContact)
            assertThat(event.daysBefore).isEqualTo(0)
        }

    @Test
    fun `when contact has leap day birthday in non-leap year 2027 on Feb 27 with daysBefore 1, returns birthday event`() =
        runTest {
            // Arrange
            val nonLeapYearEve = LocalDateTime.of(2027, 2, 27, 9, 0)
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 1, hour = 9, minute = 0)
            val leapDayContact = Contact(
                contactId = "1",
                lookupKey = "leap_key",
                fullName = "Leap Year Baby",
                birthday = LocalDate.of(2000, 2, 29)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(leapDayContact))

            // Act
            val result = useCase(nonLeapYearEve)

            // Assert
            assertThat(result).hasSize(1)
            val event = result[0]
            assertThat(event.eventType).isEqualTo(EventType.BIRTHDAY)
            assertThat(event.contacts).containsExactly(leapDayContact)
            assertThat(event.daysBefore).isEqualTo(1)
        }

    @Test
    fun `when contact has leap day birthday in non-leap year 2027 on Feb 27 with daysBefore 0, returns empty list`() =
        runTest {
            // Arrange
            val nonLeapYearEve = LocalDateTime.of(2027, 2, 27, 9, 0)
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val leapDayContact = Contact(
                contactId = "1",
                lookupKey = "leap_key",
                fullName = "Leap Year Baby",
                birthday = LocalDate.of(2000, 2, 29)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(leapDayContact))

            // Act
            val result = useCase(nonLeapYearEve)

            // Assert
            assertThat(result).isEmpty()
        }

    @Test
    fun `when contact has leap day anniversary and name day in non-leap year 2027 on Feb 28, returns events`() =
        runTest {
            // Arrange
            val nonLeapYearDate = LocalDateTime.of(2027, 2, 28, 9, 0)
            val settings = AppSettings(notificationsEnabled = true, otherEventsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val leapDayContact = Contact(
                contactId = "1",
                lookupKey = "leap_key",
                fullName = "Leap Year Contact",
                anniversary = LocalDate.of(2016, 2, 29),
                nameDay = LocalDate.of(2004, 2, 29)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(leapDayContact))

            // Act
            val result = useCase(nonLeapYearDate)

            // Assert
            assertThat(result).hasSize(2)
            val anniversaryEvent = result.first { it.eventType == EventType.ANNIVERSARY }
            assertThat(anniversaryEvent.contacts).containsExactly(leapDayContact)
            assertThat(anniversaryEvent.dbKeys).containsExactly("anniversary:leap_key")

            val nameDayEvent = result.first { it.eventType == EventType.NAME_DAY }
            assertThat(nameDayEvent.contacts).containsExactly(leapDayContact)
            assertThat(nameDayEvent.dbKeys).containsExactly("nameday:leap_key")
        }

    @Test
    fun `when worker execution is delayed by 50 minutes, rule is still evaluated and returns birthday event`() =
        runTest {
            // Arrange: Rule set to 09:00, worker executed at 09:50 (50 min delay due to Doze Mode / battery saver)
            val delayedTime = LocalDateTime.of(2024, 5, 15, 9, 50)
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val contact = Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "John Doe",
                birthday = LocalDate.of(1990, 5, 15)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))

            // Act
            val result = useCase(delayedTime)

            // Assert
            assertThat(result).hasSize(1)
            val event = result[0]
            assertThat(event.eventType).isEqualTo(EventType.BIRTHDAY)
            assertThat(event.contacts).containsExactly(contact)
            assertThat(event.daysBefore).isEqualTo(0)
            assertThat(event.dbKeys).containsExactly("key1")
        }

    @Test
    fun `when worker execution is delayed by 2 hours, rule is still evaluated and returns birthday event`() =
        runTest {
            // Arrange: Rule set to 09:00, worker executed at 11:00 (2 hours delay)
            val delayedTime = LocalDateTime.of(2024, 5, 15, 11, 0)
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val contact = Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "John Doe",
                birthday = LocalDate.of(1990, 5, 15)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))

            // Act
            val result = useCase(delayedTime)

            // Assert
            assertThat(result).hasSize(1)
            val event = result[0]
            assertThat(event.eventType).isEqualTo(EventType.BIRTHDAY)
            assertThat(event.contacts).containsExactly(contact)
            assertThat(event.daysBefore).isEqualTo(0)
        }

    @Test
    fun `when worker execution is delayed but notification was already scheduled earlier today, returns empty list`() =
        runTest {
            // Arrange: Rule set to 09:00, worker executed late at 14:00, but notification was already scheduled
            val delayedTime = LocalDateTime.of(2024, 5, 15, 14, 0)
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val contact = Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "John Doe",
                birthday = LocalDate.of(1990, 5, 15)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))
            whenever(notificationRepository.getScheduledContactLookupKeys(eq(2024), eq(0)))
                .thenReturn(setOf("key1"))

            // Act
            val result = useCase(delayedTime)

            // Assert
            assertThat(result).isEmpty()
        }

    @Test
    fun `when multiple rules exist throughout the day, only rules whose scheduled time has arrived are evaluated`() =
        runTest {
            // Arrange: Rule 1 at 09:00 (due), Rule 2 at 18:00 (future), executed at 11:30
            val midDayTime = LocalDateTime.of(2024, 5, 15, 11, 30)
            val settings = AppSettings(notificationsEnabled = true)
            val ruleMorning = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val ruleEvening = NotificationRule(daysBefore = 1, hour = 18, minute = 0)
            val contactToday = Contact(
                contactId = "1",
                lookupKey = "key_today",
                fullName = "Today Birthday",
                birthday = LocalDate.of(1990, 5, 15)
            )
            val contactTomorrow = Contact(
                contactId = "2",
                lookupKey = "key_tomorrow",
                fullName = "Tomorrow Birthday",
                birthday = LocalDate.of(1990, 5, 16)
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(
                listOf(
                    ruleMorning,
                    ruleEvening
                )
            )
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(
                listOf(
                    contactToday,
                    contactTomorrow
                )
            )

            // Act
            val result = useCase(midDayTime)

            // Assert: Only the morning rule (09:00 <= 11:30) is evaluated; evening rule (18:00 > 11:30) is skipped
            assertThat(result).hasSize(1)
            val event = result[0]
            assertThat(event.eventType).isEqualTo(EventType.BIRTHDAY)
            assertThat(event.contacts).containsExactly(contactToday)
            assertThat(event.daysBefore).isEqualTo(0)
            assertThat(event.dbKeys).containsExactly("key_today")
        }

    @Test
    fun `when contact has multiple labels and at least one is ignored, contact is ignored`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true)
        val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        val contact = Contact(
            contactId = "1",
            lookupKey = "key1",
            fullName = "Multi Label Contact",
            birthday = LocalDate.of(1990, 5, 15),
            labels = listOf("Family", "Ex-Colleagues")
        )
        val labelConfigs = listOf(
            LabelConfig(name = "Family", isIgnored = false, notificationsEnabled = true),
            LabelConfig(name = "Ex-Colleagues", isIgnored = true, notificationsEnabled = true)
        )

        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))
        whenever(contactRepository.labelsEnabled).thenReturn(flowOf(true))
        whenever(contactRepository.labelConfigs).thenReturn(flowOf(labelConfigs))

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `when contact has both hidden and non-hidden labels and none are ignored, returns notification`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true)
        val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        val contact = Contact(
            contactId = "1",
            lookupKey = "key1",
            fullName = "Multi Label Contact",
            birthday = LocalDate.of(1990, 5, 15),
            labels = listOf("Friends", "Work")
        )
        val labelConfigs = listOf(
            LabelConfig(name = "Friends", isIgnored = false, notificationsEnabled = true),
            LabelConfig(name = "Work", isIgnored = false, notificationsEnabled = false)
        )

        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))
        whenever(contactRepository.labelsEnabled).thenReturn(flowOf(true))
        whenever(contactRepository.labelConfigs).thenReturn(flowOf(labelConfigs))

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).hasSize(1)
        val event = result[0]
        assertThat(event.eventType).isEqualTo(EventType.BIRTHDAY)
        assertThat(event.contacts).containsExactly(contact)
    }

    @Test
    fun `when contact has exclusively hidden labels, skips notification`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true)
        val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        val contact = Contact(
            contactId = "1",
            lookupKey = "key1",
            fullName = "Hidden Labels Contact",
            birthday = LocalDate.of(1990, 5, 15),
            labels = listOf("Work", "Gym")
        )
        val labelConfigs = listOf(
            LabelConfig(name = "Work", isIgnored = false, notificationsEnabled = false),
            LabelConfig(name = "Gym", isIgnored = false, notificationsEnabled = false)
        )

        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))
        whenever(contactRepository.labelsEnabled).thenReturn(flowOf(true))
        whenever(contactRepository.labelConfigs).thenReturn(flowOf(labelConfigs))

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `when multiple contacts match, queries repository only once per rule for scheduled keys`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true, otherEventsEnabled = true)
        val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        val contacts = (1..10).map { i ->
            Contact(
                contactId = "$i",
                lookupKey = "key$i",
                fullName = "Contact $i",
                birthday = LocalDate.of(1990, 5, 15)
            )
        }

        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(contacts)
        whenever(notificationRepository.getScheduledContactLookupKeys(eq(2024), eq(0)))
            .thenReturn(setOf("key2", "key4"))

        // Act
        val result = useCase(baseTime)

        // Assert
        assertThat(result).hasSize(8)
        org.mockito.kotlin.verify(notificationRepository, org.mockito.kotlin.times(1))
            .getScheduledContactLookupKeys(2024, 0)
    }

    @Test
    fun `when multiple rules have the same daysBefore in the same run, deduplicates events and queries repository once`() = runTest {
        // Arrange
        val settings = AppSettings(notificationsEnabled = true)
        val ruleMorning = NotificationRule(daysBefore = 0, hour = 8, minute = 0)
        val ruleEvening = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
        val contact = Contact(
            contactId = "1",
            lookupKey = "key1",
            fullName = "John Doe",
            birthday = LocalDate.of(1990, 5, 15)
        )

        whenever(settingsRepository.settings).thenReturn(flowOf(settings))
        whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(ruleMorning, ruleEvening))
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))

        // Act
        val result = useCase(baseTime) // 09:00, so both rules are due

        // Assert
        assertThat(result).hasSize(1)
        assertThat(result[0].contacts).containsExactly(contact)
        org.mockito.kotlin.verify(notificationRepository, org.mockito.kotlin.times(1))
            .getScheduledContactLookupKeys(2024, 0)
    }

    @Test
    fun `when multiple contacts have birthdays on the same day, returns separate event for each contact`() =
        runTest {
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val contact1 = Contact(
                contactId = "1",
                lookupKey = "key_first",
                fullName = "Alice",
                birthday = LocalDate.of(1990, 5, 15),
            )
            val contact2 = Contact(
                contactId = "2",
                lookupKey = "key_second",
                fullName = "Bob",
                birthday = LocalDate.of(1985, 5, 15),
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact1, contact2))

            val result = useCase(baseTime)

            assertThat(result).hasSize(2)
            assertThat(result.map { it.contacts.single().lookupKey })
                .containsExactly("key_first", "key_second")
                .inOrder()
        }

    @Test
    fun `when multiple contacts have mixed event types on same day, returns all events`() =
        runTest {
            val customEventKey = com.heckmannch.birthdaybuddy.domain.model.ContactLabels.customEventLabel("Taufe")
            val settings = AppSettings(notificationsEnabled = true, otherEventsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val contacts = listOf(
                Contact(
                    contactId = "1",
                    lookupKey = "key1",
                    fullName = "Alice",
                    birthday = LocalDate.of(1990, 5, 15),
                    nameDay = LocalDate.of(2000, 5, 15),
                ),
                Contact(
                    contactId = "2",
                    lookupKey = "key2",
                    fullName = "Bob",
                    birthday = LocalDate.of(1992, 5, 15),
                    anniversary = LocalDate.of(2018, 5, 15),
                    customEvents = mapOf(customEventKey to LocalDate.of(2022, 5, 15)),
                ),
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(contacts)

            val result = useCase(baseTime)

            assertThat(result).hasSize(5)
            assertThat(result.count { it.eventType == EventType.BIRTHDAY }).isEqualTo(2)
            assertThat(result.count { it.eventType == EventType.ANNIVERSARY }).isEqualTo(1)
            assertThat(result.count { it.eventType == EventType.NAME_DAY }).isEqualTo(1)
            assertThat(result.count { it.eventType == EventType.CUSTOM }).isEqualTo(1)
        }

    @Test
    fun `when alarm triggers a few seconds before scheduled minute, rule is still evaluated`() =
        runTest {
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val contact = Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "Early Alarm Contact",
                birthday = LocalDate.of(1990, 5, 15),
            )
            val slightlyEarly = LocalDateTime.of(2024, 5, 15, 8, 59, 55)
            val tooEarly = LocalDateTime.of(2024, 5, 15, 8, 59, 0)

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))

            assertThat(useCase(slightlyEarly)).hasSize(1)
            assertThat(useCase(tooEarly)).isEmpty()
        }

    @Test
    fun `when spouseLookupKey is only one-sided, returns separate anniversary events for each contact`() =
        runTest {
            val settings = AppSettings(notificationsEnabled = true, otherEventsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val contact1 = Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "John Doe",
                anniversary = LocalDate.of(2015, 5, 15),
                spouseLookupKey = "key2",
            )
            val contact2 = Contact(
                contactId = "2",
                lookupKey = "key2",
                fullName = "Jane Doe",
                anniversary = LocalDate.of(2015, 5, 15),
                spouseLookupKey = null,
            )

            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact1, contact2))

            val result = useCase(baseTime)

            assertThat(result).hasSize(2)
            assertThat(result.map { it.contacts.single().lookupKey }).containsExactly("key1", "key2")
        }

    @Test
    fun `when contacts permission is revoked, returns empty list without querying contacts`() =
        runTest {
            whenever(permissionChecker.hasContactsPermission()).thenReturn(false)
            val settings = AppSettings(notificationsEnabled = true)
            val rule = NotificationRule(daysBefore = 0, hour = 9, minute = 0)
            val contact = Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "Cached Contact",
                birthday = LocalDate.of(1990, 5, 15),
            )
            whenever(settingsRepository.settings).thenReturn(flowOf(settings))
            whenever(notificationRepository.getAllRulesImmediate()).thenReturn(listOf(rule))
            whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))

            val result = useCase(baseTime)

            assertThat(result).isEmpty()
            org.mockito.kotlin.verify(contactRepository, never()).getAllContactsImmediate()
        }
}
