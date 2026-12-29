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
 * Robolectric/Room in-memory unit tests for [NotificationRuleDao].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationRuleDaoTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var database: SettingsDatabase
    private lateinit var dao: NotificationRuleDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SettingsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.notificationRuleDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun getAllRulesImmediate_returnsRulesSortedByDaysBeforeHourAndMinuteAscending() = runTest {
        dao.upsertRule(NotificationRuleEntity(daysBefore = 7, hour = 9, minute = 0))
        dao.upsertRule(NotificationRuleEntity(daysBefore = 0, hour = 14, minute = 30))
        dao.upsertRule(NotificationRuleEntity(daysBefore = 0, hour = 8, minute = 45))
        dao.upsertRule(NotificationRuleEntity(daysBefore = 0, hour = 8, minute = 15))
        dao.upsertRule(NotificationRuleEntity(daysBefore = 1, hour = 10, minute = 0))

        val stored = dao.getAllRulesImmediate()

        assertThat(stored).hasSize(5)
        assertThat(stored.all { it.id > 0 }).isTrue()
        assertThat(stored.map { Triple(it.daysBefore, it.hour, it.minute) })
            .containsExactly(
                Triple(0, 8, 15),
                Triple(0, 8, 45),
                Triple(0, 14, 30),
                Triple(1, 10, 0),
                Triple(7, 9, 0),
            )
            .inOrder()
    }

    @Test
    fun upsertRule_withExistingId_updatesRuleInPlace() = runTest {
        dao.upsertRule(NotificationRuleEntity(daysBefore = 1, hour = 9, minute = 0))
        val stored = dao.getAllRulesImmediate().single()

        val updated = stored.copy(hour = 19, minute = 45)
        dao.upsertRule(updated)

        val result = dao.getAllRulesImmediate()
        assertThat(result).hasSize(1)
        assertThat(result.single()).isEqualTo(updated)
    }

    @Test
    fun getRuleByDaysBefore_returnsMatchingRuleOrNullWhenAbsent() = runTest {
        dao.upsertRule(NotificationRuleEntity(daysBefore = 0, hour = 8, minute = 0))
        dao.upsertRule(NotificationRuleEntity(daysBefore = 7, hour = 10, minute = 30))

        val weekRule = dao.getRuleByDaysBefore(7)
        assertThat(weekRule).isNotNull()
        assertThat(weekRule?.daysBefore).isEqualTo(7)
        assertThat(weekRule?.hour).isEqualTo(10)
        assertThat(weekRule?.minute).isEqualTo(30)

        assertThat(dao.getRuleByDaysBefore(3)).isNull()
    }

    @Test
    fun deleteRule_deletesOnlySpecifiedEntity() = runTest {
        dao.upsertRule(NotificationRuleEntity(daysBefore = 0, hour = 8, minute = 0))
        dao.upsertRule(NotificationRuleEntity(daysBefore = 7, hour = 9, minute = 0))
        val (first, second) = dao.getAllRulesImmediate()

        dao.deleteRule(first)

        assertThat(dao.getAllRulesImmediate()).containsExactly(second)
    }

    @Test
    fun deleteRuleByDaysBefore_deletesAllRulesWithMatchingDaysBefore() = runTest {
        dao.upsertRule(NotificationRuleEntity(daysBefore = 1, hour = 8, minute = 0))
        dao.upsertRule(NotificationRuleEntity(daysBefore = 1, hour = 18, minute = 0))
        dao.upsertRule(NotificationRuleEntity(daysBefore = 7, hour = 9, minute = 0))

        dao.deleteRuleByDaysBefore(1)

        val remaining = dao.getAllRulesImmediate()
        assertThat(remaining).hasSize(1)
        assertThat(remaining.single().daysBefore).isEqualTo(7)
    }

    @Test
    fun getAllRules_flowEmitsSortedRulesOnInsertUpdateAndDelete() = runTest(timeout = 10.seconds) {
        val emissions = Channel<List<NotificationRuleEntity>>(Channel.UNLIMITED)
        backgroundScope.launch {
            dao.getAllRules().collect { emissions.send(it) }
        }

        assertThat(emissions.receive()).isEmpty()

        dao.upsertRule(NotificationRuleEntity(daysBefore = 7, hour = 9, minute = 0))
        val afterFirstInsert = emissions.receive()
        assertThat(afterFirstInsert.map { it.daysBefore }).containsExactly(7)

        dao.upsertRule(NotificationRuleEntity(daysBefore = 0, hour = 8, minute = 0))
        val afterSecondInsert = emissions.receive()
        assertThat(afterSecondInsert.map { Triple(it.daysBefore, it.hour, it.minute) })
            .containsExactly(
                Triple(0, 8, 0),
                Triple(7, 9, 0),
            )
            .inOrder()

        val (zeroDayRule, sevenDayRule) = afterSecondInsert
        dao.upsertRule(sevenDayRule.copy(hour = 11, minute = 30))
        val afterUpdate = emissions.receive()
        assertThat(afterUpdate.map { Triple(it.daysBefore, it.hour, it.minute) })
            .containsExactly(
                Triple(0, 8, 0),
                Triple(7, 11, 30),
            )
            .inOrder()

        dao.deleteRule(zeroDayRule)
        val afterDelete = emissions.receive()
        assertThat(afterDelete.map { Triple(it.daysBefore, it.hour, it.minute) })
            .containsExactly(Triple(7, 11, 30))
    }
}
