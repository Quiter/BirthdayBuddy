package com.heckmannch.birthdaybuddy

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.heckmannch.birthdaybuddy.domain.repository.WidgetUpdater
import com.heckmannch.birthdaybuddy.domain.usecase.ScheduleDailyWidgetUpdateUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.SyncCoupleCheckSchedulingUseCase
import com.heckmannch.birthdaybuddy.domain.usecase.SyncNotificationSchedulingUseCase
import dagger.hilt.android.EntryPointAccessors
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.spyk
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BootReceiverTest {

    private val context = mockk<Context>(relaxed = true)
    private val appContext = mockk<Context>(relaxed = true)
    private val entryPoint = mockk<BootReceiver.BootReceiverEntryPoint>()
    private val syncNotificationSchedulingUseCase = mockk<SyncNotificationSchedulingUseCase>(relaxed = true)
    private val scheduleDailyWidgetUpdateUseCase = mockk<ScheduleDailyWidgetUpdateUseCase>(relaxed = true)
    private val syncCoupleCheckSchedulingUseCase = mockk<SyncCoupleCheckSchedulingUseCase>(relaxed = true)
    private val widgetUpdater = mockk<WidgetUpdater>(relaxed = true)
    private val pendingResult = mockk<BroadcastReceiver.PendingResult>(relaxed = true)
    private val testScope = CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)

    private lateinit var receiver: BootReceiver

    @Before
    fun setUp() {
        receiver = spyk(BootReceiver())
        every { receiver.goAsync() } returns pendingResult
        every { context.applicationContext } returns appContext

        mockkStatic(android.util.Log::class)
        every { android.util.Log.w(any(), any<String>(), any()) } returns 0
        every { android.util.Log.w(any(), any<String>()) } returns 0

        mockkStatic(EntryPointAccessors::class)
        every {
            EntryPointAccessors.fromApplication(
                appContext,
                BootReceiver.BootReceiverEntryPoint::class.java
            )
        } returns entryPoint

        every { entryPoint.applicationScope() } returns testScope
        every { entryPoint.syncNotificationSchedulingUseCase() } returns syncNotificationSchedulingUseCase
        every { entryPoint.scheduleDailyWidgetUpdateUseCase() } returns scheduleDailyWidgetUpdateUseCase
        every { entryPoint.syncCoupleCheckSchedulingUseCase() } returns syncCoupleCheckSchedulingUseCase
        every { entryPoint.widgetUpdater() } returns widgetUpdater
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun createIntent(action: String?): Intent {
        val intent = mockk<Intent>(relaxed = true)
        every { intent.action } returns action
        return intent
    }

    @Test
    fun `onReceive with BOOT_COMPLETED syncs scheduling, updates widget, and finishes pending result`() {
        val intent = createIntent(Intent.ACTION_BOOT_COMPLETED)

        receiver.onReceive(context, intent)

        coVerify(exactly = 1) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 1) { widgetUpdater.updateWidget() }
        coVerify(exactly = 1) { scheduleDailyWidgetUpdateUseCase() }
        coVerify(exactly = 1) { syncCoupleCheckSchedulingUseCase() }
        verify(exactly = 1) { pendingResult.finish() }
    }

    @Test
    fun `onReceive with MY_PACKAGE_REPLACED syncs scheduling, updates widget, and finishes pending result`() {
        val intent = createIntent(Intent.ACTION_MY_PACKAGE_REPLACED)

        receiver.onReceive(context, intent)

        coVerify(exactly = 1) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 1) { widgetUpdater.updateWidget() }
        coVerify(exactly = 1) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 1) { pendingResult.finish() }
    }

    @Test
    fun `onReceive with TIMEZONE_CHANGED syncs scheduling, updates widget, and finishes pending result`() {
        val intent = createIntent(Intent.ACTION_TIMEZONE_CHANGED)

        receiver.onReceive(context, intent)

        coVerify(exactly = 1) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 1) { widgetUpdater.updateWidget() }
        coVerify(exactly = 1) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 1) { pendingResult.finish() }
    }

    @Test
    fun `onReceive with TIME_SET syncs scheduling, updates widget, and finishes pending result`() {
        val intent = createIntent(Intent.ACTION_TIME_CHANGED)

        receiver.onReceive(context, intent)

        coVerify(exactly = 1) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 1) { widgetUpdater.updateWidget() }
        coVerify(exactly = 1) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 1) { pendingResult.finish() }
    }

    @Test
    fun `onReceive with DATE_CHANGED syncs scheduling, updates widget, and finishes pending result`() {
        val intent = createIntent(Intent.ACTION_DATE_CHANGED)

        receiver.onReceive(context, intent)

        coVerify(exactly = 1) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 1) { widgetUpdater.updateWidget() }
        coVerify(exactly = 1) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 1) { pendingResult.finish() }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.S])
    fun `onReceive with ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED on API 31+ syncs scheduling, updates widget, and finishes pending result`() {
        val intent = createIntent(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)

        receiver.onReceive(context, intent)

        coVerify(exactly = 1) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 1) { widgetUpdater.updateWidget() }
        coVerify(exactly = 1) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 1) { pendingResult.finish() }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `onReceive with ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED below API 31 ignores broadcast`() {
        val intent = createIntent(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)

        receiver.onReceive(context, intent)

        coVerify(exactly = 0) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 0) { widgetUpdater.updateWidget() }
        coVerify(exactly = 0) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 0) { receiver.goAsync() }
    }

    @Test
    fun `onReceive with unsupported action ignores broadcast and does not sync scheduling or update widget`() {
        val intent = createIntent(Intent.ACTION_AIRPLANE_MODE_CHANGED)

        receiver.onReceive(context, intent)

        coVerify(exactly = 0) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 0) { widgetUpdater.updateWidget() }
        coVerify(exactly = 0) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 0) { receiver.goAsync() }
    }

    @Test
    fun `onReceive with null context or null intent does nothing`() {
        receiver.onReceive(null, createIntent(Intent.ACTION_BOOT_COMPLETED))
        receiver.onReceive(context, null)
        receiver.onReceive(context, createIntent(null))

        coVerify(exactly = 0) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 0) { widgetUpdater.updateWidget() }
        coVerify(exactly = 0) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 0) { receiver.goAsync() }
    }

    @Test
    fun `onReceive handles EntryPoint resolution failure gracefully`() {
        every {
            EntryPointAccessors.fromApplication(
                appContext,
                BootReceiver.BootReceiverEntryPoint::class.java
            )
        } throws IllegalStateException("Hilt entry point not found")

        val intent = createIntent(Intent.ACTION_TIMEZONE_CHANGED)
        receiver.onReceive(context, intent)

        coVerify(exactly = 0) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 0) { widgetUpdater.updateWidget() }
        coVerify(exactly = 0) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 0) { receiver.goAsync() }
    }

    @Test
    fun `onReceive handles syncScheduling exception gracefully and still updates widget and finishes pending result`() {
        coEvery { syncNotificationSchedulingUseCase() } throws RuntimeException("Scheduler error")

        val intent = createIntent(Intent.ACTION_TIME_CHANGED)
        receiver.onReceive(context, intent)

        coVerify(exactly = 1) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 1) { widgetUpdater.updateWidget() }
        coVerify(exactly = 1) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 1) { pendingResult.finish() }
    }

    @Test
    fun `onReceive handles widget update exception gracefully and still syncs scheduling, schedules daily widget update, and finishes pending result`() {
        coEvery { widgetUpdater.updateWidget() } throws RuntimeException("Widget update error")

        val intent = createIntent(Intent.ACTION_BOOT_COMPLETED)
        receiver.onReceive(context, intent)

        coVerify(exactly = 1) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 1) { widgetUpdater.updateWidget() }
        coVerify(exactly = 1) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 1) { pendingResult.finish() }
    }

    @Test
    fun `onReceive rethrows CancellationException from syncScheduling without running widget update and still finishes pending result`() {
        coEvery { syncNotificationSchedulingUseCase() } throws CancellationException("Cancelled")

        val intent = createIntent(Intent.ACTION_BOOT_COMPLETED)
        receiver.onReceive(context, intent)

        coVerify(exactly = 1) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 0) { widgetUpdater.updateWidget() }
        coVerify(exactly = 0) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 0) { android.util.Log.w(any(), any<String>(), any()) }
        verify(exactly = 1) { pendingResult.finish() }
    }

    @Test
    fun `onReceive rethrows CancellationException from widget update without scheduling daily widget update and still finishes pending result`() {
        coEvery { widgetUpdater.updateWidget() } throws CancellationException("Cancelled")

        val intent = createIntent(Intent.ACTION_BOOT_COMPLETED)
        receiver.onReceive(context, intent)

        coVerify(exactly = 1) { syncNotificationSchedulingUseCase() }
        coVerify(exactly = 1) { widgetUpdater.updateWidget() }
        coVerify(exactly = 0) { scheduleDailyWidgetUpdateUseCase() }
        verify(exactly = 0) { android.util.Log.w(any(), any<String>(), any()) }
        verify(exactly = 1) { pendingResult.finish() }
    }
}
