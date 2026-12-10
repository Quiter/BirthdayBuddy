package com.heckmannch.birthdaybuddy.screenshot.playstore

import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.GiftIdea
import com.heckmannch.birthdaybuddy.domain.model.NotificationRule
import com.heckmannch.birthdaybuddy.ui.model.BirthdayTier
import com.heckmannch.birthdaybuddy.ui.model.ContactUiModel
import com.heckmannch.birthdaybuddy.ui.model.HomeUiState
import com.heckmannch.birthdaybuddy.ui.model.LabelManagementModel
import com.heckmannch.birthdaybuddy.ui.screens.home.HomeActions
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.labels.LabelItemUiModel
import com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.labels.LabelUiState
import java.time.LocalDate

/**
 * Curated, completely fictional English sample dataset used exclusively for
 * Play Store screenshot generation.
 */
object PlayStoreSampleData {

    val oliviaHarper = ContactUiModel(
        id = "1",
        contactId = "1",
        lookupKey = "playstore_k1",
        fullName = "Olivia Harper",
        dateText = "May 14, 1996",
        monthName = "May",
        imageUri = null,
        phoneNumber = "+1 555 234 5678",
        initials = "OH",
        nextAge = 30,
        daysUntilNext = 0,
        isToday = true,
        isFavorite = true,
        hasWhatsApp = true,
        hasSignal = true,
        labels = listOf("Friends", "College"),
        giftIdeas = listOf(
            GiftIdea(id = "g1", text = "Ceramic espresso cups", isChecked = true),
            GiftIdea(id = "g2", text = "Vintage vinyl record", isChecked = false),
            GiftIdea(id = "g3", text = "Art museum membership", isChecked = false),
        ),
        birthday = LocalDate.of(1996, 5, 14),
        birthdayTier = BirthdayTier.MILESTONE_GOLD,
    )

    val liamAndMaya = ContactUiModel(
        id = "2",
        contactId = "2",
        lookupKey = "playstore_k2",
        fullName = "Liam & Maya",
        dateText = "May 16",
        monthName = "May",
        imageUri = null,
        phoneNumber = "+1 555 876 5432",
        initials = "LB",
        nextAge = 5,
        daysUntilNext = 2,
        isToday = false,
        isFavorite = true,
        hasWhatsApp = true,
        hasSignal = false,
        labels = listOf("Family"),
        giftIdeas = listOf(
            GiftIdea(id = "g5", text = "Sparkling rosé", isChecked = false),
            GiftIdea(id = "g6", text = "Weekend brunch voucher", isChecked = true),
        ),
        birthday = LocalDate.of(2021, 5, 16),
        secondLookupKey = "playstore_k2b",
        secondImageUri = null,
        secondInitials = "MB",
        secondFullName = "Maya Brooks",
        isCouple = true,
        birthdayTier = BirthdayTier.REGULAR,
        eventType = EventType.ANNIVERSARY,
    )

    val noahBennett = ContactUiModel(
        id = "3",
        contactId = "3",
        lookupKey = "playstore_k3",
        fullName = "Noah Bennett",
        dateText = "May 19",
        monthName = "May",
        imageUri = null,
        phoneNumber = null,
        initials = "NB",
        nextAge = 7,
        daysUntilNext = 5,
        isToday = false,
        isFavorite = false,
        hasWhatsApp = false,
        hasSignal = false,
        labels = listOf("Family"),
        giftIdeas = listOf(
            GiftIdea(id = "g7", text = "LEGO Space Shuttle", isChecked = false),
        ),
        birthday = LocalDate.of(2019, 5, 19),
        birthdayTier = BirthdayTier.CHILD,
    )

    val sophiaChen = ContactUiModel(
        id = "4",
        contactId = "4",
        lookupKey = "playstore_k4",
        fullName = "Sophia Chen",
        dateText = "May 23",
        monthName = "May",
        imageUri = null,
        phoneNumber = "+1 555 345 6789",
        initials = "SC",
        nextAge = 25,
        daysUntilNext = 9,
        isToday = false,
        isFavorite = true,
        hasWhatsApp = true,
        hasSignal = true,
        labels = listOf("Friends", "Work"),
        giftIdeas = listOf(
            GiftIdea(id = "g8", text = "Matcha starter kit", isChecked = false),
        ),
        birthday = LocalDate.of(2001, 5, 23),
        birthdayTier = BirthdayTier.MILESTONE_SILVER,
    )

    val marcusVance = ContactUiModel(
        id = "5",
        contactId = "5",
        lookupKey = "playstore_k5",
        fullName = "Marcus Vance",
        dateText = "Jun 1",
        monthName = "June",
        imageUri = null,
        phoneNumber = "+1 555 654 3210",
        initials = "MV",
        nextAge = 34,
        daysUntilNext = 18,
        isToday = false,
        isFavorite = false,
        hasWhatsApp = true,
        hasSignal = false,
        labels = listOf("Work"),
        giftIdeas = emptyList(),
        birthday = LocalDate.of(1992, 6, 1),
        birthdayTier = BirthdayTier.REGULAR,
    )

    val emmaWilson = ContactUiModel(
        id = "6",
        contactId = "6",
        lookupKey = "playstore_k6",
        fullName = "Emma Wilson",
        dateText = "Jun 10",
        monthName = "June",
        imageUri = null,
        phoneNumber = "+1 555 789 0123",
        initials = "EW",
        nextAge = 40,
        daysUntilNext = 27,
        isToday = false,
        isFavorite = false,
        hasWhatsApp = false,
        hasSignal = true,
        labels = listOf("Running Club", "Friends"),
        giftIdeas = listOf(
            GiftIdea(id = "g9", text = "Running hydration vest", isChecked = false),
        ),
        birthday = LocalDate.of(1986, 6, 10),
        birthdayTier = BirthdayTier.MILESTONE_GOLD,
    )

