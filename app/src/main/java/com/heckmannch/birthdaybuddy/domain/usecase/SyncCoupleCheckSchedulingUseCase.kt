package com.heckmannch.birthdaybuddy.domain.usecase

import com.heckmannch.birthdaybuddy.domain.repository.CoupleCheckScheduler
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import dagger.Reusable
import javax.inject.Inject

/**
 * Synchronizes the periodic background couple-check schedule with the user's persisted
 * [com.heckmannch.birthdaybuddy.domain.model.AppSettings.autoCoupleCheckEnabled] preference.
 */
@Reusable
class SyncCoupleCheckSchedulingUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val coupleCheckScheduler: CoupleCheckScheduler,
) {
    suspend operator fun invoke() {
        val enabled = settingsRepository.getSettingsImmediate().autoCoupleCheckEnabled
        if (enabled) {
            coupleCheckScheduler.schedulePeriodicCheck()
        } else {
            coupleCheckScheduler.cancelPeriodicCheck()
        }
    }
}
