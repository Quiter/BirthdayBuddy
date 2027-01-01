package com.heckmannch.birthdaybuddy.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import com.heckmannch.birthdaybuddy.domain.model.CoupleSuggestion
import com.heckmannch.birthdaybuddy.domain.repository.CoupleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class GetAllCoupleSuggestionsUseCaseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val coupleRepository: CoupleRepository = mock()
    private val potentialsFlow = MutableStateFlow<List<CoupleSuggestion>>(emptyList())
    private val ignoredFlow = MutableStateFlow<List<String>>(emptyList())
    private lateinit var useCase: GetAllCoupleSuggestionsUseCase

    @Before
    fun setUp() {
        whenever(coupleRepository.potentialCouples).thenReturn(potentialsFlow)
        whenever(coupleRepository.ignoredCouplePairs).thenReturn(ignoredFlow)
        useCase = GetAllCoupleSuggestionsUseCase(coupleRepository)
    }

    @Test
    fun `returns all unignored suggestions and filters ignored pairs regardless of key order`() = runTest {
        val pair1 = CoupleSuggestion("k1", "Max", null, "k2", "Erika", null)
        val pair2 = CoupleSuggestion("k4", "Anna", null, "k3", "Tom", null)
        val pair3 = CoupleSuggestion("k5", "Lisa", null, "k6", "Paul", null)
        potentialsFlow.value = listOf(pair1, pair2, pair3)
        ignoredFlow.value = listOf("k3:k4")

        val result = useCase().first()

        assertThat(result).containsExactly(pair1, pair3).inOrder()
    }
}
