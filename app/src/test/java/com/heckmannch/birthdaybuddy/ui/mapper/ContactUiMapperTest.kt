package com.heckmannch.birthdaybuddy.ui.mapper

import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.util.NO_YEAR_MARKER
import com.heckmannch.birthdaybuddy.ui.model.BirthdayTier
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/**
 * Unit tests for [ContactUiMapper].
 * Verifies mapping, event type translation, formatting, couple-merging, and tier classification.
 */
class ContactUiMapperTest {

    private val mapper = ContactUiMapper()
    private val today = LocalDate.of(2024, 5, 15)

    @Test
    fun toUiModel_mapsBasicFieldsCorrectly() {
        val contact = Contact(
            contactId = "123",
            lookupKey = "abc",
            fullName = "Max Mustermann",
            birthday = LocalDate.of(1990, 5, 20),
            phoneNumber = "0123456789",
            isFavorite = true,
            hasWhatsApp = true,
            hasSignal = false,
            labels = listOf("Freunde")
        )

        val uiModel = mapper.toUiModel(contact, today)

        assertThat(uiModel.contactId).isEqualTo("123")
        assertThat(uiModel.lookupKey).isEqualTo("abc")
        assertThat(uiModel.fullName).isEqualTo("Max Mustermann")
        assertThat(uiModel.phoneNumber).isEqualTo("0123456789")
        assertThat(uiModel.isFavorite).isTrue()
        assertThat(uiModel.hasWhatsApp).isTrue()
        assertThat(uiModel.hasSignal).isFalse()
        assertThat(uiModel.labels).containsExactly("Freunde")
        assertThat(uiModel.initials).isEqualTo("MM")
    }

    @Test
    fun toUiModel_calculatesAgeAndDaysUntilNextCorrectly() {
        val contact = Contact(
            contactId = "1",
            lookupKey = "k1",
            fullName = "Birthday Boy",
            birthday = LocalDate.of(1990, 5, 20) // 5 days after 'today'
        )

        val uiModel = mapper.toUiModel(contact, today)

        assertThat(uiModel.daysUntilNext).isEqualTo(5)
        assertThat(uiModel.nextAge).isEqualTo(34) // 2024 - 1990
        assertThat(uiModel.isToday).isFalse()
    }

    @Test
    fun toUiModel_handlesTodayCorrectly() {
        val contact = Contact(
            contactId = "1",
            lookupKey = "k1",
            fullName = "Today Person",
            birthday = LocalDate.of(1990, 5, 15)
        )

        val uiModel = mapper.toUiModel(contact, today)

        assertThat(uiModel.daysUntilNext).isEqualTo(0)
        assertThat(uiModel.isToday).isTrue()
        assertThat(uiModel.nextAge).isEqualTo(34)
        // 34 ist kein Vielfaches von 5, kein Kind → REGULAR
        assertThat(uiModel.birthdayTier).isEqualTo(BirthdayTier.REGULAR)
    }

    @Test
    fun toUiModel_handlesNoYearMarkerCorrectly() {
        val contact = Contact(
            contactId = "1",
            lookupKey = "k1",
            fullName = "No Year Person",
            birthday = LocalDate.of(NO_YEAR_MARKER, 5, 20)
        )

        val uiModel = mapper.toUiModel(contact, today)

        assertThat(uiModel.nextAge).isNull()
        assertThat(uiModel.daysUntilNext).isEqualTo(5)
        // Date text should not contain the year
        assertThat(uiModel.dateText).doesNotContain(NO_YEAR_MARKER.toString())
    }

    @Test
    fun toUiModel_generatesInitialsCorrectly() {
        val contact1 =
            Contact(contactId = "1", lookupKey = "1", fullName = "max mustermann", birthday = today)
        val contact2 = Contact(contactId = "2", lookupKey = "2", fullName = "  ", birthday = today)

        assertThat(mapper.toUiModel(contact1, today).initials).isEqualTo("MM")
        assertThat(mapper.toUiModel(contact2, today).initials).isEqualTo("")
    }

    @Test
    fun toUiModel_handlesNullBirthdayCorrectly() {
        val contact = Contact(
            contactId = "null_bday",
            lookupKey = "null_key",
            fullName = "No Birthday",
            birthday = null
        )

        val uiModel = mapper.toUiModel(contact, today)

        assertThat(uiModel.daysUntilNext).isNull()
        assertThat(uiModel.nextAge).isNull()
        assertThat(uiModel.isToday).isFalse()
        assertThat(uiModel.dateText).isEqualTo("-")
    }

