package com.heckmannch.birthdaybuddy.ui.screens.home.components.list

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.domain.model.ContactLabels
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.ThemeAccent
import com.heckmannch.birthdaybuddy.domain.model.ThemeMode
import com.heckmannch.birthdaybuddy.ui.model.BirthdayTier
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

/**
 * Verifies that [BirthdayStatus] adopts the exact text formatting (typography, weight, shadow,
 * color, and vertical alignment) of [BirthdayItem]'s card content across themes and birthday tiers.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BirthdayStatusTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun birthdayStatus_matchesItemTextFormatting_inLightTheme() {
        assertStatusMatchesItemFormatting(
            themeMode = ThemeMode.LIGHT,
            themeAmoled = false,
            themeAccent = ThemeAccent.BLUE,
            contact = SampleData.contact1.copy(
                isToday = false,
                nextAge = 30,
                daysUntilNext = 5,
                birthdayTier = BirthdayTier.REGULAR,
            ),
            expectedStatusTitle = "turns 30",
            expectedStatusSubtitle = "in 5 d.",
        )
    }

    @Test
    fun birthdayStatus_matchesItemTextFormatting_inDarkTheme() {
        assertStatusMatchesItemFormatting(
            themeMode = ThemeMode.DARK,
            themeAmoled = false,
            themeAccent = ThemeAccent.GREEN,
            contact = SampleData.contact1.copy(
                isToday = false,
                nextAge = 30,
                daysUntilNext = 5,
                birthdayTier = BirthdayTier.REGULAR,
            ),
            expectedStatusTitle = "turns 30",
            expectedStatusSubtitle = "in 5 d.",
        )
    }

    @Test
    fun birthdayStatus_matchesItemTextFormatting_inAmoledTheme() {
        assertStatusMatchesItemFormatting(
            themeMode = ThemeMode.DARK,
            themeAmoled = true,
            themeAccent = ThemeAccent.RED,
            contact = SampleData.contact1.copy(
                isToday = false,
                nextAge = 30,
                daysUntilNext = 5,
                birthdayTier = BirthdayTier.REGULAR,
            ),
            expectedStatusTitle = "turns 30",
            expectedStatusSubtitle = "in 5 d.",
        )
    }

    @Test
    fun birthdayStatus_matchesItemTextFormatting_forTodayGoldInDarkTheme() {
        assertStatusMatchesItemFormatting(
            themeMode = ThemeMode.DARK,
            themeAmoled = false,
            themeAccent = ThemeAccent.PURPLE,
            contact = SampleData.contact1.copy(
                isToday = true,
                nextAge = 30,
                daysUntilNext = 0,
                birthdayTier = BirthdayTier.MILESTONE_GOLD,
            ),
            expectedStatusTitle = "turns 30",
            expectedStatusSubtitle = "Today!",
        )
    }

    @Test
    fun birthdayStatus_matchesItemTextFormatting_forTodaySilverInLightTheme() {
        assertStatusMatchesItemFormatting(
            themeMode = ThemeMode.LIGHT,
            themeAmoled = false,
            themeAccent = ThemeAccent.ORANGE,
            contact = SampleData.contact2.copy(
                isToday = true,
                nextAge = 25,
                daysUntilNext = 0,
                birthdayTier = BirthdayTier.MILESTONE_SILVER,
            ),
            expectedStatusTitle = "turns 25",
            expectedStatusSubtitle = "Today!",
        )
    }

    @Test
    fun birthdayStatus_matchesItemTextFormatting_forTodayRegularInDarkTheme() {
        assertStatusMatchesItemFormatting(
            themeMode = ThemeMode.DARK,
            themeAmoled = false,
            themeAccent = ThemeAccent.BLUE,
            contact = SampleData.contact2.copy(
                isToday = true,
                nextAge = 27,
                daysUntilNext = 0,
                birthdayTier = BirthdayTier.REGULAR,
            ),
            expectedStatusTitle = "turns 27",
            expectedStatusSubtitle = "Today!",
        )
    }

    @Test
    fun birthdayStatus_matchesItemTextFormatting_forTodayChildInLightTheme() {
        assertStatusMatchesItemFormatting(
            themeMode = ThemeMode.LIGHT,
            themeAmoled = false,
            themeAccent = ThemeAccent.PINK,
            contact = SampleData.contact3.copy(
                isToday = true,
                nextAge = 5,
                daysUntilNext = 0,
                birthdayTier = BirthdayTier.CHILD,
            ),
            expectedStatusTitle = "turns 5",
            expectedStatusSubtitle = "Today!",
        )
    }

    @Test
    fun birthdayStatus_displaysEventYearsPlural_forAnniversaryEvent() {
        assertStatusMatchesItemFormatting(
            themeMode = ThemeMode.LIGHT,
            themeAmoled = false,
            themeAccent = ThemeAccent.BLUE,
            contact = SampleData.contact1.copy(
                isToday = false,
                nextAge = 10,
                daysUntilNext = 5,
                birthdayTier = BirthdayTier.REGULAR,
                eventType = EventType.ANNIVERSARY,
                eventKey = ContactLabels.LABEL_ANNIVERSARY,
            ),
            expectedStatusTitle = "10 years",
            expectedStatusSubtitle = "in 5 d.",
        )
    }

    @Test
    fun birthdayStatus_displaysEventYearsSingular_forCustomEventToday() {
        assertStatusMatchesItemFormatting(
            themeMode = ThemeMode.DARK,
            themeAmoled = false,
            themeAccent = ThemeAccent.GREEN,
            contact = SampleData.contact1.copy(
                isToday = true,
                nextAge = 1,
                daysUntilNext = 0,
                birthdayTier = BirthdayTier.REGULAR,
                eventType = EventType.CUSTOM,
                eventKey = ContactLabels.customEventLabel("Work Anniversary"),
            ),
            expectedStatusTitle = "1 year",
            expectedStatusSubtitle = "Today!",
        )
    }

    @Test
    fun birthdayItem_expandedNonBirthdayWithoutBirthday_showsAddBirthdayAction() {
        val contact = SampleData.contact2.copy(
            birthday = null,
            nextAge = null,
            daysUntilNext = 8,
            isToday = false,
            eventType = EventType.NAME_DAY,
            eventKey = ContactLabels.LABEL_NAME_DAY,
        )

        composeRule.setContent {
            BirthdayBuddyTheme {
                BirthdayItem(
                    contact = contact,
                    isExpanded = true,
                    newlyAddedIdeaId = null,
                    onExpand = {},
                    actions = HomeActions.previewDefaults(),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Add birthday").assertIsDisplayed()
    }

    private fun assertStatusMatchesItemFormatting(
        themeMode: ThemeMode,
        themeAmoled: Boolean,
        themeAccent: ThemeAccent,
        contact: ContactUiModel,
        expectedStatusTitle: String,
        expectedStatusSubtitle: String,
    ) {
        composeRule.setContent {
            BirthdayBuddyTheme(
                themeMode = themeMode,
                themeAmoled = themeAmoled,
                themeAccent = themeAccent,
            ) {
                BirthdayItem(
                    contact = contact,
                    isExpanded = false,
                    newlyAddedIdeaId = null,
                    onExpand = {},
                    actions = HomeActions.previewDefaults(),
                )
            }
        }

        val itemTitleNode = composeRule.onNodeWithText(contact.fullName, useUnmergedTree = true)
        val itemSubtitleNode = composeRule.onNodeWithText(contact.dateText, useUnmergedTree = true)
        val statusTitleNode = composeRule.onNodeWithText(expectedStatusTitle, useUnmergedTree = true)
        val statusSubtitleNode = composeRule.onNodeWithText(expectedStatusSubtitle, useUnmergedTree = true)

        assertTextStyleMatches(
            actual = statusTitleNode.getTextStyle(),
            expected = itemTitleNode.getTextStyle(),
        )
        assertTextStyleMatches(
            actual = statusSubtitleNode.getTextStyle(),
            expected = itemSubtitleNode.getTextStyle(),
        )

        val itemTitleBounds = itemTitleNode.fetchSemanticsNode().boundsInRoot
        val statusTitleBounds = statusTitleNode.fetchSemanticsNode().boundsInRoot
        assertThat(statusTitleBounds.top).isWithin(1f).of(itemTitleBounds.top)
        assertThat(statusTitleBounds.bottom).isWithin(1f).of(itemTitleBounds.bottom)

        val itemSubtitleBounds = itemSubtitleNode.fetchSemanticsNode().boundsInRoot
        val statusSubtitleBounds = statusSubtitleNode.fetchSemanticsNode().boundsInRoot
        assertThat(statusSubtitleBounds.top).isWithin(1f).of(itemSubtitleBounds.top)
        assertThat(statusSubtitleBounds.bottom).isWithin(1f).of(itemSubtitleBounds.bottom)
    }

    private fun SemanticsNodeInteraction.getTextStyle(): TextStyle {
        val results = mutableListOf<TextLayoutResult>()
        val node = fetchSemanticsNode()
        val action = node.config[SemanticsActions.GetTextLayoutResult]
        assertThat(action.action?.invoke(results)).isTrue()
        assertThat(results).isNotEmpty()
        return results.first().layoutInput.style
    }

    private fun assertTextStyleMatches(actual: TextStyle, expected: TextStyle) {
        assertThat(actual.color).isEqualTo(expected.color)
        assertThat(actual.fontSize).isEqualTo(expected.fontSize)
        assertThat(actual.fontWeight).isEqualTo(expected.fontWeight)
        assertThat(actual.fontStyle).isEqualTo(expected.fontStyle)
        assertThat(actual.fontFamily).isEqualTo(expected.fontFamily)
        assertThat(actual.letterSpacing).isEqualTo(expected.letterSpacing)
        assertThat(actual.lineHeight).isEqualTo(expected.lineHeight)
        assertThat(actual.shadow).isEqualTo(expected.shadow)
    }
}
