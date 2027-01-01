package com.heckmannch.birthdaybuddy.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.CoupleSuggestion
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.CoupleRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.util.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class CheckForNewCouplesUseCaseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val contactRepository: ContactRepository = mock()
    private val coupleRepository: CoupleRepository = mock()
    private val settingsRepository: SettingsRepository = mock()
    private val clock: Clock = mock()

    private lateinit var useCase: CheckForNewCouplesUseCase

    @Before
    fun setUp() {
        whenever(clock.currentTimeMillis()).thenReturn(9_999_000L)
        useCase = CheckForNewCouplesUseCase(
            contactRepository = contactRepository,
            coupleRepository = coupleRepository,
            settingsRepository = settingsRepository,
            clock = clock,
        )
    }

    @Test
    fun `clears ignored pairs, syncs contacts, updates timestamp, and returns suggestion count`() = runTest {
        val suggestions = listOf(
            CoupleSuggestion("k1", "Max", null, "k2", "Erika", null),
            CoupleSuggestion("k3", "Tom", null, "k4", "Anna", null),
        )
        whenever(coupleRepository.potentialCouples).thenReturn(MutableStateFlow(suggestions))
        var updatedSettings: AppSettings? = null
        whenever(settingsRepository.updateSettings(any())).doSuspendableAnswer { inv ->
            val transform = inv.getArgument<(AppSettings) -> AppSettings>(0)
            updatedSettings = transform(AppSettings(lastCoupleCheckTimestamp = 0L))
        }

        val count = useCase()

        assertThat(count).isEqualTo(2)
        assertThat(updatedSettings?.lastCoupleCheckTimestamp).isEqualTo(9_999_000L)
        inOrder(coupleRepository, contactRepository, settingsRepository) {
            verify(coupleRepository).clearIgnoredCouplePairs()
            verify(contactRepository).syncContacts()
            verify(settingsRepository).updateSettings(any())
        }
    }
}
