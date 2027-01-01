package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.sync

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.heckmannch.birthdaybuddy.di.DefaultDispatcher
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.CoupleRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.repository.TimeRepository
import com.heckmannch.birthdaybuddy.domain.usecase.CheckForNewCouplesUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.GetAllCoupleSuggestionsUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.IgnoreCoupleSuggestionUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.LinkAsCoupleUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.SyncCoupleCheckSchedulingUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.UnlinkCoupleUseCase
import com.heckmannch.birthdaybuddy.domain.util.hasYear
import com.heckmannch.birthdaybuddy.ui.components.couples.CoupleCandidateUiModel
import com.heckmannch.birthdaybuddy.ui.components.couples.toCoupleCandidates
import com.heckmannch.birthdaybuddy.ui.mapper.CoupleSuggestionUiMapper
import com.heckmannch.birthdaybuddy.ui.model.CoupleSuggestionUiModel
import com.heckmannch.birthdaybuddy.util.Clock
import com.heckmannch.birthdaybuddy.util.getInitials
import com.heckmannch.birthdaybuddy.util.mergeNames
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * UI representation of a currently linked married couple shown in the Contacts & Couples settings.
 */
@Immutable
data class LinkedCoupleUiModel(
    val firstLookupKey: String,
    val firstName: String,
    val firstImageUri: String?,
    val firstInitials: String,
    val secondLookupKey: String,
    val secondName: String,
    val secondImageUri: String?,
    val secondInitials: String,
    val mergedName: String,
    val anniversaryDateText: String? = null,
)

/**
 * UI State for the Contacts & Couples (Sync) settings screen.
 *
 * @property isSyncing Indicates whether a contact synchronization operation is currently ongoing.
 * @property isCheckingCouples Indicates whether a manual couple re-check operation is currently ongoing.
 * @property autoCoupleCheckEnabled Whether periodic background checks for new couples are enabled.
 * @property lastCoupleCheckText Formatted timestamp of the most recent couple check, or `null` if never run.
 * @property suggestedCouples Unignored potential couples sharing a wedding anniversary.
 * @property linkedCouples Currently linked couples.
 * @property linkCandidates Unlinked contacts selectable in the manual couple-linking dialog.
 * @property isManualLinkDialogOpen Whether the manual couple-linking dialog is currently visible.
 */
@Immutable
data class SyncUiState(
    val isSyncing: Boolean = false,
    val isCheckingCouples: Boolean = false,
    val autoCoupleCheckEnabled: Boolean = true,
    val lastCoupleCheckText: String? = null,
    val suggestedCouples: List<CoupleSuggestionUiModel> = emptyList(),
    val linkedCouples: List<LinkedCoupleUiModel> = emptyList(),
    val linkCandidates: List<CoupleCandidateUiModel> = emptyList(),
    val isManualLinkDialogOpen: Boolean = false,
)

/**
 * One-off UI events emitted by [SyncViewModel].
 */
sealed interface SyncEvent {
    data object Success : SyncEvent
    data class Error(val message: String? = null) : SyncEvent
    data class CouplesChecked(val foundCount: Int) : SyncEvent
    data object CoupleLinked : SyncEvent
    data object CoupleUnlinked : SyncEvent
}

/**
 * ViewModel for the Contacts & Couples settings screen.
 *
 * Coordinates manual contact synchronization, periodic and on-demand couple detection checks,
 * couple suggestions, and manual linking/unlinking of couples independently from HomeViewModel.
 */
