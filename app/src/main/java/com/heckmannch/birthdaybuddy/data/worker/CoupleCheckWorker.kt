package com.heckmannch.birthdaybuddy.data.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.CoupleCheckScheduler
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.util.Clock
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

/**
 * Periodic WorkManager worker that refreshes system contacts so newly added or updated
 * wedding anniversaries are cached locally and immediately surface as couple suggestions.
 */
@HiltWorker
class CoupleCheckWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParameters: WorkerParameters,
    private val contactRepository: ContactRepository,
    private val settingsRepository: SettingsRepository,
    private val permissionChecker: PermissionChecker,
    private val coupleCheckScheduler: CoupleCheckScheduler,
    private val clock: Clock,
) : CoroutineWorker(context, workerParameters) {

    override suspend fun doWork(): Result {
        return try {
            val settings = settingsRepository.getSettingsImmediate()
            if (!settings.autoCoupleCheckEnabled) {
                coupleCheckScheduler.cancelPeriodicCheck()
                return Result.success()
            }

            if (!permissionChecker.hasContactsPermission()) {
                return Result.success()
            }

            contactRepository.syncContacts()
            settingsRepository.updateSettings { current ->
                current.copy(lastCoupleCheckTimestamp = clock.currentTimeMillis())
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to run periodic couple check", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "CoupleCheckWorker"
        const val WORK_NAME = "PeriodicCoupleCheck"
        const val WORK_TAG = "periodic_couple_check"
    }
}
