package com.heckmannch.birthdaybuddy.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.seconds

/**
 * Robolectric/Room in-memory unit tests for [AppSettingsDao].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppSettingsDaoTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: SettingsDatabase
    private lateinit var dao: AppSettingsDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SettingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.appSettingsDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun getSettingsImmediate_emptyDatabase_returnsNull() = runTest {
        assertThat(dao.getSettingsImmediate()).isNull()
        assertThat(dao.getSettings().first()).isNull()
    }

    @Test
    fun upsertSettings_insertsAndPersistsAllFields() = runTest {
        val settings = AppSettingsEntity(
            id = 0,
            notificationsEnabled = true,
            persistentNotifications = false,
            onboardingCompleted = true,
            lastSyncTimestamp = 1_700_000_000_000L,
            calendarSyncEnabled = true,
            calendarId = 42L,
            otherEventsEnabled = true,
            showOtherEventsInHomeList = true,
            disabledOtherEventLabels = listOf("custom_event:Work"),
            ignoredCouplePairs = listOf("k1|k2"),
            birthdayCalendarColor = 0xFF112233.toInt(),
            anniversaryCalendarColor = 0xFF445566.toInt(),
            nameDayCalendarColor = 0xFF778899.toInt(),
            customEventCalendarColorsJson = "{\"Work\":-1}",
            themeModeString = "DARK",
            themeAmoled = true,
            themeAccent = "CUSTOM:#FF00FF",
            labelsEnabled = false,
            hideEmptyLabels = true,
        )

        dao.upsertSettings(settings)

        assertThat(dao.getSettingsImmediate()).isEqualTo(settings)
    }

    @Test
    fun upsertSettings_existingSettings_updatesRowInPlace() = runTest {
        val initial = AppSettingsEntity(
            id = 0,
            notificationsEnabled = false,
            themeModeString = "LIGHT",
        )
        dao.upsertSettings(initial)

        val updated = AppSettingsEntity(
            id = 0,
            notificationsEnabled = true,
            calendarId = 7L,
            themeModeString = "DARK",
            hideEmptyLabels = true,
        )
        dao.upsertSettings(updated)

        assertThat(dao.getSettingsImmediate()).isEqualTo(updated)
    }

    @Test
    fun getSettings_flowEmitsInitialNullAndSubsequentUpsertUpdates() = runTest(timeout = 10.seconds) {
        val emissions = Channel<AppSettingsEntity?>(Channel.UNLIMITED)
        backgroundScope.launch {
            dao.getSettings().collect { emissions.send(it) }
        }

        assertThat(emissions.receive()).isNull()

        val initial = AppSettingsEntity(
            id = 0,
            notificationsEnabled = true,
            themeModeString = "LIGHT",
        )
        dao.upsertSettings(initial)
        assertThat(emissions.receive()).isEqualTo(initial)

        val updated = initial.copy(
            notificationsEnabled = false,
            themeModeString = "DARK",
            calendarSyncEnabled = true,
            calendarId = 15L,
        )
        dao.upsertSettings(updated)
        assertThat(emissions.receive()).isEqualTo(updated)
    }

    @Test
    fun getSettings_queriesOnlySingletonRowWithIdZero() = runTest {
        val nonSingleton = AppSettingsEntity(id = 1, notificationsEnabled = true)
        dao.upsertSettings(nonSingleton)

        assertThat(dao.getSettingsImmediate()).isNull()
        assertThat(dao.getSettings().first()).isNull()

        val singleton = AppSettingsEntity(id = 0, notificationsEnabled = false)
        dao.upsertSettings(singleton)

        assertThat(dao.getSettingsImmediate()).isEqualTo(singleton)
        assertThat(dao.getSettings().first()).isEqualTo(singleton)
    }
}
