package com.heckmannch.birthdaybuddy.ui.mapper

import android.text.format.DateFormat
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.util.hasYear
import com.heckmannch.birthdaybuddy.domain.util.isBirthdayToday
import com.heckmannch.birthdaybuddy.domain.util.safeDaysUntilNext
import com.heckmannch.birthdaybuddy.domain.util.safeNextAge
import com.heckmannch.birthdaybuddy.ui.model.BirthdayTier
import com.heckmannch.birthdaybuddy.ui.model.ContactUiModel
import com.heckmannch.birthdaybuddy.util.getInitials
import com.heckmannch.birthdaybuddy.util.mergeNames
import dagger.Reusable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import javax.inject.Inject

/**
 * Mapper for converting domain model [Contact] to [ContactUiModel].
 * Handles formatting, event type evaluation, custom date-field events, and couple-pairing/merging logic.
 */
@Reusable
class ContactUiMapper @Inject constructor() {
    private data class LocaleFormatters(
        val locale: Locale,
        val dateFormatter: DateTimeFormatter,
        val dayMonthFormatter: DateTimeFormatter,
        val monthFormatter: DateTimeFormatter,
    )

    @Volatile
    private var cachedFormatters: LocaleFormatters? = null

    private fun getFormatters(locale: Locale): LocaleFormatters {
        val cached = cachedFormatters
        if (cached != null && cached.locale == locale) {
            return cached
        }
        return createFormatters(locale).also { cachedFormatters = it }
    }

