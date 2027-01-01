package com.heckmannch.birthdaybuddy.ui.screens.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.heckmannch.birthdaybuddy.di.DefaultDispatcher
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.domain.model.GiftIdea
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
import com.heckmannch.birthdaybuddy.domain.util.sanitizeBirthdayDate
import com.heckmannch.birthdaybuddy.ui.components.couples.toCoupleCandidates
import com.heckmannch.birthdaybuddy.ui.mapper.ContactUiMapper
import com.heckmannch.birthdaybuddy.ui.mapper.CoupleSuggestionUiMapper
import com.heckmannch.birthdaybuddy.ui.model.ContactUiModel
import com.heckmannch.birthdaybuddy.ui.model.CoupleSuggestionUiModel
import com.heckmannch.birthdaybuddy.ui.model.HomeUiState
import com.heckmannch.birthdaybuddy.ui.model.PendingBirthdayEdit
import com.heckmannch.birthdaybuddy.ui.model.PendingCoupleLink
import com.heckmannch.birthdaybuddy.ui.screens.home.HomeViewModel.Companion.SEARCH_DEBOUNCE_DURATION
import com.heckmannch.birthdaybuddy.util.Clock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * [HomeViewModel] is the architectural core and state engine for the main contacts and birthdays dashboard.
 *
 * ### Architectural & Design Patterns
 * - **MVI / UDF (Uni-Directional Data Flow)**:
 *   Employs strict Unidirectional Data Flow where the UI emits discrete events and commands ([HomeIntent])
 *   via [onIntent], and observes a single, immutable, read-only state representation ([HomeUiState]) via [uiState].
 * - **State Consolidation & Reactive Pipeline**:
 *   Combines multiple reactive streams (contact data from Room, label filters, search keyword transformations,
 *   couple suggestions, and transient user UI mutations encapsulated in internal [UserUiState]) into a unified
 *   [HomeUiState] using Kotlin Coroutines and Flows.
 * - **Harmonized Event & Transient State Handling**:
 *   Transient one-shot UI events (e.g. search bar focus, newly created gift idea IDs, list scrolling)
 *   are dispatched via a dedicated [eventFlow] ([HomeUiEvent]),
 *   preventing unnecessary recompositions of the state-consuming [HomeUiState] pipeline. Persistent UI states
 *   (e.g. active birthday picker dialogs, pull-to-refresh sync indicators) remain modeled within [HomeUiState].
 * - **Debouncing & Transformation Optimization**:
 *   Search inputs are debounced ([SEARCH_DEBOUNCE_DURATION]) and processed on [Dispatchers.Default] with
 *   `distinctUntilChanged` to avoid redundant database querying and contact filtering computations during fast typing.
 * - **Lifecycle & Resource Awareness**:
 *   Exposes state via `stateIn` with `SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS)`, preventing
 *   unnecessary background processing and memory retention when UI subscriptions cease.
 *
 * @property contactRepository Repository managing contact persistence, labels, and synchronization.
 * @property giftIdeaRepository Repository managing gift idea persistence and mutations.
 * @property coupleRepository Repository managing couple links and suggestions.
 * @property contactUiMapper Mapper converting domain contact entities to presentation-ready [ContactUiModel]s.
 * @property coupleSuggestionUiMapper Mapper transforming domain couple suggestions to [CoupleSuggestionUiModel]s.
 * @property linkAsCoupleUseCase Use case linking two independent contacts into a single couple entity.
 * @property unlinkCoupleUseCase Use case decoupling a previously linked couple back into individual contacts.
 * @property ignoreCoupleSuggestionUseCase Use case marking a suggested couple pairing as ignored/dismissed.
 * @property permissionChecker Interface verifying system-level contact permissions.
 * @property clock Abstraction for system time facilitating deterministic testing and time manipulation.
 * @property defaultDispatcher Coroutine dispatcher for offloading CPU-intensive stream transformations and mappings.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val contactRepository: ContactRepository,
    private val giftIdeaRepository: GiftIdeaRepository,
    private val coupleRepository: CoupleRepository,
    private val settingsRepository: SettingsRepository,
    getContactsUseCase: GetContactsUseCase,
    private val contactUiMapper: ContactUiMapper,
    private val coupleSuggestionUiMapper: CoupleSuggestionUiMapper,
    getCoupleSuggestionUseCase: GetCoupleSuggestionUseCase,
    private val linkAsCoupleUseCase: LinkAsCoupleUseCase,
    private val unlinkCoupleUseCase: UnlinkCoupleUseCase,
    private val ignoreCoupleSuggestionUseCase: IgnoreCoupleSuggestionUseCase,
    private val timeRepository: TimeRepository,
    private val permissionChecker: PermissionChecker,
    private val clock: Clock,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    /**
     * Tracks the timestamp (in milliseconds) of the most recent user interaction or resumed state,
     * used to calculate inactivity timeouts upon returning to the app.
     */
    private var lastInteractionTime: Long = clock.currentTimeMillis()

    // --- Search & Filter State (MVI Consolidated UI State) ---
    /**
     * Internal data holder encapsulating user-driven transient and local UI state mutations.
     *
     * @property searchQuery Current text query entered into the search input.
     * @property selectedLabel Currently active label chip filter, or `null` if none selected.
     * @property isResettingFilter Flag signalling UI components to coordinate scroll or animation reset.
     * @property isSyncing Flag indicating active background contact synchronization (shows refresh indicator).
     * @property hasContactPermission Cached status of system contact read/write permissions.
     * @property pendingBirthdayEdit Data for active birthday picker dialog, or `null` if closed.
     */
    private data class UserUiState(
        val searchQuery: String = "",
        val isSearchActive: Boolean = false,
        val selectedLabel: String? = null,
        val isResettingFilter: Boolean = false,
        val isSyncing: Boolean = false,
        val hasContactPermission: Boolean = false,
        val pendingBirthdayEdit: PendingBirthdayEdit? = null,
        val pendingCoupleLink: PendingCoupleLink? = null,
    )

    /**
     * Evaluates whether the application currently holds system contact permissions.
     */
    private fun checkContactPermission(): Boolean {
        return permissionChecker.hasContactsPermission()
    }

    /**
     * Backing StateFlow for internal user UI state mutations.
     */
    private val _userUiState = MutableStateFlow(
        UserUiState(
            hasContactPermission = checkContactPermission()
        )
    )

    companion object {
        private const val TAG = "HomeViewModel"

        /** Delay applied to search queries to debounce rapid keystrokes before triggering list filtering. */
        private val SEARCH_DEBOUNCE_DURATION = 300.milliseconds

        /** Delay applied to contact change events to debounce burst updates from the system contacts provider. */
        private val CONTACT_CHANGE_DEBOUNCE_DURATION = 1000.milliseconds

        /** Inactivity threshold (5 minutes). Exceeding this resets active search/label filters when app is resumed. */
        private const val AUTO_RESET_INACTIVITY_TIMEOUT_MS = 5 * 60 * 1000L

        /** Minimum visible duration for the manual pull-to-refresh spinner to prevent jarring UI flicker. */
        private const val MIN_SYNC_SPINNER_DURATION_MS = 800L

        /** Flow subscription stop timeout preventing upstream cancellation during brief configuration changes. */
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        /** Regex used to split search query strings into distinct whitespace-delimited keyword tokens. */
        private val WHITESPACE_REGEX = "\\s+".toRegex()
    }

    /**
     * Internal event stream dispatching one-shot UI events to the UI.
     */
    private val _eventFlow = MutableSharedFlow<HomeUiEvent>(extraBufferCapacity = 64)

    /**
     * Public stream of one-shot UI events observed by [HomeContent].
     */
    val eventFlow: SharedFlow<HomeUiEvent> = _eventFlow.asSharedFlow()

    /**
     * Reactive stream combining label configurations and user preferences to determine ignored labels
     * and event filtering rules for contacts retrieval.
     */
    private val labelSettingsState: Flow<GetContactsUseCase.LabelSettingsState> = combine(
        contactRepository.labelConfigs,
        contactRepository.labelsEnabled,
        contactRepository.otherEventsEnabled,
        contactRepository.disabledOtherEventLabels,
        contactRepository.showOtherEventsInHomeList,
    ) { configs, labelsEnabled, otherEventsEnabled, disabledOtherEventLabels, showOtherEventsInHomeList ->
        val ignored = if (!labelsEnabled) emptySet()
        else configs.asSequence()
            .filter { it.isIgnored }
            .map { it.name }
            .toSet()
        GetContactsUseCase.LabelSettingsState(
            ignoredLabels = ignored,
            labelsEnabled = labelsEnabled,
            otherEventsEnabled = otherEventsEnabled,
            disabledOtherEventLabels = disabledOtherEventLabels,
            showOtherEventsInHomeList = showOtherEventsInHomeList,
        )
    }
        .distinctUntilChanged()
        .flowOn(defaultDispatcher)

    /**
     * Reactive stream of debounced search keyword lists derived from user input.
     * Emits immediately if the query is blank, or delays by [SEARCH_DEBOUNCE_DURATION] when typing.
     */
    private val searchKeywords = _userUiState
        .map { it.searchQuery.trim() }
        .distinctUntilChanged()
        .debounce { query ->
            if (query.isEmpty()) 0.milliseconds else SEARCH_DEBOUNCE_DURATION
        }
        .map { if (it.isEmpty()) emptyList() else it.split(WHITESPACE_REGEX) }
        .flowOn(defaultDispatcher)

    /**
     * Reactive domain stream of filtered contact entities matching current search, label, and event settings.
     */
    private val filteredContacts = getContactsUseCase(
        contacts = contactRepository.allContacts,
        searchKeywords = searchKeywords,
        selectedLabel = _userUiState.map { it.selectedLabel }.distinctUntilChanged(),
        labelSettings = labelSettingsState,
    )

    /**
     * Compact snapshot of user-configured non-birthday event colors observed from [SettingsRepository],
     * isolated with `distinctUntilChanged` so unrelated settings changes do not trigger remapping.
     */
    private data class EventColorSettings(
        val anniversaryColor: Int = AppSettings.DEFAULT_ANNIVERSARY_CALENDAR_COLOR,
        val nameDayColor: Int = AppSettings.DEFAULT_NAMEDAY_CALENDAR_COLOR,
        val customColors: Map<String, Int> = emptyMap(),
    ) {
        fun colorForEvent(eventKey: String): Int = when (eventKey) {
            ContactLabels.LABEL_ANNIVERSARY -> anniversaryColor
            ContactLabels.LABEL_NAME_DAY -> nameDayColor
            else -> customColors[eventKey] ?: AppSettings.DEFAULT_CUSTOM_EVENT_CALENDAR_COLOR
        }
    }

    private val eventColorSettings: Flow<EventColorSettings> = settingsRepository.settings
        .map { settings ->
            EventColorSettings(
                anniversaryColor = settings.anniversaryCalendarColor,
                nameDayColor = settings.nameDayCalendarColor,
                customColors = settings.customEventCalendarColors,
            )
        }
        .distinctUntilChanged()
        .flowOn(defaultDispatcher)

    private val mappingContext = combine(
        timeRepository.currentDate,
        timeRepository.currentLocale,
        _userUiState.map { it.selectedLabel }.distinctUntilChanged(),
        labelSettingsState,
        eventColorSettings,
    ) { today, locale, selectedLabel, settings, eventColors ->
        MappingContext(
            today = today,
            locale = locale,
            selectedLabel = selectedLabel,
            labelSettings = settings,
            eventColors = eventColors,
        )
    }.flowOn(defaultDispatcher)

    private data class MappingContext(
        val today: java.time.LocalDate,
        val locale: java.util.Locale,
        val selectedLabel: String?,
        val labelSettings: GetContactsUseCase.LabelSettingsState,
        val eventColors: EventColorSettings,
    )

    /**
     * Reactive presentation stream transforming domain contacts into UI-ready [ContactUiModel]s,
     * computing remaining days, age calculations, relationship states, user-configured event colors,
     * and locale-aware date/month formatting via [TimeRepository.currentLocale].
     */
    private val uiContacts: Flow<List<ContactUiModel>> = combine(
        filteredContacts,
        mappingContext,
    ) { contacts, context ->
        contactUiMapper.mapToUiModels(
            contacts = contacts,
            today = context.today,
            selectedLabel = context.selectedLabel,
            labelsEnabled = context.labelSettings.labelsEnabled,
            otherEventsEnabled = context.labelSettings.otherEventsEnabled,
            disabledOtherEventLabels = context.labelSettings.disabledOtherEventLabels + context.labelSettings.ignoredLabels,
            showOtherEventsInHomeList = context.labelSettings.showOtherEventsInHomeList,
            eventColorResolver = context.eventColors::colorForEvent,
            locale = context.locale,
        )
    }.flowOn(defaultDispatcher)

    /**
     * Determines whether new couple suggestions should be surfaced proactively on the unfiltered
     * Home list (when periodic couple checks and anniversaries are active).
     */
    private val showCoupleSuggestionOnHome: Flow<Boolean> = combine(
        labelSettingsState,
        settingsRepository.settings.map { it.autoCoupleCheckEnabled }.distinctUntilChanged(),
    ) { labelSettings, autoCoupleCheckEnabled ->
        autoCoupleCheckEnabled &&
            labelSettings.otherEventsEnabled &&
            ContactLabels.LABEL_ANNIVERSARY !in labelSettings.disabledOtherEventLabels &&
            ContactLabels.LABEL_ANNIVERSARY !in labelSettings.ignoredLabels
    }
        .distinctUntilChanged()
        .flowOn(defaultDispatcher)

    /**
     * Reactive stream providing the top couple merge suggestion banner when applicable.
     */
    private val coupleSuggestion: Flow<CoupleSuggestionUiModel?> = getCoupleSuggestionUseCase(
        selectedLabel = _userUiState.map { it.selectedLabel }.distinctUntilChanged(),
        showOnHomeList = showCoupleSuggestionOnHome,
    ).map { suggestion ->
        suggestion?.let { coupleSuggestionUiMapper.toUiModel(it) }
    }.flowOn(defaultDispatcher)

    /**
     * The consolidated read-only [HomeUiState] stream consumed by the UI layer.
     * Merges contacts list, user input state, and active couple suggestions.
     */
    val uiState: StateFlow<HomeUiState> = combine(
        uiContacts,
        _userUiState,
        coupleSuggestion
    ) { contacts, userState, suggestion ->
        HomeUiState(
            contacts = contacts,
            searchQuery = userState.searchQuery,
            isSearchActive = userState.isSearchActive,
            selectedLabel = userState.selectedLabel,
            isResettingFilter = userState.isResettingFilter,
            isSyncing = userState.isSyncing,
            coupleSuggestion = suggestion,
            hasContactPermission = userState.hasContactPermission,
            pendingBirthdayEdit = userState.pendingBirthdayEdit,
            pendingCoupleLink = userState.pendingCoupleLink,
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HomeUiState())

    init {
        // Automatically trigger initial contact sync on ViewModel creation
        onIntent(HomeIntent.SyncContacts())

        viewModelScope.launch {
            searchKeywords
                .drop(1)
                .distinctUntilChanged()
                .collect { keywords ->
                    if (keywords.isNotEmpty()) {
                        triggerScrollToTop()
                    }
                }
        }

        viewModelScope.launch {
            _userUiState
                .map { it.hasContactPermission }
                .distinctUntilChanged()
                .flatMapLatest { granted ->
                    if (granted) {
                        contactRepository.contactChanges
                            .debounce(CONTACT_CHANGE_DEBOUNCE_DURATION)
                    } else {
                        emptyFlow()
                    }
                }
                .collect {
                    onIntent(HomeIntent.SyncContacts())
                }
        }

        // Clear any active label chip selection when label management is disabled globally
        viewModelScope.launch {
            contactRepository.labelsEnabled
                .distinctUntilChanged()
                .collect { enabled ->
                    if (!enabled) {
                        _userUiState.update { state ->
                            if (state.selectedLabel != null) {
                                state.copy(selectedLabel = null)
                            } else {
                                state
                            }
                        }
                    }
                }
        }
    }

    /**
     * Dispatches an asynchronous one-shot event notifying the UI to scroll the contact list to the top.
     */
    private fun triggerScrollToTop() {
        viewModelScope.launch {
            _eventFlow.emit(HomeUiEvent.ScrollToTop)
        }
    }

    /**
     * Clears both the search query and selected label filter in a single atomic update,
     * setting [UserUiState.isResettingFilter] to true and requesting a list scroll reset.
     */
    private fun resetFiltersInternal() {
        _userUiState.update { state ->
            if (state.searchQuery.isNotEmpty() || state.isSearchActive || state.selectedLabel != null) {
                state.copy(searchQuery = "", isSearchActive = false, selectedLabel = null, isResettingFilter = true)
            } else {
                state
            }
        }
        triggerScrollToTop()
    }

    // --- MVI Intent Processing ---
    /**
     * Central MVI intent dispatcher processing incoming [HomeIntent] user actions and system events.
     *
     * Updates [lastInteractionTime] on all user-driven actions to maintain accurate inactivity tracking.
     *
     * @param intent The [HomeIntent] action to process.
     */
    fun onIntent(intent: HomeIntent) {
        if (intent !is HomeIntent.AppResumed) {
            lastInteractionTime = clock.currentTimeMillis()
        }
        when (intent) {
            // Re-evaluates contact permissions and resets active search/label filters if inactive for > 5 minutes.
            is HomeIntent.AppResumed -> {
                _userUiState.update { it.copy(hasContactPermission = checkContactPermission()) }
                if ((clock.currentTimeMillis() - lastInteractionTime) > AUTO_RESET_INACTIVITY_TIMEOUT_MS) {
                    resetFiltersInternal()
                }
                lastInteractionTime = clock.currentTimeMillis()
            }

            // Toggles search mode expansion and clears query when deactivated.
            is HomeIntent.SetSearchActive -> {
                _userUiState.update { state ->
                    val newQuery = if (!intent.active) "" else state.searchQuery
                    state.copy(isSearchActive = intent.active, searchQuery = newQuery)
                }
                if (intent.active) {
                    viewModelScope.launch {
                        _eventFlow.emit(HomeUiEvent.RequestSearchFocus)
                    }
                }
            }

            // Updates the search query text, clears label selection if transitioning from blank to typed, and scrolls to top.
            is HomeIntent.SearchQueryChanged -> {
                val newQuery = intent.query
                var shouldTriggerScroll = false
                _userUiState.update { state ->
                    if (state.searchQuery == newQuery && state.isSearchActive) state
                    else {
                        val isEnteringSearch = state.searchQuery.isEmpty() && newQuery.isNotEmpty()
                        val isClearingSearch = state.searchQuery.isNotEmpty() && newQuery.isEmpty()
                        val isTransition = isEnteringSearch || isClearingSearch
                        if (isTransition) {
                            shouldTriggerScroll = true
                        }
                        val updatedLabel =
                            if (isEnteringSearch) {
                                null
                            } else {
                                state.selectedLabel
                            }
                        val isSearchActive = newQuery.isNotEmpty() || state.isSearchActive
                        state.copy(
                            searchQuery = newQuery,
                            isSearchActive = isSearchActive,
                            selectedLabel = updatedLabel,
                            isResettingFilter = isTransition || state.isResettingFilter
                        )
                    }
                }
                if (shouldTriggerScroll) {
                    triggerScrollToTop()
                }
            }

            // Toggles or selects a category label filter chip and scrolls list to top.
            is HomeIntent.LabelSelected -> {
                _userUiState.update { state ->
                    val newLabel = if (state.selectedLabel == intent.label) null else intent.label
                    if (state.selectedLabel == newLabel) state
                    else state.copy(selectedLabel = newLabel, isResettingFilter = true)
                }
                triggerScrollToTop()
            }

            // Explicitly resets all active search queries and label filters.
            is HomeIntent.ResetFilters -> {
                resetFiltersInternal()
            }

            // Creates a new empty gift idea, emits a one-shot event to trigger UI focus, and persists to repository.
            is HomeIntent.AddGiftIdea -> {
                val newIdea = GiftIdea(text = "")
                launchSafe("add gift idea") {
                    _eventFlow.emit(HomeUiEvent.FocusNewlyAddedIdea(newIdea.id))
                    giftIdeaRepository.addGiftIdea(intent.lookupKey, newIdea)
                }
            }

            // Toggles the checked/purchased status of an existing gift idea item.
            is HomeIntent.ToggleGiftIdea -> {
                launchSafe("toggle gift idea") {
                    giftIdeaRepository.toggleGiftIdea(
                        intent.lookupKey,
                        intent.idea,
                        intent.isChecked
                    )
                }
            }

            // Deletes a gift idea item by its unique ID.
            is HomeIntent.DeleteGiftIdea -> {
                launchSafe("delete gift idea") {
                    giftIdeaRepository.deleteGiftIdea(intent.lookupKey, intent.ideaId)
                }
            }

            // Updates the description text of an existing gift idea item.
            is HomeIntent.UpdateGiftIdeaText -> {
                launchSafe("update gift idea text") {
                    giftIdeaRepository.updateGiftIdeaText(
                        intent.lookupKey,
                        intent.ideaId,
                        intent.newText
                    )
                }
            }

            // Persists an updated birthday date for a specific contact and notifies the UI on failure.
            is HomeIntent.UpdateBirthday -> {
                viewModelScope.launch {
                    val success = try {
                        contactRepository.updateContactBirthday(intent.contactId, intent.birthday)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to update birthday", e)
                        false
                    }
                    if (!success) {
                        _eventFlow.emit(HomeUiEvent.ShowBirthdaySaveError)
                    }
                }
            }

            // Synchronizes contacts with system provider; enforces an 800ms minimum spinner duration on manual pull-to-refresh.
            is HomeIntent.SyncContacts -> {
                _userUiState.update { it.copy(hasContactPermission = checkContactPermission()) }
                viewModelScope.launch {
                    val startTime = clock.currentTimeMillis()
                    if (intent.showLoading) {
                        _userUiState.update { it.copy(isSyncing = true) }
                    }
                    try {
                        if (intent.showLoading) {
                            coupleRepository.clearIgnoredCouplePairs()
                        }
                        contactRepository.syncContacts()
                    } catch (e: CancellationException) {
                        // Re-throw CancellationException to ensure proper coroutine cancellation mechanics
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to sync contacts", e)
                    } finally {
                        if (intent.showLoading) {
                            val elapsedTime = clock.currentTimeMillis() - startTime
                            if (elapsedTime < MIN_SYNC_SPINNER_DURATION_MS) {
                                delay((MIN_SYNC_SPINNER_DURATION_MS - elapsedTime).milliseconds)
                            }
                            _userUiState.update { it.copy(isSyncing = false) }
                        }
                    }
                }
            }

            // Dispatches a scroll-to-top request to the UI.
            is HomeIntent.TriggerScrollToTop -> {
                triggerScrollToTop()
            }

            // Signals the UI to request focus on the search text field and show keyboard.
            is HomeIntent.TriggerSearchFocus -> {
                viewModelScope.launch {
                    _eventFlow.emit(HomeUiEvent.RequestSearchFocus)
                }
            }

            // Merges two independent contacts into a single couple entity.
            is HomeIntent.LinkAsCouple -> {
                _userUiState.update { it.copy(pendingCoupleLink = null) }
                launchSafe("link couple") {
                    linkAsCoupleUseCase(intent.lookupKey1, intent.lookupKey2)
                }
            }

            // Unlinks a linked couple entity back into two separate individual contacts.
            is HomeIntent.UnlinkCouple -> {
                launchSafe("unlink couple") {
                    unlinkCoupleUseCase(intent.lookupKey)
                }
            }

            // Dismisses and ignores a couple pairing suggestion.
            is HomeIntent.IgnoreCoupleSuggestion -> {
                launchSafe("ignore couple suggestion") {
                    ignoreCoupleSuggestionUseCase(intent.lookupKey1, intent.lookupKey2)
                }
            }

            // Updates the filter resetting state flag used for animation synchronization.
            is HomeIntent.SetIsResettingFilter -> {
                _userUiState.update { it.copy(isResettingFilter = intent.isResetting) }
            }

            // Resolves the contact and safely normalizes leap day (Feb 29) & day bounds before opening the birthday picker dialog.
            is HomeIntent.OpenBirthdayPicker -> {
                launchSafe("open birthday picker") {
                    val contact = findContact(intent.contactLookupKey)
                    if (contact != null) {
                        val initialDate = sanitizeBirthdayDate(
                            year = intent.year,
                            month = intent.month,
                            day = intent.day
                        )
                        _userUiState.update {
                            it.copy(
                                pendingBirthdayEdit = PendingBirthdayEdit(
                                    contactId = contact.contactId,
                                    contactName = contact.fullName,
                                    initialDate = initialDate
                                )
                            )
                        }
                    }
                }
            }

            // Dismisses the active birthday picker dialog and clears pending edit state.
            is HomeIntent.DismissBirthdayPicker -> {
                _userUiState.update { it.copy(pendingBirthdayEdit = null) }
            }

            // Opens the manual couple-linking dialog pre-selected with the tapped contact.
            is HomeIntent.OpenCoupleLinkDialog -> {
                launchSafe("open couple link dialog") {
                    val allContacts = contactRepository.getAllContactsImmediate()
                    val locale = timeRepository.currentLocale.first()
                    val candidates = withContext(defaultDispatcher) {
                        allContacts.toCoupleCandidates(
                            locale = locale,
                            includeLookupKey = intent.lookupKey,
                        )
                    }
                    if (candidates.any { it.lookupKey == intent.lookupKey }) {
                        _userUiState.update {
                            it.copy(
                                pendingCoupleLink = PendingCoupleLink(
                                    firstContactLookupKey = intent.lookupKey,
                                    candidates = candidates,
                                )
                            )
                        }
                    }
                }
            }

            // Dismisses the active manual couple-linking dialog.
            is HomeIntent.DismissCoupleLinkDialog -> {
                _userUiState.update { it.copy(pendingCoupleLink = null) }
            }
        }
    }

    /**
     * Launches a coroutine in [viewModelScope] that catches non-cancellation exceptions,
     * logs them with [actionName], and rethrows [CancellationException] to preserve structured concurrency.
     */
    private fun launchSafe(
        actionName: String,
        block: suspend CoroutineScope.() -> Unit,
    ) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to $actionName", e)
            }
        }
    }

    /**
     * Resolves a [Contact] by matching either its [Contact.lookupKey] or [Contact.contactId] against [contactLookupKey].
     *
     * If the contact is not found immediately in the cached contact list, triggers a background
     * synchronization with the contacts provider and retries lookup before returning.
     *
     * @param contactLookupKey Unique lookup key or system contact ID.
     * @return Resolved [Contact] instance, or `null` if not found.
     */
    private suspend fun findContact(contactLookupKey: String): Contact? {
        val directMatch = contactRepository.getAllContactsImmediate()
            .find { it.lookupKey == contactLookupKey || it.contactId == contactLookupKey }
        if (directMatch != null) return directMatch

        contactRepository.syncContacts()
        return contactRepository.getAllContactsImmediate()
            .find { it.lookupKey == contactLookupKey || it.contactId == contactLookupKey }
    }
}

