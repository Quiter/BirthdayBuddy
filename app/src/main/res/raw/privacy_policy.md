# Privacy Policy

Protecting your personal data is a top priority for **BirthdayBuddy**. This Privacy Policy explains transparently what data the app processes on your device, why system permissions are requested, and how you remain in full control of your data at all times.

## 1. Controller and Contact

The party responsible for the BirthdayBuddy app is:

* **Developer / Project:** Christof Heckmann (Project identifier: Quiter)
* **Email:** [geburtstagsbuddy@gmail.com](mailto:geburtstagsbuddy@gmail.com)
* **Postal Address:** **To be added by the maintainer prior to publication if legally required**

If you have any questions regarding privacy in connection with BirthdayBuddy, you can contact the address above by email at any time.

## 2. Core Principle: 100% Offline and No Server Transmission

BirthdayBuddy is engineered strictly around data minimization ("Offline-First"):

* **No Internet Permission:** The app does **not** request network or internet access (INTERNET) in its Android manifest and is technically unable to establish network connections.
* **No Proprietary Servers:** The developer operates no backend servers or cloud databases. Neither the developer nor third parties gain access to your address book or events through BirthdayBuddy.
* **No Tracking and No Ads:** BirthdayBuddy contains zero analytics, telemetry, crash-reporting, or advertising SDKs and does **not** use Google Play Services.

All data processing takes place exclusively locally on your Android device.

## 3. Processed Data and Android Permissions

To display and remind you of birthdays, wedding anniversaries, name days, and custom contact events, BirthdayBuddy accesses the following local interfaces strictly after you grant the respective Android permission:

* **Read Contacts (READ_CONTACTS):** Used solely to read relevant entries locally from the Android system Contacts Provider (names, profile photo URIs, contact groups/labels, phone numbers, existing messenger links, and date events such as birthdays, anniversaries, name days, and custom events). This data is required to display events inside the app and optionally in the homescreen widget.
* **Modify Contacts (WRITE_CONTACTS – optional):** Used exclusively when you actively add or edit a contact's birthday inside BirthdayBuddy. Changes are written directly to the Android system Contacts Provider. Without write permission, BirthdayBuddy remains usable in read-only mode.
* **Read and Write Calendar (READ_CALENDAR / WRITE_CALENDAR – optional):** Requested only if you enable Calendar Sync in Settings. BirthdayBuddy then creates local calendars under the local account name "BirthdayBuddy" in the Android system Calendar Provider and writes your enabled birthdays and events locally.
* **Notifications and Exact Alarms (POST_NOTIFICATIONS / SCHEDULE_EXACT_ALARM – optional):** Used exclusively to display locally configured event reminders reliably at the times you choose on your device.
* **Run at Startup (RECEIVE_BOOT_COMPLETED):** Allows the app to reschedule local reminders and daily homescreen widget updates locally after a device reboot, app update, or time/timezone change.

## 4. Local Storage, Caching, and Backups

BirthdayBuddy strictly separates cached system contacts from your personal app settings:

* **Local Contact Cache (AppDatabase):** Contact data read from the system address book, pending notification states, and locally cached contact avatars (internal image cache) are stored exclusively in protected local app storage on your device. Via Android's backup extraction rules, this database is explicitly excluded from cloud backups and device-to-device transfers.
* **App Settings and User Metadata (SettingsDatabase):** Your app preferences (theme, color scheme, filter options), notification rules, label configurations, as well as gift ideas and spouse links you create inside the app (referenced via technical contact lookup keys) are stored in a separate settings database. This settings database may be backed up and restored via operating-system-level Android Backup (such as Google Cloud Backup, if enabled in your Android system settings) and direct Android device-to-device transfer. The developer has no access to operating-system backups; such backups are governed by the privacy policy of your OS or cloud provider.
* **Manual Local JSON Export and Import:** Under "Settings → Backup", you can manually export and import your gift ideas (including contact name and lookup key for re-association) as a local JSON file via the Android system file picker (Storage Access Framework). You alone choose and control where this file is stored (local device storage or a storage provider of your choice).

## 5. Optional System Integration and User-Initiated Sharing

Data is passed to other apps on your device strictly upon your explicit action:

* **Phone, SMS, Messenger, and Contacts Apps:** Only when you actively tap an action button (for example calling, composing an SMS, editing a contact in the system Contacts app, or opening a chat in an installed messenger app such as WhatsApp, Signal, Telegram, Threema, Viber, Facebook Messenger, Skype, Discord, or Google Meet) does BirthdayBuddy pass the respective phone number or contact URI to the selected target app via a local Android Intent. To display matching action buttons locally, BirthdayBuddy queries the local Android Package Manager on-device to check which supported messengers are installed; no data leaves the device.
* **Android 16+ System Integration (AppFunctionService):** On Android 16 and newer, BirthdayBuddy exposes local capabilities via the OS-protected AppFunctionService interface (guarded by the system permission BIND_APP_FUNCTION_SERVICE) to query upcoming birthdays or a contact's birthday and to prepare a birthday message or birthday edit. Only the Android system and on-device system agents or assistants authorized by you can bind to this interface, and only while BirthdayBuddy holds the Contacts permission. Sending a message or saving an edit always requires your confirmation.
* **Homescreen Widget:** If you add the optional BirthdayBuddy widget to your home screen, it locally displays upcoming birthdays according to your label visibility settings.

## 6. Revocation, Data Deletion, and Your Rights

Because all data is processed exclusively locally on your device, you can exercise full control over your data directly at any time:

* **Revoking Permissions:** You can revoke any granted permission (Contacts, Calendar, Notifications, Alarms) at any time in the Android system settings. As soon as the Contacts permission (READ_CONTACTS) is revoked, BirthdayBuddy automatically clears the local contact cache (AppDatabase) on the next sync and stops exposing contact data in the app, widget, notifications, and AppFunctionService.
* **Clearing Local Data and Cache:** Under "Settings → Storage Management", you can clear the app and image cache at any time and jump directly to Android's App Info screen to wipe all stored app data completely. Local calendar entries created by BirthdayBuddy are automatically removed from the system calendar when you disable Calendar Sync.
* **Uninstallation:** Uninstalling BirthdayBuddy permanently deletes all local app databases and caches from your device. Your original contacts in the Android system address book remain untouched. Manually exported JSON backup files and OS-level cloud backups can be deleted at their respective storage locations at any time.
* **Access and Right to Lodge a Complaint:** Because the developer does not collect or store any personal usage data, the developer holds no personal data about you. Nevertheless, if you have privacy-related concerns, you have the right to contact the developer or lodge a complaint with a competent data protection supervisory authority.

## 7. Open-Source License (GPLv3)

BirthdayBuddy is free and open-source software licensed under the [GNU General Public License Version 3 (GPLv3)](https://www.gnu.org/licenses/gpl-3.0.html). In accordance with this license, you are expressly permitted to inspect the source code, copy, redistribute, and modify the software under the terms of the GPLv3. To the extent permitted by applicable law and as set forth in the GPLv3, the software is provided free of charge and without warranty.

## 8. Updates to This Privacy Policy

This Privacy Policy may be updated to reflect new app features or changes in legal requirements. The current version is always available directly inside the app under "Settings → About the app → Privacy Policy".

---

**Effective Date:** 2026-12-01
