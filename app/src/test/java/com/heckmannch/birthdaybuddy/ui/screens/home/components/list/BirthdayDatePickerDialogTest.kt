package com.heckmannch.birthdaybuddy.ui.screens.home.components.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.domain.util.NO_YEAR_MARKER
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Compose UI tests for [BirthdayDatePickerDialog] verifying `rememberSaveable` state restoration,
 * keying on `initialDate`, and safe year-range handling on the year wheel.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BirthdayDatePickerDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val switchMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)

    @Test
    fun includeYearToggle_survivesStateRestoration() {
        val context = RuntimeEnvironment.getApplication()
        val saveText = context.getString(R.string.gift_dialog_save)
        val restorationTester = StateRestorationTester(composeRule)
        var savedDate: LocalDate? = null

        restorationTester.setContent {
            BirthdayBuddyTheme {
                BirthdayDatePickerDialog(
                    initialDate = LocalDate.of(1992, 6, 15),
                    contactName = "Anna Schmidt",
                    onDismissRequest = {},
                    onDateSelected = { savedDate = it },
                )
            }
        }

        // Toggle "Include year" off (initialDate had a year -> initially true)
        composeRule.onNode(switchMatcher).performClick()
        composeRule.waitForIdle()

        // Simulate configuration change / process death restoration
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        // Save after restoration: includeYear must remain false (NO_YEAR_MARKER)
        composeRule.onNodeWithText(saveText).performClick()
        composeRule.waitForIdle()

        assertThat(savedDate).isEqualTo(LocalDate.of(NO_YEAR_MARKER, 6, 15))
    }

    @Test
    fun changingInitialDate_resetsPickerStateToNewInitialDate() {
        val context = RuntimeEnvironment.getApplication()
        val saveText = context.getString(R.string.gift_dialog_save)
        var initialDate by mutableStateOf<LocalDate?>(LocalDate.of(1992, 6, 15))
        var savedDate: LocalDate? = null

        composeRule.setContent {
            BirthdayBuddyTheme {
                BirthdayDatePickerDialog(
                    initialDate = initialDate,
                    contactName = "Anna Schmidt",
                    onDismissRequest = {},
                    onDateSelected = { savedDate = it },
                )
            }
        }

        // Modify state for the first date
        composeRule.onNode(switchMatcher).performClick()
        composeRule.waitForIdle()

        // Switch to a different initialDate (keyed on rememberSaveable)
        initialDate = LocalDate.of(1985, 11, 3)
        composeRule.waitForIdle()

        composeRule.onNodeWithText(saveText).performClick()
        composeRule.waitForIdle()

        assertThat(savedDate).isEqualTo(LocalDate.of(1985, 11, 3))
    }

    @Test
    fun initialDateBefore1900_expandsWheelRangeAndSavesSelectedYearAccurately() {
        val context = RuntimeEnvironment.getApplication()
        val saveText = context.getString(R.string.gift_dialog_save)
        var savedDate: LocalDate? = null

        composeRule.setContent {
            BirthdayBuddyTheme {
                BirthdayDatePickerDialog(
                    initialDate = LocalDate.of(1885, 4, 12),
                    contactName = "Historical Contact",
                    onDismissRequest = {},
                    onDateSelected = { savedDate = it },
                )
            }
        }

        composeRule.onNodeWithText("1885").assertIsDisplayed()
        composeRule.onNodeWithText(saveText).performClick()
        composeRule.waitForIdle()

        assertThat(savedDate).isEqualTo(LocalDate.of(1885, 4, 12))
    }

    @Test
    fun initialDateWithoutYear_togglingIncludeYearUsesValidYearInRange() {
        val context = RuntimeEnvironment.getApplication()
        val saveText = context.getString(R.string.gift_dialog_save)
        val currentYear = LocalDate.now().year
        var savedDate: LocalDate? = null

        composeRule.setContent {
            BirthdayBuddyTheme {
                BirthdayDatePickerDialog(
                    initialDate = LocalDate.of(NO_YEAR_MARKER, 3, 21),
                    contactName = "No Year Contact",
                    onDismissRequest = {},
                    onDateSelected = { savedDate = it },
                )
            }
        }

        // Enable year selection -> defaults to current year inside wheel range
        composeRule.onNode(switchMatcher).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(saveText).performClick()
        composeRule.waitForIdle()

        assertThat(savedDate).isEqualTo(LocalDate.of(currentYear, 3, 21))
    }
}
