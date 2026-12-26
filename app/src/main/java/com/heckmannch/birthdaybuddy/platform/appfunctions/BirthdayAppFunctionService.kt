/**
 * # Package: platform.appfunctions
 *
 * **Architekturentscheidung:** Dieser Service liegt bewusst im `platform`-Layer und nicht in
 * `domain`. Er implementiert die Android-spezifische `AppFunctionService`-Klasse und verwendet
 * Framework-APIs (`PendingIntent`, `Intent`, `MainActivity`), die im Domain-Layer verboten sind.
 *
 * **Abhängigkeitsrichtung:** `platform` → `domain` (erlaubt). Der Service operiert auf
 * Domain-Interfaces (`ContactRepository`), während die Framework-spezifischen DTOs
 * (`UpcomingBirthday`, `ContactBirthday`) im `platform.appfunctions.model`-Package liegen.
 *
 * **Modelle:** Die `@AppFunctionSerializable`-Datenklassen (`UpcomingBirthday`, `ContactBirthday`)
 * liegen in `platform.appfunctions.model`, da sie Framework-spezifische DTOs für AppFunctions sind.
 */
package com.heckmannch.birthdaybuddy.platform.appfunctions

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionPermissionRequiredException
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import com.heckmannch.birthdaybuddy.MainActivity
import com.heckmannch.birthdaybuddy.di.IoDispatcher
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.permission.PermissionChecker
import com.heckmannch.birthdaybuddy.domain.repository.ContactRepository
import com.heckmannch.birthdaybuddy.domain.repository.SettingsRepository
import com.heckmannch.birthdaybuddy.domain.util.ContactFilterLogic
import com.heckmannch.birthdaybuddy.domain.util.DeviceRegionProvider
import com.heckmannch.birthdaybuddy.domain.util.NO_YEAR_MARKER
import com.heckmannch.birthdaybuddy.domain.util.hasYear
import com.heckmannch.birthdaybuddy.domain.util.safeDaysUntilNext
import com.heckmannch.birthdaybuddy.domain.util.safeNextAge
import com.heckmannch.birthdaybuddy.platform.appfunctions.model.ContactBirthday
import com.heckmannch.birthdaybuddy.platform.appfunctions.model.UpcomingBirthday
import com.heckmannch.birthdaybuddy.util.Clock
import com.heckmannch.birthdaybuddy.util.IntentExtras
import com.heckmannch.birthdaybuddy.util.IntentParser
import com.heckmannch.birthdaybuddy.util.MessengerIntentBuilder
import com.heckmannch.birthdaybuddy.util.isPackageInstalled as isAppPackageInstalled
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.DateTimeException
import java.time.LocalDate
import java.time.Month
import java.util.Locale
import javax.inject.Inject

/**
 * AppFunction service for BirthdayBuddy, exposing birthday-related workflows to the Android
 * system, Google Assistant, and on-device AI agents.
 *
 * This app manages birthday, anniversary, and name-day reminders for your contacts.
 *
 * Operational patterns:
 * - Call `getUpcomingBirthdays` or `getContactBirthday` first to obtain a valid `contactId`
 *   before passing it to `sendBirthdayMessage` or `addBirthdayToContact`.
 * - `sendBirthdayMessage` opens a third-party messaging app; the user may need to confirm
 *   the action in that app.
 * - `addBirthdayToContact` returns a PendingIntent that opens the in-app edit screen.
 *   The user confirms the birthday change inside BirthdayBuddy.
 *
 * Constraints:
 * - `withinDays` in `getUpcomingBirthdays` is clamped to the range [1, 365].
 * - `contactName` in `getContactBirthday` uses a case-insensitive substring match.
 * - Supported values for the `app` parameter in `sendBirthdayMessage` are:
 *   `"whatsapp"`, `"signal"`, `"telegram"`, `"sms"`.
 */
@RequiresApi(Build.VERSION_CODES.BAKLAVA)
@AndroidEntryPoint
@AppFunctionServiceEntryPoint(
    serviceName = "BirthdayBuddyGeneratedAppFunctionService",
    appFunctionXmlFileName = "birthday_app_function_service",
)
abstract class BirthdayAppFunctionService : AppFunctionService() {

    @Inject
    internal lateinit var contactRepository: ContactRepository

    @Inject
    internal lateinit var settingsRepository: SettingsRepository

