package com.heckmannch.birthdaybuddy.domain.usecase

import com.heckmannch.birthdaybuddy.domain.repository.NotificationRepository
import com.heckmannch.birthdaybuddy.domain.repository.NotificationScheduler
import dagger.Reusable
import javax.inject.Inject

/**
 * Marks a pending notification as completed in the local database via
 * [NotificationRepository.markAsDone] and cancels any pending snoozed or re-shown
 * WorkManager job for that notification via [NotificationScheduler.cancelSnoozedNotification].
 */
@Reusable
class MarkNotificationAsDoneUseCase @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val notificationScheduler: NotificationScheduler,
) {
    suspend operator fun invoke(pendingId: Int) {
        notificationRepository.markAsDone(pendingId)
        notificationScheduler.cancelSnoozedNotification(pendingId)
    }
}
