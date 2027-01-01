package com.heckmannch.birthdaybuddy.domain.usecase

import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.CoupleRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.util.Clock
import dagger.Reusable
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Forces a fresh couple detection pass by clearing previously ignored couple suggestions,
 * synchronizing system contacts, recording the check timestamp, and returning the number of
 * detected potential couples.
 */
@Reusable
class CheckForNewCouplesUseCase @Inject constructor(
    private val contactRepository: ContactRepository,
    private val coupleRepository: CoupleRepository,
    private val settingsRepository: SettingsRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(): Int {
        coupleRepository.clearIgnoredCouplePairs()
        contactRepository.syncContacts()
        settingsRepository.updateSettings { current ->
            current.copy(lastCoupleCheckTimestamp = clock.currentTimeMillis())
        }
        return coupleRepository.potentialCouples.first().size
    }
}
