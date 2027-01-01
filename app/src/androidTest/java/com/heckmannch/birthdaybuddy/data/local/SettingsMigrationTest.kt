package com.heckmannch.birthdaybuddy.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class SettingsMigrationTest {
    private val testDb = "settings-migration-test"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SettingsDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    @Throws(IOException::class)
    fun migrate1To2() {
        // 1. Create database in version 1
        helper.createDatabase(testDb, 1).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp) " +
                        "VALUES (0, 1, 1, 1, 123456789)"
            )
            close()
        }

        // 2. Run migration to version 2 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            2,
            true,
            SETTINGS_MIGRATION_1_2
        )

        // 3. Verify that columns exist and defaults are applied
        val cursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(cursor.moveToFirst())

        val calendarSyncEnabledIdx = cursor.getColumnIndex("calendarSyncEnabled")
        val calendarIdIdx = cursor.getColumnIndex("calendarId")

        assert(cursor.getInt(calendarSyncEnabledIdx) == 0)
        assert(cursor.isNull(calendarIdIdx))

        cursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate2To3() {
        // 1. Create database in version 2
        helper.createDatabase(testDb, 2).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId) " +
                        "VALUES (0, 1, 1, 1, 123456789, 0, NULL)"
            )
            close()
        }

        // 2. Run migration to version 3 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            3,
            true,
            SETTINGS_MIGRATION_2_3
        )

        // 3. Verify that data is intact and new column has the default value 0 (false)
        val cursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(cursor.moveToFirst())

        val notificationsIndex = cursor.getColumnIndex("notificationsEnabled")
        val otherEventsIndex = cursor.getColumnIndex("otherEventsEnabled")

        assert(cursor.getInt(notificationsIndex) == 1)
        assert(cursor.getInt(otherEventsIndex) == 0) // Should default to false/0

        cursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate3To4() {
        // 1. Create database in version 3
        helper.createDatabase(testDb, 3).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled) " +
                        "VALUES (0, 1, 1, 1, 123456789, 0, NULL, 0)"
            )
            execSQL(
                "INSERT INTO contact_user_data (lookupKey, giftIdeas) " +
                        "VALUES ('k1', '[]')"
            )
            close()
        }

        // 2. Run migration to version 4 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            4,
            true,
            SETTINGS_MIGRATION_3_4
        )

        // 3. Verify columns and default values
        val settingsCursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(settingsCursor.moveToFirst())
        val ignoredCouplePairsIndex = settingsCursor.getColumnIndex("ignoredCouplePairs")
        assert(settingsCursor.getString(ignoredCouplePairsIndex) == "[]")
        settingsCursor.close()

        val userDataCursor =
            migratedDb.query("SELECT * FROM contact_user_data WHERE lookupKey = 'k1'")
        assert(userDataCursor.moveToFirst())
        val spouseLookupKeyIndex = userDataCursor.getColumnIndex("spouseLookupKey")
        assert(userDataCursor.isNull(spouseLookupKeyIndex))
        userDataCursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate4To5() {
        // 1. Create database in version 4
        helper.createDatabase(testDb, 4).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, ignoredCouplePairs) " +
                        "VALUES (0, 1, 1, 1, 123456789, 0, NULL, 0, '[]')"
            )
            close()
        }

        // 2. Run migration to version 5 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            5,
            true,
            SETTINGS_MIGRATION_4_5
        )

        // 3. Verify columns and default values
        val settingsCursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(settingsCursor.moveToFirst())

        val birthdayColorIdx = settingsCursor.getColumnIndex("birthdayCalendarColor")
        val anniversaryColorIdx = settingsCursor.getColumnIndex("anniversaryCalendarColor")
        val nameDayColorIdx = settingsCursor.getColumnIndex("nameDayCalendarColor")

        assert(settingsCursor.getInt(birthdayColorIdx) == 0xFFE91E63.toInt())
        assert(settingsCursor.getInt(anniversaryColorIdx) == 0xFF9C27B0.toInt())
        assert(settingsCursor.getInt(nameDayColorIdx) == 0xFFFF9800.toInt())

        settingsCursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate5To6() {
        // 1. Create database in version 5
        helper.createDatabase(testDb, 5).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, nameDayCalendarColor) " +
                        "VALUES (0, 1, 1, 1, 123456789, 0, NULL, 0, '[]', -1564957, -6543440, -26624)"
            )
            close()
        }

        // 2. Run migration to version 6 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            6,
            true,
            SETTINGS_MIGRATION_5_6
        )

        // 3. Verify columns and default values
        val settingsCursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(settingsCursor.moveToFirst())

        val themeModeIdx = settingsCursor.getColumnIndex("themeMode")
        val themeAmoledIdx = settingsCursor.getColumnIndex("themeAmoled")
        val themeAccentIdx = settingsCursor.getColumnIndex("themeAccent")

        assert(settingsCursor.getString(themeModeIdx) == "SYSTEM")
        assert(settingsCursor.getInt(themeAmoledIdx) == 0) // Boolean represented as 0/1 in SQLite
        assert(settingsCursor.getString(themeAccentIdx) == "SYSTEM")

        settingsCursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate6To7() {
        // 1. Create database in version 6
        helper.createDatabase(testDb, 6).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, nameDayCalendarColor, themeMode, themeAmoled, themeAccent) " +
                        "VALUES (0, 1, 1, 1, 123456789, 0, NULL, 0, '[]', -1564957, -6543440, -26624, 'SYSTEM', 0, 'SYSTEM')"
            )
            close()
        }

        // 2. Run migration to version 7 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            7,
            true,
            SETTINGS_MIGRATION_6_7
        )

        // 3. Verify columns and default values
        val settingsCursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(settingsCursor.moveToFirst())

        val themeContrastIdx = settingsCursor.getColumnIndex("themeContrast")
        assert(settingsCursor.getDouble(themeContrastIdx) == 0.0)

        settingsCursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate7To8() {
        // 1. Create database in version 7
        helper.createDatabase(testDb, 7).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, nameDayCalendarColor, themeMode, themeAmoled, themeAccent, themeContrast) " +
                        "VALUES (0, 1, 1, 1, 123456789, 0, NULL, 0, '[]', -1564957, -6543440, -26624, 'SYSTEM', 0, 'SYSTEM', 0.0)"
            )
            close()
        }

        // 2. Run migration to version 8 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            8,
            true,
            SETTINGS_MIGRATION_7_8
        )

        // 3. Verify columns and default values
        val settingsCursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(settingsCursor.moveToFirst())

        val labelsEnabledIdx = settingsCursor.getColumnIndex("labelsEnabled")
        assert(settingsCursor.getInt(labelsEnabledIdx) == 1) // represented as 1 (true) in SQLite

        settingsCursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate8To9() {
        // 1. Create database in version 8
        helper.createDatabase(testDb, 8).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, nameDayCalendarColor, themeMode, themeAmoled, themeAccent, themeContrast, labelsEnabled) " +
                        "VALUES (0, 1, 1, 1, 123456789, 0, NULL, 0, '[]', -1564957, -6543440, -26624, 'SYSTEM', 0, 'SYSTEM', 0.0, 1)"
            )
            close()
        }

        // 2. Run migration to version 9 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            9,
            true,
            SETTINGS_MIGRATION_8_9
        )

        // 3. Verify columns and default values
        val settingsCursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(settingsCursor.moveToFirst())

        // Verify that themeContrast column does not exist anymore (-1)
        val themeContrastIdx = settingsCursor.getColumnIndex("themeContrast")
        assert(themeContrastIdx == -1)

        // Verify that labelsEnabled still exists and is 1
        val labelsEnabledIdx = settingsCursor.getColumnIndex("labelsEnabled")
        assert(settingsCursor.getInt(labelsEnabledIdx) == 1)

        settingsCursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate9To10() {
        // 1. Create database in version 9
        helper.createDatabase(testDb, 9).apply {
            execSQL(
                "INSERT INTO label_configs (name, isHiddenFromFilter, isIgnored, isSystem) " +
                        "VALUES ('Family', 0, 0, 0)"
            )
            close()
        }

        // 2. Run migration to version 10 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            10,
            true,
            SETTINGS_MIGRATION_9_10
        )

        // 3. Verify columns and default values
        val cursor = migratedDb.query("SELECT * FROM label_configs WHERE name = 'Family'")
        assert(cursor.moveToFirst())

        val notificationsEnabledIdx = cursor.getColumnIndex("notificationsEnabled")
        val showInWidgetIdx = cursor.getColumnIndex("showInWidget")

        assert(cursor.getInt(notificationsEnabledIdx) == 1)
        assert(cursor.getInt(showInWidgetIdx) == 1)

        cursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate10To11() {
        // 1. Create database in version 10
        helper.createDatabase(testDb, 10).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, nameDayCalendarColor, themeMode, themeAmoled, themeAccent, labelsEnabled) " +
                        "VALUES (0, 1, 1, 1, 123456789, 0, NULL, 0, '[]', -1564957, -6543440, -26624, 'DARK', 0, 'SYSTEM', 1)"
            )
            execSQL(
                "INSERT INTO contact_user_data (lookupKey, giftIdeas, spouseLookupKey) " +
                        "VALUES ('alice', '[{\"id\":\"idea1\",\"text\":\"Book\",\"isChecked\":false}]', 'bob')"
            )
            close()
        }

        // 2. Run migration to version 11 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            11,
            true,
            SETTINGS_MIGRATION_10_11
        )

        // 3. Verify columns and default values
        val settingsCursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(settingsCursor.moveToFirst())
        val themeModeIdx = settingsCursor.getColumnIndex("themeMode")
        assert(settingsCursor.getString(themeModeIdx) == "DARK")
        settingsCursor.close()

        val contactCursor = migratedDb.query("SELECT * FROM contact_user_data WHERE lookupKey = 'alice'")
        assert(contactCursor.moveToFirst())
        val giftIdeasIdx = contactCursor.getColumnIndex("giftIdeas")
        assert(contactCursor.getString(giftIdeasIdx) == "[{\"id\":\"idea1\",\"text\":\"Book\",\"isChecked\":false}]")
        contactCursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate11To12() {
        // 1. Create database in version 11
        helper.createDatabase(testDb, 11).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, nameDayCalendarColor, themeMode, themeAmoled, themeAccent, labelsEnabled) " +
                        "VALUES (0, 1, 1, 1, 123456789, 1, 42, 1, '[]', -1564957, -6543440, -26624, 'DARK', 0, 'SYSTEM', 1)"
            )
            close()
        }

        // 2. Run migration to version 12 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            12,
            true,
            SETTINGS_MIGRATION_11_12
        )

        // 3. Verify existing data and new columns with default values
        val cursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(cursor.moveToFirst())
        assert(cursor.getInt(cursor.getColumnIndex("otherEventsEnabled")) == 1)
        assert(cursor.getString(cursor.getColumnIndex("disabledOtherEventLabels")) == "[]")
        assert(cursor.getString(cursor.getColumnIndex("customEventCalendarColors")) == "{}")
        cursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate12To13() {
        // 1. Create database in version 12
        helper.createDatabase(testDb, 12).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, disabledOtherEventLabels, ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, nameDayCalendarColor, customEventCalendarColors, themeMode, themeAmoled, themeAccent, labelsEnabled) " +
                        "VALUES (0, 1, 1, 1, 123456789, 1, 42, 1, '[]', '[]', -1564957, -6543440, -26624, '{}', 'DARK', 0, 'SYSTEM', 1)"
            )
            close()
        }

        // 2. Run migration to version 13 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            13,
            true,
            SETTINGS_MIGRATION_12_13
        )

        // 3. Verify existing data and new column with default value 0 (false)
        val cursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(cursor.moveToFirst())
        assert(cursor.getInt(cursor.getColumnIndex("otherEventsEnabled")) == 1)
        assert(cursor.getInt(cursor.getColumnIndex("showOtherEventsInHomeList")) == 0)
        cursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate13To14() {
        // 1. Create database in version 13
        helper.createDatabase(testDb, 13).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, showOtherEventsInHomeList, disabledOtherEventLabels, ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, nameDayCalendarColor, customEventCalendarColors, themeMode, themeAmoled, themeAccent, labelsEnabled) " +
                        "VALUES (0, 1, 1, 1, 123456789, 1, 42, 1, 1, '[]', '[]', -1564957, -6543440, -26624, '{}', 'DARK', 0, 'SYSTEM', 1)"
            )
            close()
        }

        // 2. Run migration to version 14 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            14,
            true,
            SETTINGS_MIGRATION_13_14
        )

        // 3. Verify existing data and new column with default value 0 (false)
        val cursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(cursor.moveToFirst())
        assert(cursor.getInt(cursor.getColumnIndex("labelsEnabled")) == 1)
        assert(cursor.getInt(cursor.getColumnIndex("hideEmptyLabels")) == 0)
        cursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrate14To15() {
        // 1. Create database in version 14
        helper.createDatabase(testDb, 14).apply {
            execSQL(
                "INSERT INTO app_settings (id, notificationsEnabled, persistentNotifications, onboardingCompleted, lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, showOtherEventsInHomeList, disabledOtherEventLabels, ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, nameDayCalendarColor, customEventCalendarColors, themeMode, themeAmoled, themeAccent, labelsEnabled, hideEmptyLabels) " +
                        "VALUES (0, 1, 1, 1, 123456789, 1, 42, 1, 1, '[]', '[]', -1564957, -6543440, -26624, '{}', 'DARK', 0, 'SYSTEM', 1, 0)"
            )
            close()
        }

        // 2. Run migration to version 15 and validate
        val migratedDb = helper.runMigrationsAndValidate(
            testDb,
            15,
            true,
            SETTINGS_MIGRATION_14_15
        )

        // 3. Verify existing data and new columns with default values
        val cursor = migratedDb.query("SELECT * FROM app_settings WHERE id = 0")
        assert(cursor.moveToFirst())
        assert(cursor.getInt(cursor.getColumnIndex("autoCoupleCheckEnabled")) == 1)
        assert(cursor.getLong(cursor.getColumnIndex("lastCoupleCheckTimestamp")) == 0L)
        cursor.close()
    }

    @Test
    @Throws(IOException::class)
    fun migrateAll() {
        // 1. Create database in version 1
        helper.createDatabase(testDb, 1).close()

        // 2. Run all migrations to version 15 and validate
        helper.runMigrationsAndValidate(
            testDb,
            15,
            true,
            SETTINGS_MIGRATION_1_2,
            SETTINGS_MIGRATION_2_3,
            SETTINGS_MIGRATION_3_4,
            SETTINGS_MIGRATION_4_5,
            SETTINGS_MIGRATION_5_6,
            SETTINGS_MIGRATION_6_7,
            SETTINGS_MIGRATION_7_8,
            SETTINGS_MIGRATION_8_9,
            SETTINGS_MIGRATION_9_10,
            SETTINGS_MIGRATION_10_11,
            SETTINGS_MIGRATION_11_12,
            SETTINGS_MIGRATION_12_13,
            SETTINGS_MIGRATION_13_14,
            SETTINGS_MIGRATION_14_15
        )
    }
}

