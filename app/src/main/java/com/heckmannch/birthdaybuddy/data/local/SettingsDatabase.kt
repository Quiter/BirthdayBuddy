package com.heckmannch.birthdaybuddy.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Room-Datenbank für persistente Einstellungen und nutzerspezifische Konfigurationen.
 *
 * Beinhaltet:
 * - [AppSettingsEntity]: Allgemeine App-Einstellungen (Theme, Kalender-Farben, Features).
 * - [LabelConfigEntity]: Konfigurationen für benutzerdefinierte Labels (Farben, Benachrichtigungen, Widget-Sichtbarkeit).
 * - [NotificationRuleEntity]: Globale und label-spezifische Benachrichtigungsregeln.
 * - [ContactUserData]: Nutzerspezifische, in der Cloud gesicherte Kontaktdaten (z. B. Notizen, Geschenkideen, Beziehungsstatus).
 *
 * Konfiguration & Sicherheit:
 * - `exportSchema = true`: Ermöglicht versionierte Schemata-Exporte nach `app/schemas` für automatisierte
 *   Migrationstests mittels `MigrationTestHelper`.
 * - Destructive Migration (`fallbackToDestructiveMigration`): Bewusst nicht im Builder konfiguriert (Projekt-Richtlinie),
 *   um Datenverlust bei Schema-Upgrades strikt zu verhindern und fehlende Migrationen transparent aufzudecken.
 *
 * Migrationen:
 * - Version 1 -> 2: [SETTINGS_MIGRATION_1_2] (Hinzufügen von `calendarSyncEnabled` und `calendarId` in `app_settings`)
 * - Version 2 -> 3: [SETTINGS_MIGRATION_2_3] (Hinzufügen von `otherEventsEnabled` in `app_settings`)
 * - Version 3 -> 4: [SETTINGS_MIGRATION_3_4] (Hinzufügen von `spouseLookupKey` in `contact_user_data` und `ignoredCouplePairs` in `app_settings`)
 * - Version 4 -> 5: [SETTINGS_MIGRATION_4_5] (Hinzufügen der Kalender-Farben `birthdayCalendarColor`, `anniversaryCalendarColor`, `nameDayCalendarColor` in `app_settings`)
 * - Version 5 -> 6: [SETTINGS_MIGRATION_5_6] (Hinzufügen von Theme-Einstellungen `themeMode`, `themeAmoled`, `themeAccent` in `app_settings`)
 * - Version 6 -> 7: [SETTINGS_MIGRATION_6_7] (Hinzufügen von `themeContrast` in `app_settings`)
 * - Version 7 -> 8: [SETTINGS_MIGRATION_7_8] (Hinzufügen von `labelsEnabled` in `app_settings`)
 * - Version 8 -> 9: [SETTINGS_MIGRATION_8_9] (Tabellenrekonstruktion von `app_settings` zur Entfernung von `themeContrast`)
 * - Version 9 -> 10: [SETTINGS_MIGRATION_9_10] (Hinzufügen von `notificationsEnabled` und `showInWidget` in `label_configs`)
 * - Version 10 -> 11: [SETTINGS_MIGRATION_10_11] (Entkopplung von Domain-Models: Umstellung auf giftIdeasJson in contact_user_data und themeModeString in app_settings)
 * - Version 11 -> 12: [SETTINGS_MIGRATION_11_12] (Hinzufügen von `disabledOtherEventLabels` und `customEventCalendarColors` in `app_settings`)
 * - Version 12 -> 13: [SETTINGS_MIGRATION_12_13] (Hinzufügen von `showOtherEventsInHomeList` in `app_settings`)
 * - Version 13 -> 14: [SETTINGS_MIGRATION_13_14] (Hinzufügen von `hideEmptyLabels` in `app_settings`)
 * - Version 14 -> 15: [SETTINGS_MIGRATION_14_15] (Hinzufügen von `autoCoupleCheckEnabled` und `lastCoupleCheckTimestamp` in `app_settings`)
 */
@Database(
    entities = [LabelConfigEntity::class, NotificationRuleEntity::class, AppSettingsEntity::class, ContactUserData::class],
    version = 15,
    exportSchema = true
)
@TypeConverters(Converters::class, GiftIdeaConverters::class)
abstract class SettingsDatabase : RoomDatabase() {
    abstract fun labelConfigDao(): LabelConfigDao
    abstract fun notificationRuleDao(): NotificationRuleDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun contactUserDataDao(): ContactUserDataDao
}

