package com.heckmannch.birthdaybuddy.ui.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate

/**
 * Holds pending birthday edit requests (e.g. triggered from the contact list, detail pane,
 * or an authenticated AppFunctions deep link).
 *
 * @property contactId Unique system contact ID whose birthday will be updated.
 * @property contactName Resolved display name of the contact displayed in the picker header
 *   so the user can clearly verify which contact is being edited.
 * @property initialDate Initial date pre-selected in the birthday picker dialog.
 */
@Immutable
data class PendingBirthdayEdit(
    val contactId: String,
    val contactName: String,
    val initialDate: LocalDate,
)

/**
 * Gebündelter UI-State für den Home-Bildschirm.
 */
@Immutable
data class HomeUiState(
    val contacts: List<ContactUiModel>? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val availableLabels: List<String> = emptyList(),
    val selectedLabel: String? = null,
    val isResettingFilter: Boolean = false,
    val isSyncing: Boolean = false,
    val searchFocusRequested: Boolean = false,
    val coupleSuggestion: CoupleSuggestionUiModel? = null,
    val hasContactPermission: Boolean = false,
    val pendingBirthdayEdit: PendingBirthdayEdit? = null,
)
