package com.heckmannch.birthdaybuddy.domain.repository

import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.LabelConfig
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Domain repository interface for managing contacts, contact caching, and label configurations.
 */
interface ContactRepository {
    val allContacts: Flow<List<Contact>>
    val labelConfigs: Flow<List<LabelConfig>>
    val otherEventsEnabled: Flow<Boolean>
    val showOtherEventsInHomeList: Flow<Boolean>
    val disabledOtherEventLabels: Flow<Set<String>>
    val labelsEnabled: Flow<Boolean>
    val hideEmptyLabels: Flow<Boolean>

    /**
     * Emits an event whenever the system contacts provider detects a change in contacts.
     */
    val contactChanges: Flow<Unit>

    suspend fun getAllContactsImmediate(): List<Contact>

    /**
     * Synchronizes system contacts into the local cache.
     *
     * Propagates synchronization failures after logging so callers such as workers or sync screens
     * can trigger retries or display errors; downstream best-effort side effects (widget/calendar)
     * remain isolated.
     */
    suspend fun syncContacts()

    /**
     * Persists the given [LabelConfig] and refreshes the home screen widget defensively.
     */
    suspend fun updateLabelConfig(config: LabelConfig)

    suspend fun updateContactBirthday(contactId: String, birthday: LocalDate): Boolean

    /**
     * Updates the global label-filtering toggle and refreshes the home screen widget defensively.
     */
    suspend fun updateLabelsEnabled(enabled: Boolean)

    /**
     * Updates whether empty labels (0 assigned contacts) are hidden on the Labels screen.
     */
    suspend fun updateHideEmptyLabels(hide: Boolean)
}
