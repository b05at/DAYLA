# DAYLA

Kalender-Dashboard für Android-Tablets und Linux – Uhr, Datum, Monatskalender mit Tagesliste,
Wetter und die nächste Müllabfuhr als Vollbild.

## Funktionen

![Funktionsskizze](docs/skizze.png)

*Die Skizze wird bei jedem Build automatisch aus dem App-Code erzeugt.*

- **Uhr und Datum** groß in der Kopfzeile (ohne Begrüßung)
- **Monatskalender** mit Punkten an Tagen mit Terminen; Tag antippen zeigt die Termine rechts.
  Nach 2 Minuten ohne Berührung springt die Ansicht zurück auf heute.
- **Kalender-Anbindung**
  - **CalDAV** (Nextcloud, iCloud mit App-Passwort, Synology, Radicale, Baïkal …): Server-Adresse,
    Benutzer und Passwort eingeben → „Verbinden“ findet alle Kalender, einzeln an-/abwählbar
  - **Google Kalender** über die „Privatadresse im iCal-Format“
    (calendar.google.com → Einstellungen → Kalender wählen → Privatadresse im iCal-Format)
  - beliebige **iCal-/ICS-Links** (webcal:// wird unterstützt)
- **Müllkalender**: jeden Kalender als „Müll“ markieren → Abholtermine erscheinen nicht im Monatskalender, sondern in „Als Nächstes“ und am Abholtag als schmales Band unten („Müllabfuhr heute: Gelber Sack“).
- **Wetter** von Open-Meteo (kostenlos, ohne Konto), Ort frei wählbar
- Termine werden zwischengespeichert – das Dashboard zeigt auch ohne Netz die letzten Daten

## Installation

Unter [Releases](https://github.com/b05at/DAYLA/releases):

- **Android** (ab Android 10): `DAYLA-x.y.z.apk`. Aktualisiert sich selbst über GitHub-Releases.
- **Linux**: `DAYLA-x.y.z-linux-amd64.deb` (Debian/Ubuntu/Mint) bzw. `…-linux-x86_64.rpm` (Fedora/openSUSE).
  Nutzt die Java-Laufzeit der Distribution (Java 17 oder neuer).
  Tasten: F11 Vollbild, Esc zurück, F5 aktualisieren, Strg+Q beenden. Start im Fenster: `dayla --window`.

## Bauen

Jeder Push auf `main` baut per GitHub Actions APK, .deb und .rpm und legt ein Release an.
Lokal: `./gradlew :app:assembleRelease` bzw. `./gradlew :desktop:run`.

Die Oberfläche (Dashboard + Einstellungen) und die Kalender-Logik liegen einmal unter
`app/src/main/java/at/b05/dayla/{core,ui}` und werden für Linux unverändert mitübersetzt.