    @Test
    fun toUiModelForEvent_mapsAnniversaryCorrectly() {
        val contact = Contact(
            contactId = "anniv_1",
            lookupKey = "anniv_key",
            fullName = "Married Couple",
            birthday = LocalDate.of(1990, 5, 20),
            anniversary = LocalDate.of(2020, 5, 25) // 10 days after today (May 15)
        )

        val uiModel = mapper.toUiModelForEvent(contact, today, EventType.ANNIVERSARY)

        assertThat(uiModel.daysUntilNext).isEqualTo(10)
        assertThat(uiModel.nextAge).isEqualTo(4) // 2024 - 2020
        assertThat(uiModel.isToday).isFalse()
        // Dates with years should be formatted with standard date formatter
        assertThat(uiModel.dateText).contains("2020")
    }

    @Test
    fun toUiModelForEvent_mapsNameDayCorrectly() {
        val contact = Contact(
            contactId = "nd_1",
            lookupKey = "nd_key",
            fullName = "Saint Name",
            nameDay = LocalDate.of(NO_YEAR_MARKER, 5, 18) // 3 days after today (May 15)
        )

        val uiModel = mapper.toUiModelForEvent(contact, today, EventType.NAME_DAY)

        assertThat(uiModel.daysUntilNext).isEqualTo(3)
        assertThat(uiModel.nextAge).isNull() // Name day with NO_YEAR_MARKER has no age
        assertThat(uiModel.isToday).isFalse()
        // No year should be included in the text
        assertThat(uiModel.dateText).doesNotContain(NO_YEAR_MARKER.toString())
    }

    @Test
    fun toUiModelForEvent_handlesNullEventsCorrectly() {
        val contact = Contact(
            contactId = "empty_1",
            lookupKey = "empty_key",
            fullName = "Empty Event Person",
            anniversary = null,
            nameDay = null
        )

        val uiModelAnniv = mapper.toUiModelForEvent(contact, today, EventType.ANNIVERSARY)
        assertThat(uiModelAnniv.daysUntilNext).isNull()
        assertThat(uiModelAnniv.dateText).isEqualTo("-")

        val uiModelNameDay = mapper.toUiModelForEvent(contact, today, EventType.NAME_DAY)
        assertThat(uiModelNameDay.daysUntilNext).isNull()
        assertThat(uiModelNameDay.dateText).isEqualTo("-")
    }

    // ────────────────────────────────────────────────────────────────
    // BirthdayTier.from(nextAge?) – Unit-Tests
    // ────────────────────────────────────────────────────────────────

    @Test
    fun `from - null returns REGULAR`() {
        assertThat(BirthdayTier.from(null)).isEqualTo(BirthdayTier.REGULAR)
    }

    @Test
    fun `from - age 27 returns REGULAR`() {
        assertThat(BirthdayTier.from(27)).isEqualTo(BirthdayTier.REGULAR)
    }

    @Test
    fun `from - age 10 returns MILESTONE_GOLD`() {
        assertThat(BirthdayTier.from(10)).isEqualTo(BirthdayTier.MILESTONE_GOLD)
    }

    @Test
    fun `from - age 30 returns MILESTONE_GOLD`() {
        assertThat(BirthdayTier.from(30)).isEqualTo(BirthdayTier.MILESTONE_GOLD)
    }

    @Test
    fun `from - age 25 returns MILESTONE_SILVER`() {
        assertThat(BirthdayTier.from(25)).isEqualTo(BirthdayTier.MILESTONE_SILVER)
    }

    @Test
    fun `from - single-digit ages including 0 and 5 return CHILD`() {
        for (age in 0..9) {
            assertThat(BirthdayTier.from(age)).isEqualTo(BirthdayTier.CHILD)
        }
    }

    // ────────────────────────────────────────────────────────────────
    // Integrations-Tests: ContactUiMapper setzt birthdayTier korrekt
    // ────────────────────────────────────────────────────────────────

    @Test
    fun `toUiModel - age 30 (today) maps to MILESTONE_GOLD`() {
        val contact = Contact(
            contactId = "1", lookupKey = "k1", fullName = "Gold Person",
            birthday = LocalDate.of(1994, 5, 15)
        )
        val model = mapper.toUiModel(contact, today)
        assertThat(model.birthdayTier).isEqualTo(BirthdayTier.MILESTONE_GOLD)
    }

