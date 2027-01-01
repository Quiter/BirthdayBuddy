package com.heckmannch.birthdaybuddy.domain.usecase

import com.heckmannch.birthdaybuddy.MainDispatcherRule
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.repository.CoupleCheckScheduler
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class SyncCoupleCheckSchedulingUseCaseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settingsRepository: SettingsRepository = mock()
    private val coupleCheckScheduler: CoupleCheckScheduler = mock()
    private lateinit var useCase: SyncCoupleCheckSchedulingUseCase

    @Before
    fun setUp() {
        useCase = SyncCoupleCheckSchedulingUseCase(settingsRepository, coupleCheckScheduler)
    }

    @Test
    fun `schedules periodic check when autoCoupleCheckEnabled is true`() = runTest {
        whenever(settingsRepository.getSettingsImmediate())
            .thenReturn(AppSettings(autoCoupleCheckEnabled = true))

        useCase()

        verify(coupleCheckScheduler).schedulePeriodicCheck()
        verify(coupleCheckScheduler, never()).cancelPeriodicCheck()
    }

    @Test
    fun `cancels periodic check when autoCoupleCheckEnabled is false`() = runTest {
        whenever(settingsRepository.getSettingsImmediate())
            .thenReturn(AppSettings(autoCoupleCheckEnabled = false))

        useCase()

        verify(coupleCheckScheduler).cancelPeriodicCheck()
        verify(coupleCheckScheduler, never()).schedulePeriodicCheck()
    }
}