    private fun createFormatters(locale: Locale): LocaleFormatters = LocaleFormatters(
        locale = locale,
        dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale),
        // Creates the best format ONLY for day/month based on the user's locale (e.g. "12. Mai" vs "May 12")
        dayMonthFormatter = try {
            DateTimeFormatter.ofPattern(
                DateFormat.getBestDateTimePattern(locale, "dMMMM"),
                locale,
            )
        } catch (_: Throwable) {
            // Fallback for local JVM tests (where DateFormat is not mocked)
            if (locale.language == Locale.GERMAN.language) {
                DateTimeFormatter.ofPattern("d. MMMM", locale)
            } else {
                DateTimeFormatter.ofPattern("d MMMM", locale)
            }
        },
        monthFormatter = DateTimeFormatter.ofPattern("MMMM", locale),
    )

    /**
     * Maps a domain [Contact] to a birthday [ContactUiModel] formatted for [locale].
     */
    fun toUiModel(
        contact: Contact,
        today: LocalDate,
        locale: Locale = Locale.getDefault(),
    ): ContactUiModel {
        return toUiModelForEvent(contact, today, EventType.BIRTHDAY, locale = locale)
    }

    /**
     * Maps a domain [Contact] to a [ContactUiModel] for the specified [eventType] formatted for [locale].
     */
    fun toUiModelForEvent(
        contact: Contact,
        today: LocalDate,
        eventType: EventType,
        customEventKey: String? = null,
        eventColorResolver: (String) -> Int = DEFAULT_EVENT_COLOR_RESOLVER,
        locale: Locale = Locale.getDefault(),
    ): ContactUiModel {
        val eventDate = when (eventType) {
            EventType.ANNIVERSARY -> contact.anniversary
            EventType.NAME_DAY -> contact.nameDay
            EventType.CUSTOM -> customEventKey?.let { contact.customEvents[it] }
            EventType.BIRTHDAY -> contact.birthday
        }
        val resolvedEventKey = when (eventType) {
            EventType.ANNIVERSARY -> ContactLabels.LABEL_ANNIVERSARY
            EventType.NAME_DAY -> ContactLabels.LABEL_NAME_DAY
            EventType.CUSTOM -> customEventKey
            EventType.BIRTHDAY -> null
        }
        val resolvedEventColor = if (eventType == EventType.BIRTHDAY) {
            null
        } else {
            resolvedEventKey?.let(eventColorResolver)
        }
        return buildUiModel(
            contact = contact,
            today = today,
            eventDate = eventDate,
            id = contact.lookupKey,
            eventType = eventType,
            eventKey = resolvedEventKey,
            eventColor = resolvedEventColor,
            locale = locale,
        )
    }

    private fun buildUiModel(
        contact: Contact,
        today: LocalDate,
        eventDate: LocalDate?,
        id: String,
        eventType: EventType = EventType.BIRTHDAY,
        eventKey: String? = null,
        eventColor: Int? = null,
        locale: Locale = Locale.getDefault(),
    ): ContactUiModel {
        val formatters = getFormatters(locale)
        val hasYear = eventDate?.hasYear ?: false
        val daysLeft = eventDate?.safeDaysUntilNext(today)
        val nextAgeValue = eventDate?.safeNextAge(today)

        return ContactUiModel(
            id = id,
            contactId = contact.contactId,
            lookupKey = contact.lookupKey,
            fullName = contact.fullName,
            dateText = when {
                eventDate == null -> "-"
                !hasYear -> eventDate.format(formatters.dayMonthFormatter)
                else -> eventDate.format(formatters.dateFormatter)
            },
            monthName = eventDate?.format(formatters.monthFormatter) ?: "",
            imageUri = contact.imageUri,
            phoneNumber = contact.phoneNumber,
            initials = contact.fullName.getInitials(),
            nextAge = nextAgeValue,
            daysUntilNext = daysLeft,
            isToday = eventDate?.isBirthdayToday(today) ?: false,
            isFavorite = contact.isFavorite,
            hasWhatsApp = contact.hasWhatsApp,
            hasSignal = contact.hasSignal,
            labels = contact.labels,
            giftIdeas = contact.giftIdeas,
            birthday = contact.birthday,
            birthdayTier = BirthdayTier.from(nextAgeValue),
            eventType = eventType,
            eventKey = eventKey,
            eventColor = eventColor,
        )
    }

    /**
     * Maps a filtered list of domain [Contact] models to their corresponding [ContactUiModel]s,
     * applying couple pairing/merging for anniversaries, resolving standard or custom event types
     * and their configured event colors, and formatting date and month strings according to [locale].
     *
     * When labels are disabled, or when [showOtherEventsInHomeList] is enabled while viewing the
     * unfiltered home list or a regular user label, all enabled non-birthday events are expanded
     * into individual list items with unique IDs and sorted chronologically alongside birthdays.
     */
    fun mapToUiModels(
        contacts: List<Contact>,
        today: LocalDate,
        selectedLabel: String?,
        labelsEnabled: Boolean,
        otherEventsEnabled: Boolean,
        disabledOtherEventLabels: Set<String> = emptySet(),
        showOtherEventsInHomeList: Boolean = false,
        eventColorResolver: (String) -> Int = DEFAULT_EVENT_COLOR_RESOLVER,
        locale: Locale = Locale.getDefault(),
    ): List<ContactUiModel> {
        val isSpecificEventOrNoBirthdayFilter =
            selectedLabel == ContactLabels.LABEL_NO_BIRTHDAY ||
                selectedLabel == ContactLabels.LABEL_ANNIVERSARY ||
                selectedLabel == ContactLabels.LABEL_NAME_DAY ||
                (selectedLabel != null && ContactLabels.isDynamicCustomEventKey(selectedLabel))

        val mergeOtherEventsIntoList =
            !labelsEnabled || (showOtherEventsInHomeList && !isSpecificEventOrNoBirthdayFilter)

        val uiList = if (mergeOtherEventsIntoList) {
            // Combined flat list path: Show birthdays, enabled name days, anniversaries, and custom
            // events in one chronologically sorted list, with couple merging for anniversaries.
            val preserveLabels = labelsEnabled
            val anniversaryEnabled = otherEventsEnabled &&
                ContactLabels.LABEL_ANNIVERSARY !in disabledOtherEventLabels
            val nameDayEnabled = otherEventsEnabled &&
                ContactLabels.LABEL_NAME_DAY !in disabledOtherEventLabels

            val birthdays = contacts.asSequence()
                .filter { it.birthday != null }
                .map {
                    toUiModelForEvent(it, today, EventType.BIRTHDAY, locale = locale).let { model ->
                        if (preserveLabels) model else model.copy(labels = emptyList())
                    }
                }
                .toList()

            val nameDays = if (nameDayEnabled) {
                val nameDayColor = eventColorResolver(ContactLabels.LABEL_NAME_DAY)
                contacts.asSequence()
                    .filter { it.nameDay != null }
                    .map {
                        buildUiModel(
                            contact = it,
                            today = today,
                            eventDate = it.nameDay,
                            id = "${it.lookupKey}_${ContactLabels.LABEL_NAME_DAY}",
                            eventType = EventType.NAME_DAY,
                            eventKey = ContactLabels.LABEL_NAME_DAY,
                            eventColor = nameDayColor,
                            locale = locale,
                        ).let { model ->
                            if (preserveLabels) model else model.copy(labels = emptyList())
                        }
                    }
                    .toList()
            } else emptyList()

            val pairedAnniversaries = if (anniversaryEnabled) {
                buildAnniversaryList(
                    contacts = contacts,
                    today = today,
                    mergeLabels = preserveLabels,
                    uniqueIdSuffix = true,
                    eventColorResolver = eventColorResolver,
                    locale = locale,
                )
            } else emptyList()

            val customEvents = if (otherEventsEnabled) {
                contacts.asSequence()
                    .flatMap { contact ->
                        contact.customEvents.entries.asSequence()
                            .filter { (key, _) -> key !in disabledOtherEventLabels }
                            .map { (key, date) ->
                                buildUiModel(
                                    contact = contact,
                                    today = today,
                                    eventDate = date,
                                    id = "${contact.lookupKey}_$key",
                                    eventType = EventType.CUSTOM,
                                    eventKey = key,
                                    eventColor = eventColorResolver(key),
                                    locale = locale,
                                ).let { model ->
                                    if (preserveLabels) model else model.copy(labels = emptyList())
                                }
                            }
                    }
                    .toList()
            } else emptyList()

            val mergedSpouseKeys = pairedAnniversaries.mapNotNull { it.secondLookupKey }.toSet()

            // Contacts without any enabled event are displayed as birthdays with "-" date text (visible during search)
            val contactsWithNoEvent = contacts.asSequence()
                .filter { contact ->
                    if (contact.lookupKey in mergedSpouseKeys) return@filter false
                    val hasNoAnniversary = !anniversaryEnabled || contact.anniversary == null
                    val hasNoNameDay = !nameDayEnabled || contact.nameDay == null
                    val hasNoCustomEvents = !otherEventsEnabled ||
                        contact.customEvents.keys.none { it !in disabledOtherEventLabels }
                    contact.birthday == null && hasNoAnniversary && hasNoNameDay && hasNoCustomEvents
                }
                .map {
                    toUiModelForEvent(it, today, EventType.BIRTHDAY, locale = locale).let { model ->
                        if (preserveLabels) model else model.copy(labels = emptyList())
                    }
                }
                .toList()

            birthdays + nameDays + pairedAnniversaries + customEvents + contactsWithNoEvent
        } else {
            // "Labels enabled" path without merged other events (or with a specific event/no-birthday filter).
            when {
                selectedLabel == ContactLabels.LABEL_ANNIVERSARY -> {
                    buildAnniversaryList(
                        contacts = contacts,
                        today = today,
                        mergeLabels = true,
                        uniqueIdSuffix = false,
                        eventColorResolver = eventColorResolver,
                        locale = locale,
                    )
                }

                selectedLabel == ContactLabels.LABEL_NAME_DAY -> {
                    contacts.map {
                        toUiModelForEvent(
                            contact = it,
                            today = today,
                            eventType = EventType.NAME_DAY,
                            eventColorResolver = eventColorResolver,
                            locale = locale,
                        )
                    }
                }

                selectedLabel != null && ContactLabels.isDynamicCustomEventKey(selectedLabel) -> {
                    contacts.map {
                        toUiModelForEvent(
                            contact = it,
                            today = today,
                            eventType = EventType.CUSTOM,
                            customEventKey = selectedLabel,
                            eventColorResolver = eventColorResolver,
                            locale = locale,
                        )
                    }
                }

                else -> {
                    contacts.map { toUiModelForEvent(it, today, EventType.BIRTHDAY, locale = locale) }
                }
            }
        }

        return uiList.sortedWith(
            compareBy<ContactUiModel, Long?>(nullsLast(naturalOrder())) { it.daysUntilNext }
                .thenBy { it.fullName }
        )
    }

    private fun buildAnniversaryList(
        contacts: List<Contact>,
        today: LocalDate,
        mergeLabels: Boolean,
        uniqueIdSuffix: Boolean,
        eventColorResolver: (String) -> Int = DEFAULT_EVENT_COLOR_RESOLVER,
        locale: Locale = Locale.getDefault(),
    ): List<ContactUiModel> {
        val processedKeys = mutableSetOf<String>()
        val list = mutableListOf<ContactUiModel>()
        val contactMap = contacts.associateBy { it.lookupKey }

        for (contact in contacts) {
            if (contact.anniversary == null) continue
            if (processedKeys.contains(contact.lookupKey)) continue

            val spouseKey = contact.spouseLookupKey
            val spouse = if (spouseKey != null) contactMap[spouseKey] else null
            val canMergeWithSpouse = spouse != null && (
                spouse.anniversary != null || spouse.spouseLookupKey == contact.lookupKey
            )

            if (canMergeWithSpouse) {
                processedKeys.add(contact.lookupKey)
                processedKeys.add(spouse.lookupKey)

                val uiModelA = toUiModelForEvent(
                    contact = contact,
                    today = today,
                    eventType = EventType.ANNIVERSARY,
                    eventColorResolver = eventColorResolver,
                    locale = locale,
                )
                val uiModelB = toUiModelForEvent(
                    contact = spouse,
                    today = today,
                    eventType = EventType.ANNIVERSARY,
                    eventColorResolver = eventColorResolver,
                    locale = locale,
                )

                val mergedId = if (uniqueIdSuffix) {
                    "${contact.lookupKey}_${spouse.lookupKey}_${ContactLabels.LABEL_ANNIVERSARY}"
                } else {
                    "${contact.lookupKey}_${spouse.lookupKey}"
                }

                val mergedModel = ContactUiModel(
                    id = mergedId,
                    contactId = contact.contactId,
                    lookupKey = contact.lookupKey,
                    fullName = mergeNames(contact.fullName, spouse.fullName),
                    dateText = uiModelA.dateText,
                    monthName = uiModelA.monthName,
                    imageUri = contact.imageUri,
                    phoneNumber = contact.phoneNumber,
                    initials = uiModelA.initials,
                    nextAge = uiModelA.nextAge,
                    daysUntilNext = uiModelA.daysUntilNext,
                    isToday = uiModelA.isToday,
                    isFavorite = contact.isFavorite || spouse.isFavorite,
                    hasWhatsApp = contact.hasWhatsApp || spouse.hasWhatsApp,
                    hasSignal = contact.hasSignal || spouse.hasSignal,
                    labels = if (mergeLabels) {
                        (contact.labels + spouse.labels).distinct()
                    } else emptyList(),
                    giftIdeas = uiModelA.giftIdeas + uiModelB.giftIdeas,
                    birthday = contact.birthday,
                    secondLookupKey = spouse.lookupKey,
                    secondImageUri = spouse.imageUri,
                    secondInitials = uiModelB.initials,
                    secondFullName = spouse.fullName,
                    isCouple = true,
                    birthdayTier = uiModelA.birthdayTier,
                    eventType = EventType.ANNIVERSARY,
                    eventKey = ContactLabels.LABEL_ANNIVERSARY,
                    eventColor = uiModelA.eventColor,
                )
                list.add(mergedModel)
            } else {
                processedKeys.add(contact.lookupKey)
                val single = toUiModelForEvent(
                    contact = contact,
                    today = today,
                    eventType = EventType.ANNIVERSARY,
                    eventColorResolver = eventColorResolver,
                    locale = locale,
                ).let { model ->
                    if (uniqueIdSuffix) {
                        model.copy(id = "${contact.lookupKey}_${ContactLabels.LABEL_ANNIVERSARY}")
                    } else {
                        model
                    }
                }
                list.add(if (mergeLabels) single else single.copy(labels = emptyList()))
            }
        }
        return list
    }

    private companion object {
        val DEFAULT_SETTINGS = AppSettings()
        val DEFAULT_EVENT_COLOR_RESOLVER: (String) -> Int = { eventKey ->
            DEFAULT_SETTINGS.calendarColorForEvent(eventKey)
        }
    }
}
