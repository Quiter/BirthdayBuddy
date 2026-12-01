package com.heckmannch.birthdaybuddy.ui.screens.home.components.list

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.window.core.layout.WindowSizeClass
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.ui.components.layout.LocalWindowSizeClass
import com.heckmannch.birthdaybuddy.ui.model.ContactUiModel
import com.heckmannch.birthdaybuddy.ui.model.SampleData
import com.heckmannch.birthdaybuddy.ui.screens.home.HomeActions
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Compose UI tests for [BirthdayDetailPane] verifying event-type-specific rendering,
 * read-only protection of non-birthday events, and accurate `hasBirthday` wiring in
 * [com.heckmannch.birthdaybuddy.ui.screens.home.components.actions.ContactActionRow].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BirthdayDetailPaneTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun birthdayEvent_displaysBirthdayLabelsAndOpensBirthdayPickerOnClick() {
        var pickerCalls = 0
        var capturedYear: Int? = null
        var capturedMonth = -1
        var capturedDay = -1

        val contact = SampleData.contact1.copy(
            birthday = LocalDate.of(1991, 8, 15),
            nextAge = 35,
            daysUntilNext = 12,
            isToday = false,
            eventType = EventType.BIRTHDAY,
            eventKey = null,
        )

        setDetailPaneContent(
            contact = contact,
            actions = HomeActions(
                onOpenBirthdayPicker = { _, year, month, day ->
                    pickerCalls++
                    capturedYear = year
                    capturedMonth = month
                    capturedDay = day
                },
            ),
        )

        composeRule.onNodeWithText("Birthday").assertIsDisplayed()
        composeRule.onNodeWithText("in 12 d.").assertIsDisplayed()
        composeRule.onNodeWithText("Upcoming age").assertIsDisplayed()
        composeRule.onNodeWithText("turns 35").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Edit birthday").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add birthday").assertDoesNotExist()

        composeRule.onNodeWithText("Birthday").performClick()
        assertThat(pickerCalls).isEqualTo(1)
        assertThat(capturedYear).isEqualTo(1991)
        assertThat(capturedMonth).isEqualTo(8)
        assertThat(capturedDay).isEqualTo(15)

        composeRule.onNodeWithText("turns 35").performClick()
        assertThat(pickerCalls).isEqualTo(2)
    }

    @Test
    fun anniversaryWithYears_displaysEventYearsAndDoesNotTriggerBirthdayPicker() {
        var pickerCalls = 0

        val contact = SampleData.contact1.copy(
            birthday = LocalDate.of(1990, 5, 1),
            dateText = "20 June 2016",
            nextAge = 10,
            daysUntilNext = 14,
            isToday = false,
            eventType = EventType.ANNIVERSARY,
            eventKey = ContactLabels.LABEL_ANNIVERSARY,
        )

        setDetailPaneContent(
            contact = contact,
            actions = HomeActions(
                onOpenBirthdayPicker = { _, _, _, _ -> pickerCalls++ },
            ),
        )

        composeRule.onNodeWithText("Anniversary").assertIsDisplayed()
        composeRule.onNodeWithText("in 14 d.").assertIsDisplayed()
        composeRule.onNodeWithText("Years").assertIsDisplayed()
        composeRule.onNodeWithText("10 years").assertIsDisplayed()

        composeRule.onNodeWithText("Birthday").assertDoesNotExist()
        composeRule.onNodeWithText("Upcoming age").assertDoesNotExist()
        composeRule.onNodeWithText("turns 10").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Edit birthday").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Add birthday").assertDoesNotExist()

        composeRule.onNodeWithText("Anniversary").assertHasNoClickAction()
        composeRule.onNodeWithText("10 years").assertHasNoClickAction()
        composeRule.onNodeWithText("Anniversary").performClick()
        composeRule.onNodeWithText("10 years").performClick()
        assertThat(pickerCalls).isEqualTo(0)
    }

    @Test
    fun nameDayWithoutBirthday_displaysNameDayAndShowsAddBirthdayAction() {
        var pickerCalls = 0
        var capturedLookupKey: String? = null

        val contact = SampleData.contact2.copy(
            birthday = null,
            dateText = "6 December",
            nextAge = null,
            daysUntilNext = 7,
            isToday = false,
            eventType = EventType.NAME_DAY,
            eventKey = ContactLabels.LABEL_NAME_DAY,
        )

        setDetailPaneContent(
            contact = contact,
            actions = HomeActions(
                onOpenBirthdayPicker = { lookupKey, _, _, _ ->
                    pickerCalls++
                    capturedLookupKey = lookupKey
                },
            ),
        )

        composeRule.onNodeWithText("Name Day").assertIsDisplayed()
        composeRule.onNodeWithText("in 7 d.").assertIsDisplayed()

        composeRule.onNodeWithText("Birthday").assertDoesNotExist()
        composeRule.onNodeWithText("Upcoming age").assertDoesNotExist()
        composeRule.onNodeWithText("Years").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Edit birthday").assertDoesNotExist()

        // Tapping the Name Day row must NOT open the birthday picker
        composeRule.onNodeWithText("Name Day").assertHasNoClickAction()
        composeRule.onNodeWithText("Name Day").performClick()
        assertThat(pickerCalls).isEqualTo(0)

        // ContactActionRow must still offer "Add birthday" because contact.birthday == null
        val addBirthdayButton = composeRule.onNodeWithContentDescription("Add birthday")
        addBirthdayButton.assertIsDisplayed()
        addBirthdayButton.assertHasClickAction()
        addBirthdayButton.performClick()

        assertThat(pickerCalls).isEqualTo(1)
        assertThat(capturedLookupKey).isEqualTo(contact.lookupKey)
    }

    @Test
    fun customEventWithSingleYear_displaysCustomTitleSingularYearAndBlocksEventRowClick() {
        var pickerCalls = 0

        val contact = SampleData.contact1.copy(
            birthday = null,
            dateText = "1 March 2025",
            nextAge = 1,
            daysUntilNext = 3,
            isToday = false,
            eventType = EventType.CUSTOM,
            eventKey = ContactLabels.customEventLabel("Work Anniversary"),
        )

        setDetailPaneContent(
            contact = contact,
            actions = HomeActions(
                onOpenBirthdayPicker = { _, _, _, _ -> pickerCalls++ },
            ),
        )

        composeRule.onNodeWithText("Work Anniversary").assertIsDisplayed()
        composeRule.onNodeWithText("Years").assertIsDisplayed()
        composeRule.onNodeWithText("1 year").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Edit birthday").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Add birthday").assertIsDisplayed()

        composeRule.onNodeWithText("Work Anniversary").performClick()
        composeRule.onNodeWithText("1 year").performClick()
        assertThat(pickerCalls).isEqualTo(0)
    }

    private fun setDetailPaneContent(
        contact: ContactUiModel,
        actions: HomeActions,
    ) {
        composeRule.setContent {
            BirthdayBuddyTheme {
                CompositionLocalProvider(
                    LocalWindowSizeClass provides WindowSizeClass(360, 640),
                ) {
                    BirthdayDetailPane(
                        contact = contact,
                        newlyAddedIdeaId = null,
                        actions = actions,
                        onClose = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }
}
