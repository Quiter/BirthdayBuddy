package com.heckmannch.birthdaybuddy.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric/Room in-memory unit tests for [ContactUserDataDao].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ContactUserDataDaoTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: SettingsDatabase
    private lateinit var dao: ContactUserDataDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SettingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.contactUserDataDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun getAllUserDataImmediate_emptyDatabase_returnsEmptyListAndUnknownLookupReturnsNull() = runTest {
        assertThat(dao.getAllUserDataImmediate()).isEmpty()
        assertThat(dao.getUserDataForContact("missing")).isNull()
    }

    @Test
    fun upsertUserData_insertsNewEntryAndUpdatesExistingByLookupKey() = runTest {
        val initial = ContactUserData(
            lookupKey = "k1",
            giftIdeasJson = "[{\"id\":\"g1\",\"text\":\"Book\",\"isChecked\":false}]",
            spouseLookupKey = "k2",
        )
        dao.upsertUserData(initial)

        assertThat(dao.getUserDataForContact("k1")).isEqualTo(initial)
        assertThat(dao.getUserDataForContact("k2")).isNull()

        val updated = ContactUserData(
            lookupKey = "k1",
            giftIdeasJson = "[]",
            spouseLookupKey = null,
        )
        dao.upsertUserData(updated)

        assertThat(dao.getUserDataForContact("k1")).isEqualTo(updated)
        assertThat(dao.getAllUserDataImmediate()).hasSize(1)
    }

    @Test
    fun upsertUserDataList_insertsMultipleAndUpdatesExistingEntries() = runTest {
        val initialK1 = ContactUserData(lookupKey = "k1", giftIdeasJson = "[\"old\"]", spouseLookupKey = "k2")
        val initialK2 = ContactUserData(lookupKey = "k2", spouseLookupKey = "k1")
        dao.upsertUserDataList(listOf(initialK1, initialK2))

        val updatedK1 = ContactUserData(lookupKey = "k1", giftIdeasJson = "[\"new\"]", spouseLookupKey = "k2")
        val newK3 = ContactUserData(lookupKey = "k3", giftIdeasJson = "[]")
        dao.upsertUserDataList(listOf(updatedK1, newK3))

        val all = dao.getAllUserDataImmediate()
        assertThat(all).hasSize(3)
        assertThat(all).containsExactly(updatedK1, initialK2, newK3)
    }

    @Test
    fun upsertUserDataList_emptyList_preservesExistingData() = runTest {
        val existing = ContactUserData(lookupKey = "k1", giftIdeasJson = "[\"Book\"]")
        dao.upsertUserData(existing)

        dao.upsertUserDataList(emptyList())

        assertThat(dao.getAllUserDataImmediate()).containsExactly(existing)
    }
}
