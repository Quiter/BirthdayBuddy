package com.heckmannch.birthdaybuddy.data.worker

import android.content.Context
import android.util.Log
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import com.heckmannch.birthdaybuddy.domain.model.AppSettings
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.CoupleCheckScheduler
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.util.Clock
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class CoupleCheckWorkerTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val context: Context = mock()
    private val workerParams: WorkerParameters = mock()
    private val contactRepository: ContactRepository = mock()
    private val settingsRepository: SettingsRepository = mock()
    private val permissionChecker: PermissionChecker = mock()
    private val coupleCheckScheduler: CoupleCheckScheduler = mock()
    private val clock: Clock = mock()

    private lateinit var worker: CoupleCheckWorker

    @Before
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.e(any(), any(), any()) } returns 0
        every { Log.e(any(), any()) } returns 0
        whenever(clock.currentTimeMillis()).thenReturn(123_456_789L)

        worker = CoupleCheckWorker(
            context = context,
            workerParameters = workerParams,
            contactRepository = contactRepository,
            settingsRepository = settingsRepository,
            permissionChecker = permissionChecker,
            coupleCheckScheduler = coupleCheckScheduler,
            clock = clock,
        )
    }

    @After
    fun tearDown() {
        unmockkStatic(Log::class)
    }

    @Test
    fun `when autoCoupleCheckEnabled is false, cancels periodic work and succeeds without syncing`() = runTest {
        whenever(settingsRepository.getSettingsImmediate())
            .thenReturn(AppSettings(autoCoupleCheckEnabled = false))

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        verify(coupleCheckScheduler).cancelPeriodicCheck()
        verify(contactRepository, never()).syncContacts()
    }

    @Test
    fun `when contacts permission is missing, succeeds without syncing`() = runTest {
        whenever(settingsRepository.getSettingsImmediate())
            .thenReturn(AppSettings(autoCoupleCheckEnabled = true))
        whenever(permissionChecker.hasContactsPermission()).thenReturn(false)

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        verify(contactRepository, never()).syncContacts()
    }

    @Test
    fun `when enabled and permitted, syncs contacts and records timestamp`() = runTest {
        whenever(settingsRepository.getSettingsImmediate())
            .thenReturn(AppSettings(autoCoupleCheckEnabled = true))
        whenever(permissionChecker.hasContactsPermission()).thenReturn(true)
        var savedSettings: AppSettings? = null
        whenever(settingsRepository.updateSettings(any())).doSuspendableAnswer { inv ->
            val transform = inv.getArgument<(AppSettings) -> AppSettings>(0)
            savedSettings = transform(AppSettings())
        }

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        verify(contactRepository).syncContacts()
        assertThat(savedSettings?.lastCoupleCheckTimestamp).isEqualTo(123_456_789L)
    }

    @Test
    fun `when contact sync throws, returns retry`() = runTest {
        whenever(settingsRepository.getSettingsImmediate())
            .thenReturn(AppSettings(autoCoupleCheckEnabled = true))
        whenever(permissionChecker.hasContactsPermission()).thenReturn(true)
        whenever(contactRepository.syncContacts()).thenThrow(RuntimeException("Provider busy"))

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.retry())
    }
}
