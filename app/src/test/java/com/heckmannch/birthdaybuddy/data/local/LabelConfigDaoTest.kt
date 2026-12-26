package com.heckmannch.birthdaybuddy.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import kotlinx.coroutines.channels.Channel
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
 * Robolectric/Room in-memory unit tests for [LabelConfigDao].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LabelConfigDaoTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: SettingsDatabase
    private lateinit var dao: LabelConfigDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SettingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.labelConfigDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun upsertConfig_insertsAndUpdatesExistingConfigInPlace() = runTest {
        val initial = LabelConfigEntity(
            name = "Family",
            isHiddenFromFilter = false,
            isIgnored = false,
            isSystem = false,
            notificationsEnabled = true,
            showInWidget = true,
        )
        dao.upsertConfig(initial)

        val updated = LabelConfigEntity(
            name = "Family",
            isHiddenFromFilter = true,
            isIgnored = true,
            isSystem = true,
            notificationsEnabled = false,
            showInWidget = false,
        )
        dao.upsertConfig(updated)

        assertThat(dao.getAllConfigsImmediate()).containsExactly(updated)
    }

    @Test
    fun upsertConfigs_batchInsertsAndUpdatesConfigs() = runTest {
        val initialFriends = LabelConfigEntity(name = "Friends", isIgnored = false)
        dao.upsertConfig(initialFriends)

        val updatedFriends = LabelConfigEntity(name = "Friends", isIgnored = true, showInWidget = false)
        val workConfig = LabelConfigEntity(name = "Work", isHiddenFromFilter = true)
        dao.upsertConfigs(listOf(updatedFriends, workConfig))

        assertThat(dao.getAllConfigsImmediate()).containsExactly(updatedFriends, workConfig)
    }

    @Test
    fun getAllConfigs_flowEmitsReactiveUpdates() = runTest(timeout = 10.seconds) {
        val emissions = Channel<List<LabelConfigEntity>>(Channel.UNLIMITED)
        backgroundScope.launch {
            dao.getAllConfigs().collect { emissions.send(it) }
        }

        assertThat(emissions.receive()).isEmpty()

        val family = LabelConfigEntity(name = "Family")
        val work = LabelConfigEntity(name = "Work")
        dao.upsertConfigs(listOf(family, work))
        assertThat(emissions.receive()).containsExactly(family, work)

        dao.deleteConfigsByNames(listOf("work"))
        assertThat(emissions.receive()).containsExactly(family)
    }

    @Test
    fun deleteConfigsByNames_matchesStoredNamesCaseInsensitively() = runTest {
        dao.upsertConfigs(
            listOf(
                LabelConfigEntity(name = "My Contacts"),
                LabelConfigEntity(name = "STARRED IN ANDROID"),
                LabelConfigEntity(name = "favorites"),
                LabelConfigEntity(name = "FoRmEr FrIeNdS"),
                LabelConfigEntity(name = "Family"),
            ),
        )

        dao.deleteConfigsByNames(
            listOf("my contacts", "starred in android", "favorites", "former friends"),
        )

        assertThat(dao.getAllConfigsImmediate().map { it.name }).containsExactly("Family")

        dao.deleteConfigsByNames(listOf("nonexistent"))
        assertThat(dao.getAllConfigsImmediate().map { it.name }).containsExactly("Family")
    }

    @Test
    fun deleteConfigsByNames_emptyList_deletesNothing() = runTest {
        val family = LabelConfigEntity(name = "Family")
        val work = LabelConfigEntity(name = "Work")
        dao.upsertConfigs(listOf(family, work))

        dao.deleteConfigsByNames(emptyList())

        assertThat(dao.getAllConfigsImmediate()).containsExactly(family, work)
    }
}
