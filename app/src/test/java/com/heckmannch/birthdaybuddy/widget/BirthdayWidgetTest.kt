package com.heckmannch.birthdaybuddy.widget

import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate

/**
 * Unit tests for defensive permission handling in [BirthdayWidget].
 */
class BirthdayWidgetTest {

    private val contactRepository: ContactRepository = mockk()
    private val permissionChecker: PermissionChecker = mockk()
    private val widget = BirthdayWidget()

    @Test
    fun `loadWidgetContacts returns empty list without reading repository when contacts permission is revoked`() =
        runTest {
            every { permissionChecker.hasContactsPermission() } returns false

            val result = widget.loadWidgetContacts(
                repository = contactRepository,
                permissionChecker = permissionChecker,
            )

            assertThat(result).isEmpty()
            confirmVerified(contactRepository)
        }

    @Test
    fun `loadWidgetContacts returns filtered contacts when contacts permission is granted`() =
        runTest {
            val contact = Contact(
                contactId = "1",
                lookupKey = "key1",
                fullName = "Alice",
                birthday = LocalDate.of(1990, 5, 10),
            )
            every { permissionChecker.hasContactsPermission() } returns true
            every { contactRepository.allContacts } returns flowOf(listOf(contact))
            every { contactRepository.labelConfigs } returns flowOf(emptyList())
            every { contactRepository.labelsEnabled } returns flowOf(false)

            val result = widget.loadWidgetContacts(
                repository = contactRepository,
                permissionChecker = permissionChecker,
            )

            assertThat(result).containsExactly(contact)
        }
}
