# Roller-Navi

Android-Navi für Roller: Die App nutzt nur Straßen bis zu einer einstellbaren Höchstgeschwindigkeit (z. B. 60 km/h). Autobahnen, Kraftfahrstraßen, Anliegerstraßen sowie Rad- und Fußwege sind gesperrt. Gibt es keine Route ohne Regelverstoß, zeigt die App die betroffenen Abschnitte und fragt nach.

Die Routen werden offline auf dem Handy berechnet, mit [BRouter](https://github.com/abrensch/brouter) (MIT-Lizenz) und OpenStreetMap-Daten.

## Installieren

1. Unter **Releases** (rechts auf der GitHub-Seite) die neueste Datei `RollerNavi-x.y.z.apk` auf dem Handy herunterladen.
2. Die Datei antippen. Beim ersten Mal fragt Android, ob der Browser Apps installieren darf. Das einmal erlauben.
3. Nach dem ersten Start: lange auf die Karte tippen (zuerst Start, dann Ziel). Die App fragt dann, ob sie die Kartendaten fürs Routing laden soll (ca. 250 MB, am besten im WLAN).

> Hinweis: Bis die App eine feste Signatur hat (Etappe 2), muss man sie vor einem Update eventuell deinstallieren.

## Stand

Etappe 1 (Prototyp): Start und Ziel per langem Tippen, Tempo-Grenze per Regler, Route auf der Karte, Ausnahme mit Bestätigung. Alles Weitere steht in [ANFORDERUNGEN.md](ANFORDERUNGEN.md).

## Entwicklung

- Die APK baut GitHub Actions bei jedem Push (`.github/workflows/build.yml`). Das Ergebnis liegt beim jeweiligen Lauf unter „Artifacts“.
- Ein Release entsteht durch einen Tag, z. B. `git tag v0.1.0 && git push origin v0.1.0`.
- Das Routing-Profil liegt in [`profile/roller.brf`](profile/roller.brf).
- Zum Testen des Profils ohne App: [`tools/testkarte.html`](tools/testkarte.html).
