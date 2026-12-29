package com.heckmannch.birthdaybuddy.ui.model

import androidx.compose.runtime.Immutable
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.GiftIdea
import java.time.LocalDate

/**
 * UI-Modell für einen Kontakt. 
 * Alle Daten sind bereits für die Anzeige vorformatiert.
 */
@Immutable
data class ContactUiModel(
    val id: String,
    val contactId: String,
    val lookupKey: String,
    val fullName: String,
    val dateText: String,
    val monthName: String,
    val imageUri: String?,
    val phoneNumber: String?,
    val initials: String,
    val nextAge: Int?,
    val daysUntilNext: Long?,
    val isToday: Boolean,
    val isFavorite: Boolean = false,
    val hasWhatsApp: Boolean,
    val hasSignal: Boolean,
    val labels: List<String>,
    val giftIdeas: List<GiftIdea>,
    val birthday: LocalDate? = null,
    val secondLookupKey: String? = null,
    val secondImageUri: String? = null,
    val secondInitials: String? = null,
    val secondFullName: String? = null,
    val isCouple: Boolean = false,
    val birthdayTier: BirthdayTier = BirthdayTier.REGULAR,
    val eventType: EventType = EventType.BIRTHDAY,
    val eventKey: String? = null,
    val eventColor: Int? = null,
) {
    /**
     * Resolves the ARGB seed color for non-birthday events, falling back to the canonical
     * [AppSettings] default for [eventType] when [eventColor] is not explicitly populated.
     * Returns `null` for [EventType.BIRTHDAY], which uses [birthdayTier] styling instead.
     */
    fun resolvedEventColorArgb(): Int? {
        if (eventType == EventType.BIRTHDAY) return null
        return eventColor ?: when (eventType) {
            EventType.ANNIVERSARY -> AppSettings.DEFAULT_ANNIVERSARY_CALENDAR_COLOR
            EventType.NAME_DAY -> AppSettings.DEFAULT_NAMEDAY_CALENDAR_COLOR
            EventType.CUSTOM -> AppSettings.DEFAULT_CUSTOM_EVENT_CALENDAR_COLOR
            EventType.BIRTHDAY -> null
        }
    }
}
