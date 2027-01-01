package com.heckmannch.birthdaybuddy.ui.model

import androidx.compose.runtime.Immutable
import com.heckmannch.birthdaybuddy.ui.components.couples.CoupleCandidateUiModel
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
 * Holds state for an open manual couple-linking dialog triggered from a contact on the Home screen.
 *
 * @property firstContactLookupKey Lookup key of the contact pre-selected as the first partner.
 * @property candidates Eligible unlinked contacts available to pair with [firstContactLookupKey].
 */
@Immutable
data class PendingCoupleLink(
    val firstContactLookupKey: String,
    val candidates: List<CoupleCandidateUiModel>,
)

/**
 * Bundled UI state for the Home screen.
 */
@Immutable
data class HomeUiState(
    val contacts: List<ContactUiModel>? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val selectedLabel: String? = null,
    val isResettingFilter: Boolean = false,
    val isSyncing: Boolean = false,
    val coupleSuggestion: CoupleSuggestionUiModel? = null,
    val hasContactPermission: Boolean = false,
    val pendingBirthdayEdit: PendingBirthdayEdit? = null,
    val pendingCoupleLink: PendingCoupleLink? = null,
)
