package com.heckmannch.birthdaybuddy.util

import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Unit tests for [ContextExtensions] covering [findActivity], [openAppSettings],
 * and [openDefaultCalendarApp].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ContextExtensionsTest {

    private lateinit var appContext: Application

    @Before
    fun setUp() {
        appContext = ApplicationProvider.getApplicationContext()
        mockkStatic(Log::class)
        every { Log.w(any(), any<String>(), any()) } returns 0
        every { Log.e(any(), any<String>(), any()) } returns 0
    }

    @After
    fun tearDown() {
        unmockkStatic(Log::class)
    }

    @Test
    fun `findActivity returns null for Application context`() {
        assertThat(appContext.findActivity()).isNull()
    }

    @Test
    fun `findActivity unwraps nested ContextWrappers to return Activity`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val wrapped = ContextWrapper(ContextWrapper(activity))

        assertThat(wrapped.findActivity()).isSameInstanceAs(activity)
    }

    @Test
    fun `openAppSettings adds NEW_TASK flag when context is not an Activity`() {
        appContext.openAppSettings()

        val started = shadowOf(appContext).nextStartedActivity
        assertThat(started).isNotNull()
        assertThat(started.action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(started.dataString).isEqualTo("package:${appContext.packageName}")
        assertThat(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK).isEqualTo(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Test
    fun `openAppSettings omits NEW_TASK flag when context wraps an Activity`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val wrapped = ContextWrapper(activity)

        wrapped.openAppSettings()

        val started = shadowOf(activity).nextStartedActivity
        assertThat(started).isNotNull()
        assertThat(started.action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(started.dataString).isEqualTo("package:${activity.packageName}")
        assertThat(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK).isEqualTo(0)
    }

    @Test
    fun `openAppSettings catches ActivityNotFoundException and logs warning`() {
        val throwingContext = object : ContextWrapper(appContext) {
            override fun startActivity(intent: Intent) {
                throw ActivityNotFoundException("No settings app")
            }
        }

        throwingContext.openAppSettings()

        verify(exactly = 1) {
            Log.w("ContextExtensions", "Unable to open application details settings.", any<ActivityNotFoundException>())
        }
    }

    @Test
    fun `openAppSettings catches SecurityException and logs warning`() {
        val throwingContext = object : ContextWrapper(appContext) {
            override fun startActivity(intent: Intent) {
                throw SecurityException("Denied")
            }
        }

        throwingContext.openAppSettings()

        verify(exactly = 1) {
            Log.w(
                "ContextExtensions",
                "Security error while opening application details settings.",
                any<SecurityException>(),
            )
        }
    }

    @Test
    fun `openDefaultCalendarApp launches calendar time view intent`() {
        appContext.openDefaultCalendarApp()

        val started = shadowOf(appContext).nextStartedActivity
        assertThat(started).isNotNull()
        assertThat(started.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(started.dataString).startsWith("content://com.android.calendar/time/")
        assertThat(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK).isEqualTo(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Test
    fun `openDefaultCalendarApp falls back to CATEGORY_APP_CALENDAR when time view fails`() {
        val startedIntents = mutableListOf<Intent>()
        val fallbackContext: Context = object : ContextWrapper(appContext) {
            override fun startActivity(intent: Intent) {
                startedIntents.add(Intent(intent))
                if (intent.action == Intent.ACTION_VIEW) {
                    throw ActivityNotFoundException("No time view handler")
                }
            }
        }

        fallbackContext.openDefaultCalendarApp()

        assertThat(startedIntents).hasSize(2)
        assertThat(startedIntents[0].action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(startedIntents[1].action).isEqualTo(Intent.ACTION_MAIN)
        assertThat(startedIntents[1].hasCategory(Intent.CATEGORY_APP_CALENDAR)).isTrue()
        assertThat(startedIntents[1].flags and Intent.FLAG_ACTIVITY_NEW_TASK).isEqualTo(Intent.FLAG_ACTIVITY_NEW_TASK)
        verify(exactly = 1) {
            Log.w(
                "ContextExtensions",
                "Unable to open default calendar time view, trying fallback category.",
                any<ActivityNotFoundException>(),
            )
        }
    }

    @Test
    fun `openDefaultCalendarApp catches secondary failure and logs error`() {
        val throwingContext: Context = object : ContextWrapper(appContext) {
            override fun startActivity(intent: Intent) {
                throw ActivityNotFoundException("No calendar app")
            }
        }

        throwingContext.openDefaultCalendarApp()

        verify(exactly = 1) {
            Log.e("ContextExtensions", "Could not open calendar app", any<ActivityNotFoundException>())
        }
    }
}
