# Architektur (arc42, schlank)

## 1 Einführung und Ziele

Android-Navi für Roller, das nur erlaubte Straßen bis zu einer einstellbaren Geschwindigkeit nutzt (Details: [specification.md](specification.md)).

Qualitätsziele:
1. **Regeltreue:** Die km/h-Grenze ist hart; Ausnahmen nur mit Bestätigung.
2. **Offline-Routing:** Routen entstehen auf dem Handy, ohne Server.
3. **Wartbarkeit ohne lokale Werkzeuge:** Bauen, Testen und Verteilen laufen komplett über GitHub.

## 2 Randbedingungen

- Allgemeine Vorgaben: Masterprompt Privat & Verein (Versionierung, Doku, Sicherheit, Design).
- Kein Android Studio lokal, kein Java am Mac → Build nur in GitHub Actions.
- Verteilung als APK über GitHub Releases (öffentliches Repo), zwei Nutzer.
- Keine Konten, keine API-Schlüssel, kein Tracking.

## 3 Kontextabgrenzung

| Partner | Zweck | Richtung |
|---|---|---|
| OpenFreeMap | Vektorkacheln und Kartenstil | App → Dienst |
| brouter.de | Routing-Kacheln (rd5), einmalig je Region | App → Dienst |
| Photon (komoot) | Adresssuche | App → Dienst |
| Overpass API | Tankstellen entlang der Route | App → Dienst |
| RainViewer | Radar-Kacheln | App → Dienst |
| Bright Sky (DWD) | Regenvorhersage | App → Dienst |
| GitHub API | Update-Check | App → Dienst |
| GitHub Actions/Releases | Build, Tests, Verteilung | Entwicklung |

## 4 Lösungsstrategie

BRouter läuft als Bibliothek in der App. Das Rollerprofil `profile/roller.brf` wird als Asset mitgeliefert; pro Kombination aus Profil-Optionen schreibt die App eine eigene Profildatei (Parameter per Regex ersetzt). Erst wird streng gerechnet, ohne Ergebnis im `soft_mode`; dann zeigt ein Dialog die Verstöße. Navigation, Ansagen und Aufzeichnung hängen am selben Standort-Listener im ViewModel; ein Foreground Service hält den Prozess bei gesperrtem Bildschirm am Leben.

## 5 Bausteinsicht

| Paket | Aufgabe |
|---|---|
| `routing` | BRouter-Aufruf, Profilerzeugung, GeoJSON-Parser, Regeln für die Anzeige, Kachel-Download |
| `navigation` | Position auf der Route, Sprachausgabe, Standort, Foreground Service |
| `daten` | Einstellungen, Rollerprofile, Favoriten, Fahrtenbuch, Online-Dienste (Netz, Suche, Tankstellen, Wetter, Update) |
| `karte` | MapLibre-Ansicht mit eigenen Ebenen (Route, Punkte, Tankstellen, Spur, Radar, Roller-Symbol) |
| `ui` | Compose-Oberfläche, ein `HauptViewModel`, Seiten Planung/Navigation/Einstellungen/Profil |

## 8 Querschnittliche Konzepte

- **Persistenz:** SharedPreferences für Einstellungen, Profile und Favoriten (JSON); je Fahrt eine JSON-Datei plus `index.json` für die Liste.
- **Theming:** Material 3 mit Farben aus dem Privat Design System (Tokens als Kotlin-Konstanten in `ui/Theme.kt`). Kartenstil passend hell/dunkel.
- **Fehlerbehandlung:** Online-Dienste geben `null` zurück; die Oberfläche zeigt eine verständliche Meldung (kein stiller Fehlschlag).
- **Versionierung:** eine Konstante `appVersion` in `app/build.gradle.kts` → `BuildConfig.VERSION_NAME`; die CI prüft, dass der Tag passt.
- **Signatur:** feste PKCS12-Signatur aus GitHub-Secrets, sonst Debug-Signatur.

## 9 Entscheidungen

| Datum | Kontext | Entscheidung | Begründung |
|---|---|---|---|
| 05.12.2026 | Routing-Dienst | BRouter offline statt GraphHopper | kostenlos, offline, harte Sperren möglich |
| 05.12.2026 | Plattform | Native Kotlin/Compose | beide Nutzer Android, Hintergrundbetrieb und TTS nötig |
| 05.12.2026 | Startweg | APK aus GitHub Releases, Installation per Datei | kein Play Store, kein Server |
| 05.12.2026 | Lokale Daten | JSON-Dateien statt Room | wenige, einfache Datensätze; spart Annotation-Processing (KSP) und Build-Risiko ohne lokale Tests |
| 05.12.2026 | Fahrzeit | eigene Schätzung aus Tempolimits | BRouter-Schätzung für Roller unbrauchbar |
| 05.12.2026 | Design | Design-System-Farben in Compose übernommen | Masterprompt; das CSS-System selbst ist für Web-UIs gedacht |
| 05.12.2026 | Code-Stil | `.editorconfig` mit 4 Leerzeichen für Kotlin/XML | Kotlin-Konvention, sonst Standard-Config aus dem Masterprompt |
| 05.12.2026 | Versionierung | Wechsel 0.x → `26.12-Build.001b`, versionCode = 100 + Zähler | Masterprompt; Offset hält den Code über den alten Laufnummern |
| 05.12.2026 | Signatur | PKCS12 per openssl, als GitHub-Secret | kein Java am Mac nötig, Schlüssel nie im Repo |
| 06.12.2026 | Dunkler Kartenstil | Eigener Stil als Asset, per Skript aus OpenFreeMap „liberty“ umgefärbt | inoffizieller Dunkelstil könnte verschwinden; Farben pro Ebenen-Rolle statt Invertieren |
| 06.12.2026 | Updates | APK in der App laden (FileProvider) und den System-Installer öffnen | Handy-Browser brach Downloads ab; kein Play Store |
| 06.12.2026 | Oberfläche | Material 3 mit Design-System-Farben, Material You optional | aktuelle Android-Standards, Markenfarben bleiben Standard |
| 06.12.2026 | App-Icon | Adaptives Vektor-Icon aus Skript (`scripts/app-icon.py`), nur Verläufe, keine Filter | als VectorDrawable darstellbar, reproduzierbar |

## 11 Risiken und technische Schulden

- OSM unterscheidet „100 per Schild“ und „100 per Gesetz“ in den BRouter-Daten nicht; Variante B wirkt deshalb oft wie „streng“.
- Der eigene Dunkelstil basiert auf dem liberty-Stil; ändert OpenFreeMap dessen Ebenen, Skript neu laufen lassen.
- Öffentliche Dienste (Photon, Overpass, RainViewer, Bright Sky) ohne Garantie; die App funktioniert ohne sie weiter, nur ohne die jeweilige Funktion.
- Ansagen ohne Straßennamen.
- Aufzeichnung hängt am ViewModel: Wird die App aus dem Task-Manager entfernt, endet sie (die Fahrt wird gespeichert).
