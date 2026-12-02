package com.heckmannch.birthdaybuddy.ui.screens.home

import androidx.lifecycle.viewModelScope
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.CoupleRepository
import com.heckmannch.birthdaybuddy.domain.repository.GiftIdeaRepository
import com.heckmannch.birthdaybuddy.domain.repository.TimeRepository
import com.heckmannch.birthdaybuddy.domain.usecase.GetAvailableLabelsUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.GetContactsUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.GetCoupleSuggestionUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.IgnoreCoupleSuggestionUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.LinkAsCoupleUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.UnlinkCoupleUseCase
import com.heckmannch.birthdaybuddy.ui.mapper.ContactUiMapper
import com.heckmannch.birthdaybuddy.ui.mapper.CoupleSuggestionUiMapper
import com.heckmannch.birthdaybuddy.util.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelSearchTest {

    private lateinit var viewModel: HomeViewModel

    @After
    fun tearDown() = runTest {
        if (::viewModel.isInitialized) {
            val job = viewModel.viewModelScope.coroutineContext[Job]
            job?.cancel()
            job?.join()
        }
    }

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val contactRepository: ContactRepository = mock()
    private val giftIdeaRepository: GiftIdeaRepository = mock()
    private val coupleRepository: CoupleRepository = mock()
    private val timeRepository: TimeRepository = mock()
    private val getContactsUseCase = GetContactsUseCase(mainDispatcherRule.testDispatcher)
    private val getAvailableLabelsUseCase = GetAvailableLabelsUseCase(mainDispatcherRule.testDispatcher)
    private val getCoupleSuggestionUseCase = GetCoupleSuggestionUseCase(coupleRepository)
    private val linkAsCoupleUseCase = LinkAsCoupleUseCase(coupleRepository)
    private val unlinkCoupleUseCase = UnlinkCoupleUseCase(coupleRepository)
    private val ignoreCoupleSuggestionUseCase = IgnoreCoupleSuggestionUseCase(coupleRepository)
    private val permissionChecker: PermissionChecker = mock()
    private val clock = TestClock()

    private class TestClock(var time: Long = 0L) : Clock {
        override fun currentTimeMillis(): Long = time
    }

    private fun createViewModel() = HomeViewModel(
        contactRepository = contactRepository,
        giftIdeaRepository = giftIdeaRepository,
        coupleRepository = coupleRepository,
        getContactsUseCase = getContactsUseCase,
        contactUiMapper = ContactUiMapper(),
        coupleSuggestionUiMapper = CoupleSuggestionUiMapper(),
        getAvailableLabelsUseCase = getAvailableLabelsUseCase,
        getCoupleSuggestionUseCase = getCoupleSuggestionUseCase,
        linkAsCoupleUseCase = linkAsCoupleUseCase,
        unlinkCoupleUseCase = unlinkCoupleUseCase,
        ignoreCoupleSuggestionUseCase = ignoreCoupleSuggestionUseCase,
        timeRepository = timeRepository,
        permissionChecker = permissionChecker,
        clock = clock,
    )

    @Before
    fun setup() {
        // Basiskonfiguration für die Mocks
        whenever(contactRepository.allContacts).doReturn(MutableStateFlow(emptyList()))
        whenever(contactRepository.labelConfigs).doReturn(MutableStateFlow(emptyList()))
        whenever(contactRepository.otherEventsEnabled).doReturn(MutableStateFlow(false))
        whenever(contactRepository.showOtherEventsInHomeList).doReturn(MutableStateFlow(false))
        whenever(contactRepository.disabledOtherEventLabels).doReturn(MutableStateFlow(emptySet()))
        whenever(contactRepository.labelsEnabled).doReturn(MutableStateFlow(true))
        whenever(contactRepository.contactChanges).doReturn(emptyFlow())
        whenever(coupleRepository.potentialCouples).doReturn(MutableStateFlow(emptyList()))
        whenever(coupleRepository.ignoredCouples).doReturn(MutableStateFlow(emptyList()))
        whenever(coupleRepository.ignoredCouplePairs).doReturn(MutableStateFlow(emptyList()))
        whenever(timeRepository.currentDate).doReturn(MutableStateFlow(LocalDate.of(2024, 5, 15)))
        whenever(timeRepository.currentLocale).doReturn(MutableStateFlow(Locale.getDefault()))
        whenever(permissionChecker.hasContactsPermission()).doReturn(true)
    }

    @Test
    fun searchLogic_findsContactsRegardlessOfNameOrder() = runTest {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "1",
                fullName = "Max Mustermann",
                birthday = LocalDate.of(1990, 1, 1)
            ),
            Contact(
                contactId = "2",
                lookupKey = "2",
                fullName = "Erika Muster",
                birthday = LocalDate.of(1995, 1, 1)
            )
        )
        whenever(contactRepository.allContacts).thenReturn(MutableStateFlow(contacts))

        viewModel = createViewModel()

        // Suche nach "Mustermann Max"
        viewModel.onIntent(HomeIntent.SearchQueryChanged("Mustermann Max"))

        // Warten bis der State die Suche reflektiert und Ergebnisse liefert
        val state =
            viewModel.uiState.first { (it.searchQuery == "Mustermann Max") && (it.contacts != null) }

        assertThat(state.contacts).hasSize(1)
        assertThat(state.contacts?.first()?.fullName).isEqualTo("Max Mustermann")
    }

    @Test
    fun searchLogic_ignoresLeadingAndTrailingSpaces() = runTest {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "1",
                fullName = "Max Mustermann",
                birthday = LocalDate.of(1990, 1, 1)
            )
        )
        whenever(contactRepository.allContacts).thenReturn(MutableStateFlow(contacts))

        viewModel = createViewModel()

        viewModel.onIntent(HomeIntent.SearchQueryChanged("  Max  "))

        val state =
            viewModel.uiState.first { (it.searchQuery == "  Max  ") && (it.contacts != null) }

        assertThat(state.contacts).hasSize(1)
        assertThat(state.contacts?.first()?.fullName).isEqualTo("Max Mustermann")
    }

    @Test
    fun searchQueryChanged_onlySetsIsResettingFilterOnSearchTransitions() = runTest {
        viewModel = createViewModel()

        // 1. Initial State: searchQuery="", isResettingFilter=false
        val initialState = viewModel.uiState.first()
        assertThat(initialState.isResettingFilter).isFalse()

        // 2. Entering Search (first character): isResettingFilter should become true
        viewModel.onIntent(HomeIntent.SearchQueryChanged("M"))
        val enteringState =
            viewModel.uiState.first { it.searchQuery == "M" && it.isResettingFilter }
        assertThat(enteringState.isResettingFilter).isTrue()

        // UI resets filter flag
        viewModel.onIntent(HomeIntent.SetIsResettingFilter(false))
        val resetState = viewModel.uiState.first { !it.isResettingFilter }
        assertThat(resetState.isResettingFilter).isFalse()

        // 3. Continuous typing: isResettingFilter should remain false
        viewModel.onIntent(HomeIntent.SearchQueryChanged("Ma"))
        val typingState = viewModel.uiState.first { it.searchQuery == "Ma" }
        assertThat(typingState.isResettingFilter).isFalse()

        // 4. Clearing search: isResettingFilter should become true again
        viewModel.onIntent(HomeIntent.SearchQueryChanged(""))
        val clearingState =
            viewModel.uiState.first { it.searchQuery.isEmpty() && it.isResettingFilter }
        assertThat(clearingState.isResettingFilter).isTrue()
    }

    @Test
    fun searchQueryChanged_doesNotEmitImmediateScrollOnContinuousTyping() = runTest {
        viewModel = createViewModel()

        var scrollCount = 0
        val collectJob = launch {
            viewModel.eventFlow.collect { event ->
                if (event is HomeUiEvent.ScrollToTop) {
                    scrollCount++
                }
            }
        }
        runCurrent()

        // Entering search triggers scroll
        viewModel.onIntent(HomeIntent.SearchQueryChanged("M"))
        runCurrent()
        val countAfterFirstChar = scrollCount
        assertThat(countAfterFirstChar).isAtLeast(1)

        // Continuous typing within debounce does NOT trigger immediate scroll
        viewModel.onIntent(HomeIntent.SearchQueryChanged("Ma"))
        runCurrent()
        assertThat(scrollCount).isEqualTo(countAfterFirstChar)

        collectJob.cancel()
    }
}