    @Inject
    @IoDispatcher
    internal lateinit var ioDispatcher: CoroutineDispatcher

    @Inject
    internal lateinit var deviceRegionProvider: DeviceRegionProvider

    @Inject
    internal lateinit var clock: Clock

    @Inject
    internal lateinit var permissionChecker: PermissionChecker

    /**
     * Ensures that `READ_CONTACTS` permission is currently granted before executing an
     * addressing or edit action.
     *
     * @throws AppFunctionPermissionRequiredException if contacts permission is not granted.
     */
    private fun requireContactsPermission() {
        if (!permissionChecker.hasContactsPermission()) {
            throw AppFunctionPermissionRequiredException(
                errorMessage = "Contacts permission (READ_CONTACTS) is required to access contacts.",
            )
        }
    }

    /**
     * Returns all cached contacts excluding those assigned to ignored labels when label filtering
     * is enabled in [SettingsRepository].
     *
     * Returns an empty list immediately when [PermissionChecker.hasContactsPermission] is `false`
     * so cached contacts can never be leaked to AI agents after permission revocation.
     */
    private suspend fun getVisibleContacts(): List<Contact> {
        if (!permissionChecker.hasContactsPermission()) return emptyList()
        val contacts = contactRepository.getAllContactsImmediate()
        val settings = settingsRepository.getSettingsImmediate()
        if (!settings.labelsEnabled) return contacts
        val labelConfigs = contactRepository.labelConfigs.first()
        return ContactFilterLogic.filterOutIgnored(
            contacts = contacts,
            labelsEnabled = true,
            configs = labelConfigs,
        )
    }

    // -----------------------------------------------------------------------------------------
    // getUpcomingBirthdays
    // -----------------------------------------------------------------------------------------

