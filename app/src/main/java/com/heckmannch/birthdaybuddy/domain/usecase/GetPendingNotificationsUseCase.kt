package com.heckmannch.birthdaybuddy.domain.usecase

import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.LabelConfig
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.NotificationRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.util.ContactFilterLogic
import com.heckmannch.birthdaybuddy.domain.util.NotificationKeyUtils
import com.heckmannch.birthdaybuddy.domain.util.toYear
import dagger.Reusable
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject

/**
 * Evaluates active notification rules for the given time and returns the list of events
 * (birthdays, anniversaries, name days, and custom date-field events) that should be notified
 * to the user.
 *
 * It considers any rules whose scheduled time has arrived today and filters out already
 * scheduled notifications via the database to prevent duplicates even when execution is delayed.
 * Defensively checks [PermissionChecker.hasContactsPermission] before accessing cached contacts
 * so revoked permissions can never trigger notifications.
 */
@Reusable
class GetPendingNotificationsUseCase @Inject constructor(
    private val contactRepository: ContactRepository,
    private val notificationRepository: NotificationRepository,
    private val settingsRepository: SettingsRepository,
    private val permissionChecker: PermissionChecker,
) {
    /**
     * Represents a single notification event that should be scheduled/shown.
     */
    data class PendingNotificationEvent(
        val contacts: List<Contact>,
        val eventType: EventType,
        val dbKeys: List<String>,
        val daysBefore: Int,
        val customEventKey: String? = null,
    )

    private fun isEventLabelEligibleForNotifications(
        eventKey: String,
        labelsEnabled: Boolean,
        configMap: Map<String, LabelConfig>,
    ): Boolean {
        if (!labelsEnabled) return true
        val config = configMap[eventKey] ?: return true
        return !config.isIgnored && config.notificationsEnabled
    }

    suspend operator fun invoke(now: LocalDateTime): List<PendingNotificationEvent> {
        if (!permissionChecker.hasContactsPermission()) return emptyList()

        val settings = settingsRepository.settings.first()
        if (!settings.notificationsEnabled) return emptyList()

        val rules = notificationRepository.getAllRulesImmediate()
        if (rules.isEmpty()) return emptyList()

        val today = now.toLocalDate()
        val effectiveNow = now.plusSeconds(EARLY_TRIGGER_TOLERANCE_SECONDS)

        // Find rules that are due today up to the current time (including a small early-trigger
        // tolerance for AlarmManager RTC drift). Also tolerates arbitrary WorkManager / Doze mode
        // wake-up delays without skipping notifications, relying on scheduledKeys below for deduplication.
        val currentRules = rules.filter { rule ->
            val ruleDateTime = LocalDateTime.of(today, LocalTime.of(rule.hour, rule.minute))
            !ruleDateTime.isAfter(effectiveNow)
        }

        if (currentRules.isEmpty()) return emptyList()

        val labelsEnabled = contactRepository.labelsEnabled.first()
        val labelConfigs = if (!labelsEnabled) emptyList() else contactRepository.labelConfigs.first()
        val labelConfigMap = labelConfigs.associateBy { it.name }

        // Optimization: Use getAllContactsImmediate() directly instead of collecting from allContacts.first()
        // to avoid unnecessary Flow collector overhead during one-shot notification evaluations.
        val contactList = contactRepository.getAllContactsImmediate()
        val allContacts = ContactFilterLogic.filterForNotifications(
            contacts = contactList,
            labelsEnabled = labelsEnabled,
            configs = labelConfigs
        )
        val pendingEvents = mutableListOf<PendingNotificationEvent>()
        val scheduledKeysMap = mutableMapOf<Int, MutableSet<String>>()

        for ((daysBefore) in currentRules) {
            val targetDate = today.plusDays(daysBefore.toLong())
            val scheduledKeys = scheduledKeysMap.getOrPut(daysBefore) {
                notificationRepository.getScheduledContactLookupKeys(
                    today.year,
                    daysBefore
                ).toMutableSet()
            }

            // 1. Birthdays
            val birthdays = allContacts.filter { contact ->
                contact.birthday?.let { bday ->
                    bday.toYear(targetDate.year) == targetDate
                } ?: false
            }
            for (contact in birthdays) {
                val dbKey = NotificationKeyUtils.encodeKey(contact.lookupKey, EventType.BIRTHDAY)
                if (!scheduledKeys.contains(dbKey)) {
                    scheduledKeys.add(dbKey)
                    pendingEvents.add(
                        PendingNotificationEvent(
                            contacts = listOf(contact),
                            eventType = EventType.BIRTHDAY,
                            dbKeys = listOf(dbKey),
                            daysBefore = daysBefore
                        )
                    )
                }
            }

            // 2. Further events (only if otherEventsEnabled is active)
            if (settings.otherEventsEnabled) {
                // Anniversaries with spouse coupling
                if (settings.isOtherEventEnabled(ContactLabels.LABEL_ANNIVERSARY) &&
                    isEventLabelEligibleForNotifications(
                        ContactLabels.LABEL_ANNIVERSARY,
                        labelsEnabled,
                        labelConfigMap
                    )
                ) {
                    val anniversaries = allContacts.filter { contact ->
                        contact.anniversary?.let { anniv ->
                            anniv.toYear(targetDate.year) == targetDate
                        } ?: false
                    }
                    val processedAnniversaries = mutableSetOf<String>()
                    for (contact in anniversaries) {
                        if (processedAnniversaries.contains(contact.lookupKey)) continue

                        val spouseKey = contact.spouseLookupKey
                        val spouse = if (spouseKey != null) {
                            anniversaries.find {
                                it.lookupKey == spouseKey && it.spouseLookupKey == contact.lookupKey
                            } ?: allContacts.find {
                                it.lookupKey == spouseKey &&
                                    it.spouseLookupKey == contact.lookupKey &&
                                    it.anniversary == null
                            }
                        } else {
                            null
                        }

                        if (spouse != null) {
                            val dbKeys = listOf(
                                NotificationKeyUtils.encodeKey(contact.lookupKey, EventType.ANNIVERSARY),
                                NotificationKeyUtils.encodeKey(spouse.lookupKey, EventType.ANNIVERSARY)
                            )
                            val anyScheduled = dbKeys.any { dbKey -> scheduledKeys.contains(dbKey) }
                            if (!anyScheduled) {
                                scheduledKeys.addAll(dbKeys)
                                pendingEvents.add(
                                    PendingNotificationEvent(
                                        contacts = listOf(contact, spouse),
                                        eventType = EventType.ANNIVERSARY,
                                        dbKeys = dbKeys,
                                        daysBefore = daysBefore
                                    )
                                )
                            }
                            processedAnniversaries.add(contact.lookupKey)
                            processedAnniversaries.add(spouse.lookupKey)
                        } else {
                            val dbKey = NotificationKeyUtils.encodeKey(contact.lookupKey, EventType.ANNIVERSARY)
                            if (!scheduledKeys.contains(dbKey)) {
                                scheduledKeys.add(dbKey)
                                pendingEvents.add(
                                    PendingNotificationEvent(
                                        contacts = listOf(contact),
                                        eventType = EventType.ANNIVERSARY,
                                        dbKeys = listOf(dbKey),
                                        daysBefore = daysBefore
                                    )
                                )
                            }
                            processedAnniversaries.add(contact.lookupKey)
                        }
                    }
                }

                // Name days
                if (settings.isOtherEventEnabled(ContactLabels.LABEL_NAME_DAY) &&
                    isEventLabelEligibleForNotifications(
                        ContactLabels.LABEL_NAME_DAY,
                        labelsEnabled,
                        labelConfigMap
                    )
                ) {
                    val nameDays = allContacts.filter { contact ->
                        contact.nameDay?.let { nd ->
                            nd.toYear(targetDate.year) == targetDate
                        } ?: false
                    }
                    for (contact in nameDays) {
                        val dbKey = NotificationKeyUtils.encodeKey(contact.lookupKey, EventType.NAME_DAY)
                        if (!scheduledKeys.contains(dbKey)) {
                            scheduledKeys.add(dbKey)
                            pendingEvents.add(
                                PendingNotificationEvent(
                                    contacts = listOf(contact),
                                    eventType = EventType.NAME_DAY,
                                    dbKeys = listOf(dbKey),
                                    daysBefore = daysBefore
                                )
                            )
                        }
                    }
                }

                // Dynamic custom / other date-field events
                for (contact in allContacts) {
                    for ((eventKey, eventDate) in contact.customEvents) {
                        if (!settings.isOtherEventEnabled(eventKey)) continue
                        if (!isEventLabelEligibleForNotifications(eventKey, labelsEnabled, labelConfigMap)) continue
                        if (eventDate.toYear(targetDate.year) != targetDate) continue

                        val dbKey = NotificationKeyUtils.encodeKey(
                            lookupKey = contact.lookupKey,
                            eventType = EventType.CUSTOM,
                            customEventKey = eventKey,
                        )
                        if (!scheduledKeys.contains(dbKey)) {
                            scheduledKeys.add(dbKey)
                            pendingEvents.add(
                                PendingNotificationEvent(
                                    contacts = listOf(contact),
                                    eventType = EventType.CUSTOM,
                                    dbKeys = listOf(dbKey),
                                    daysBefore = daysBefore,
                                    customEventKey = eventKey,
                                )
                            )
                        }
                    }
                }
            }
        }

        return pendingEvents
    }

    companion object {
        /**
         * Tolerance window in seconds to absorb slight early wake-ups from [android.app.AlarmManager]
         * (e.g. firing at 08:59:59 for a 09:00 rule) without skipping the day's notifications.
         */
        internal const val EARLY_TRIGGER_TOLERANCE_SECONDS = 15L
    }
}
