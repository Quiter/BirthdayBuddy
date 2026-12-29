package com.heckmannch.birthdaybuddy.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.work.WorkManager
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.util.AlarmScheduler
import dagger.hilt.android.EntryPointAccessors
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BirthdayWidgetReceiverTest {

    private val context = mockk<Context>(relaxed = true)
    private val appContext = mockk<Context>(relaxed = true)
    private val entryPoint = mockk<BirthdayWidgetReceiver.BirthdayWidgetReceiverEntryPoint>()
    private val alarmScheduler = mockk<AlarmScheduler>(relaxed = true)
    private val workManager = mockk<WorkManager>(relaxed = true)
    private val appWidgetManager = mockk<AppWidgetManager>(relaxed = true)

    private lateinit var receiver: BirthdayWidgetReceiver

    @Before
    fun setUp() {
        receiver = BirthdayWidgetReceiver()
        every { context.applicationContext } returns appContext

        mockkObject(WorkManager.Companion)
        every { WorkManager.getInstance(any()) } returns workManager

        mockkStatic(AppWidgetManager::class)
        every { AppWidgetManager.getInstance(any()) } returns appWidgetManager

        mockkStatic(android.util.Log::class)
        every { android.util.Log.w(any(), any<String>(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0

        mockkStatic(EntryPointAccessors::class)
        every {
            EntryPointAccessors.fromApplication(
                appContext,
                BirthdayWidgetReceiver.BirthdayWidgetReceiverEntryPoint::class.java,
            )
        } returns entryPoint
        every { entryPoint.alarmScheduler() } returns alarmScheduler
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `onEnabled schedules midnight widget alarm unconditionally`() {
        receiver.onEnabled(context)

        verify(exactly = 1) { alarmScheduler.scheduleNextWidgetUpdateAlarmOnWidgetEnabled() }
    }

    @Test
    fun `onEnabled handles EntryPoint resolution failure gracefully`() {
        every {
            EntryPointAccessors.fromApplication(
                appContext,
                BirthdayWidgetReceiver.BirthdayWidgetReceiverEntryPoint::class.java,
            )
        } throws IllegalStateException("EntryPoint unavailable")

        receiver.onEnabled(context)

        verify(exactly = 0) { alarmScheduler.scheduleNextWidgetUpdateAlarmOnWidgetEnabled() }
    }

    @Test
    fun `onDisabled cancels unique widget worker and midnight alarm`() {
        receiver.onDisabled(context)

        verify(exactly = 1) { workManager.cancelUniqueWork("DailyWidgetUpdateSingle") }
        verify(exactly = 1) { alarmScheduler.cancelWidgetUpdateAlarm() }
    }

    @Test
    fun `onDisabled still cancels unique worker when EntryPoint resolution fails`() {
        every {
            EntryPointAccessors.fromApplication(
                appContext,
                BirthdayWidgetReceiver.BirthdayWidgetReceiverEntryPoint::class.java,
            )
        } throws IllegalStateException("EntryPoint unavailable")

        receiver.onDisabled(context)

        verify(exactly = 1) { workManager.cancelUniqueWork("DailyWidgetUpdateSingle") }
        verify(exactly = 0) { alarmScheduler.cancelWidgetUpdateAlarm() }
    }

    @Test
    fun `hasPlacedWidgets returns true when widget IDs are non-empty`() {
        every { appWidgetManager.getAppWidgetIds(any()) } returns intArrayOf(42)

        assertThat(BirthdayWidgetReceiver.hasPlacedWidgets(context)).isTrue()
    }

    @Test
    fun `hasPlacedWidgets returns false when widget IDs are empty`() {
        every { appWidgetManager.getAppWidgetIds(any()) } returns intArrayOf()

        assertThat(BirthdayWidgetReceiver.hasPlacedWidgets(context)).isFalse()
    }

    @Test
    fun `hasPlacedWidgets returns false when AppWidgetManager is null`() {
        every { AppWidgetManager.getInstance(any()) } returns null

        assertThat(BirthdayWidgetReceiver.hasPlacedWidgets(context)).isFalse()
    }
}
