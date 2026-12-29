# Datenschutzerklärung

Der Schutz Ihrer persönlichen Daten hat bei **BirthdayBuddy** höchste Priorität. Diese Datenschutzerklärung informiert Sie transparent darüber, welche Daten die App auf Ihrem Endgerät verarbeitet, wofür Systemberechtigungen benötigt werden und wie Sie jederzeit die volle Kontrolle über Ihre Daten behalten.

## 1. Verantwortlicher und Kontakt

Verantwortlich für die App BirthdayBuddy ist:

* **Entwickler / Projekt:** Christof Heckmann (Projektkennung: Quiter)
* **E-Mail:** [geburtstagsbuddy@gmail.com](mailto:geburtstagsbuddy@gmail.com)
* **Anschrift:** **PLZ / Ort / Straße vor Veröffentlichung durch den Betreiber zu ergänzen, sofern rechtlich erforderlich**

Bei Fragen zum Datenschutz im Zusammenhang mit BirthdayBuddy können Sie sich jederzeit per E-Mail an die oben genannte Kontaktadresse wenden.

## 2. Grundprinzip: 100 % Offline und keine Serverübertragung

BirthdayBuddy wurde nach dem Prinzip der strengen Datensparsamkeit („Offline-First“) entwickelt:

* **Keine Internetberechtigung:** Die App fordert im Android-Systemmanifest **keine** Berechtigung für den Netzwerk- oder Internetzugriff (INTERNET) an und kann technisch keine Netzwerkverbindungen aufbauen.
* **Keine eigenen Server:** Es existieren keine Backend-Server oder Cloud-Datenbanken des Entwicklers. Weder der Entwickler noch Dritte erhalten durch BirthdayBuddy Zugriff auf Ihr Adressbuch oder Ihre Termine.
* **Kein Tracking und keine Werbung:** BirthdayBuddy enthält keinerlei Analyse-, Telemetrie-, Crash-Reporting- oder Werbe-SDKs und nutzt **keine** Google Play Services.

Sämtliche Verarbeitungsschritte finden ausschließlich lokal auf Ihrem Android-Endgerät statt.

## 3. Verarbeitete Daten und Android-Berechtigungen

Um Geburtstage, Hochzeitstage, Namenstage und weitere Kontakt-Ereignisse darzustellen und daran zu erinnern, greift BirthdayBuddy ausschließlich bei ausdrücklich erteilter Systemberechtigung lokal auf folgende Schnittstellen zu:

* **Kontakte lesen (READ_CONTACTS):** Dient dem lokalen Auslesen relevanter Einträge aus dem Android-System-Adressbuch (Namen, Profilbild-Verweise, Kontaktgruppen/Labels, Telefonnummern, vorhandene Messenger-Verknüpfungen sowie Datumsfelder wie Geburtstage, Jahrestage, Namenstage und benutzerdefinierte Ereignisse). Diese Daten werden benötigt, um Ereignisse in der App und optional im Homescreen-Widget anzuzeigen.
* **Kontakte bearbeiten (WRITE_CONTACTS – optional):** Wird ausschließlich dann verwendet, wenn Sie in BirthdayBuddy aktiv ein Geburtsdatum für einen Kontakt eintragen oder ändern. Die Änderung wird direkt im Android-System-Adressbuch gespeichert. Ohne Schreibberechtigung bleibt BirthdayBuddy im reinen Lesemodus nutzbar.
* **Kalender lesen und schreiben (READ_CALENDAR / WRITE_CALENDAR – optional):** Wird nur angefordert, wenn Sie in den Einstellungen die Kalender-Synchronisation aktivieren. BirthdayBuddy legt dann lokale Kalender unter dem lokalen Kontonamen „BirthdayBuddy“ im Android-Systemkalender an und trägt dort Ihre aktivierten Geburtstage und Ereignisse lokal ein.
* **Benachrichtigungen und exakte Alarme (POST_NOTIFICATIONS / SCHEDULE_EXACT_ALARM – optional):** Werden ausschließlich verwendet, um lokal konfigurierte Erinnerungen zuverlässig zu den von Ihnen festgelegten Uhrzeiten auf Ihrem Gerät anzuzeigen.
* **Start nach Geräteneustart (RECEIVE_BOOT_COMPLETED):** Ermöglicht es der App, geplante lokale Erinnerungen sowie die tägliche Aktualisierung des Homescreen-Widgets nach einem Neustart des Geräts, einem App-Update oder einer Zeit-/Zeitzonenänderung lokal neu einzuplanen.

