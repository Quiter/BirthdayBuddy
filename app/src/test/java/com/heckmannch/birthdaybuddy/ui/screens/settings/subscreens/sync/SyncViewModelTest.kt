package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.sync

import android.content.ContentResolver
import android.util.Log
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import com.heckmannch.birthdaybuddy.data.local.ContactDao
import com.heckmannch.birthdaybuddy.data.local.ContactUserDataDao
import com.heckmannch.birthdaybuddy.data.local.LabelConfigDao
import com.heckmannch.birthdaybuddy.data.mapper.ContactDbMapper
import com.heckmannch.birthdaybuddy.data.mapper.LabelConfigMapper
import com.heckmannch.birthdaybuddy.data.repository.ContactRepositoryImpl
import com.heckmannch.birthdaybuddy.data.repository.SystemContactDataSource
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.CoupleSuggestion
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.CalendarSyncRepository
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.CoupleCheckScheduler
import com.heckmannch.birthdaybuddy.domain.repository.CoupleRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.repository.TimeRepository
import com.heckmannch.birthdaybuddy.domain.repository.WidgetUpdater
import com.heckmannch.birthdaybuddy.domain.usecase.CheckForNewCouplesUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.GetAllCoupleSuggestionsUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.IgnoreCoupleSuggestionUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.LinkAsCoupleUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.SyncCoupleCheckSchedulingUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.UnlinkCoupleUseCase
import com.heckmannch.birthdaybuddy.ui.mapper.CoupleSuggestionUiMapper
import com.heckmannch.birthdaybuddy.util.Clock
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class SyncViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val contactRepository: ContactRepository = mock()
    private val coupleRepository: CoupleRepository = mock()
    private val settingsRepository: SettingsRepository = mock()
    private val timeRepository: TimeRepository = mock()
    private val coupleCheckScheduler: CoupleCheckScheduler = mock()
    private val clock: Clock = mock()

    private val contactsFlow = MutableStateFlow<List<Contact>>(emptyList())
    private val potentialCouplesFlow = MutableStateFlow<List<CoupleSuggestion>>(emptyList())
    private val ignoredPairsFlow = MutableStateFlow<List<String>>(emptyList())
    private val settingsFlow = MutableStateFlow(AppSettings())
    private val localeFlow = MutableStateFlow(Locale.GERMANY)

    private lateinit var viewModel: SyncViewModel

    @Before
    fun setup() {
        mockkStatic(Log::class)
        every { Log.e(any(), any(), any()) } returns 0
        every { Log.e(any(), any()) } returns 0
        whenever(clock.currentTimeMillis()).thenReturn(1000L)
        whenever(clock.zone).thenReturn(ZoneId.of("UTC"))
        whenever(contactRepository.allContacts).thenReturn(contactsFlow)
        whenever(coupleRepository.potentialCouples).thenReturn(potentialCouplesFlow)
        whenever(coupleRepository.ignoredCouplePairs).thenReturn(ignoredPairsFlow)
        whenever(settingsRepository.settings).thenReturn(settingsFlow)
        whenever(timeRepository.currentLocale).thenReturn(localeFlow)

        viewModel = createViewModel(contactRepository)
    }

    private fun createViewModel(contactRepo: ContactRepository): SyncViewModel = SyncViewModel(
        contactRepository = contactRepo,
        coupleRepository = coupleRepository,
        settingsRepository = settingsRepository,
        timeRepository = timeRepository,
        getAllCoupleSuggestionsUseCase = GetAllCoupleSuggestionsUseCase(coupleRepository),
        checkForNewCouplesUseCase = CheckForNewCouplesUseCase(
            contactRepository = contactRepo,
            coupleRepository = coupleRepository,
            settingsRepository = settingsRepository,
            clock = clock,
        ),
        syncCoupleCheckSchedulingUseCase = SyncCoupleCheckSchedulingUseCase(
            settingsRepository = settingsRepository,
            coupleCheckScheduler = coupleCheckScheduler,
        ),
        linkAsCoupleUseCase = LinkAsCoupleUseCase(coupleRepository),
        unlinkCoupleUseCase = UnlinkCoupleUseCase(coupleRepository),
        ignoreCoupleSuggestionUseCase = IgnoreCoupleSuggestionUseCase(coupleRepository),
        coupleSuggestionUiMapper = CoupleSuggestionUiMapper(),
        clock = clock,
        defaultDispatcher = mainDispatcherRule.testDispatcher,
    )

    @After
    fun tearDown() {
        unmockkStatic(Log::class)
    }

    @Test
    fun `syncContacts clears ignored couple pairs, calls sync, and emits Success event`() =
        runTest {
            var event: SyncEvent? = null

            val eventJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect {
                    event = it
                }
            }

            viewModel.syncContacts()
            testScheduler.advanceUntilIdle()

            verify(coupleRepository).clearIgnoredCouplePairs()
            verify(contactRepository).syncContacts()
            assertThat(event).isEqualTo(SyncEvent.Success)
            assertThat(viewModel.uiState.value.isSyncing).isFalse()

            eventJob.cancel()
        }

    @Test
    fun `syncContacts prevents parallel syncs when isSyncing is true`() =
        runTest {
            val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect {}
            }
            val syncStarted = kotlinx.coroutines.CompletableDeferred<Unit>()
            val allowSyncToFinish = kotlinx.coroutines.CompletableDeferred<Unit>()
            whenever(contactRepository.syncContacts()).doSuspendableAnswer {
                syncStarted.complete(Unit)
                allowSyncToFinish.await()
            }

            viewModel.syncContacts()
            syncStarted.await()
            testScheduler.runCurrent()

            assertThat(viewModel.uiState.value.isSyncing).isTrue()
            // Attempt second sync while the first is still running
            viewModel.syncContacts()
            allowSyncToFinish.complete(Unit)
            testScheduler.advanceUntilIdle()

            verify(contactRepository, times(1)).syncContacts()
            assertThat(viewModel.uiState.value.isSyncing).isFalse()
            collectJob.cancel()
        }

    @Test
    fun `syncContacts emits Error event and resets isSyncing when exception occurs`() =
        runTest {
            val errorMsg = "Network timeout"
            whenever(contactRepository.syncContacts()).thenAnswer {
                throw IOException(errorMsg)
            }

            val receivedEvents = mutableListOf<SyncEvent>()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect {
                    receivedEvents.add(it)
                }
            }

            viewModel.syncContacts()
            testScheduler.advanceUntilIdle()

            assertThat(receivedEvents).containsExactly(SyncEvent.Error(errorMsg))
            assertThat(viewModel.uiState.value.isSyncing).isFalse()

            job.cancel()
        }

    @Test
    fun `syncContacts with real ContactRepositoryImpl emits Error event when contact provider fails`() =
        runTest {
            val permissionChecker: PermissionChecker = mock()
            val contactDao: ContactDao = mock()
            val labelConfigDao: LabelConfigDao = mock()
            val contactUserDataDao: ContactUserDataDao = mock()
            val systemContactDataSource: SystemContactDataSource = mock()
            val realSettingsRepository: SettingsRepository = mock()
            val calendarSyncRepository: CalendarSyncRepository = mock()
            val widgetUpdater: WidgetUpdater = mock()
            val contentResolver: ContentResolver = mock()

            whenever(contactDao.getAllContacts()).thenReturn(MutableStateFlow(emptyList()))
            whenever(labelConfigDao.getAllConfigs()).thenReturn(MutableStateFlow(emptyList()))
            whenever(realSettingsRepository.settings).thenReturn(MutableStateFlow(AppSettings()))
            whenever(permissionChecker.hasContactsPermission()).thenReturn(true)
            whenever(systemContactDataSource.fetchContactGroups())
                .thenThrow(RuntimeException("Contacts provider unavailable"))

            val realRepository = ContactRepositoryImpl(
                permissionChecker = permissionChecker,
                contactDao = contactDao,
                labelConfigDao = labelConfigDao,
                contactUserDataDao = contactUserDataDao,
                systemContactDataSource = systemContactDataSource,
                settingsRepository = realSettingsRepository,
                calendarSyncRepository = calendarSyncRepository,
                widgetUpdater = widgetUpdater,
                contactDbMapper = ContactDbMapper(),
                labelConfigMapper = LabelConfigMapper(),
                contentResolver = contentResolver,
                clock = clock,
                ioDispatcher = mainDispatcherRule.testDispatcher,
                defaultDispatcher = mainDispatcherRule.testDispatcher,
            )
            val realViewModel = createViewModel(realRepository)

            val receivedEvents = mutableListOf<SyncEvent>()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                realViewModel.events.collect { receivedEvents.add(it) }
            }

            realViewModel.syncContacts()
            testScheduler.advanceUntilIdle()

            assertThat(receivedEvents).containsExactly(SyncEvent.Error("Contacts provider unavailable"))
            assertThat(realViewModel.uiState.value.isSyncing).isFalse()

            job.cancel()
        }

    @Test
    fun `syncContacts resets isSyncing and does not emit Error when CancellationException occurs`() =
        runTest {
            whenever(contactRepository.syncContacts()).thenAnswer {
                throw CancellationException("Sync cancelled")
            }

            val receivedEvents = mutableListOf<SyncEvent>()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { receivedEvents.add(it) }
            }

            viewModel.syncContacts()
            testScheduler.advanceUntilIdle()

            assertThat(receivedEvents).isEmpty()
            assertThat(viewModel.uiState.value.isSyncing).isFalse()

            job.cancel()
        }

    @Test
    fun `syncContacts buffers Success event when no collector is active and delivers on resume`() =
        runTest {
            viewModel.syncContacts()
            testScheduler.advanceUntilIdle()

            val receivedEvents = mutableListOf<SyncEvent>()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { receivedEvents.add(it) }
            }
            testScheduler.advanceUntilIdle()

            assertThat(receivedEvents).containsExactly(SyncEvent.Success)
            job.cancel()
        }

    @Test
    fun `syncContacts delivers buffered Error event after collector pauses and resumes without replaying consumed events`() =
        runTest {
            val firstCollectorEvents = mutableListOf<SyncEvent>()
            val firstJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { firstCollectorEvents.add(it) }
            }

            viewModel.syncContacts()
            testScheduler.advanceUntilIdle()
            assertThat(firstCollectorEvents).containsExactly(SyncEvent.Success)

            firstJob.cancel()

            whenever(contactRepository.syncContacts()).thenAnswer {
                throw IOException("Sync failed while paused")
            }
            viewModel.syncContacts()
            testScheduler.advanceUntilIdle()

            val resumedCollectorEvents = mutableListOf<SyncEvent>()
            val resumedJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { resumedCollectorEvents.add(it) }
            }
            testScheduler.advanceUntilIdle()

            assertThat(resumedCollectorEvents).containsExactly(SyncEvent.Error("Sync failed while paused"))
            resumedJob.cancel()
        }

    @Test
    fun `setAutoCoupleCheckEnabled updates settings and syncs periodic scheduler`() = runTest {
        whenever(settingsRepository.updateSettings(any())).doSuspendableAnswer { inv ->
            val transform = inv.getArgument<(AppSettings) -> AppSettings>(0)
            settingsFlow.value = transform(settingsFlow.value)
        }
        whenever(settingsRepository.getSettingsImmediate()).doSuspendableAnswer {
            settingsFlow.value
        }

        viewModel.setAutoCoupleCheckEnabled(false)
        testScheduler.advanceUntilIdle()

        assertThat(settingsFlow.value.autoCoupleCheckEnabled).isFalse()
        verify(coupleCheckScheduler).cancelPeriodicCheck()

        viewModel.setAutoCoupleCheckEnabled(true)
        testScheduler.advanceUntilIdle()

        assertThat(settingsFlow.value.autoCoupleCheckEnabled).isTrue()
        verify(coupleCheckScheduler).schedulePeriodicCheck()
    }

    @Test
    fun `checkForNewCouples clears ignored pairs, syncs contacts, and emits CouplesChecked count`() =
        runTest {
            potentialCouplesFlow.value = listOf(
                CoupleSuggestion("k1", "Max Mustermann", null, "k2", "Erika Mustermann", null)
            )
            val receivedEvents = mutableListOf<SyncEvent>()
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { receivedEvents.add(it) }
            }

            viewModel.checkForNewCouples()
            testScheduler.advanceUntilIdle()

            verify(coupleRepository).clearIgnoredCouplePairs()
            verify(contactRepository).syncContacts()
            assertThat(receivedEvents).containsExactly(SyncEvent.CouplesChecked(1))
            assertThat(viewModel.uiState.value.isCheckingCouples).isFalse()
            job.cancel()
        }

    @Test
    fun `uiState exposes linked couples, suggested couples, and unlinked link candidates`() = runTest {
        contactsFlow.value = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Max Mustermann",
                anniversary = LocalDate.of(2015, 6, 15),
                spouseLookupKey = "k2",
            ),
            Contact(
                contactId = "2",
                lookupKey = "k2",
                fullName = "Erika Mustermann",
                anniversary = LocalDate.of(2015, 6, 15),
                spouseLookupKey = "k1",
            ),
            Contact(
                contactId = "3",
                lookupKey = "k3",
                fullName = "Anna Schmidt",
                anniversary = LocalDate.of(2020, 8, 1),
            ),
            Contact(
                contactId = "4",
                lookupKey = "k4",
                fullName = "Tom Schmidt",
                anniversary = LocalDate.of(2020, 8, 1),
            ),
        )
        potentialCouplesFlow.value = listOf(
            CoupleSuggestion("k3", "Anna Schmidt", null, "k4", "Tom Schmidt", null)
        )

        val state = viewModel.uiState.first {
            it.linkedCouples.size == 1 && it.suggestedCouples.size == 1
        }

        assertThat(state.linkedCouples.single().mergedName).isEqualTo("Max & Erika Mustermann")
        assertThat(state.suggestedCouples.single().firstName).isEqualTo("Anna Schmidt")
        assertThat(state.linkCandidates.map { it.lookupKey }).containsExactly("k3", "k4")
    }

    @Test
    fun `linkAsCouple closes manual dialog, calls repository, and emits CoupleLinked`() = runTest {
        val receivedEvents = mutableListOf<SyncEvent>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { receivedEvents.add(it) }
        }
        val stateJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.openManualLinkDialog()
        testScheduler.advanceUntilIdle()
        assertThat(viewModel.uiState.value.isManualLinkDialogOpen).isTrue()

        viewModel.linkAsCouple("k3", "k4")
        testScheduler.advanceUntilIdle()

        verify(coupleRepository).linkAsCouple("k3", "k4")
        assertThat(viewModel.uiState.value.isManualLinkDialogOpen).isFalse()
        assertThat(receivedEvents).containsExactly(SyncEvent.CoupleLinked)

        job.cancel()
        stateJob.cancel()
    }

    @Test
    fun `unlinkCouple calls repository and emits CoupleUnlinked`() = runTest {
        val receivedEvents = mutableListOf<SyncEvent>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { receivedEvents.add(it) }
        }

        viewModel.unlinkCouple("k1")
        testScheduler.advanceUntilIdle()

        verify(coupleRepository).unlinkCouple("k1")
        assertThat(receivedEvents).containsExactly(SyncEvent.CoupleUnlinked)
        job.cancel()
    }
}
