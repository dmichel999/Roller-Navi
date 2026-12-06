# Roller-Navi

Android-Navi für Roller: Die App nutzt nur Straßen bis zu einer einstellbaren Höchstgeschwindigkeit (z. B. 60 km/h). Autobahnen, Kraftfahrstraßen, Anliegerstraßen sowie Rad- und Fußwege sind gesperrt. Gibt es keine Route ohne Regelverstoß, zeigt die App die betroffenen Abschnitte und fragt nach.

Die Routen werden offline auf dem Handy berechnet, mit [BRouter](https://github.com/abrensch/brouter) (MIT-Lizenz) und OpenStreetMap-Daten.

## Funktionen

- Adresssuche, Favoriten, Zwischenziele, Ziel per langem Tippen
- Mehrere Rollerprofile (eigene km/h-Grenze, Variante B, Belag, ruhige Strecken, Farbe des Roller-Symbols)
- Live-Navigation mit Sprachansagen (auch über Bluetooth-Helm), Tempolimit-Schild, Ankunftszeit, Neuberechnung, läuft bei gesperrtem Bildschirm weiter
- Tankstellen entlang der Route, Regenradar und Regenwarnung
- Profilseite: automatische Fahrtaufzeichnung, Statistik, Fahrtenliste mit Karte, GPX-Export, Sicherung
- Hell, dunkel oder automatisch; Hinweis auf neue Versionen

Details: [docs/specification.md](docs/specification.md) · Änderungen: [docs/releases.md](docs/releases.md)

## Installieren

1. Unter **Releases** (rechts auf der GitHub-Seite) die neueste Datei `RollerNavi-<Version>.apk` herunterladen. Klappt der Download am Handy nicht, einen anderen Browser (z. B. Firefox) nehmen oder die Datei am Laptop laden und aufs Handy kopieren. Spätere Updates lädt die App selbst.
2. Die Datei antippen. Beim ersten Mal fragt Android, ob die App (Browser oder Dateimanager) Apps installieren darf. Das einmal erlauben.
3. Beim ersten Start Standort und Benachrichtigungen erlauben. Ziel suchen; die App fragt dann, ob sie die Kartendaten fürs Routing laden soll (ca. 250 MB, am besten im WLAN).

> **Update auf 26.12-Build.002b:** Ein letztes Mal die alte App deinstallieren (ab jetzt feste Signatur). Danach meldet die App neue Versionen selbst und installiert sie auf Tipp, die Kartendaten bleiben erhalten.

## Versionierung

Schema `YY.MM-Build.XXXb` (z. B. `26.12-Build.001b`), `b` = Beta. Die Version steht nur an einer Stelle: `appVersion` in [`app/build.gradle.kts`](app/build.gradle.kts). Sie erscheint in der App unten in den Einstellungen.

## Entwicklung

- GitHub Actions baut bei jedem Push Tests und APK (`.github/workflows/build.yml`). Das Ergebnis liegt beim jeweiligen Lauf unter „Artifacts“.
- Release: `appVersion` erhöhen, `docs/releases.md` und `docs/release-text.md` pflegen, dann Tag `v<Version>` pushen, z. B. `git tag v26.12-Build.002b && git push origin v26.12-Build.002b`. Passt der Tag nicht zur Version, bricht der Build ab.
- Das Routing-Profil liegt in [`profile/roller.brf`](profile/roller.brf).

### Feste Signatur einrichten (einmalig)

Ohne feste Signatur baut die CI mit einem zufälligen Debug-Schlüssel, und jedes Update braucht eine Neuinstallation.

1. Am Mac im Repo-Ordner: `bash scripts/signatur-erstellen.sh` – legt den Schlüssel in `~/RollerNavi-Signatur` an (nicht im Repo). Ordner sichern.
2. Auf GitHub unter *Settings → Secrets and variables → Actions* zwei Secrets anlegen: `KEYSTORE_BASE64` und `KEYSTORE_PASSWORD` (Inhalte der beiden Dateien, die das Skript nennt).
3. Ab dem nächsten Build ist die Signatur fest. Einmal noch deinstallieren, danach nie wieder.

## Datenschutz

Alle Fahrten, Favoriten und Einstellungen bleiben auf dem Handy. Online-Dienste werden nur für Kartenbild, Adresssuche (Photon), Tankstellen (Overpass), Regenradar (RainViewer), Regenvorhersage (Bright Sky) und den Update-Check (GitHub) genutzt – ohne Konto, ohne Tracking.