internal const val SETTINGS_DATABASE_NAME = "settings_database"

/**
 * Migration von Version 1 auf 2.
 *
 * Fügt die Spalten `calendarSyncEnabled` und `calendarId` zur Tabelle `app_settings` hinzu.
 */
internal val SETTINGS_MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN calendarSyncEnabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN calendarId INTEGER")
    }
}

/**
 * Migration von Version 2 auf 3.
 *
 * Fügt die Spalte `otherEventsEnabled` zur Tabelle `app_settings` hinzu.
 */
internal val SETTINGS_MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN otherEventsEnabled INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Migration von Version 3 auf 4.
 *
 * Fügt die Spalte `spouseLookupKey` zur Tabelle `contact_user_data` sowie
 * die Spalte `ignoredCouplePairs` zur Tabelle `app_settings` hinzu.
 */
internal val SETTINGS_MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE contact_user_data ADD COLUMN spouseLookupKey TEXT")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN ignoredCouplePairs TEXT NOT NULL DEFAULT '[]'")
    }
}

/**
 * Migration von Version 4 auf 5.
 *
 * Fügt die Kalender-Farben (`birthdayCalendarColor`, `anniversaryCalendarColor`,
 * `nameDayCalendarColor`) zur Tabelle `app_settings` hinzu.
 */
internal val SETTINGS_MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN birthdayCalendarColor INTEGER NOT NULL DEFAULT ${0xFFE91E63.toInt()}")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN anniversaryCalendarColor INTEGER NOT NULL DEFAULT ${0xFF9C27B0.toInt()}")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN nameDayCalendarColor INTEGER NOT NULL DEFAULT ${0xFFFF9800.toInt()}")
    }
}

/**
 * Migration von Version 5 auf 6.
 *
 * Fügt die Theme-Einstellungen (`themeMode`, `themeAmoled`, `themeAccent`)
 * zur Tabelle `app_settings` hinzu.
 */
internal val SETTINGS_MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN themeMode TEXT NOT NULL DEFAULT 'SYSTEM'")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN themeAmoled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN themeAccent TEXT NOT NULL DEFAULT 'SYSTEM'")
    }
}

/**
 * Migration von Version 6 auf 7.
 *
 * Fügt die Spalte `themeContrast` zur Tabelle `app_settings` hinzu.
 */
internal val SETTINGS_MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN themeContrast REAL NOT NULL DEFAULT 0.0")
    }
}

/**
 * Migration von Version 7 auf 8.
 *
 * Fügt die Spalte `labelsEnabled` zur Tabelle `app_settings` hinzu.
 */
internal val SETTINGS_MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN labelsEnabled INTEGER NOT NULL DEFAULT 1")
    }
}

/**
 * Migration von Version 8 auf 9.
 *
 * Führt eine Tabellenrekonstruktion von `app_settings` durch, um die nicht mehr
 * benötigte Spalte `themeContrast` zu entfernen.
 */