## 4. Lokale Datenspeicherung, Caching und Backups

BirthdayBuddy trennt zwischengespeicherte Systemkontakte strikt von Ihren persönlichen App-Einstellungen:

* **Lokaler Kontakt-Cache (AppDatabase):** Aus dem System-Adressbuch gelesene Kontaktdaten, der Status ausstehender Benachrichtigungen sowie lokal zwischengespeicherte Kontaktbilder (interner Bild-Cache) werden ausschließlich lokal im geschützten App-Speicher vorgehalten. Diese Datenbank ist über die Android-Sicherungsregeln explizit vom Cloud-Backup und vom Gerätetransfer ausgeschlossen.
* **App-Einstellungen und Zusatzdaten (SettingsDatabase):** Ihre App-Konfiguration (Design, Farbschema, Filteroptionen), Benachrichtigungsregeln, Label-Einstellungen sowie von Ihnen in der App hinterlegte Geschenkideen und Ehepartner-Verknüpfungen (gespeichert über technische Kontakt-Lookup-Keys) liegen in einer separaten Einstellungsdatenbank. Diese Einstellungsdatenbank kann über die betriebssystemseitige Android-Datensicherung (z. B. Google-Cloud-Backup, sofern in Ihren Android-Systemeinstellungen aktiviert) sowie beim direkten Android-Gerät-zu-Gerät-Transfer gesichert und wiederhergestellt werden. Auf etwaige Sicherungen Ihres Betriebssystem-Anbieters hat der Entwickler keinen Zugriff; hierfür gelten die Datenschutzbestimmungen des jeweiligen Plattformanbieters.
* **Manueller lokaler JSON-Export und -Import:** Über „Einstellungen → Backup“ können Sie Ihre Geschenkideen (einschließlich Kontaktname und Lookup-Key zur Wiederzuordnung) auf eigenen Wunsch als lokale JSON-Datei über die Android-Dateiauswahl exportieren und importieren. Wo diese Datei gespeichert wird (lokaler Gerätespeicher oder ein von Ihnen gewählter Speicheranbieter), entscheiden allein Sie.

## 5. Optionale Systemintegration und Weitergabe auf Nutzeraktion

Eine Übergabe von Daten an andere Apps auf Ihrem Gerät erfolgt ausschließlich auf Ihre ausdrückliche Veranlassung hin:

* **Telefon, SMS, Messenger und Kontakte-App:** Erst wenn Sie aktiv auf eine Aktionsschaltfläche tippen (z. B. Anrufen, SMS verfassen, Kontakt in der System-Kontakte-App bearbeiten oder einen Chat in einer installierten Messenger-App wie WhatsApp, Signal, Telegram, Threema, Viber, Facebook Messenger, Skype, Discord oder Google Meet öffnen), übergibt BirthdayBuddy die entsprechende Telefonnummer bzw. Kontakt-URI per lokalem Android-Intent an die gewählte App. Zur rein lokalen Anzeige passender Schaltflächen prüft BirthdayBuddy über die Android-Paketabfrage auf dem Gerät, welche unterstützten Messenger installiert sind; es werden dabei keine Daten versendet.
* **Android 16+ System-Integration (AppFunctionService):** Auf Geräten ab Android 16 stellt BirthdayBuddy über die durch das Betriebssystem geschützte Schnittstelle AppFunctionService (Systemberechtigung BIND_APP_FUNCTION_SERVICE) lokale Funktionen bereit (Abfrage anstehender Geburtstage oder eines Kontaktgeburtstags sowie Vorbereiten einer Nachricht oder Geburtstagsänderung). Auf diese Schnittstelle können ausschließlich vom Android-System und von Ihnen autorisierte lokale System-Agenten oder Assistenten zugreifen – und nur solange BirthdayBuddy die Kontaktberechtigung besitzt. Das Absenden einer Nachricht oder Speichern einer Änderung erfordert stets Ihre Bestätigung.
* **Homescreen-Widget:** Wenn Sie das optionale BirthdayBuddy-Widget zu Ihrem Startbildschirm hinzufügen, zeigt es lokal die nächsten anstehenden Geburtstage gemäß Ihren Label-Einstellungen an.

