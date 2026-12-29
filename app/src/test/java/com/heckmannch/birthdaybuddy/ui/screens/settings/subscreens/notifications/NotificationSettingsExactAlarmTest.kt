package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.notifications

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
class NotificationSettingsExactAlarmTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val appContext: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `exact alarm notice is shown and clickable when notifications enabled and permission missing`() {
        var clicked = false
        val title = appContext.getString(R.string.notifications_exact_alarm_title)
        val buttonText = appContext.getString(R.string.notifications_exact_alarm_btn)

        composeTestRule.setContent {
            BirthdayBuddyTheme {
                NotificationSettingsContent(
                    notificationsEnabled = true,
                    persistentNotifications = true,
                    rules = emptyList(),
                    hasSystemPermission = true,
                    canScheduleExactAlarms = false,
                    state = NotificationSettingsState(),
                    onToggleNotifications = {},
                    onTogglePersistent = {},
                    onAddRule = { _, _, _ -> },
                    onUpdateRule = {},
                    onReplaceRule = { _, _, _, _ -> },
                    onDeleteRule = {},
                    onRequestPermission = {},
                    onRequestExactAlarmPermission = { clicked = true },
                    onNavigateBack = {},
                )
            }
        }

        composeTestRule.onNodeWithText(title).assertIsDisplayed()
        composeTestRule.onNodeWithText(buttonText).assertIsDisplayed().performClick()
        assertThat(clicked).isTrue()
    }

    @Test
    fun `exact alarm notice is hidden when canScheduleExactAlarms is true`() {
        val title = appContext.getString(R.string.notifications_exact_alarm_title)

        composeTestRule.setContent {
            BirthdayBuddyTheme {
                NotificationSettingsContent(
                    notificationsEnabled = true,
                    persistentNotifications = true,
                    rules = emptyList(),
                    hasSystemPermission = true,
                    canScheduleExactAlarms = true,
                    state = NotificationSettingsState(),
                    onToggleNotifications = {},
                    onTogglePersistent = {},
                    onAddRule = { _, _, _ -> },
                    onUpdateRule = {},
                    onReplaceRule = { _, _, _, _ -> },
                    onDeleteRule = {},
                    onRequestPermission = {},
                    onRequestExactAlarmPermission = {},
                    onNavigateBack = {},
                )
            }
        }

        composeTestRule.onNodeWithText(title).assertDoesNotExist()
    }

    @Test
    fun `exact alarm notice is hidden when notifications are disabled`() {
        val title = appContext.getString(R.string.notifications_exact_alarm_title)

        composeTestRule.setContent {
            BirthdayBuddyTheme {
                NotificationSettingsContent(
                    notificationsEnabled = false,
                    persistentNotifications = false,
                    rules = emptyList(),
                    hasSystemPermission = true,
                    canScheduleExactAlarms = false,
                    state = NotificationSettingsState(),
                    onToggleNotifications = {},
                    onTogglePersistent = {},
                    onAddRule = { _, _, _ -> },
                    onUpdateRule = {},
                    onReplaceRule = { _, _, _, _ -> },
                    onDeleteRule = {},
                    onRequestPermission = {},
                    onRequestExactAlarmPermission = {},
                    onNavigateBack = {},
                )
            }
        }

        composeTestRule.onNodeWithText(title).assertDoesNotExist()
    }

    @Test
    fun `openExactAlarmSettings opens ACTION_REQUEST_SCHEDULE_EXACT_ALARM with package URI on API 34`() {
        val mockContext = mockk<Context>(relaxed = true)
        every { mockContext.packageName } returns "com.heckmannch.birthdaybuddy"
        val intentSlot = slot<Intent>()
        every { mockContext.startActivity(capture(intentSlot)) } returns Unit

        openExactAlarmSettings(mockContext)

        assertThat(intentSlot.captured.action).isEqualTo(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
        assertThat(intentSlot.captured.data?.toString()).isEqualTo("package:com.heckmannch.birthdaybuddy")
    }

    @Test
    fun `openExactAlarmSettings falls back to ACTION_APPLICATION_DETAILS_SETTINGS on ActivityNotFoundException`() {
        val mockContext = mockk<Context>(relaxed = true)
        every { mockContext.packageName } returns "com.heckmannch.birthdaybuddy"
        val capturedIntents = mutableListOf<Intent>()
        every { mockContext.startActivity(capture(capturedIntents)) } answers {
            if (capturedIntents.size == 1) {
                throw ActivityNotFoundException("Exact alarm screen unavailable")
            }
        }

        openExactAlarmSettings(mockContext)

        verify(exactly = 2) { mockContext.startActivity(any()) }
        assertThat(capturedIntents[0].action).isEqualTo(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
        assertThat(capturedIntents[1].action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(capturedIntents[1].data?.toString()).isEqualTo("package:com.heckmannch.birthdaybuddy")
    }
}
