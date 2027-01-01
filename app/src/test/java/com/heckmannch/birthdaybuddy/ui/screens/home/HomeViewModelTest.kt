package com.heckmannch.birthdaybuddy.ui.screens.home

import androidx.lifecycle.viewModelScope
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.LabelConfig
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.CoupleRepository
import com.heckmannch.birthdaybuddy.domain.repository.GiftIdeaRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.repository.TimeRepository
import com.heckmannch.birthdaybuddy.domain.usecase.GetContactsUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.GetCoupleSuggestionUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.IgnoreCoupleSuggestionUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.LinkAsCoupleUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.UnlinkCoupleUseCase
import com.heckmannch.birthdaybuddy.domain.util.NO_YEAR_MARKER
import com.heckmannch.birthdaybuddy.domain.util.hasYear
import com.heckmannch.birthdaybuddy.ui.mapper.ContactUiMapper
import com.heckmannch.birthdaybuddy.ui.mapper.CoupleSuggestionUiMapper
import com.heckmannch.birthdaybuddy.ui.model.HomeUiState
import com.heckmannch.birthdaybuddy.util.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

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
    private val settingsRepository: SettingsRepository = mock()
    private val clock = FakeClock()

    private class FakeClock(var time: Long = 0L) : Clock {
        override fun currentTimeMillis(): Long = time
    }

    private val timeRepository: TimeRepository = mock()
    private val getContactsUseCase = GetContactsUseCase(mainDispatcherRule.testDispatcher)
    private val contactUiMapper = ContactUiMapper()
    private val coupleSuggestionUiMapper = CoupleSuggestionUiMapper()
    private val getCoupleSuggestionUseCase = GetCoupleSuggestionUseCase(coupleRepository)
    private val linkAsCoupleUseCase = LinkAsCoupleUseCase(coupleRepository)
    private val unlinkCoupleUseCase = UnlinkCoupleUseCase(coupleRepository)
    private val ignoreCoupleSuggestionUseCase = IgnoreCoupleSuggestionUseCase(coupleRepository)
    private val today = LocalDate.of(2024, 5, 15)
    private val permissionChecker: PermissionChecker = mock()

    @Before
    fun setup() {
        whenever(timeRepository.currentDate).doReturn(MutableStateFlow(today))
        whenever(timeRepository.currentLocale).doReturn(MutableStateFlow(Locale.getDefault()))
        whenever(contactRepository.labelConfigs).doReturn(MutableStateFlow(emptyList()))
        whenever(contactRepository.allContacts).doReturn(MutableStateFlow(emptyList()))
        whenever(contactRepository.otherEventsEnabled).doReturn(MutableStateFlow(false))
        whenever(contactRepository.showOtherEventsInHomeList).doReturn(MutableStateFlow(false))
        whenever(contactRepository.disabledOtherEventLabels).doReturn(MutableStateFlow(emptySet()))
        whenever(contactRepository.labelsEnabled).doReturn(MutableStateFlow(true))
        whenever(contactRepository.contactChanges).doReturn(emptyFlow())
        whenever(coupleRepository.potentialCouples).doReturn(MutableStateFlow(emptyList()))
        whenever(coupleRepository.ignoredCouplePairs).doReturn(MutableStateFlow(emptyList()))
        whenever(settingsRepository.settings).doReturn(MutableStateFlow(AppSettings()))
        whenever(permissionChecker.hasContactsPermission()).doReturn(true)
    }

    private fun createViewModel(
        getContactsUseCase: GetContactsUseCase = this.getContactsUseCase,
        defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    ): HomeViewModel {
        return HomeViewModel(
            contactRepository = contactRepository,
            giftIdeaRepository = giftIdeaRepository,
            coupleRepository = coupleRepository,
            settingsRepository = settingsRepository,
            getContactsUseCase = getContactsUseCase,
            contactUiMapper = contactUiMapper,
            coupleSuggestionUiMapper = coupleSuggestionUiMapper,
            getCoupleSuggestionUseCase = getCoupleSuggestionUseCase,
            linkAsCoupleUseCase = linkAsCoupleUseCase,
            unlinkCoupleUseCase = unlinkCoupleUseCase,
            ignoreCoupleSuggestionUseCase = ignoreCoupleSuggestionUseCase,
            timeRepository = timeRepository,
            permissionChecker = permissionChecker,
            clock = clock,
            defaultDispatcher = defaultDispatcher,
        )
    }

    @Test
    fun initialState_isCorrect() = runTest {
        viewModel = createViewModel()
        val state = viewModel.uiState.first()

        assertThat(state.searchQuery).isEmpty()
        assertThat(state.selectedLabel).isNull()
        assertThat(state.isSyncing).isFalse()
    }

    @Test
    fun onLabelSelected_updatesState() = runTest {
        viewModel = createViewModel()
        viewModel.onIntent(HomeIntent.LabelSelected("Freunde"))

        val state = viewModel.uiState.first { it.selectedLabel == "Freunde" }
        assertThat(state.selectedLabel).isEqualTo("Freunde")
    }

    @Test
    fun labelFiltering_worksCorrectly() = runTest {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Friend",
                birthday = today,
                labels = listOf("Freunde")
            ),
            Contact(
                contactId = "2",
                lookupKey = "k2",
                fullName = "Family",
                birthday = today,
                labels = listOf("Familie")
            )
        )
        whenever(contactRepository.allContacts).thenReturn(MutableStateFlow(contacts))

        viewModel = createViewModel()

        viewModel.onIntent(HomeIntent.LabelSelected("Freunde"))
        val state = viewModel.uiState.first { state ->
            state.selectedLabel == "Freunde" && state.contacts?.size == 1
        }

        assertThat(state.contacts?.first()?.fullName).isEqualTo("Friend")
    }

    @Test
    fun ignoredLabels_areExcludedFromList() = runTest {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Visible",
                birthday = today,
                labels = listOf("Normal")
            ),
            Contact(
                contactId = "2",
                lookupKey = "k2",
                fullName = "Hidden",
                birthday = today,
                labels = listOf("Ignored")
            )
        )
        val labelConfigs = listOf(
            LabelConfig(name = "Ignored", isIgnored = true)
        )
        whenever(contactRepository.allContacts).thenReturn(MutableStateFlow(contacts))
        whenever(contactRepository.labelConfigs).thenReturn(MutableStateFlow(labelConfigs))

        viewModel = createViewModel()
        val state = viewModel.uiState.first { (it.contacts != null) }

        assertThat(state.contacts).hasSize(1)
        assertThat(state.contacts?.first()?.fullName).isEqualTo("Visible")
    }

    @Test
    fun ignoredLabel_whenSelected_showsIgnoredContactsInList() = runTest {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Visible",
                birthday = today,
                labels = listOf("Normal")
            ),
            Contact(
                contactId = "2",
                lookupKey = "k2",
                fullName = "Ignored Person",
                birthday = today,
                labels = listOf("Ignored")
            )
        )
        val labelConfigs = listOf(
            LabelConfig(name = "Ignored", isIgnored = true)
        )
        whenever(contactRepository.allContacts).thenReturn(MutableStateFlow(contacts))
        whenever(contactRepository.labelConfigs).thenReturn(MutableStateFlow(labelConfigs))

        viewModel = createViewModel()
        viewModel.onIntent(HomeIntent.LabelSelected("Ignored"))

        val state = viewModel.uiState.first {
            it.selectedLabel == "Ignored" && it.contacts?.map { c -> c.fullName } == listOf("Ignored Person")
        }

        assertThat(state.contacts?.map { it.fullName }).containsExactly("Ignored Person")
    }

    @Test
    fun otherEventsFiltering_worksCorrectly() = runTest {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Anniversary Person",
                birthday = today,
                anniversary = today.plusDays(5),
                nameDay = null
            ),
            Contact(
                contactId = "2",
                lookupKey = "k2",
                fullName = "Name Day Person",
                birthday = today,
                anniversary = null,
                nameDay = today.plusDays(10)
            )
        )
        whenever(contactRepository.allContacts).thenReturn(MutableStateFlow(contacts))
        whenever(contactRepository.otherEventsEnabled).thenReturn(MutableStateFlow(true))

        viewModel = createViewModel()

        // Wait for initial contacts to be emitted
        viewModel.uiState.first { it.contacts?.size == 2 }

        // Select Anniversary label
        viewModel.onIntent(HomeIntent.LabelSelected(ContactLabels.LABEL_ANNIVERSARY))

        val anniversaryState = viewModel.uiState.first { state ->
            state.selectedLabel == ContactLabels.LABEL_ANNIVERSARY &&
                    state.contacts?.size == 1 &&
                    state.contacts.first().fullName == "Anniversary Person" &&
                    state.contacts.first().daysUntilNext == 5L
        }
        assertThat(anniversaryState.contacts?.first()?.daysUntilNext).isEqualTo(5)

        // Select Name Day label
        viewModel.onIntent(HomeIntent.LabelSelected(ContactLabels.LABEL_NAME_DAY))

        val nameDayState = viewModel.uiState.first { state ->
            state.selectedLabel == ContactLabels.LABEL_NAME_DAY &&
                    state.contacts?.size == 1 &&
                    state.contacts.first().fullName == "Name Day Person" &&
                    state.contacts.first().daysUntilNext == 10L
        }
        assertThat(nameDayState.contacts?.first()?.daysUntilNext).isEqualTo(10)
    }

    @Test
    fun whenLabelsDisabled_thenIgnoredContactsRemainVisibleAndHaveNoLabels() = runTest {
        val labelConfigs = listOf(
            LabelConfig("Family", isHiddenFromFilter = false, isIgnored = true)
        )
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "1",
                fullName = "Test Contact",
                birthday = today.plusDays(5),
                labels = listOf("Family")
            )
        )
        whenever(contactRepository.labelConfigs).thenReturn(MutableStateFlow(labelConfigs))
        whenever(contactRepository.allContacts).thenReturn(MutableStateFlow(contacts))
        whenever(contactRepository.labelsEnabled).thenReturn(MutableStateFlow(false))

        viewModel = createViewModel()

        // Wait for UI State to propagate contacts
        val state = viewModel.uiState.first { it.contacts != null }

        // Mapped contacts should not contain the ignored label in UI, and should not be filtered out (even if marked ignored)
        assertThat(state.contacts).hasSize(1)
        assertThat(state.contacts?.first()?.labels).isEmpty()
    }

    @Test
    fun whenLabelsDisabled_thenMainListCombinesBirthdaysAnniversariesAndNameDays() = runTest {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "1",
                fullName = "Birthday Person",
                birthday = today.plusDays(5),
                anniversary = null,
                nameDay = null
            ),
            Contact(
                contactId = "2",
                lookupKey = "2",
                fullName = "Anniversary Person",
                birthday = null,
                anniversary = today.plusDays(10),
                nameDay = null
            ),
            Contact(
                contactId = "3",
                lookupKey = "3",
                fullName = "NameDay Person",
                birthday = null,
                anniversary = null,
                nameDay = today.plusDays(15)
            )
        )
        whenever(contactRepository.labelConfigs).thenReturn(MutableStateFlow(emptyList()))
        whenever(contactRepository.allContacts).thenReturn(MutableStateFlow(contacts))
        whenever(contactRepository.labelsEnabled).thenReturn(MutableStateFlow(false))
        whenever(contactRepository.otherEventsEnabled).thenReturn(MutableStateFlow(true))

        viewModel = createViewModel()

        // Wait for UI State to propagate contacts
        val state = viewModel.uiState.first { it.contacts != null && it.contacts.size == 3 }

        // Main list should contain 3 events, sorted by daysUntilNext
        val uiContacts = state.contacts!!
        assertThat(uiContacts).hasSize(3)
        assertThat(uiContacts[0].fullName).isEqualTo("Birthday Person")
        assertThat(uiContacts[1].fullName).isEqualTo("Anniversary Person")
        assertThat(uiContacts[2].fullName).isEqualTo("NameDay Person")
    }

    @Test
    fun whenLabelsDisabledAndOtherEventsDisabled_thenMainListOnlyContainsBirthdays() = runTest {
        val contactsList = listOf(
            Contact(
                contactId = "1",
                lookupKey = "1",
                fullName = "Birthday Person",
                birthday = today.plusDays(5),
                anniversary = null,
                nameDay = null
            ),
            Contact(
                contactId = "2",
                lookupKey = "2",
                fullName = "Anniversary Person",
                birthday = null,
                anniversary = today.plusDays(10),
                nameDay = null
            ),
            Contact(
                contactId = "3",
                lookupKey = "3",
                fullName = "NameDay Person",
                birthday = null,
                anniversary = null,
                nameDay = today.plusDays(15)
            )
        )
        whenever(contactRepository.labelConfigs).thenReturn(MutableStateFlow(emptyList()))
        whenever(contactRepository.allContacts).thenReturn(MutableStateFlow(contactsList))
        whenever(contactRepository.labelsEnabled).thenReturn(MutableStateFlow(false))
        whenever(contactRepository.otherEventsEnabled).thenReturn(MutableStateFlow(false))

        viewModel = createViewModel()

        // Wait for UI State to propagate contacts
        val state = viewModel.uiState.first { it.contacts != null && it.contacts.size == 1 }

        // Main list should contain only 1 event
        val contacts = state.contacts!!
        assertThat(contacts).hasSize(1)
        assertThat(contacts[0].fullName).isEqualTo("Birthday Person")
    }

    @Test
    fun onAppResumed_underFiveMinutes_doesNotResetFilters() = runTest {
        viewModel = createViewModel()

        // Set search query so we have active filters
        viewModel.onIntent(HomeIntent.SearchQueryChanged("test"))
        viewModel.uiState.first { it.searchQuery == "test" }

        // Mock current time using FakeClock
        clock.time = 1000000L

        // Simulating the user interaction
        viewModel.onIntent(HomeIntent.SearchQueryChanged("test")) // this sets lastInteractionTime to clock.time

        clock.time += 4 * 60 * 1000 // advance by 4 mins

        viewModel.onIntent(HomeIntent.AppResumed)

        // Verify filter is still present
        val state = viewModel.uiState.first { it.searchQuery == "test" }
        assertThat(state.searchQuery).isEqualTo("test")
    }

    @Test
    fun onAppResumed_overFiveMinutes_resetsFilters() = runTest {
        viewModel = createViewModel()

        // Set search query so we have active filters
        viewModel.onIntent(HomeIntent.SearchQueryChanged("test"))
        viewModel.uiState.first { it.searchQuery == "test" }

        // Mock current time using FakeClock
        clock.time = 1000000L

        // Simulating the user interaction
        viewModel.onIntent(HomeIntent.SearchQueryChanged("test")) // this sets lastInteractionTime to clock.time

        clock.time += 6 * 60 * 1000 // advance by 6 mins

        viewModel.onIntent(HomeIntent.AppResumed)

        // Verify filter is reset
        val state = viewModel.uiState.first { it.searchQuery.isEmpty() }
        assertThat(state.searchQuery).isEmpty()
    }

    @Test
    fun syncContacts_withShowLoading_throttlesMinimum800ms() = runTest {
        clock.time = 1000L
        whenever(contactRepository.syncContacts()).thenAnswer {
            clock.time += 200
        }

        viewModel = createViewModel()

        val startTime = testScheduler.currentTime
        viewModel.onIntent(HomeIntent.SyncContacts(showLoading = true))
        advanceUntilIdle()

        val duration = testScheduler.currentTime - startTime
        assertThat(duration).isEqualTo(600)
        assertThat(viewModel.uiState.value.isSyncing).isFalse()
    }

    @Test
    fun syncContacts_withShowLoading_noThrottleIfSyncTakesMoreThan800ms() = runTest {
        clock.time = 1000L
        whenever(contactRepository.syncContacts()).thenAnswer {
            clock.time += 1000
        }

        viewModel = createViewModel()

        val startTime = testScheduler.currentTime
        viewModel.onIntent(HomeIntent.SyncContacts(showLoading = true))
        advanceUntilIdle()

        val duration = testScheduler.currentTime - startTime
        assertThat(duration).isEqualTo(0)
        assertThat(viewModel.uiState.value.isSyncing).isFalse()
    }

    @Test
    fun onOpenBirthdayPicker_withValidLookupKeyAndYear_setsPendingBirthdayEdit() = runTest {
        val contact = Contact(
            contactId = "c1",
            lookupKey = "key1",
            fullName = "Max Mustermann",
            birthday = null,
        )
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))

        viewModel = createViewModel()

        viewModel.onIntent(
            HomeIntent.OpenBirthdayPicker(
                contactLookupKey = "key1",
                year = 1995,
                month = 8,
                day = 29,
            )
        )

        val state = viewModel.uiState.first { it.pendingBirthdayEdit != null }
        val edit = state.pendingBirthdayEdit
        assertThat(edit).isNotNull()
        assertThat(edit!!.contactId).isEqualTo("c1")
        assertThat(edit.contactName).isEqualTo("Max Mustermann")
        assertThat(edit.initialDate).isEqualTo(LocalDate.of(1995, 8, 29))
        assertThat(edit.initialDate.hasYear).isTrue()
    }

    @Test
    fun onOpenBirthdayPicker_withoutYear_usesNoYearMarker() = runTest {
        val contact = Contact(
            contactId = "c2",
            lookupKey = "key2",
            fullName = "Erika Mustermann",
            birthday = null,
        )
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))

        viewModel = createViewModel()

        viewModel.onIntent(
            HomeIntent.OpenBirthdayPicker(
                contactLookupKey = "key2",
                year = null,
                month = 12,
                day = 25,
            )
        )

        val state = viewModel.uiState.first { it.pendingBirthdayEdit != null }
        val edit = state.pendingBirthdayEdit
        assertThat(edit).isNotNull()
        assertThat(edit!!.contactId).isEqualTo("c2")
        assertThat(edit.contactName).isEqualTo("Erika Mustermann")
        assertThat(edit.initialDate).isEqualTo(LocalDate.of(NO_YEAR_MARKER, 12, 25))
        assertThat(edit.initialDate.hasYear).isFalse()
    }

    @Test
    fun onOpenBirthdayPicker_matchingContactId_setsPendingBirthdayEdit() = runTest {
        val contact = Contact(
            contactId = "123",
            lookupKey = "lookup_123",
            fullName = "John Doe",
            birthday = null,
        )
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))

        viewModel = createViewModel()

        viewModel.onIntent(
            HomeIntent.OpenBirthdayPicker(
                contactLookupKey = "123",
                year = 2000,
                month = 5,
                day = 10,
            )
        )

        val state = viewModel.uiState.first { it.pendingBirthdayEdit != null }
        val edit = state.pendingBirthdayEdit
        assertThat(edit).isNotNull()
        assertThat(edit!!.contactId).isEqualTo("123")
        assertThat(edit.contactName).isEqualTo("John Doe")
        assertThat(edit.initialDate).isEqualTo(LocalDate.of(2000, 5, 10))
    }

    @Test
    fun onDismissBirthdayPicker_clearsPendingBirthdayEdit() = runTest {
        val contact = Contact(
            contactId = "c1",
            lookupKey = "key1",
            fullName = "Max Mustermann",
            birthday = null,
        )
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))

        viewModel = createViewModel()

        viewModel.onIntent(
            HomeIntent.OpenBirthdayPicker(
                contactLookupKey = "key1",
                year = 1995,
                month = 8,
                day = 29,
            )
        )

        val stateWithEdit = viewModel.uiState.first { it.pendingBirthdayEdit != null }
        assertThat(stateWithEdit.pendingBirthdayEdit).isNotNull()

        viewModel.onIntent(HomeIntent.DismissBirthdayPicker)

        val stateDismissed = viewModel.uiState.first { it.pendingBirthdayEdit == null }
        assertThat(stateDismissed.pendingBirthdayEdit).isNull()
    }

    @Test
    fun onOpenBirthdayPicker_withUnknownContact_doesNotSetPendingBirthdayEdit() = runTest {
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(emptyList())

        viewModel = createViewModel()

        viewModel.onIntent(
            HomeIntent.OpenBirthdayPicker(
                contactLookupKey = "unknown_key",
                year = 2000,
                month = 1,
                day = 1,
            )
        )

        val state = viewModel.uiState.first()
        assertThat(state.pendingBirthdayEdit).isNull()
    }

    @Test
    fun onOpenBirthdayPicker_withoutYear_february29_preservesLeapDay() = runTest {
        val contact = Contact(
            contactId = "c_leap",
            lookupKey = "key_leap",
            fullName = "Leap Day Baby",
            birthday = null,
        )
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(contact))

        viewModel = createViewModel()

        viewModel.onIntent(
            HomeIntent.OpenBirthdayPicker(
                contactLookupKey = "key_leap",
                year = null,
                month = 2,
                day = 29,
            )
        )

        val state = viewModel.uiState.first { it.pendingBirthdayEdit != null }
        val edit = state.pendingBirthdayEdit
        assertThat(edit).isNotNull()
        assertThat(edit!!.contactId).isEqualTo("c_leap")
        assertThat(edit.contactName).isEqualTo("Leap Day Baby")
        assertThat(edit.initialDate).isEqualTo(LocalDate.of(NO_YEAR_MARKER, 2, 29))
        assertThat(edit.initialDate.dayOfMonth).isEqualTo(29)
        assertThat(edit.initialDate.hasYear).isFalse()
    }

    @Test
    fun contactChanges_triggersContactSyncWithDebounce() = runTest {
        val contactChangesFlow = MutableSharedFlow<Unit>()
        whenever(contactRepository.contactChanges).doReturn(contactChangesFlow)

        viewModel = createViewModel()
        advanceUntilIdle()

        // Initial sync occurred on creation
        verify(contactRepository, times(1)).syncContacts()

        // Emit burst changes
        contactChangesFlow.emit(Unit)
        contactChangesFlow.emit(Unit)
        contactChangesFlow.emit(Unit)

        // Advance by less than debounce duration (1000ms)
        testScheduler.advanceTimeBy(500)
        testScheduler.runCurrent()

        // Should not have triggered extra sync yet
        verify(contactRepository, times(1)).syncContacts()

        // Advance past debounce duration (1000ms total)
        testScheduler.advanceTimeBy(600)
        testScheduler.runCurrent()

        // Now syncContacts should have been called again (total 2 times)
        verify(contactRepository, times(2)).syncContacts()
    }

    @Test
    fun contactChanges_whenPermissionChangesFromFalseToTrue_subscribesAndTriggersSync() = runTest {
        val contactChangesFlow = MutableSharedFlow<Unit>()
        whenever(contactRepository.contactChanges).doReturn(contactChangesFlow)
        whenever(permissionChecker.hasContactsPermission()).doReturn(false)

        viewModel = createViewModel()
        advanceUntilIdle()

        // Initial sync called on creation, but contactChanges must not be subscribed without permission
        verify(contactRepository, times(1)).syncContacts()
        assertThat(contactChangesFlow.subscriptionCount.value).isEqualTo(0)

        // Grant permission later and resume app
        whenever(permissionChecker.hasContactsPermission()).doReturn(true)
        viewModel.onIntent(HomeIntent.AppResumed)
        testScheduler.runCurrent()

        // contactChanges is now actively subscribed
        assertThat(contactChangesFlow.subscriptionCount.value).isEqualTo(1)

        // Emit change and advance past debounce duration (1000ms)
        contactChangesFlow.emit(Unit)
        testScheduler.advanceTimeBy(1100)
        testScheduler.runCurrent()

        // Sync should have been triggered by the contactChanges emission
        verify(contactRepository, times(2)).syncContacts()
    }

    @Test
    fun contactChanges_whenPermissionRevoked_cancelsCollectionAndIgnoresEmissions() = runTest {
        val contactChangesFlow = MutableSharedFlow<Unit>()
        whenever(contactRepository.contactChanges).doReturn(contactChangesFlow)
        whenever(permissionChecker.hasContactsPermission()).doReturn(true)

        viewModel = createViewModel()
        advanceUntilIdle()

        verify(contactRepository, times(1)).syncContacts()
        assertThat(contactChangesFlow.subscriptionCount.value).isEqualTo(1)

        // Revoke permission and resume app
        whenever(permissionChecker.hasContactsPermission()).doReturn(false)
        viewModel.onIntent(HomeIntent.AppResumed)
        testScheduler.runCurrent()

        // Collection must be cancelled immediately
        assertThat(contactChangesFlow.subscriptionCount.value).isEqualTo(0)

        // Subsequent emissions must not trigger a sync
        contactChangesFlow.emit(Unit)
        testScheduler.advanceTimeBy(1100)
        testScheduler.runCurrent()

        verify(contactRepository, times(1)).syncContacts()
    }

    @Test
    fun showOtherEventsInHomeList_togglesOtherEventsInMainListChronologically() = runTest {
        val showInHomeListFlow = MutableStateFlow(false)
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Alice",
                birthday = today.plusDays(10),
                anniversary = today.plusDays(2),
            ),
            Contact(
                contactId = "2",
                lookupKey = "k2",
                fullName = "Bob",
                nameDay = today.plusDays(5),
            ),
        )
        whenever(contactRepository.allContacts).thenReturn(MutableStateFlow(contacts))
        whenever(contactRepository.otherEventsEnabled).thenReturn(MutableStateFlow(true))
        whenever(contactRepository.showOtherEventsInHomeList).thenReturn(showInHomeListFlow)

        viewModel = createViewModel()

        // Toggle OFF -> only Alice's birthday appears in the unfiltered list
        val stateOff = viewModel.uiState.first { it.contacts?.size == 1 }
        assertThat(stateOff.contacts?.map { it.eventType }).containsExactly(EventType.BIRTHDAY)

        // Toggle ON -> anniversary (+2d), name day (+5d), and birthday (+10d) are sorted chronologically
        showInHomeListFlow.value = true
        val stateOn = viewModel.uiState.first { it.contacts?.size == 3 }
        assertThat(stateOn.contacts?.map { it.eventType })
            .containsExactly(EventType.ANNIVERSARY, EventType.NAME_DAY, EventType.BIRTHDAY)
            .inOrder()
    }

    @Test
    fun showOtherEventsInHomeList_mergesAnniversariesAsCoupleAfterLinking() = runTest {
        val aliceUnlinked = Contact(
            contactId = "1",
            lookupKey = "k1",
            fullName = "Liv Heckmann",
            birthday = today.plusDays(10),
            anniversary = today.plusDays(3),
            labels = listOf("Familie"),
        )
        val bobUnlinked = Contact(
            contactId = "2",
            lookupKey = "k2",
            fullName = "Rolf Heckmann",
            birthday = today.plusDays(20),
            anniversary = today.plusDays(3),
            labels = listOf("Familie"),
        )
        val contactsFlow = MutableStateFlow(listOf(aliceUnlinked, bobUnlinked))
        whenever(contactRepository.allContacts).thenReturn(contactsFlow)
        whenever(contactRepository.otherEventsEnabled).thenReturn(MutableStateFlow(true))
        whenever(contactRepository.showOtherEventsInHomeList).thenReturn(MutableStateFlow(true))

        viewModel = createViewModel()

        // Before linking: 2 separate anniversary entries + 2 birthdays = 4 entries
        val unlinkedState = viewModel.uiState.first { it.contacts?.size == 4 }
        val unlinkedAnniversaries = unlinkedState.contacts!!.filter { it.eventType == EventType.ANNIVERSARY }
        assertThat(unlinkedAnniversaries).hasSize(2)
        assertThat(unlinkedAnniversaries.all { !it.isCouple }).isTrue()

        // After linking in the Anniversary label: repository emits symmetrical spouseLookupKeys
        contactsFlow.value = listOf(
            aliceUnlinked.copy(spouseLookupKey = "k2"),
            bobUnlinked.copy(spouseLookupKey = "k1"),
        )

        // Home list now shows 1 merged couple anniversary + 2 birthdays = 3 entries
        val linkedState = viewModel.uiState.first { it.contacts?.size == 3 }
        val linkedAnniversaries = linkedState.contacts!!.filter { it.eventType == EventType.ANNIVERSARY }
        assertThat(linkedAnniversaries).hasSize(1)
        assertThat(linkedAnniversaries.first().isCouple).isTrue()
        assertThat(linkedAnniversaries.first().fullName).isEqualTo("Liv & Rolf Heckmann")
        assertThat(linkedAnniversaries.first().secondLookupKey).isEqualTo("k2")
    }

    @Test
    fun disablingLabelsEnabled_clearsActiveSelectedLabel() = runTest {
        val labelsEnabledFlow = MutableStateFlow(true)
        whenever(contactRepository.labelsEnabled).thenReturn(labelsEnabledFlow)

        viewModel = createViewModel()
        viewModel.onIntent(HomeIntent.LabelSelected("Familie"))

        val selectedState = viewModel.uiState.first { it.selectedLabel == "Familie" }
        assertThat(selectedState.selectedLabel).isEqualTo("Familie")

        labelsEnabledFlow.value = false

        val clearedState = viewModel.uiState.first { it.selectedLabel == null }
        assertThat(clearedState.selectedLabel).isNull()
    }

    @Test
    fun updateBirthday_whenRepositoryReturnsTrue_doesNotEmitErrorEvent() = runTest {
        val birthday = LocalDate.of(1990, 5, 15)
        whenever(contactRepository.updateContactBirthday("c1", birthday)).thenReturn(true)

        viewModel = createViewModel()
        val events = mutableListOf<HomeUiEvent>()
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.eventFlow.collect { events.add(it) }
        }

        viewModel.onIntent(HomeIntent.UpdateBirthday("c1", birthday))
        advanceUntilIdle()

        verify(contactRepository).updateContactBirthday("c1", birthday)
        assertThat(events.filterIsInstance<HomeUiEvent.ShowBirthdaySaveError>()).isEmpty()
        collectJob.cancel()
    }

    @Test
    fun updateBirthday_whenRepositoryReturnsFalse_emitsShowBirthdaySaveErrorEvent() = runTest {
        val birthday = LocalDate.of(1990, 5, 15)
        whenever(contactRepository.updateContactBirthday("c1", birthday)).thenReturn(false)

        viewModel = createViewModel()
        val events = mutableListOf<HomeUiEvent>()
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.eventFlow.collect { events.add(it) }
        }

        viewModel.onIntent(HomeIntent.UpdateBirthday("c1", birthday))
        advanceUntilIdle()

        verify(contactRepository).updateContactBirthday("c1", birthday)
        assertThat(events.filterIsInstance<HomeUiEvent.ShowBirthdaySaveError>()).hasSize(1)
        collectJob.cancel()
    }

    @Test
    fun currentLocaleChange_reformatsContactDateAndMonthStrings() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val localeFlow = MutableStateFlow(Locale.GERMAN)
        whenever(timeRepository.currentLocale).doReturn(localeFlow)

        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Max Mustermann",
                birthday = LocalDate.of(1990, 5, 20),
            ),
            Contact(
                contactId = "2",
                lookupKey = "k2",
                fullName = "Erika Muster",
                birthday = LocalDate.of(NO_YEAR_MARKER, 12, 3),
            ),
        )
        whenever(contactRepository.allContacts).doReturn(MutableStateFlow(contacts))

        viewModel = createViewModel(
            getContactsUseCase = GetContactsUseCase(testDispatcher),
            defaultDispatcher = testDispatcher,
        )

        val collectedStates = mutableListOf<HomeUiState>()
        val collectJob = launch(testDispatcher) {
            viewModel.uiState.collect { collectedStates.add(it) }
        }
        advanceUntilIdle()

        val germanContacts = collectedStates.last().contacts.orEmpty()
        assertThat(germanContacts).hasSize(2)
        val maxDe = germanContacts.first { it.lookupKey == "k1" }
        val erikaDe = germanContacts.first { it.lookupKey == "k2" }
        assertThat(maxDe.monthName).isEqualTo("Mai")
        assertThat(maxDe.dateText).contains("Mai")
        assertThat(erikaDe.monthName).isEqualTo("Dezember")
        assertThat(erikaDe.dateText).isEqualTo("3. Dezember")

        // Dynamically switch app locale while HomeViewModel survives the configuration change
        localeFlow.value = Locale.ENGLISH
        advanceUntilIdle()

        val englishContacts = collectedStates.last().contacts.orEmpty()
        assertThat(englishContacts).hasSize(2)
        val maxEn = englishContacts.first { it.lookupKey == "k1" }
        val erikaEn = englishContacts.first { it.lookupKey == "k2" }
        assertThat(maxEn.monthName).isEqualTo("May")
        assertThat(maxEn.dateText).contains("May")
        assertThat(erikaEn.monthName).isEqualTo("December")
        assertThat(erikaEn.dateText).isEqualTo("3 December")

        collectJob.cancel()
    }

    @Test
    fun `uiState reactively updates non-birthday event colors when settings change`() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val settingsFlow = MutableStateFlow(
            AppSettings(
                otherEventsEnabled = true,
                showOtherEventsInHomeList = true,
                anniversaryCalendarColor = 0xFFD81B60.toInt(),
                nameDayCalendarColor = 0xFF457B9D.toInt(),
            )
        )
        whenever(settingsRepository.settings).doReturn(settingsFlow)
        whenever(contactRepository.otherEventsEnabled).doReturn(MutableStateFlow(true))
        whenever(contactRepository.showOtherEventsInHomeList).doReturn(MutableStateFlow(true))
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Max",
                birthday = LocalDate.of(1990, 5, 25),
                anniversary = LocalDate.of(2015, 5, 20),
                nameDay = LocalDate.of(NO_YEAR_MARKER, 5, 22),
            )
        )
        whenever(contactRepository.allContacts).doReturn(MutableStateFlow(contacts))

        viewModel = createViewModel(
            getContactsUseCase = GetContactsUseCase(testDispatcher),
            defaultDispatcher = testDispatcher,
        )

        val collectedStates = mutableListOf<HomeUiState>()
        val collectJob = launch(testDispatcher) {
            viewModel.uiState.collect { collectedStates.add(it) }
        }
        advanceUntilIdle()

        val initialContacts = collectedStates.last().contacts.orEmpty()
        assertThat(initialContacts.first { it.eventType == EventType.BIRTHDAY }.eventColor).isNull()
        assertThat(initialContacts.first { it.eventType == EventType.ANNIVERSARY }.eventColor)
            .isEqualTo(0xFFD81B60.toInt())
        assertThat(initialContacts.first { it.eventType == EventType.NAME_DAY }.eventColor)
            .isEqualTo(0xFF457B9D.toInt())

        // Update anniversary and name day colors in settings
        settingsFlow.value = settingsFlow.value.copy(
            anniversaryCalendarColor = 0xFF4CAF50.toInt(),
            nameDayCalendarColor = 0xFFFF9800.toInt(),
        )
        advanceUntilIdle()

        val updatedContacts = collectedStates.last().contacts.orEmpty()
        assertThat(updatedContacts.first { it.eventType == EventType.ANNIVERSARY }.eventColor)
            .isEqualTo(0xFF4CAF50.toInt())
        assertThat(updatedContacts.first { it.eventType == EventType.NAME_DAY }.eventColor)
            .isEqualTo(0xFFFF9800.toInt())

        collectJob.cancel()
    }

    @Test
    fun `openCoupleLinkDialog loads unlinked candidates and dismiss clears state`() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val c1 = Contact(
            contactId = "1",
            lookupKey = "k1",
            fullName = "Max Mustermann",
            anniversary = LocalDate.of(2015, 6, 15),
        )
        val c2 = Contact(
            contactId = "2",
            lookupKey = "k2",
            fullName = "Erika Mustermann",
            anniversary = LocalDate.of(2015, 6, 15),
        )
        val c3 = Contact(
            contactId = "3",
            lookupKey = "k3",
            fullName = "Already Linked",
            spouseLookupKey = "k4",
        )
        whenever(contactRepository.getAllContactsImmediate()).thenReturn(listOf(c1, c2, c3))

        viewModel = createViewModel(
            getContactsUseCase = GetContactsUseCase(testDispatcher),
            defaultDispatcher = testDispatcher,
        )
        val collectJob = launch(testDispatcher) {
            viewModel.uiState.collect {}
        }

        viewModel.onIntent(HomeIntent.OpenCoupleLinkDialog("k1"))
        advanceUntilIdle()

        val pending = viewModel.uiState.value.pendingCoupleLink
        assertThat(pending).isNotNull()
        assertThat(pending!!.firstContactLookupKey).isEqualTo("k1")
        assertThat(pending.candidates.map { it.lookupKey }).containsExactly("k1", "k2")

        viewModel.onIntent(HomeIntent.DismissCoupleLinkDialog)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.pendingCoupleLink).isNull()
        collectJob.cancel()
    }
}