    @Test
    fun `mapToUiModels - handles couple-merging and sorting`() {
        val contacts = listOf(
            Contact(
                contactId = "1", lookupKey = "k1", fullName = "Alice",
                imageUri = "content://alice",
                anniversary = today.plusDays(3), spouseLookupKey = "k2",
            ),
            Contact(
                contactId = "2", lookupKey = "k2", fullName = "Bob",
                imageUri = "content://bob",
                anniversary = today.plusDays(3), spouseLookupKey = "k1",
            ),
            Contact(
                contactId = "3", lookupKey = "k3", fullName = "Single",
                anniversary = today.plusDays(1),
            )
        )

        val result = mapper.mapToUiModels(
            contacts = contacts,
            today = today,
            selectedLabel = ContactLabels.LABEL_ANNIVERSARY,
            labelsEnabled = true,
            otherEventsEnabled = true
        )

        assertThat(result).hasSize(2)
        // Sorted by daysUntilNext (Single is 1 day, Couple is 3 days)
        assertThat(result[0].fullName).isEqualTo("Single")
        assertThat(result[0].secondLookupKey).isNull()
        assertThat(result[1].fullName).isEqualTo("Alice & Bob")
        assertThat(result[1].isCouple).isTrue()
        assertThat(result[1].lookupKey).isEqualTo("k1")
        assertThat(result[1].secondLookupKey).isEqualTo("k2")
        assertThat(result[1].imageUri).isEqualTo("content://alice")
        assertThat(result[1].secondImageUri).isEqualTo("content://bob")
    }

    @Test
    fun `mapToUiModels - preserves birthdayTier for couple-merged anniversaries`() {
        val contacts = listOf(
            // 50th golden anniversary (2024 - 1974 = 50 -> MILESTONE_GOLD)
            Contact(
                contactId = "1", lookupKey = "k1", fullName = "Alice Gold",
                anniversary = LocalDate.of(1974, 5, 20), spouseLookupKey = "k2",
            ),
            Contact(
                contactId = "2", lookupKey = "k2", fullName = "Bob Gold",
                anniversary = LocalDate.of(1974, 5, 20), spouseLookupKey = "k1",
            ),
            // 25th silver anniversary (2024 - 1999 = 25 -> MILESTONE_SILVER)
            Contact(
                contactId = "3", lookupKey = "k3", fullName = "Clara Silver",
                anniversary = LocalDate.of(1999, 5, 25), spouseLookupKey = "k4",
            ),
            Contact(
                contactId = "4", lookupKey = "k4", fullName = "David Silver",
                anniversary = LocalDate.of(1999, 5, 25), spouseLookupKey = "k3",
            ),
        )

        val result = mapper.mapToUiModels(
            contacts = contacts,
            today = today,
            selectedLabel = ContactLabels.LABEL_ANNIVERSARY,
            labelsEnabled = true,
            otherEventsEnabled = true,
        )

        assertThat(result).hasSize(2)
        assertThat(result[0].isCouple).isTrue()
        assertThat(result[0].nextAge).isEqualTo(50)
        assertThat(result[0].birthdayTier).isEqualTo(BirthdayTier.MILESTONE_GOLD)

        assertThat(result[1].isCouple).isTrue()
        assertThat(result[1].nextAge).isEqualTo(25)
        assertThat(result[1].birthdayTier).isEqualTo(BirthdayTier.MILESTONE_SILVER)
    }

