package com.heckmannch.birthdaybuddy.util

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import com.heckmannch.birthdaybuddy.domain.model.MessengerApp
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Unit tests for [MessengerUtils] covering in-memory caching, async dispatcher execution,
 * and backwards-compatible [isPackageInstalled] checks across API 33+ and pre-API 33.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MessengerUtilsTest {

    private val testDispatcher = StandardTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(testDispatcher)

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        MessengerApp.clearCache()
        mockkStatic(Log::class)
        every { Log.w(any(), any<String>(), any()) } returns 0
    }

    @After
    fun tearDown() {
        MessengerApp.clearCache()
        unmockkAll()
    }

    private fun installPackage(packageName: String) {
        val packageInfo = PackageInfo().apply { this.packageName = packageName }
        shadowOf(context.packageManager).installPackage(packageInfo)
    }

    @Test
    fun getCachedMessengers_initiallyNull_andPopulatedAfterGetInstalledMessengers() {
        assertThat(MessengerApp.getCachedMessengers()).isNull()

        installPackage(MessengerApp.WHATSAPP.packageName)
        installPackage(MessengerApp.SIGNAL.packageName)

        val installed = MessengerApp.getInstalledMessengers(context)

        assertThat(installed).containsExactly(MessengerApp.WHATSAPP, MessengerApp.SIGNAL).inOrder()
        assertThat(MessengerApp.getCachedMessengers()).isEqualTo(installed)
    }

    @Test
    fun getInstalledMessengers_returnsCachedListWithoutRequerying_whenForceRefreshIsFalse() {
        installPackage(MessengerApp.WHATSAPP.packageName)
        val initial = MessengerApp.getInstalledMessengers(context)
        assertThat(initial).containsExactly(MessengerApp.WHATSAPP)

        installPackage(MessengerApp.TELEGRAM.packageName)
        val mockContext = mockk<Context>()

        val cached = MessengerApp.getInstalledMessengers(mockContext, forceRefresh = false)

        assertThat(cached).containsExactly(MessengerApp.WHATSAPP)
        verify(exactly = 0) { mockContext.packageManager }
    }

    @Test
    fun getInstalledMessengers_withForceRefreshTrue_invalidatesCacheAndRequeriesPackageManager() {
        installPackage(MessengerApp.WHATSAPP.packageName)
        assertThat(MessengerApp.getInstalledMessengers(context)).containsExactly(MessengerApp.WHATSAPP)

        installPackage(MessengerApp.TELEGRAM.packageName)
        val refreshed = MessengerApp.getInstalledMessengers(context, forceRefresh = true)

        assertThat(refreshed).containsExactly(MessengerApp.WHATSAPP, MessengerApp.TELEGRAM).inOrder()
        assertThat(MessengerApp.getCachedMessengers()).isEqualTo(refreshed)
    }

    @Test
    fun clearCache_resetsCachedMessengersToNullAndTriggersFreshQueryOnNextCall() {
        installPackage(MessengerApp.WHATSAPP.packageName)
        assertThat(MessengerApp.getInstalledMessengers(context)).containsExactly(MessengerApp.WHATSAPP)

        MessengerApp.clearCache()
        assertThat(MessengerApp.getCachedMessengers()).isNull()

        installPackage(MessengerApp.DISCORD.packageName)
        val result = MessengerApp.getInstalledMessengers(context)

        assertThat(result).containsExactly(MessengerApp.WHATSAPP, MessengerApp.DISCORD).inOrder()
        assertThat(MessengerApp.getCachedMessengers()).isEqualTo(result)
    }

    @Test
    fun getInstalledMessengersAsync_executesOnProvidedStandardTestDispatcherAndPopulatesCache() =
        runTest(testDispatcher) {
            installPackage(MessengerApp.SIGNAL.packageName)
            installPackage(MessengerApp.THREEMA.packageName)

            val deferred = async {
                MessengerApp.getInstalledMessengersAsync(
                    context = context,
                    ioDispatcher = testDispatcher,
                )
            }

            assertThat(deferred.isCompleted).isFalse()
            assertThat(MessengerApp.getCachedMessengers()).isNull()

            advanceUntilIdle()

            assertThat(deferred.isCompleted).isTrue()
            val result = deferred.await()
            assertThat(result).containsExactly(MessengerApp.SIGNAL, MessengerApp.THREEMA).inOrder()
            assertThat(MessengerApp.getCachedMessengers()).isEqualTo(result)
        }

    @Test
    fun getInstalledMessengersAsync_withForceRefreshTrue_refreshesStaleCache() =
        runTest(testDispatcher) {
            installPackage(MessengerApp.WHATSAPP.packageName)
            assertThat(MessengerApp.getInstalledMessengers(context)).containsExactly(MessengerApp.WHATSAPP)

            installPackage(MessengerApp.VIBER.packageName)
            val refreshed = MessengerApp.getInstalledMessengersAsync(
                context = context,
                ioDispatcher = testDispatcher,
                forceRefresh = true,
            )

            assertThat(refreshed).containsExactly(MessengerApp.WHATSAPP, MessengerApp.VIBER).inOrder()
            assertThat(MessengerApp.getCachedMessengers()).isEqualTo(refreshed)
        }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun isPackageInstalled_api33_returnsTrueForInstalledPackage() {
        installPackage(MessengerApp.WHATSAPP.packageName)

        assertThat(isPackageInstalled(context.packageManager, MessengerApp.WHATSAPP.packageName)).isTrue()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun isPackageInstalled_api33_returnsFalseWithoutLoggingOnNameNotFoundException() {
        assertThat(isPackageInstalled(context.packageManager, "com.nonexistent.app")).isFalse()
        verify(exactly = 0) { Log.w(any(), any<String>(), any()) }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun isPackageInstalled_api33_returnsFalseAndLogsWarningOnUnexpectedException() {
        val pm = mockk<PackageManager>()
        every {
            pm.getPackageInfo("com.broken.app", any<PackageManager.PackageInfoFlags>())
        } throws RuntimeException("Binder failure")

        assertThat(isPackageInstalled(pm, "com.broken.app")).isFalse()
        verify(exactly = 1) {
            Log.w("MessengerUtils", match { it.contains("com.broken.app") }, any<RuntimeException>())
        }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.S_V2])
    fun isPackageInstalled_belowApi33_returnsTrueForInstalledPackage() {
        installPackage(MessengerApp.SIGNAL.packageName)

        assertThat(isPackageInstalled(context.packageManager, MessengerApp.SIGNAL.packageName)).isTrue()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.S_V2])
    fun isPackageInstalled_belowApi33_returnsFalseWithoutLoggingOnNameNotFoundException() {
        assertThat(isPackageInstalled(context.packageManager, "com.nonexistent.app")).isFalse()
        verify(exactly = 0) { Log.w(any(), any<String>(), any()) }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.S_V2])
    @Suppress("DEPRECATION")
    fun isPackageInstalled_belowApi33_returnsFalseAndLogsWarningOnUnexpectedException() {
        val pm = mockk<PackageManager>()
        every { pm.getPackageInfo("com.broken.app", 0) } throws RuntimeException("Binder failure")

        assertThat(isPackageInstalled(pm, "com.broken.app")).isFalse()
        verify(exactly = 1) {
            Log.w("MessengerUtils", match { it.contains("com.broken.app") }, any<RuntimeException>())
        }
    }
}