## 6. Widerruf, Datenlöschung und Ihre Rechte

Da sämtliche Daten ausschließlich lokal auf Ihrem Gerät verarbeitet werden, können Sie Ihre Datenschutzrechte jederzeit unmittelbar selbst ausüben:

* **Widerruf von Berechtigungen:** Sie können jede erteilte Berechtigung (Kontakte, Kalender, Benachrichtigungen, Alarme) jederzeit in den Android-Systemeinstellungen entziehen. Sobald die Kontaktberechtigung (READ_CONTACTS) entzogen wird, leert BirthdayBuddy bei der nächsten Synchronisation automatisch den lokalen Kontakt-Cache (AppDatabase) und blendet Kontaktdaten in der App, im Widget, in Benachrichtigungen und über AppFunctionService aus.
* **Lokale Daten und Cache löschen:** Unter „Einstellungen → Speicherverwaltung“ können Sie den App- und Bild-Cache jederzeit leeren sowie direkt die Android-App-Einstellungen öffnen, um sämtliche gespeicherten App-Daten vollständig zurückzusetzen. Lokale Kalendereinträge von BirthdayBuddy werden beim Deaktivieren der Kalender-Synchronisation automatisch aus dem Systemkalender entfernt.
* **Deinstallation:** Durch das Deinstallieren von BirthdayBuddy werden alle lokalen Datenbanken und Caches der App vollständig vom Gerät gelöscht. Ihre Originalkontakte im Android-Adressbuch bleiben davon unberührt. Manuell exportierte JSON-Dateien sowie betriebssystemseitige Backups können Sie jederzeit am jeweiligen Speicherort löschen.
* **Auskunft und Beschwerderecht:** Da der Entwickler keinerlei personenbezogene Nutzungsdaten erhebt oder speichert, liegen dem Entwickler keine Daten zu Ihrer Person vor. Unbeschadet dessen haben Sie bei datenschutzrechtlichen Anliegen das Recht, den Entwickler zu kontaktieren oder sich an eine zuständige Datenschutz-Aufsichtsbehörde zu wenden.

## 7. Open-Source-Lizenz (GPLv3)

BirthdayBuddy ist freie Open-Source-Software und steht unter der [GNU General Public License Version 3 (GPLv3)](https://www.gnu.org/licenses/gpl-3.0.html). Im Einklang mit dieser Lizenz sind Sie berechtigt, den Quellcode einzusehen, die Software zu kopieren, weiterzugeben und unter den Bedingungen der GPLv3 zu modifizieren. Die Software wird im Rahmen der gesetzlichen Zulässigkeit und gemäß den Bestimmungen der GPLv3 unentgeltlich und ohne Gewährleistung bereitgestellt.

## 8. Aktualität und Änderungen dieser Datenschutzerklärung

Diese Datenschutzerklärung kann bei neuen App-Funktionen oder geänderten rechtlichen Anforderungen angepasst werden. Die jeweils aktuelle Fassung ist jederzeit direkt in der App unter „Einstellungen → Über die App → Datenschutzerklärung“ einsehbar.

---

**Stand:** 01.12.2026