    /**
     * Returns a list of contacts whose birthdays fall within the next `withinDays` days
     * (including today).
     *
     * Required workflow: Use the returned `contactId` field with `sendBirthdayMessage` or
     * `addBirthdayToContact` in follow-up calls.
     *
     * @param withinDays Number of days to look ahead (inclusive). Clamped to 1–365.
     *   Defaults to 30.
     * @return A list of [UpcomingBirthday] objects sorted by `daysUntil` ascending,
     *   or an empty list if no birthdays fall within the window or contacts permission is not granted.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun getUpcomingBirthdays(withinDays: Int = 30): List<UpcomingBirthday> =
        withContext(ioDispatcher) {
            val clampedDays = withinDays.coerceIn(1, 365)
            val today = clock.nowLocalDate()
            getVisibleContacts()
                .mapNotNull { contact ->
                    val birthday = contact.birthday ?: return@mapNotNull null
                    val days = birthday.safeDaysUntilNext(today)
                    if (days !in 0..clampedDays.toLong()) return@mapNotNull null
                    UpcomingBirthday(
                        contactId = contact.lookupKey,
                        fullName = contact.fullName,
                        birthdayMonth = birthday.monthValue,
                        birthdayDay = birthday.dayOfMonth,
                        birthdayYear = if (birthday.hasYear) birthday.year else null,
                        daysUntil = days.toInt(),
                        age = birthday.safeNextAge(today),
                    )
                }
                .sortedBy { it.daysUntil }
        }

    // -----------------------------------------------------------------------------------------
    // getContactBirthday
    // -----------------------------------------------------------------------------------------

    /**
     * Returns birthday details for a single contact whose name contains the supplied string.
     *
     * The match is case-insensitive and uses substring matching, so partial names like "anna"
     * will match "Anna Schmidt". When multiple contacts match, the first alphabetical match is
     * returned.
     *
     * @param contactName Full or partial name of the contact to search for. Must not be blank.
     * @return A [ContactBirthday] for the first matching contact, or null if no contact was
     *   found or contacts permission is not granted. The birthday fields (`birthdayMonth`,
     *   `birthdayDay`, etc.) are null if the matched contact has no birthday stored.
     * @throws AppFunctionInvalidArgumentException if `contactName` is blank.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun getContactBirthday(contactName: String): ContactBirthday? =
        withContext(ioDispatcher) {
            if (contactName.isBlank()) {
                throw AppFunctionInvalidArgumentException(
                    errorMessage = "contactName must not be blank.",
                )
            }
            val today = clock.nowLocalDate()
            val contact = getVisibleContacts()
                .filter { it.fullName.contains(contactName, ignoreCase = true) }
                .minByOrNull { it.fullName }
                ?: return@withContext null

            val birthday = contact.birthday
            ContactBirthday(
                contactId = contact.lookupKey,
                fullName = contact.fullName,
                birthdayMonth = birthday?.monthValue,
                birthdayDay = birthday?.dayOfMonth,
                birthdayYear = birthday?.let { if (it.hasYear) it.year else null },
                daysUntil = birthday?.safeDaysUntilNext(today)?.toInt(),
                age = birthday?.safeNextAge(today),
            )
        }

    // -----------------------------------------------------------------------------------------
    // sendBirthdayMessage
    // -----------------------------------------------------------------------------------------

    /**
     * Returns a [PendingIntent] that opens a messaging app pre-addressed to the contact,
     * allowing the user to send a birthday message without navigating through the app UI.
     *
     * Required workflow: Obtain a valid `contactId` from `getUpcomingBirthdays` or
     * `getContactBirthday` before calling this function.
     *
     * @param contactId Unique contact lookup key obtained from a prior `getUpcomingBirthdays`
     *   or `getContactBirthday` call.
     * @param app Messaging app to open. Must be one of (case-insensitive):
     *   `"whatsapp"`, `"signal"`, `"telegram"`, `"sms"`. This parameter is required.
     * @return A [PendingIntent] that launches the specified messaging app addressed to the
     *   contact's phone number.
     * @throws AppFunctionPermissionRequiredException if the app does not have contacts permission.
     * @throws AppFunctionInvalidArgumentException if `contactId` does not match any
     *   stored contact, the contact has no phone number, or `app` is not a recognised value.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun sendBirthdayMessage(
        contactId: String,
        app: String,
    ): PendingIntent = withContext(ioDispatcher) {
        requireContactsPermission()

        val contact = getVisibleContacts()
            .find { it.lookupKey == contactId }
            ?: throw AppFunctionInvalidArgumentException(
                errorMessage = "No contact found for contactId '$contactId'. " +
                        "Obtain a valid contactId from getUpcomingBirthdays or getContactBirthday.",
            )

        val phone = contact.phoneNumber
            ?: throw AppFunctionInvalidArgumentException(
                errorMessage = "Contact '${contact.fullName}' has no phone number stored.",
            )

        val intent: Intent = buildSendBirthdayMessageIntent(app = app, phone = phone)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        PendingIntent.getActivity(
            this@BirthdayAppFunctionService,
            contactId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Builds the messaging [Intent] for [phone] using [MessengerIntentBuilder] so AppFunctions and
     * in-app `ContactActions` produce identical, properly URI-encoded deep links.
     *
     * For WhatsApp, dynamically resolves whether standard WhatsApp (`com.whatsapp`) or WhatsApp
     * Business (`com.whatsapp.w4b`) is installed and scopes the intent accordingly; otherwise falls
     * back to the universal HTTPS link without a package restriction.
     */
    @VisibleForTesting
    internal fun buildSendBirthdayMessageIntent(app: String, phone: String): Intent {
        val region = deviceRegionProvider.getCountryIso()
        return when (app.lowercase(Locale.ROOT)) {
            "whatsapp" -> MessengerIntentBuilder.buildWhatsAppIntent(
                phoneNumber = phone,
                countryIso = region,
                targetPackage = resolveWhatsAppPackage(),
            )

            "signal" -> MessengerIntentBuilder.buildSignalIntent(
                phoneNumber = phone,
                countryIso = region,
            )

            "telegram" -> MessengerIntentBuilder.buildTelegramIntent(
                phoneNumber = phone,
                countryIso = region,
            )

            "sms" -> MessengerIntentBuilder.buildSmsIntent(
                phoneNumber = phone,
                countryIso = region,
            )

            else -> throw AppFunctionInvalidArgumentException(
                errorMessage = "Unsupported app '$app'. Valid values: whatsapp, signal, telegram, sms.",
            )
        }
    }

    /**
     * Resolves the installed WhatsApp package (`com.whatsapp` or `com.whatsapp.w4b`).
     * Returns `null` if neither package is found via [PackageManager].
     */
    @VisibleForTesting
    internal open fun resolveWhatsAppPackage(): String? {
        val pm = runCatching { packageManager }.getOrNull() ?: return null
        return MessengerIntentBuilder.resolveWhatsAppPackage(pm, ::isPackageInstalled)
    }

