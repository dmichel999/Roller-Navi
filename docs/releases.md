# Releases

Format nach [Keep a Changelog](https://keepachangelog.com/de/1.1.0/). Versionsschema `YY.MM-Build.XXXb`: Jahr.Monat, projektweit fortlaufender Build-Zähler, `b` = Beta (bis die App ausdrücklich für stabil erklärt wird). Die Version steht nur in `app/build.gradle.kts` (`appVersion`).

## 26.12-Build.002b – 06.12.2026

Erster Build mit fester Signatur. Die App muss ein letztes Mal deinstalliert werden, danach gehen Updates einfach drüber (die Kartendaten bleiben erhalten).

### Added
- Eigener dunkler Kartenstil für die Nachtfahrt (erzeugt mit `scripts/dunkler-kartenstil.py`).
- Update direkt in der App: neue Version laden und Installation starten, ohne Browser.
- Übersicht der Kartendaten fürs Routing in den Einstellungen (Größe, Stand, aktualisieren, löschen).
- Knöpfe „Mein Standort“ und „Regenradar“ auf der Karte.
- Positionssymbol wählbar: Pfeil im Kreis oder Roller von oben.
- Farben aus dem Hintergrundbild (Material You) zuschaltbar, Standard bleiben die Design-System-Farben.
- Neues App-Icon: Roller mit 45er-Schild auf hellem Grund, mit Monochrom-Ebene für Designfarben-Icons (erzeugt mit `scripts/app-icon.py`).

### Changed
- Oberfläche nach Material 3: Suchleiste, Bottom Sheets für Route, Fahrt und Tankstelle, Abbiegekarte, Seiten mit großer Titelleiste und Listen-Einstellungen, Zurück-Geste mit Vorschau.
- Größerer Zwischenspeicher für Kartenbilder (400 MB).

### Fixed
- Feste Release-Signatur aktiv: Updates ohne Deinstallieren, Kartendaten müssen nicht mehr neu geladen werden.

## 26.12-Build.001b – 05.12.2026

Wechsel vom alten Schema (0.x) auf die datumsbasierte Versionierung. Die App muss einmal neu installiert werden.

### Added
- Mehrere Rollerprofile mit eigener km/h-Grenze, Variante B, „unbefestigte Wege meiden“, „ruhige Strecken bevorzugen“ und Symbolfarbe.
- Roller-Symbol mit Fahrtrichtung statt blauem Punkt, Farbe wählbar.
- Design hell, dunkel oder automatisch; Farben aus dem Design System; neues App-Symbol.
- Favoriten (Stern in der Routenkarte, Schnellauswahl unter der Suche).
- Zwischenziele über Suche, langes Tippen oder Tankstelle.
- Tankstellen entlang der Route (antippen → als Zwischenziel).
- Regenradar als Kartenebene und Regenwarnung für die nächsten 3 Stunden.
- Navigation und Aufzeichnung laufen bei gesperrtem Bildschirm weiter (Benachrichtigung mit nächstem Abbiegehinweis).
- Profilseite: automatische Fahrtaufzeichnung, freie Aufzeichnung, Statistik pro Woche/Monat/Jahr, Balkendiagramm, Fahrtenliste mit Spur auf der Karte, Löschen, GPX-Export, Sicherung und Wiederherstellung.
- Ansagen: Lautstärke, „nur wichtige Ansagen“, Testansage; Bildschirm-an abschaltbar.
- Hinweise bei ausgeschaltetem GPS und fehlendem Internet, Update-Hinweis bei neuer Version auf GitHub.
- Einstellungen als eigene Seite mit Versionsanzeige.
- Unit-Tests (Regeln, Versionsvergleich, Statistik, JSON) laufen in der CI.
- Vorbereitung fester Release-Signatur (Skript und GitHub-Secrets).

### Changed
- Neutrale Startansicht der Karte (Deutschland) statt eines festen Orts.
- Doku nach Masterprompt: `docs/`-Ordner, Spezifikation, Architektur, Lizenzen; reale Ortsangaben aus den Testberichten entfernt.

### Removed
- Testkarte `tools/testkarte.html` (enthielt reale Strecken).

## 0.2.0 – 05.12.2026

### Added
- Adresssuche, Menü mit Einstellungsdialog, Navigation mit Sprachansagen.

## 0.1.1 – 05.12.2026

### Fixed
- Download der Kartendaten zuverlässig (eigener Downloader statt DownloadManager).

## 0.1.0 – 05.12.2026

### Added
- Prototyp: Routing offline mit BRouter, Route auf der Karte, Ausnahme mit Bestätigung.