    val danielKim = ContactUiModel(
        id = "7",
        contactId = "7",
        lookupKey = "playstore_k7",
        fullName = "Daniel Kim",
        dateText = "Jun 21",
        monthName = "June",
        imageUri = null,
        phoneNumber = "+1 555 432 1098",
        initials = "DK",
        nextAge = 29,
        daysUntilNext = 38,
        isToday = false,
        isFavorite = false,
        hasWhatsApp = true,
        hasSignal = false,
        labels = listOf("Work"),
        giftIdeas = emptyList(),
        birthday = LocalDate.of(1997, 6, 21),
        birthdayTier = BirthdayTier.REGULAR,
    )

    val claireJenkins = ContactUiModel(
        id = "8",
        contactId = "8",
        lookupKey = "playstore_k8",
        fullName = "Claire Jenkins",
        dateText = "Jul 4",
        monthName = "July",
        imageUri = null,
        phoneNumber = "+1 555 998 8776",
        initials = "CJ",
        nextAge = 60,
        daysUntilNext = 51,
        isToday = false,
        isFavorite = true,
        hasWhatsApp = false,
        hasSignal = false,
        labels = listOf("Family"),
        giftIdeas = listOf(
            GiftIdea(id = "g10", text = "Botanical garden tour", isChecked = false),
        ),
        birthday = LocalDate.of(1966, 7, 4),
        birthdayTier = BirthdayTier.MILESTONE_GOLD,
    )

    val chloeTaylor = ContactUiModel(
        id = "9",
        contactId = "9",
        lookupKey = "playstore_k9",
        fullName = "Chloe Taylor",
        dateText = "Jul 19",
        monthName = "July",
        imageUri = null,
        phoneNumber = null,
        initials = "CT",
        nextAge = 19,
        daysUntilNext = 66,
        isToday = false,
        isFavorite = false,
        hasWhatsApp = false,
        hasSignal = false,
        labels = listOf("College"),
        giftIdeas = emptyList(),
        birthday = LocalDate.of(2007, 7, 19),
        birthdayTier = BirthdayTier.REGULAR,
    )

    val sampleContacts = listOf(
        oliviaHarper,
        liamAndMaya,
        noahBennett,
        sophiaChen,
        marcusVance,
        emmaWilson,
        danielKim,
        claireJenkins,
        chloeTaylor,
    )

    val homeUiState = HomeUiState(
        contacts = sampleContacts,
        availableLabels = listOf("Family", "Friends", "Work", "College", "Running Club"),
        hasContactPermission = true,
    )

    val searchFilteredHomeUiState = HomeUiState(
        contacts = listOf(liamAndMaya, marcusVance, emmaWilson),
        searchQuery = "Ma",
        isSearchActive = true,
        availableLabels = listOf("Family", "Friends", "Work", "College", "Running Club"),
        hasContactPermission = true,
    )

    val labelUiState = LabelUiState(
        labelsEnabled = true,
        hideEmptyLabels = false,
        activeLabels = listOf(
            LabelItemUiModel(
                label = LabelManagementModel(
                    name = "Family",
                    isHiddenFromFilter = false,
                    isIgnored = false,
                    isSystem = true,
                    notificationsEnabled = true,
                    showInWidget = true,
                ),
                contactsCount = 3,
            ),
            LabelItemUiModel(
                label = LabelManagementModel(
                    name = "Friends",
                    isHiddenFromFilter = false,
                    isIgnored = false,
                    isSystem = false,
                    notificationsEnabled = true,
                    showInWidget = true,
                ),
                contactsCount = 3,
            ),
            LabelItemUiModel(
                label = LabelManagementModel(
                    name = "Work",
                    isHiddenFromFilter = false,
                    isIgnored = false,
                    isSystem = false,
                    notificationsEnabled = true,
                    showInWidget = false,
                ),
                contactsCount = 3,
            ),
            LabelItemUiModel(
                label = LabelManagementModel(
                    name = "Running Club",
                    isHiddenFromFilter = false,
                    isIgnored = false,
                    isSystem = false,
                    notificationsEnabled = false,
                    showInWidget = false,
                ),
                contactsCount = 1,
            ),
        ),
        otherEventLabels = listOf(
            LabelItemUiModel(
                label = LabelManagementModel(
                    name = ContactLabels.LABEL_ANNIVERSARY,
                    isHiddenFromFilter = false,
                    isIgnored = false,
                    isSystem = false,
                    notificationsEnabled = true,
                    showInWidget = true,
                ),
                contactsCount = 2,
            ),
            LabelItemUiModel(
                label = LabelManagementModel(
                    name = ContactLabels.customEventLabel("Graduation"),
                    isHiddenFromFilter = false,
                    isIgnored = false,
                    isSystem = false,
                    notificationsEnabled = true,
                    showInWidget = true,
                ),
                contactsCount = 1,
            ),
        ),
        hiddenLabels = listOf(
            LabelItemUiModel(
                label = LabelManagementModel(
                    name = "Acquaintances",
                    isHiddenFromFilter = true,
                    isIgnored = false,
                    isSystem = false,
                    notificationsEnabled = false,
                    showInWidget = false,
                ),
                contactsCount = 4,
            ),
        ),
        allLabeledContactsCount = sampleContacts.size,
    )

    val notificationRules = listOf(
        NotificationRule(daysBefore = 0, hour = 8, minute = 0),
        NotificationRule(daysBefore = 1, hour = 9, minute = 30),
        NotificationRule(daysBefore = 7, hour = 10, minute = 0),
    )

    val noOpActions = HomeActions.previewDefaults()
}
