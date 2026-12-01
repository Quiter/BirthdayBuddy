package com.heckmannch.birthdaybuddy.domain.usecase

import com.heckmannch.birthdaybuddy.domain.repository.NotificationRepository
import com.heckmannch.birthdaybuddy.domain.repository.NotificationScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock

/**
 * Unit tests for [MarkNotificationAsDoneUseCase].
 */
class MarkNotificationAsDoneUseCaseTest {

    private val notificationRepository: NotificationRepository = mock()
    private val notificationScheduler: NotificationScheduler = mock()
    private lateinit var useCase: MarkNotificationAsDoneUseCase

    @Before
    fun setUp() {
        useCase = MarkNotificationAsDoneUseCase(
            notificationRepository = notificationRepository,
            notificationScheduler = notificationScheduler,
        )
    }

    @Test
    fun `when invoked, marks notification as done and cancels pending snoozed work`() = runTest {
        val pendingId = 123

        useCase(pendingId)

        inOrder(notificationRepository, notificationScheduler) {
            verify(notificationRepository).markAsDone(pendingId)
            verify(notificationScheduler).cancelSnoozedNotification(pendingId)
        }
    }
}
