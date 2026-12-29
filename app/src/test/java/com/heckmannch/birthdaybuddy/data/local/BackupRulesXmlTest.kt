package com.heckmannch.birthdaybuddy.data.local

import android.content.Context
import androidx.annotation.XmlRes
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/**
 * Verifies Android Auto Backup (`backup_rules.xml`) and Android 12+ Data Extraction
 * (`data_extraction_rules.xml`) rules to prevent regressions such as D2D transfer data loss
 * of `settings_database` or accidental leakage of the contact cache (`birthday_database`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupRulesXmlTest {

    private data class BackupRule(
        val tag: String,
        val domain: String?,
        val path: String?,
    )

    private val expectedSettingsDbIncludes = listOf(
        BackupRule(tag = "include", domain = "database", path = "settings_database"),
        BackupRule(tag = "include", domain = "database", path = "settings_database-shm"),
        BackupRule(tag = "include", domain = "database", path = "settings_database-wal"),
    )

    @Test
    fun databaseConstants_matchBackupRuleNames() {
        assertThat(SETTINGS_DATABASE_NAME).isEqualTo("settings_database")
        assertThat(APP_DATABASE_NAME).isEqualTo("birthday_database")
    }

    @Test
    fun dataExtractionRules_cloudBackup_includesSettingsDatabaseAndExcludesBirthdayDatabase() {
        val sections = parseDataExtractionSections(R.xml.data_extraction_rules)
        val cloudBackupRules = sections["cloud-backup"].orEmpty()

        assertThat(cloudBackupRules).containsExactlyElementsIn(expectedSettingsDbIncludes)
        assertExcludesBirthdayDatabase(cloudBackupRules)
    }

    @Test
    fun dataExtractionRules_deviceTransfer_includesSettingsDatabaseAndExcludesBirthdayDatabase() {
        val sections = parseDataExtractionSections(R.xml.data_extraction_rules)
        val deviceTransferRules = sections["device-transfer"].orEmpty()

        assertThat(deviceTransferRules).containsExactlyElementsIn(expectedSettingsDbIncludes)
        assertThat(deviceTransferRules).doesNotContain(
            BackupRule(tag = "include", domain = "root", path = "."),
        )
        assertExcludesBirthdayDatabase(deviceTransferRules)
    }

    @Test
    fun backupRules_fullBackupContent_includesSettingsDatabaseAndExcludesBirthdayDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rules = mutableListOf<BackupRule>()

        context.resources.getXml(R.xml.backup_rules).use { parser ->
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    when (val name = parser.name) {
                        "include", "exclude" -> {
                            rules += BackupRule(
                                tag = name,
                                domain = parser.getAttributeValue(null, "domain"),
                                path = parser.getAttributeValue(null, "path"),
                            )
                        }
                    }
                }
                eventType = parser.next()
            }
        }

        assertThat(rules).containsExactlyElementsIn(expectedSettingsDbIncludes)
        assertExcludesBirthdayDatabase(rules)
    }

    private fun assertExcludesBirthdayDatabase(rules: List<BackupRule>) {
        val paths = rules.map(BackupRule::path)
        assertThat(paths).doesNotContain(APP_DATABASE_NAME)
        assertThat(paths.none { path -> path?.startsWith(APP_DATABASE_NAME) == true }).isTrue()
    }

    private fun parseDataExtractionSections(@XmlRes xmlResId: Int): Map<String, List<BackupRule>> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sections = linkedMapOf<String, MutableList<BackupRule>>()
        var currentSection: String? = null

        context.resources.getXml(xmlResId).use { parser ->
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> when (val name = parser.name) {
                        "cloud-backup", "device-transfer" -> {
                            currentSection = name
                            sections.getOrPut(name) { mutableListOf() }
                        }
                        "include", "exclude" -> {
                            val section = checkNotNull(currentSection) {
                                "Found <$name> outside of <cloud-backup> or <device-transfer>"
                            }
                            sections.getValue(section) += BackupRule(
                                tag = name,
                                domain = parser.getAttributeValue(null, "domain"),
                                path = parser.getAttributeValue(null, "path"),
                            )
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == currentSection) {
                            currentSection = null
                        }
                    }
                }
                eventType = parser.next()
            }
        }
        return sections
    }
}