internal val SETTINGS_MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        try {
            // 1. Create a new table without themeContrast
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `app_settings_new` (
                    `id` INTEGER NOT NULL, 
                    `notificationsEnabled` INTEGER NOT NULL, 
                    `persistentNotifications` INTEGER NOT NULL, 
                    `onboardingCompleted` INTEGER NOT NULL, 
                    `lastSyncTimestamp` INTEGER NOT NULL, 
                    `calendarSyncEnabled` INTEGER NOT NULL, 
                    `calendarId` INTEGER, 
                    `otherEventsEnabled` INTEGER NOT NULL, 
                    `ignoredCouplePairs` TEXT NOT NULL, 
                    `birthdayCalendarColor` INTEGER NOT NULL, 
                    `anniversaryCalendarColor` INTEGER NOT NULL, 
                    `nameDayCalendarColor` INTEGER NOT NULL, 
                    `themeMode` TEXT NOT NULL, 
                    `themeAmoled` INTEGER NOT NULL, 
                    `themeAccent` TEXT NOT NULL, 
                    `labelsEnabled` INTEGER NOT NULL, 
                    PRIMARY KEY(`id`)
                )
            """.trimIndent()
            )

            // 2. Copy the data
            db.execSQL(
                """
                INSERT INTO app_settings_new (
                    id, notificationsEnabled, persistentNotifications, onboardingCompleted, 
                    lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, 
                    ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, 
                    nameDayCalendarColor, themeMode, themeAmoled, themeAccent, labelsEnabled
                )
                SELECT 
                    id, notificationsEnabled, persistentNotifications, onboardingCompleted, 
                    lastSyncTimestamp, calendarSyncEnabled, calendarId, otherEventsEnabled, 
                    ignoredCouplePairs, birthdayCalendarColor, anniversaryCalendarColor, 
                    nameDayCalendarColor, themeMode, themeAmoled, themeAccent, labelsEnabled
                FROM app_settings
            """.trimIndent()
            )

            // 3. Drop the old table
            db.execSQL("DROP TABLE app_settings")

            // 4. Rename the new table
            db.execSQL("ALTER TABLE app_settings_new RENAME TO app_settings")
        } catch (e: Exception) {
            throw RuntimeException(
                "Migration 8 to 9 failed: app_settings table recreation error.",
                e
            )
        }
    }
}

/**
 * Migration von Version 9 auf 10.
 *
 * Fügt die Spalten `notificationsEnabled` und `showInWidget` zur Tabelle `label_configs` hinzu.
 */
internal val SETTINGS_MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE label_configs ADD COLUMN notificationsEnabled INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE label_configs ADD COLUMN showInWidget INTEGER NOT NULL DEFAULT 1")
    }
}

/**
 * Migration von Version 10 auf 11.
 *
 * Entkopplung von Domain-Models: In 'contact_user_data' und 'app_settings'
 * werden die Kotlin-Entity-Felder zu String entkoppelt. Die SQLite-Spalten
 * 'giftIdeas' und 'themeMode' bleiben unverändert als TEXT NOT NULL erhalten.
 */
internal val SETTINGS_MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // No-Op auf Tabellenebene: Spalten 'giftIdeas' und 'themeMode' existieren bereits als TEXT NOT NULL
    }
}

/**
 * Migration von Version 11 auf 12.
 *
 * Fügt die Spalten `disabledOtherEventLabels` (Default `'[]'`) und `customEventCalendarColors`
 * (Default `'{}'`) zur Tabelle `app_settings` hinzu, um einzelne Datumsfeld-Labels für
 * „Weitere Ereignisse“ und deren Kalenderfarben persistent zu speichern.
 */
internal val SETTINGS_MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN disabledOtherEventLabels TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN customEventCalendarColors TEXT NOT NULL DEFAULT '{}'")
    }
}

/**
 * Migration von Version 12 auf 13.
 *
 * Fügt die Spalte `showOtherEventsInHomeList` (Default `0`) zur Tabelle `app_settings` hinzu,
 * um festzulegen, ob weitere Ereignisse direkt in die Hauptliste auf dem Homescreen einsortiert werden.
 */
internal val SETTINGS_MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN showOtherEventsInHomeList INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Migration von Version 13 auf 14.
 *
 * Fügt die Spalte `hideEmptyLabels` (Default `0`) zur Tabelle `app_settings` hinzu,
 * um festzulegen, ob leere Labels (0 Mitglieder) auf dem Labels-Screen ausgeblendet werden.
 */
internal val SETTINGS_MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN hideEmptyLabels INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Migration von Version 14 auf 15.
 *
 * Fügt die Spalten `autoCoupleCheckEnabled` (Default `1`) und `lastCoupleCheckTimestamp`
 * (Default `0`) zur Tabelle `app_settings` hinzu, um die regelmäßige Hintergrundprüfung
 * nach neuen Paaren sowie den Zeitpunkt der letzten Prüfung persistent zu speichern.
 */
internal val SETTINGS_MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE app_settings ADD COLUMN autoCoupleCheckEnabled INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE app_settings ADD COLUMN lastCoupleCheckTimestamp INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Erstellt und konfiguriert die [SettingsDatabase]-Instanz.
 *
 * Gemäß Projekt-Richtlinie wird [RoomDatabase.Builder.fallbackToDestructiveMigration] bewusst nicht aufgerufen,
 * um unbeabsichtigten Datenverlust bei Schema-Änderungen zu verhindern und eine lückenlose Migrationshistorie
 * zu erzwingen.
 *
 * @param context Der Anwendungskontext.
 * @return Die gebaute [SettingsDatabase]-Instanz.
 */
internal fun buildSettingsDatabase(context: Context): SettingsDatabase {
    return Room.databaseBuilder(
        context.applicationContext,
        SettingsDatabase::class.java,
        SETTINGS_DATABASE_NAME,
    )
        .addMigrations(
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
        .build()
}
