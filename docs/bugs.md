# Bugs

| Datum | Problem | Ursache | Lösung |
|---|---|---|---|
| 05.12.2026 | BRouter meldet „unknown lookup value: concrete:plates“ | Profil nutzte Werte, die es in `lookups.dat` nur als Alias gibt | Nur Haupt-Lookup-Werte verwenden; `moped` im Knoten-Kontext entfernt |
| 05.12.2026 | Kartendaten-Download endet nicht (0.1.0) | Android-DownloadManager meldet das Ende unzuverlässig | Eigener Downloader mit Fortsetzen (0.1.1) |
| 05.12.2026 | APK-Download am Handy bleibt bei 100 % hängen | Handy-Browser, nicht die App | APK am Laptop laden und kopieren; APK durch ABI-Filter von 52 auf 28 MB verkleinert |
| 06.12.2026 | App lädt die Kartendaten immer neu | Für jedes Update wurde deinstalliert, Android löscht dabei den App-Speicher | Feste Signatur aktiv (002b), Updates ohne Deinstallieren; Kartendaten-Übersicht in den Einstellungen |
| 06.12.2026 | APK-Download am Handy wird nicht fertig | Server-Antwort geprüft und korrekt (Typ und Größe stimmen), Problem liegt im Handy-Browser | Update direkt in der App (002b); für die Erstinstallation anderen Browser oder die Dateien-App nutzen |
| 05.12.2026 | Update lässt sich nicht installieren | Jeder CI-Lauf nutzt einen neuen Debug-Schlüssel | Alte App deinstallieren; feste Signatur per GitHub-Secrets vorbereitet |
