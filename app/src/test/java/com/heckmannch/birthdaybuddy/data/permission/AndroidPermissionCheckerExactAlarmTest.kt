package com.heckmannch.birthdaybuddy.data.permission

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
class AndroidPermissionCheckerExactAlarmTest {

    @Test
    @Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
    fun `canScheduleExactAlarms on API 34 returns true when granted`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ShadowAlarmManager.setCanScheduleExactAlarms(true)

        val checker = AndroidPermissionChecker(context)

        assertThat(checker.canScheduleExactAlarms()).isTrue()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
    fun `canScheduleExactAlarms on API 34 returns false when revoked`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ShadowAlarmManager.setCanScheduleExactAlarms(false)

        val checker = AndroidPermissionChecker(context)

        assertThat(checker.canScheduleExactAlarms()).isFalse()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `canScheduleExactAlarms on API 30 always returns true`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val checker = AndroidPermissionChecker(context)

        assertThat(checker.canScheduleExactAlarms()).isTrue()
    }
}
