package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.otherevents

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.heckmannch.birthdaybuddy.di.DefaultDispatcher
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.usecase.GetDetectedOtherEventsUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.SyncCalendarUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.UpdateCalendarColorUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the "Other Events" settings subpage.
 *
 * Shares the canonical event-label discovery source ([GetDetectedOtherEventsUseCase]) with
 * Calendar settings, Home filtering, and Label categorization.
 */
@HiltViewModel
class OtherEventsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val contactRepository: ContactRepository,
    private val syncCalendarUseCase: SyncCalendarUseCase,
    private val updateCalendarColorUseCase: UpdateCalendarColorUseCase,
    getDetectedOtherEventsUseCase: GetDetectedOtherEventsUseCase,
    private val permissionChecker: PermissionChecker,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val otherEventsEnabledFlow = settingsRepository.settings
        .map { it.otherEventsEnabled }
        .distinctUntilChanged()

    private val showOtherEventsInHomeListFlow = settingsRepository.settings
        .map { it.showOtherEventsInHomeList }
        .distinctUntilChanged()

    private val disabledEventKeysFlow = settingsRepository.settings
        .map { it.disabledOtherEventLabels.toSet() }
        .distinctUntilChanged()

    private val detectedEventsFlow = getDetectedOtherEventsUseCase(
        contacts = contactRepository.allContacts,
        disabledEventKeys = disabledEventKeysFlow,
    )

    val uiState: StateFlow<OtherEventsUiState> = combine(
        otherEventsEnabledFlow,
        showOtherEventsInHomeListFlow,
        detectedEventsFlow,
        settingsRepository.settings,
    ) { otherEventsEnabled, showOtherEventsInHomeList, detectedEvents, settings ->
        OtherEventsUiState(
            otherEventsEnabled = otherEventsEnabled,
            showOtherEventsInHomeList = showOtherEventsInHomeList,
            detectedEvents = detectedEvents.map { event ->
                DetectedOtherEventUiModel(
                    eventKey = event.eventKey,
                    contactCount = event.contactCount,
                    isEnabled = event.isEnabled,
                    color = settings.calendarColorForEvent(event.eventKey),
                )
            },
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = OtherEventsUiState(),
        )

    fun onIntent(intent: OtherEventsIntent) {
        when (intent) {
            is OtherEventsIntent.SetOtherEventsEnabled -> setOtherEventsEnabled(intent.enabled)
            is OtherEventsIntent.SetShowOtherEventsInHomeList -> setShowOtherEventsInHomeList(intent.enabled)
            is OtherEventsIntent.SetEventLabelEnabled -> setEventLabelEnabled(
                eventKey = intent.eventKey,
                enabled = intent.enabled,
            )
            is OtherEventsIntent.UpdateEventColor -> updateEventColor(
                eventKey = intent.eventKey,
                color = intent.color,
            )
        }
    }

    /**
     * Toggles global "Other Events" support, refreshes contacts when enabling (if contacts
     * permission is granted), and ensures calendar synchronization stays up to date without
     * triggering a duplicate sync when [ContactRepository.syncContacts] already handled it.
     */
    private fun setOtherEventsEnabled(enabled: Boolean) = viewModelScope.launch {
        try {
            settingsRepository.updateSettings { it.copy(otherEventsEnabled = enabled) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update otherEventsEnabled setting", e)
            return@launch
        }

        var calendarSyncedViaContacts = false
        if (enabled && permissionChecker.hasContactsPermission()) {
            try {
                contactRepository.syncContacts()
                calendarSyncedViaContacts = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to sync contacts after enabling other events", e)
            }
        }

        if (!calendarSyncedViaContacts) {
            try {
                syncCalendarUseCase()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to sync calendar after toggling other events", e)
            }
        }
    }

    /**
     * Enables or disables a single detected event category via opt-out persistence in
     * `disabledOtherEventLabels` and refreshes calendar synchronization.
     */
    private fun setEventLabelEnabled(eventKey: String, enabled: Boolean) = viewModelScope.launch {
        try {
            settingsRepository.updateSettings { current ->
                val updated = current.disabledOtherEventLabels.toMutableSet()
                if (enabled) {
                    updated.remove(eventKey)
                } else {
                    updated.add(eventKey)
                }
                current.copy(disabledOtherEventLabels = updated.sorted())
            }
            syncCalendarUseCase()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update event label setting for $eventKey", e)
        }
    }

    /**
     * Toggles whether enabled non-birthday events are chronologically sorted into the main
     * home screen list alongside birthdays.
     */
    private fun setShowOtherEventsInHomeList(enabled: Boolean) = viewModelScope.launch {
        try {
            settingsRepository.updateSettings { it.copy(showOtherEventsInHomeList = enabled) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update showOtherEventsInHomeList setting", e)
        }
    }

    /**
     * Updates the unified color for a non-birthday event category in app settings and,
     * if calendar synchronization is active, updates the corresponding system calendar color.
     */
    private fun updateEventColor(eventKey: String, color: Int) = viewModelScope.launch {
        try {
            updateCalendarColorUseCase(eventKey, color)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update event color for $eventKey", e)
        }
    }

    private companion object {
        private const val TAG = "OtherEventsViewModel"
    }
}

sealed interface OtherEventsIntent {
    data class SetOtherEventsEnabled(val enabled: Boolean) : OtherEventsIntent
    data class SetShowOtherEventsInHomeList(val enabled: Boolean) : OtherEventsIntent
    data class SetEventLabelEnabled(val eventKey: String, val enabled: Boolean) : OtherEventsIntent
    data class UpdateEventColor(val eventKey: String, val color: Int) : OtherEventsIntent
}
