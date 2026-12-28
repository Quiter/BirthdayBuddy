package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.heckmannch.birthdaybuddy.di.DefaultDispatcher
import com.heckmannch.birthdaybuddy.domain.repository.CalendarSyncRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.usecase.SetCalendarSyncEnabledUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.UpdateCalendarColorUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Calendar Synchronization settings subpage.
 *
 * Manages calendar sync activation, permission status, and the birthday calendar color.
 * Colors for additional events (anniversaries, name days, custom events) are managed centrally
 * in [com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.otherevents.OtherEventsViewModel].
 */
@HiltViewModel
class CalendarViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val calendarSyncRepository: CalendarSyncRepository,
    private val setCalendarSyncEnabledUseCase: SetCalendarSyncEnabledUseCase,
    private val updateCalendarColorUseCase: UpdateCalendarColorUseCase,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val _hasCalendarPermission =
        MutableStateFlow(calendarSyncRepository.hasCalendarPermissions())

    val uiState: StateFlow<CalendarUiState> = combine(
        settingsRepository.settings,
        _hasCalendarPermission
    ) { settings, hasPermission ->
        CalendarUiState(
            calendarSyncEnabled = settings.calendarSyncEnabled,
            birthdayCalendarColor = settings.birthdayCalendarColor,
            hasCalendarPermission = hasPermission
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CalendarUiState()
        )

    fun onIntent(intent: CalendarIntent) {
        when (intent) {
            is CalendarIntent.UpdateCalendarColor -> {
                updateCalendarColor(intent.type, intent.color)
            }

            is CalendarIntent.CheckPermissionStatus -> {
                checkPermissionStatus()
            }

            is CalendarIntent.SetCalendarSyncEnabled -> {
                setCalendarSyncEnabled(intent.enabled)
            }
        }
    }

    private fun updateCalendarColor(type: CalendarSyncRepository.CalendarType, color: Int) =
        viewModelScope.launch {
            updateCalendarColorUseCase(type, color)
        }

    private fun checkPermissionStatus() {
        _hasCalendarPermission.value = calendarSyncRepository.hasCalendarPermissions()
    }

    private fun setCalendarSyncEnabled(enabled: Boolean) = viewModelScope.launch {
        setCalendarSyncEnabledUseCase(enabled)
    }
}

sealed interface CalendarIntent {
    data class UpdateCalendarColor(
        val type: CalendarSyncRepository.CalendarType,
        val color: Int
    ) : CalendarIntent

    data object CheckPermissionStatus : CalendarIntent

    data class SetCalendarSyncEnabled(val enabled: Boolean) : CalendarIntent
}
