# Roller-Navi

Android-Navi für Roller (Kotlin, Compose, MapLibre, BRouter offline). Allgemeine Regeln: root-`MASTERPROMPT.md` (Privat & Verein). Projektumfang: komplex → Spezifikation in `docs/specification.md`, Architektur in `docs/architecture.md`, Aufgaben in `docs/tasks.md`.

- **Version:** Schema `YY.MM-Build.XXXb`, einzige Stelle `appVersion` in `app/build.gradle.kts`; Tag `v<Version>` erzeugt das Release. Jede Änderung → neuer Build in `docs/releases.md` und `docs/release-text.md`.
- **Bauen/Testen:** nur GitHub Actions (kein Java lokal). Push per `git push` im Terminal-Tab des Users (SSH).
- **Stand:** 26.12-Build.002b – Material 3, eigener Dunkelstil, In-App-Update; offene Punkte in `docs/tasks.md`.

## Datei-Karte

| Datei | Zuständig für |
|---|---|
| `profile/roller.brf` | BRouter-Rollerprofil (Regeln) |
| `scripts/dunkler-kartenstil.py` → `assets/karte_dunkel.json` | eigener dunkler Kartenstil |
| `scripts/app-icon.py` → `res/drawable/ic_launcher_*.xml` | App-Icon (nicht von Hand bearbeiten) |
| `routing/RollerRouter.kt` | BRouter-Aufruf, Profilerzeugung je Option |
| `routing/Route.kt` | Route, Abschnitte, Hinweise, Anzeige-Regeln, GeoJSON-Parser |
| `routing/Kacheln.kt` | Download der rd5-Kacheln |
| `navigation/Navigator.kt` | Position auf der Route, nächster Hinweis |
| `navigation/Sprache.kt`, `Standort.kt`, `FahrtDienst.kt` | TTS, GPS, Foreground Service |
| `daten/Einstellungen.kt`, `Profile.kt`, `Favoriten.kt` | gespeicherte Einstellungen |
| `daten/Fahrten.kt` | Aufzeichnung, Fahrtenbuch, GPX, Statistik |
| `daten/Netz.kt`, `Adresssuche.kt`, `Tankstellen.kt`, `Wetter.kt`, `Aktualisierung.kt` | Online-Dienste |
| `karte/KartenAnsicht.kt` | Karte und Ebenen, Roller-Symbol |
| `ui/HauptViewModel.kt` | gesamter Zustand und Abläufe |
| `ui/RollerNaviApp.kt` | Wurzel, Berechtigungen, Dialoge |
| `ui/PlanungsAnsicht.kt`, `NavigationsAnsicht.kt` | Overlays über der Karte |
| `ui/EinstellungenSeite.kt`, `ProfilSeite.kt`, `Seitenbausteine.kt` | Vollbild-Seiten, M3-Bausteine (Vollseite, Schalter, Auswahl, Blatt) |
| `ui/Theme.kt`, `Format.kt` | Farben, Formatierung |
| `app/src/test/…` | Unit-Tests |