    @Test
    fun `toUiModel - reacts immediately to default Locale changes on same instance`() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.ENGLISH)
            val contactWithYear = Contact(
                contactId = "loc_1",
                lookupKey = "loc_key_1",
                fullName = "Locale Test",
                birthday = LocalDate.of(1990, 5, 20),
            )
            val contactWithoutYear = Contact(
                contactId = "loc_2",
                lookupKey = "loc_key_2",
                fullName = "Locale No Year",
                birthday = LocalDate.of(NO_YEAR_MARKER, 5, 20),
            )

            val englishWithYear = mapper.toUiModel(contactWithYear, today)
            val englishWithoutYear = mapper.toUiModel(contactWithoutYear, today)
            assertThat(englishWithYear.dateText).contains("May")
            assertThat(englishWithYear.monthName).isEqualTo("May")
            assertThat(englishWithoutYear.dateText).isEqualTo("20 May")

            // Switch to German on the exact same mapper instance
            Locale.setDefault(Locale.GERMAN)
            val germanWithYear = mapper.toUiModel(contactWithYear, today)
            val germanWithoutYear = mapper.toUiModel(contactWithoutYear, today)
            assertThat(germanWithYear.dateText).contains("Mai")
            assertThat(germanWithYear.monthName).isEqualTo("Mai")
            assertThat(germanWithoutYear.dateText).isEqualTo("20. Mai")

            // Switch back to English on the same instance
            Locale.setDefault(Locale.ENGLISH)
            val backToEnglish = mapper.toUiModel(contactWithYear, today)
            assertThat(backToEnglish.dateText).contains("May")
            assertThat(backToEnglish.monthName).isEqualTo("May")
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun `mapToUiModels - showOtherEventsInHomeList true combines birthdays and other events chronologically`() {
        val customKey = ContactLabels.customEventLabel("Jahrestag")
        val disabledKey = ContactLabels.customEventLabel("DisabledEvent")

        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Alice",
                birthday = LocalDate.of(1990, 5, 25),       // +10 days
                anniversary = LocalDate.of(2020, 5, 18),    // +3 days
                nameDay = LocalDate.of(NO_YEAR_MARKER, 5, 20), // +5 days
                customEvents = mapOf(
                    customKey to LocalDate.of(2019, 5, 16),   // +1 day
                    disabledKey to LocalDate.of(2018, 5, 17), // disabled
                ),
                labels = listOf("Familie"),
                spouseLookupKey = "k2",
            ),
            Contact(
                contactId = "2",
                lookupKey = "k2",
                fullName = "Bob",
                birthday = LocalDate.of(1988, 5, 22),       // +7 days
                anniversary = LocalDate.of(2020, 5, 18),    // +3 days (merged with Alice)
                labels = listOf("Freunde"),
                spouseLookupKey = "k1",
            ),
        )

        val mergedResult = mapper.mapToUiModels(
            contacts = contacts,
            today = today,
            selectedLabel = null,
            labelsEnabled = true,
            otherEventsEnabled = true,
            disabledOtherEventLabels = setOf(disabledKey),
            showOtherEventsInHomeList = true,
        )

        // Expected chronological order:
        // 1. Alice custom event (+1d)
        // 2. Alice & Bob anniversary (+3d)
        // 3. Alice name day (+5d)
        // 4. Bob birthday (+7d)
        // 5. Alice birthday (+10d)
        assertThat(mergedResult).hasSize(5)
        assertThat(mergedResult.map { it.id }.distinct()).hasSize(5)

        assertThat(mergedResult[0].fullName).isEqualTo("Alice")
        assertThat(mergedResult[0].eventType).isEqualTo(EventType.CUSTOM)
        assertThat(mergedResult[0].eventKey).isEqualTo(customKey)
        assertThat(mergedResult[0].daysUntilNext).isEqualTo(1)
        assertThat(mergedResult[0].labels).containsExactly("Familie")

        assertThat(mergedResult[1].fullName).isEqualTo("Alice & Bob")
        assertThat(mergedResult[1].eventType).isEqualTo(EventType.ANNIVERSARY)
        assertThat(mergedResult[1].eventKey).isEqualTo(ContactLabels.LABEL_ANNIVERSARY)
        assertThat(mergedResult[1].isCouple).isTrue()
        assertThat(mergedResult[1].daysUntilNext).isEqualTo(3)
        assertThat(mergedResult[1].labels).containsExactly("Familie", "Freunde")

        assertThat(mergedResult[2].fullName).isEqualTo("Alice")
        assertThat(mergedResult[2].eventType).isEqualTo(EventType.NAME_DAY)
        assertThat(mergedResult[2].eventKey).isEqualTo(ContactLabels.LABEL_NAME_DAY)
        assertThat(mergedResult[2].daysUntilNext).isEqualTo(5)

        assertThat(mergedResult[3].fullName).isEqualTo("Bob")
        assertThat(mergedResult[3].eventType).isEqualTo(EventType.BIRTHDAY)
        assertThat(mergedResult[3].eventKey).isNull()
        assertThat(mergedResult[3].daysUntilNext).isEqualTo(7)

        assertThat(mergedResult[4].fullName).isEqualTo("Alice")
        assertThat(mergedResult[4].eventType).isEqualTo(EventType.BIRTHDAY)
        assertThat(mergedResult[4].eventKey).isNull()
        assertThat(mergedResult[4].daysUntilNext).isEqualTo(10)
    }

    @Test
    fun `mapToUiModels - showOtherEventsInHomeList false keeps only birthdays when selectedLabel is null`() {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Alice",
                birthday = LocalDate.of(1990, 5, 25),
                anniversary = LocalDate.of(2020, 5, 18),
                nameDay = LocalDate.of(NO_YEAR_MARKER, 5, 20),
            ),
        )

        val result = mapper.mapToUiModels(
            contacts = contacts,
            today = today,
            selectedLabel = null,
            labelsEnabled = true,
            otherEventsEnabled = true,
            showOtherEventsInHomeList = false,
        )

        assertThat(result).hasSize(1)
        assertThat(result[0].eventType).isEqualTo(EventType.BIRTHDAY)
        assertThat(result[0].daysUntilNext).isEqualTo(10)
    }

    @Test
    fun `mapToUiModels - showOtherEventsInHomeList true does not mix events into LABEL_NO_BIRTHDAY`() {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "No Birthday With Anniversary",
                birthday = null,
                anniversary = LocalDate.of(2020, 5, 18),
            ),
        )

        val result = mapper.mapToUiModels(
            contacts = contacts,
            today = today,
            selectedLabel = ContactLabels.LABEL_NO_BIRTHDAY,
            labelsEnabled = true,
            otherEventsEnabled = true,
            showOtherEventsInHomeList = true,
        )

        assertThat(result).hasSize(1)
        assertThat(result[0].eventType).isEqualTo(EventType.BIRTHDAY)
        assertThat(result[0].dateText).isEqualTo("-")
    }

    @Test
    fun `mapToUiModels - assigns resolved event colors to non-birthday events and null to birthdays`() {
        val customKey = ContactLabels.customEventLabel("Jahrestag")
        val colors = mapOf(
            ContactLabels.LABEL_ANNIVERSARY to 0xFFD81B60.toInt(),
            ContactLabels.LABEL_NAME_DAY to 0xFF457B9D.toInt(),
            customKey to 0xFF4CAF50.toInt(),
        )
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Alice",
                birthday = LocalDate.of(1990, 5, 25),
                anniversary = LocalDate.of(2020, 5, 18),
                nameDay = LocalDate.of(NO_YEAR_MARKER, 5, 20),
                customEvents = mapOf(customKey to LocalDate.of(2022, 5, 22)),
                spouseLookupKey = "k2",
            ),
            Contact(
                contactId = "2",
                lookupKey = "k2",
                fullName = "Bob",
                anniversary = LocalDate.of(2020, 5, 18),
                spouseLookupKey = "k1",
            ),
        )

        val result = mapper.mapToUiModels(
            contacts = contacts,
            today = today,
            selectedLabel = null,
            labelsEnabled = true,
            otherEventsEnabled = true,
            showOtherEventsInHomeList = true,
            eventColorResolver = { key -> colors.getValue(key) },
        )

        assertThat(result.first { it.eventType == EventType.BIRTHDAY }.eventColor).isNull()
        val coupleAnniversary = result.first { it.eventType == EventType.ANNIVERSARY }
        assertThat(coupleAnniversary.isCouple).isTrue()
        assertThat(coupleAnniversary.eventColor).isEqualTo(0xFFD81B60.toInt())
        assertThat(result.first { it.eventType == EventType.NAME_DAY }.eventColor).isEqualTo(0xFF457B9D.toInt())
        assertThat(result.first { it.eventType == EventType.CUSTOM }.eventColor).isEqualTo(0xFF4CAF50.toInt())
    }

    @Test
    fun `mapToUiModels merges manually linked symmetrical couple even when only one partner has anniversary`() {
        val contacts = listOf(
            Contact(
                contactId = "1",
                lookupKey = "k1",
                fullName = "Max Mustermann",
                anniversary = LocalDate.of(2015, 6, 15),
                spouseLookupKey = "k2",
            ),
            Contact(
                contactId = "2",
                lookupKey = "k2",
                fullName = "Erika Mustermann",
                anniversary = null,
                spouseLookupKey = "k1",
            ),
        )

        val result = mapper.mapToUiModels(
            contacts = contacts,
            today = today,
            selectedLabel = ContactLabels.LABEL_ANNIVERSARY,
            labelsEnabled = true,
            otherEventsEnabled = true,
        )

        assertThat(result).hasSize(1)
        val merged = result.single()
        assertThat(merged.isCouple).isTrue()
        assertThat(merged.fullName).isEqualTo("Max & Erika Mustermann")
        assertThat(merged.secondLookupKey).isEqualTo("k2")
    }
}