    // -----------------------------------------------------------------------------------------
    // addBirthdayToContact
    // -----------------------------------------------------------------------------------------

    /**
     * Returns a [PendingIntent] that opens the BirthdayBuddy edit screen for the specified
     * contact, pre-filled with the supplied birthday date. The user confirms the change inside
     * the app.
     *
     * This function does not write data directly. User confirmation via the app UI is required
     * to protect the integrity of the contacts database.
     *
     * Required workflow: Obtain a valid `contactId` from `getUpcomingBirthdays` or
     * `getContactBirthday` before calling this function.
     *
     * @param contactId Unique contact lookup key obtained from a prior call.
     * @param year Birth year (1900 to current year), or null to leave the year unset.
     * @param month Month of the birthday (1 = January, 12 = December). Must be in 1–12.
     * @param day Day of the birthday (1–31). Must be a valid day for the given month.
     * @return A [PendingIntent] that opens the contact's edit screen inside BirthdayBuddy.
     * @throws AppFunctionPermissionRequiredException if the app does not have contacts permission.
     * @throws AppFunctionInvalidArgumentException if the contact is not found or
     *   the date values are out of range.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun addBirthdayToContact(
        contactId: String,
        year: Int?,
        month: Int,
        day: Int,
    ): PendingIntent = withContext(ioDispatcher) {
        requireContactsPermission()

        val currentYear = clock.nowLocalDate().year
        if (year != null && year !in MIN_BIRTH_YEAR..currentYear) {
            throw AppFunctionInvalidArgumentException(
                errorMessage = "Invalid year $year: must be between $MIN_BIRTH_YEAR and $currentYear",
            )
        }

        val parsedMonth = try {
            Month.of(month)
        } catch (e: DateTimeException) {
            throw AppFunctionInvalidArgumentException(
                errorMessage = "Invalid month $month: ${e.message}",
            )
        }

        try {
            // If year is provided, validate with the specific year (handles leap years),
            // otherwise use a leap year (e.g. 2000 / 2024) so Feb 29 remains a valid birthday date.
            val validationYear = year ?: 2024
            LocalDate.of(validationYear, parsedMonth, day)
        } catch (e: DateTimeException) {
            throw AppFunctionInvalidArgumentException(
                errorMessage = "Invalid birthday date ($day.$month${year?.let { ".$it" } ?: ""}): ${e.message}",
            )
        }

        val contact = getVisibleContacts()
            .find { it.lookupKey == contactId }
            ?: throw AppFunctionInvalidArgumentException(
                errorMessage = "No contact found for contactId '$contactId'. " +
                        "Obtain a valid contactId from getUpcomingBirthdays or getContactBirthday.",
            )

        // Deep-link into MainActivity with the contact's ID and a single-use launch token so
        // IntentParser authenticates this PendingIntent and rejects external spoofed intents.
        val launchToken = IntentParser.issueAppFunctionToken(
            contactId = contactId,
            year = year,
            month = month,
            day = day,
        )
        val intent = Intent(this@BirthdayAppFunctionService, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(IntentExtras.APPFN_CONTACT_ID, contactId)
            putExtra(IntentExtras.APPFN_CONTACT_NAME, contact.fullName)
            putExtra(IntentExtras.APPFN_BIRTHDAY_YEAR, year ?: NO_YEAR_MARKER)
            putExtra(IntentExtras.APPFN_BIRTHDAY_MONTH, month)
            putExtra(IntentExtras.APPFN_BIRTHDAY_DAY, day)
            putExtra(IntentExtras.APPFN_LAUNCH_TOKEN, launchToken)
        }

        PendingIntent.getActivity(
            this@BirthdayAppFunctionService,
            contactId.hashCode() xor 0xFF,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Checks whether [packageName] is installed on the device.
     * Delegates to the shared API-level-safe helper in `MessengerUtils`.
     */
    @VisibleForTesting
    internal open fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean =
        isAppPackageInstalled(pm, packageName)

    companion object {
        /**
         * Earliest supported birth year matching the in-app birthday picker wheel range.
         */
        internal const val MIN_BIRTH_YEAR: Int = 1900

        /**
         * Supported WhatsApp package names in priority order:
         * standard WhatsApp (`com.whatsapp`), followed by WhatsApp Business (`com.whatsapp.w4b`).
         */
        val WHATSAPP_PACKAGES: List<String> = MessengerIntentBuilder.WHATSAPP_PACKAGES
    }
}
