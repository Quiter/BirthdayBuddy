package com.heckmannch.birthdaybuddy.ui.screens.onboarding

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.window.core.layout.WindowSizeClass
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.ui.components.layout.LocalWindowSizeClass
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Compose UI tests for [OnboardingScreenContent] and [com.heckmannch.birthdaybuddy.ui.screens.onboarding.components.ContactsPage]
 * verifying permission-driven contact onboarding without an ineffective synthetic switch.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OnboardingContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val switchMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)

    @Test
    fun contactsPage_withoutPermission_showsGrantButtonNoFakeSwitchAndEnablesNext() {
        val context = RuntimeEnvironment.getApplication()
        val grantText = context.getString(R.string.onboarding_contacts_btn)
        val fakeSwitchLabel = context.getString(R.string.settings_sync_title)
        var grantClicked = 0
        var nextPageRequested: Int? = null

        composeRule.setContent {
            BirthdayBuddyTheme {
                CompositionLocalProvider(
                    LocalWindowSizeClass provides WindowSizeClass(360, 640),
                ) {
                    OnboardingScreenContent(
                        uiState = OnboardingUiState(
                            currentPage = 1,
                            hasContactPermission = false,
                        ),
                        onIntent = { intent ->
                            if (intent is OnboardingIntent.SetCurrentPage) {
                                nextPageRequested = intent.page
                            }
                        },
                        onRequestContactPermission = { grantClicked++ },
                    )
                }
            }
        }

        composeRule.onNodeWithText(grantText).assertIsDisplayed()
        composeRule.onNodeWithText(fakeSwitchLabel).assertDoesNotExist()
        composeRule.onNode(switchMatcher).assertDoesNotExist()
        composeRule.onNodeWithTag("onboarding_next_button").assertIsEnabled()

        composeRule.onNodeWithText(grantText).performClick()
        assertThat(grantClicked).isEqualTo(1)

        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        assertThat(nextPageRequested).isEqualTo(2)
    }

    @Test
    fun contactsPage_withPermission_showsGrantedStatusAndHidesGrantButton() {
        val context = RuntimeEnvironment.getApplication()
        val grantText = context.getString(R.string.onboarding_contacts_btn)
        val grantedText = context.getString(R.string.onboarding_contacts_granted)

        composeRule.setContent {
            BirthdayBuddyTheme {
                CompositionLocalProvider(
                    LocalWindowSizeClass provides WindowSizeClass(360, 640),
                ) {
                    OnboardingScreenContent(
                        uiState = OnboardingUiState(
                            currentPage = 1,
                            hasContactPermission = true,
                        ),
                    )
                }
            }
        }

        composeRule.onNodeWithText(grantedText).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(grantText).assertDoesNotExist()
        composeRule.onNode(switchMatcher).assertDoesNotExist()
        composeRule.onNodeWithTag("onboarding_next_button").assertIsEnabled()
    }

    @Test
    fun readyPage_reflectsActualContactPermissionAndFinishesWithEffectiveFlags() {
        val context = RuntimeEnvironment.getApplication()
        val contactsDisabledText = context.getString(R.string.onboarding_summary_contacts_desc_disabled)
        var finishedNotifications: Boolean? = null
        var finishedCalendar: Boolean? = null

        // Ready is index 4 when showCalendarGuide is false (Welcome, Contacts, Notifications, Calendar, Ready)
        composeRule.setContent {
            BirthdayBuddyTheme {
                CompositionLocalProvider(
                    LocalWindowSizeClass provides WindowSizeClass(360, 640),
                ) {
                    OnboardingScreenContent(
                        uiState = OnboardingUiState(
                            currentPage = 4,
                            hasContactPermission = false,
                            hasNotificationPermission = true,
                            hasCalendarPermission = false,
                        ),
                        onFinish = { notificationsEnabled, calendarEnabled ->
                            finishedNotifications = notificationsEnabled
                            finishedCalendar = calendarEnabled
                        },
                    )
                }
            }
        }

        composeRule.onNodeWithText(contactsDisabledText).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_start_button").performClick()
        composeRule.waitForIdle()

        assertThat(finishedNotifications).isTrue()
        assertThat(finishedCalendar).isTrue()
    }
}