@HiltViewModel
class SyncViewModel @Inject constructor(
    private val contactRepository: ContactRepository,
    private val coupleRepository: CoupleRepository,
    private val settingsRepository: SettingsRepository,
    private val timeRepository: TimeRepository,
    private val getAllCoupleSuggestionsUseCase: GetAllCoupleSuggestionsUseCase,
    private val checkForNewCouplesUseCase: CheckForNewCouplesUseCase,
    private val syncCoupleCheckSchedulingUseCase: SyncCoupleCheckSchedulingUseCase,
    private val linkAsCoupleUseCase: LinkAsCoupleUseCase,
    private val unlinkCoupleUseCase: UnlinkCoupleUseCase,
    private val ignoreCoupleSuggestionUseCase: IgnoreCoupleSuggestionUseCase,
    private val coupleSuggestionUiMapper: CoupleSuggestionUiMapper,
    private val clock: Clock,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private data class TransientState(
        val isSyncing: Boolean = false,
        val isCheckingCouples: Boolean = false,
        val isManualLinkDialogOpen: Boolean = false,
    )

    private data class CoupleSettingsSnapshot(
        val autoCoupleCheckEnabled: Boolean = true,
        val lastCoupleCheckTimestamp: Long = 0L,
    )

    private val _transientState = MutableStateFlow(TransientState())

    private val coupleSettingsFlow: Flow<CoupleSettingsSnapshot> = settingsRepository.settings
        .map { settings ->
            CoupleSettingsSnapshot(
                autoCoupleCheckEnabled = settings.autoCoupleCheckEnabled,
                lastCoupleCheckTimestamp = settings.lastCoupleCheckTimestamp,
            )
        }
        .distinctUntilChanged()

    private val suggestionsUiFlow: Flow<List<CoupleSuggestionUiModel>> =
        getAllCoupleSuggestionsUseCase()
            .map { list -> list.map(coupleSuggestionUiMapper::toUiModel) }
            .flowOn(defaultDispatcher)
            .distinctUntilChanged()

    private val contactsDerivedFlow: Flow<Pair<List<LinkedCoupleUiModel>, List<CoupleCandidateUiModel>>> =
        combine(
            contactRepository.allContacts,
            timeRepository.currentLocale,
        ) { contacts, locale ->
            buildLinkedCouples(contacts, locale) to contacts.toCoupleCandidates(locale)
        }
            .flowOn(defaultDispatcher)
            .distinctUntilChanged()

    val uiState: StateFlow<SyncUiState> = combine(
        _transientState,
        coupleSettingsFlow,
        suggestionsUiFlow,
        contactsDerivedFlow,
        timeRepository.currentLocale,
    ) { transient, coupleSettings, suggestions, (linkedCouples, candidates), locale ->
        SyncUiState(
            isSyncing = transient.isSyncing,
            isCheckingCouples = transient.isCheckingCouples,
            autoCoupleCheckEnabled = coupleSettings.autoCoupleCheckEnabled,
            lastCoupleCheckText = formatCheckTimestamp(coupleSettings.lastCoupleCheckTimestamp, locale),
            suggestedCouples = suggestions,
            linkedCouples = linkedCouples,
            linkCandidates = candidates,
            isManualLinkDialogOpen = transient.isManualLinkDialogOpen,
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SyncUiState(),
        )

    private val _events = Channel<SyncEvent>(Channel.BUFFERED)

    /**
     * Buffered one-off UI events emitted by this ViewModel.
     * Uses a buffered [Channel] so events sent during brief lifecycle pauses or rotations
     * are retained and delivered once collection resumes.
     */
    val events: Flow<SyncEvent> = _events.receiveAsFlow()

    /**
     * Synchronizes contacts from the device system repository.
     * Guards against duplicate concurrent runs and ensures proper error handling.
     */
    fun syncContacts() {
        if (_transientState.value.isSyncing || _transientState.value.isCheckingCouples) return

        viewModelScope.launch {
            _transientState.update { it.copy(isSyncing = true) }
            val startTime = clock.currentTimeMillis()
            try {
                coupleRepository.clearIgnoredCouplePairs()
                contactRepository.syncContacts()

                ensureMinimumSpinnerDuration(startTime)
                _events.send(SyncEvent.Success)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureMinimumSpinnerDuration(startTime)
                _events.send(SyncEvent.Error(e.message))
            } finally {
                _transientState.update { it.copy(isSyncing = false) }
            }
        }
    }

    /**
     * Toggles the periodic background check for newly unlinked couples and updates WorkManager scheduling.
     */
    fun setAutoCoupleCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                settingsRepository.updateSettings { current ->
                    current.copy(autoCoupleCheckEnabled = enabled)
                }
                syncCoupleCheckSchedulingUseCase()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(SyncEvent.Error(e.message))
            }
        }
    }

    /**
     * Triggers an immediate couple re-check: resets ignored suggestions, synchronizes contacts,
     * updates the check timestamp, and reports the number of detected potential couples.
     */
    fun checkForNewCouples() {
        if (_transientState.value.isSyncing || _transientState.value.isCheckingCouples) return

        viewModelScope.launch {
            _transientState.update { it.copy(isCheckingCouples = true) }
            val startTime = clock.currentTimeMillis()
            try {
                val foundCount = checkForNewCouplesUseCase()
                ensureMinimumSpinnerDuration(startTime)
                _events.send(SyncEvent.CouplesChecked(foundCount))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureMinimumSpinnerDuration(startTime)
                _events.send(SyncEvent.Error(e.message))
            } finally {
                _transientState.update { it.copy(isCheckingCouples = false) }
            }
        }
    }

    /**
     * Links two contacts as a married couple and closes the manual link dialog if open.
     */
    fun linkAsCouple(lookupKey1: String, lookupKey2: String) {
        _transientState.update { it.copy(isManualLinkDialogOpen = false) }
        viewModelScope.launch {
            try {
                linkAsCoupleUseCase(lookupKey1, lookupKey2)
                _events.send(SyncEvent.CoupleLinked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(SyncEvent.Error(e.message))
            }
        }
    }

    /**
     * Unlinks a previously linked married couple.
     */
    fun unlinkCouple(lookupKey: String) {
        viewModelScope.launch {
            try {
                unlinkCoupleUseCase(lookupKey)
                _events.send(SyncEvent.CoupleUnlinked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(SyncEvent.Error(e.message))
            }
        }
    }

    /**
     * Marks a suggested couple pair as ignored so it is hidden until the next explicit re-check.
     */
    fun ignoreCoupleSuggestion(lookupKey1: String, lookupKey2: String) {
        viewModelScope.launch {
            try {
                ignoreCoupleSuggestionUseCase(lookupKey1, lookupKey2)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(SyncEvent.Error(e.message))
            }
        }
    }

    /**
     * Opens the manual couple-linking dialog.
     */
    fun openManualLinkDialog() {
        _transientState.update { it.copy(isManualLinkDialogOpen = true) }
    }

    /**
     * Dismisses the manual couple-linking dialog.
     */
    fun dismissManualLinkDialog() {
        _transientState.update { it.copy(isManualLinkDialogOpen = false) }
    }

    private suspend fun ensureMinimumSpinnerDuration(startTime: Long) {
        val elapsedTime = clock.currentTimeMillis() - startTime
        if (elapsedTime < MIN_SPINNER_DURATION_MS) {
            delay((MIN_SPINNER_DURATION_MS - elapsedTime).milliseconds)
        }
    }

    private fun buildLinkedCouples(
        contacts: List<Contact>,
        locale: Locale,
    ): List<LinkedCoupleUiModel> {
        val contactMap = contacts.associateBy { it.lookupKey }
        val seenKeys = mutableSetOf<String>()
        val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        val dayMonthPattern = if (locale.language == Locale.GERMAN.language) "d. MMM" else "MMM d"
        val dayMonthFormatter = DateTimeFormatter.ofPattern(dayMonthPattern, locale)

        return buildList {
            for (contact in contacts) {
                if (contact.lookupKey in seenKeys) continue
                val spouseKey = contact.spouseLookupKey ?: continue
                val spouse = contactMap[spouseKey] ?: continue
                if (spouse.spouseLookupKey != contact.lookupKey) continue

                seenKeys.add(contact.lookupKey)
                seenKeys.add(spouse.lookupKey)

                val anniversary = contact.anniversary ?: spouse.anniversary
                val formattedAnniv = anniversary?.let { date ->
                    if (date.hasYear) date.format(dateFormatter) else date.format(dayMonthFormatter)
                }

                add(
                    LinkedCoupleUiModel(
                        firstLookupKey = contact.lookupKey,
                        firstName = contact.fullName,
                        firstImageUri = contact.imageUri,
                        firstInitials = contact.fullName.getInitials(),
                        secondLookupKey = spouse.lookupKey,
                        secondName = spouse.fullName,
                        secondImageUri = spouse.imageUri,
                        secondInitials = spouse.fullName.getInitials(),
                        mergedName = mergeNames(contact.fullName, spouse.fullName),
                        anniversaryDateText = formattedAnniv,
                    )
                )
            }
        }.sortedBy { it.mergedName.lowercase(Locale.ROOT) }
    }

    private fun formatCheckTimestamp(timestampMillis: Long, locale: Locale): String? {
        if (timestampMillis <= 0L) return null
        val formatter = DateTimeFormatter
            .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)
        return Instant.ofEpochMilli(timestampMillis)
            .atZone(clock.zone)
            .format(formatter)
    }

    private companion object {
        private const val MIN_SPINNER_DURATION_MS = 800L
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
