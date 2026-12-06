# Roller-Navi – Spezifikation

Stand: 05.12.2026 · App-Version 26.12-Build.001b

Quelle der Wahrheit für Funktionen und Regeln. Technische Entscheidungen stehen in [architecture.md](architecture.md), der Umsetzungsstand in Kapitel 11.

## 1. Ziel

Eine Android-Navi-App für Roller, die **nur Straßen nutzt, auf denen man mit dem Roller fahren darf und will**. Kern ist eine **harte Geschwindigkeitsgrenze**: Straßen mit einer erlaubten Höchstgeschwindigkeit über X km/h werden nicht genutzt. Gedacht ist die App hauptsächlich für die Stadt.

Normale Navi-Apps können das nicht: Im Auto-Modus kann man nur Autobahnen abwählen, Schnellstraßen nicht. Im Fahrrad-Modus werden Radwege genutzt.

## 2. Nutzer und Verteilung

- Zwei Nutzer, beide mit Android-Handys.
- Verteilung als **APK über GitHub Releases**, kein Play Store.
- Die APK wird automatisch per **GitHub Actions** gebaut.
- Die App prüft beim Start, ob auf GitHub eine neue Version liegt, und weist darauf hin.
- Kein eigener Server. Alle persönlichen Daten bleiben auf dem Handy.

## 3. Technik

| Bereich | Entscheidung |
|---|---|
| Plattform | Android (native) |
| Sprache | Kotlin |
| Oberfläche | Jetpack Compose (Material 3, mit Dunkelmodus) |
| Karte | MapLibre Native Android, Kartenkacheln von OpenFreeMap (Stil „Liberty“, dunkel vorerst der inoffizielle Stil „dark“) |
| Routing | **BRouter**, offline auf dem Handy (MIT-Lizenz), eigenes Rollerprofil, das die App aus den Einstellungen erzeugt (siehe 4.5) |
| Kartendaten fürs Routing | BRouter-Segmentdateien (5×5°-Kacheln, wöchentlich aktualisiert, ca. 100–250 MB pro Kachel) |
| Adresssuche | Photon (OSM, online) |
| Tankstellen | Overpass API (OSM-Daten) |
| Regenradar | RainViewer (Radarbild), Bright Sky (Regenvorhersage, Daten des Deutschen Wetterdiensts) |
| Sprachausgabe | Android TextToSpeech, Audio-Fokus für Bluetooth-Helm |
| Lokale Daten | JSON-Dateien pro Fahrt (statt Room, siehe architecture.md) |
| Einstellungen | SharedPreferences |
| Live-Navigation | Foreground Service (läuft bei gesperrtem Bildschirm weiter) |
| Build und Verteilung | GitHub Actions → GitHub Releases (signierte APK) |

## 4. Routing-Regeln

### 4.1 Grundregeln (immer aktiv)

- Nur Wege, die für Roller oder Mopeds erlaubt sind. **Keine Radwege, Fußwege, Fußgängerzonen, Treppen oder Feldwege ohne Moped-Freigabe.**
- Das Rollerprofil sperrt diese Wegtypen ausdrücklich (über `highway`, `access`, `moped`, `motor_vehicle`).
- Autobahnen sind immer gesperrt.
- Anliegerstraßen („Anlieger frei“, `access=destination`) sind gesperrt. Ausnahme nur nach 4.3.

### 4.2 Routing-Modus (in den Einstellungen wählbar)

**Modus „Streng nach km/h“ (Standard)**
- Straßen mit erlaubter Höchstgeschwindigkeit **über X km/h** werden nicht genutzt.
- X ist per Regler einstellbar (30–100 km/h, 10er-Schritte), gespeichert pro Rollerprofil.

**Modus „Straßenart + Schilder“ (Variante B, ein- und ausschaltbar)**
- Gesperrt sind Autobahnen, Kraftfahrstraßen und autobahnähnlich ausgebaute Bundesstraßen.
- Zusätzlich gesperrt sind Straßen mit **ausgeschildertem** Tempo über X km/h.
- Erlaubt bleiben Landstraßen, bei denen 100 km/h nur per Gesetz gelten (kein Schild).

### 4.3 Ausnahme, wenn es nicht anders geht

1. Die App berechnet die Route zuerst mit der **harten** Regel.
2. Gibt es keine Route, berechnet sie sie mit einer **weichen** Regel: Verbotene Straßen werden nur genutzt, wenn es nicht anders geht.
3. Die App zeigt einen **Hinweis mit den betroffenen Abschnitten**, z. B.: „1,2 km auf der B 12 mit 80 km/h“. Die Abschnitte sind auf der Karte markiert.
4. Die Route wird erst nach **Bestätigung** gestartet.

### 4.4 Zusätzliche Wünsche (pro Profil einstellbar)

- Unbefestigte Wege meiden.
- Ruhige Strecken bevorzugen (Hauptverkehrsstraßen abwerten).
- Zwischenziele.

### 4.5 Umsetzung mit BRouter

- Die App erzeugt aus den Einstellungen des Rollerprofils eine BRouter-Profildatei (`.brf`).
- **Harte Sperre:** Wege mit `maxspeed` über X, `motorroad=yes`, Autobahnen sowie Rad- und Fußwege bekommen `costfactor` 10000. BRouter behandelt sie dann so, als gäbe es sie nicht.
- **Weiche Regel für die Ausnahme:** Dieselben Wege über X km/h bekommen einen hohen, aber endlichen Kostenfaktor, z. B. 50. Sie werden dann nur genutzt, wenn es nicht anders geht.
- `maxspeed` wird in BRouter nach Werten abgefragt (30, 50, 70 …, `urban`, `rural`). Die App schreibt deshalb alle Werte über X in die Profildatei.
- **Fehlende Tempolimits – Regel „vorsichtig“ (entschieden):** Kleine Straßen (`residential`, `living_street`, `service`, `unclassified`, `tertiary`) ohne Angabe gelten als erlaubt. Große Straßen (`trunk`, `primary`, ggf. `secondary`) ohne Angabe gelten als „zu schnell“ und werden gesperrt. Gibt es dadurch keine Route, greift die Ausnahme mit Bestätigung (4.3). Die genaue Zuordnung wird im Prototyp an echten Strecken feinjustiert.
- Abbiegebeschränkungen (Turn Restrictions) müssen im Profil eingeschaltet sein. Das vorhandene BRouter-Moped-Profil ist als „experimentell“ markiert und berücksichtigt sie nicht. Deshalb schreiben wir ein eigenes Profil auf Basis der Auto-Profile.
- Abbiegehinweise für die Ansagen kommen aus den BRouter-Sprachhinweisen (`turnInstructionMode`).
- Das Tempolimit für die Anzeige und die markierten Ausnahme-Abschnitte kommen aus den Weg-Informationen, die BRouter pro Abschnitt mitliefert.

## 5. Funktionen

Priorität: **M** = Muss (Version 1), **S** = Sollte, **K** = Kann (später).

### 5.1 Routenplanung

| ID | Funktion | Prio |
|---|---|---|
| R1 | Start und Ziel per Adresssuche, Start auch „mein Standort“ | M |
| R2 | Ziel durch langes Tippen auf die Karte setzen | M |
| R3 | Routing nach Kapitel 4 inklusive Ausnahme mit Hinweis und Bestätigung | M |
| R4 | Anzeige von Route, Länge, Fahrzeit und Ankunftszeit | M |
| R5 | Favoriten (Zuhause, Arbeit, eigene) | M |
| R6 | Zwischenziele | S |
| R7 | Tankstellen entlang der Route anzeigen, auch als Zwischenziel wählbar | S |
| R8 | Regenwarnung für die geplante Fahrtzeit, Regenradar als Kartenebene | S |

### 5.2 Live-Navigation

| ID | Funktion | Prio |
|---|---|---|
| N1 | Karte folgt dem Standort, Ausrichtung in Fahrtrichtung | M |
| N2 | Abbiegehinweise visuell, mit Pfeil und Entfernung | M |
| N3 | Sprachansagen auf Deutsch | M |
| N4 | Läuft bei gesperrtem Bildschirm weiter, mit Benachrichtigung und Hinweis auf dem Sperrbildschirm | M |
| N5 | Ansagen über Bluetooth-Helm, Musik wird dabei leiser | M |
| N6 | Automatische Neuberechnung beim Abkommen von der Route | M |
| N7 | Anzeige von Ankunftszeit, Reststrecke und Restzeit | M |
| N8 | Tempolimit der aktuellen Straße als Verkehrsschild | M |
| N9 | Lautstärke und Ansage-Umfang einstellbar („alle“ / „nur wichtige“) | S |
| N10 | Bildschirm bleibt während der Navigation an (abschaltbar) | S |

### 5.3 Darstellung

| ID | Funktion | Prio |
|---|---|---|
| D1 | Dunkelmodus: automatisch (System oder Uhrzeit) und manuell | M |
| D2 | Eigenes Positionssymbol: Roller statt Pfeil, Farbe wählbar | M |

### 5.4 Profil und Fahrdaten

| ID | Funktion | Prio |
|---|---|---|
| P1 | Profilseite mit Name und Bild bzw. Symbol | M |
| P2 | Mehrere Rollerprofile (z. B. „Roller 45“, „Roller 60“), jeweils mit eigenen Routing-Einstellungen | M |
| P3 | Jede Fahrt wird automatisch gespeichert: Datum, Start, Ziel, Strecke, Dauer, Ø- und Höchstgeschwindigkeit, gefahrene Spur | M |
| P4 | Fahrtenliste, Detailansicht mit Karte der gefahrenen Spur | M |
| P5 | Statistik: Gesamt-km, Anzahl Fahrten, Fahrzeit; pro Woche, Monat und Jahr als Diagramm; filterbar nach Rollerprofil | M |
| P6 | In der Fahrt markieren, wo eine Ausnahme (Abschnitt über X km/h) gefahren wurde | S |
| P7 | Fahrten einzeln löschen | M |
| P8 | Fahrdaten als Datei sichern und wiederherstellen (für Handywechsel), Fahrt als GPX exportieren | S |

### 5.5 Sonstiges

| ID | Funktion | Prio |
|---|---|---|
| S1 | Update-Hinweis bei neuer Version auf GitHub | S |
| S2 | Hinweis, wenn kein Internet oder kein GPS verfügbar ist | M |

## 6. Bildschirme

1. **Karte und Routenplanung** – Start, Ziel, Route, Fahrzeit, Tankstellen, Regenwarnung, Knopf „Losfahren“.
2. **Hinweis bei Ausnahme** – betroffene Abschnitte, Knöpfe „Trotzdem fahren“ und „Abbrechen“.
3. **Live-Navigation** – Abbiegehinweis oben, Tempolimit-Schild, Ankunftszeit und Reststrecke unten.
4. **Profil** – Name, Rollerprofile, Statistik, Fahrtenliste.
5. **Fahrt-Detail** – Karte mit Spur, Kennzahlen.
6. **Einstellungen** – Routing-Modus, X km/h, Wünsche, Ansagen, Dunkelmodus, Rollersymbol, Datensicherung.

## 7. Datenmodell (lokal)

| Ablage | Inhalt |
|---|---|
| Einstellungen: `profile` (JSON) | id, name, maxKmh, farbe, varianteB, unbefestigtMeiden, ruhigBevorzugen |
| Einstellungen: `favoriten` (JSON) | name, lat, lon |
| `fahrten/<id>.json` | id (Startzeit), ende, meter, maxKmh, profil, ziel, ausnahmeM, punkte [lat, lon, zeit, kmh] |
| `fahrten/index.json` | wie oben, ohne Punkte (für die Liste) |

Allgemeine Einstellungen (Design, Ansagen, aktives Profil, Kartenebenen) liegen in SharedPreferences. Kartenkacheln fürs Routing liegen im App-Speicher (`segments4`).

## 8. Bewusst nicht enthalten

- Rundtour-Modus
- Route teilen
- Höhenprofil
- Blitzerwarnungen (in Deutschland während der Fahrt verboten)
- iPhone-Version, Play Store
- Offline-Karte (die Kartenansicht braucht Internet, das Routing nicht)

## 9. Geprüft am 05.12.2026

| Frage | Ergebnis |
|---|---|
| GraphHopper Gratis-Tarif | ❌ Eigene Regeln brauchen den „flexiblen Modus“, den der Gratis-Tarif nicht hat. Dort gibt es nur `car`, `bike` und `foot`, kein `scooter`. Erst ab „Basic“ für 69 €/Monat. **Verworfen.** |
| GraphHopper selbst betreiben | Möglich, kostet aber einen Server (geschätzt 10–20 €/Monat für Deutschland) und Wartung. **Reserve.** |
| BRouter | ✅ Kostenlos, offline, keine Anfragegrenzen. Kann `maxspeed`, `motorroad`, `highway`, `moped`, `access` und `surface` auswerten und Wege hart sperren. Liefert Sprachhinweise. Aktiv gepflegt (Version 1.7.10, Okt. 2026). **Gewählt.** |
| Kraftfahrstraßen erkennen | ✅ In BRouter über `motorroad=yes`. |
| Ausgeschildertes vs. gesetzliches Tempo | ✅ Teilweise: OSM unterscheidet Zahlenwerte (Schild) von `urban`/`rural` (nur gesetzlich). Fehlt die Angabe ganz, gelten Regeln nach Straßentyp (siehe 4.5). |
| Kartenkacheln | ✅ OpenFreeMap: kostenlos, ohne Schlüssel. Der Dunkel-Stil dort ist nicht offiziell und wird nicht mehr gepflegt. Ein eigener Dunkel-Stil ist geplant (siehe Kapitel 11). |
| API-Schlüssel | ✅ Entfällt, keiner der gewählten Dienste braucht einen. |

### Noch offen (im Prototyp klären)

- [x] BRouter direkt in die App einbauen (Version 0.1.0).
- [ ] Regel „vorsichtig“ für Straßen ohne Tempolimit an echten Strecken feinjustieren.
- [x] Download weiterer Kacheln, falls Fahrten über die Kachelgrenze hinausgehen (die App fragt nach).

### Erster Profiltest (05.12.2026, Profil `profile/roller.brf`, öffentlicher BRouter-Server)

| Strecke | Auto (Vergleich) | Roller, streng 60 km/h |
|---|---|---|
| Strecke A: Nachbarort → Stadtteil | 6,9 km, davon ca. 2,5 km Bundesstraße mit 100 km/h und 0,5 km mit 70 km/h | 6,9 km, **keine Straße über 50 km/h**: Kreis- und Gemeindestraßen durch die Stadt |
| Strecke B: Wohngebiet → Innenstadt | 1,5 km | 1,9 km, keine Straße über 50 km/h. Die letzten 36 m führen durch die Fußgängerzone, die dort für Anlieger freigegeben ist (`motor_vehicle=destination`). |

Erkenntnisse:
- Die harte Sperre funktioniert: Die Bundesstraße wird komplett umfahren, ohne Umweg in der Länge.
- Auf Strecke A nutzt die Route einen 854 m langen Abschnitt (Gemeindestraße), der in OSM nur mit `mofa=yes` markiert ist. **Geprüft: Er ist für Roller frei** (Bestätigung durch Nutzer).
- Die Fahrzeit-Schätzung von BRouter ist für Roller unbrauchbar. Die App berechnet die Fahrzeit selbst aus Strecke und Tempolimits.
- Zu prüfen: Ansagen mit Straßennamen. Die BRouter-Daten enthalten wahrscheinlich keine Straßennamen. Sie müssen aus den Kartendaten oder der Adresssuche kommen.
- Noch nicht getestet: Variante B, Abbiegeverbote.

### Zweiter Profiltest (05.12.2026): Anliegerstraßen und Ausnahme-Modus

- **Anliegerstraßen sind jetzt gesperrt** (Entscheidung, siehe 9a). Im Ausnahme-Modus zählen sie wie zu schnelle Straßen: nur im Notfall und mit Bestätigung. Strecke B fährt jetzt 1,5 km ohne die Fußgängerzone.
- **Ausnahme-Modus funktioniert:** Für Strecke C (Wohngebiet → Bahnhof der Nachbarstadt) findet die strenge Regel keine Route. Der Ausnahme-Modus findet eine 21,8 km lange Route (Auto: 18,2 km) mit nur **271 m Regelverstoß**, einer Kreisstraße mit 70 km/h am Ortseingang der Nachbarstadt. Genau dieser Abschnitt würde im Hinweis angezeigt und auf der Karte markiert.
- Außerorts gibt es mit „streng 60“ oft keine durchgehende Route, weil Landstraßen 70–100 km/h haben. Die Ausnahme hält die Verstöße dann aber sehr kurz.

### Dritter Profiltest (05.12.2026): Variante B und Abbiegeverbote

**Variante B**
- Funktioniert wie definiert. Auf allen Teststrecken liefert sie aber **dieselben Ergebnisse wie „streng“**. Strecke A ist identisch, für Strecke C gibt es auch mit Variante B keine Route.
- Grund: Die BRouter-Daten können „100 per Schild“ nicht von „100 per Gesetz“ unterscheiden, wenn in OSM die Zahl 100 steht. Das ist in Deutschland üblich (`maxspeed=100` + `source:maxspeed=DE:rural`, und `source:maxspeed` fehlt in den BRouter-Daten). Variante B greift nur, wo `maxspeed=DE:rural` steht oder die Angabe ganz fehlt.
- Der Engpass auf Strecke C (271 m mit 70 km/h) ist ausgeschildert und damit auch in Variante B gesperrt.
- **Entschieden:** Variante B bleibt wie definiert (siehe 9a).

**Abbiegeverbote**
- Getestet an echten Verboten (aus OSM), jeweils mit und ohne Berücksichtigung:
  - Kreuzung 1 (Linksabbiegen verboten): **mit Verboten 203 m Umweg** (wie das Auto-Profil), ohne Verbote 58 m direkt.
  - Kreuzung 2 (Linksabbiegen verboten): **mit Verboten 131 m**, ohne Verbote 54 m direkt.
- **Ergebnis: Abbiegeverbote werden beachtet** (`considerTurnRestrictions = true` im Profil). Zwei weitere Testfälle waren nicht aussagekräftig, weil die Testpunkte die Kreuzung nicht nutzten.

## 9a. Entscheidungen

| Datum | Entscheidung |
|---|---|
| 05.12.2026 | Native Android-App in Kotlin, beide Nutzer haben Android |
| 05.12.2026 | Verteilung als APK über GitHub Releases, kein Play Store |
| 05.12.2026 | Routing mit BRouter offline auf dem Handy, nicht mit GraphHopper |
| 05.12.2026 | **Eine App:** BRouter wird eingebaut, keine separate BRouter-App nötig |
| 05.12.2026 | Fehlende Tempolimits: Regel **„vorsichtig“** (große Straßen ohne Angabe gesperrt) |
| 05.12.2026 | **Alles über GitHub:** kein Android Studio lokal, Build per GitHub Actions |
| 05.12.2026 | Routing-Modus: „Streng nach km/h“ (Standard), Variante B in den Einstellungen umschaltbar |
| 05.12.2026 | **Anliegerstraßen („Anlieger frei“) werden nicht befahren**, nur als Ausnahme mit Bestätigung |
| 05.12.2026 | Variante B bleibt wie definiert, ohne eigene Landstraßen-Grenze. Bekannt: Sie wirkt wegen der OSM-Daten oft wie „streng“. |
- [x] Weg-Informationen pro Abschnitt kommen aus den BRouter-„messages“ (WayTags).
- [x] Download der benötigten Kachel in der App. Offen: automatische Aktualisierung.

## 10. Etappen

1. **Prototyp Routing:** Rollerprofil für BRouter schreiben und am Rechner gegen eine bekannte Problemstrecke testen. Danach BRouter in eine minimale App einbauen, die die Route auf der Karte zeigt.
2. **Grundversion:** Planung, Favoriten, Rollerprofile, Dunkelmodus, Rollersymbol. APK über GitHub Actions.
3. **Live-Navigation:** Ansagen, Hintergrundbetrieb, Bluetooth, Tempolimit, Neuberechnung.
4. **Profil und Fahrdaten:** Aufzeichnung, Statistik, Fahrtenliste.
5. **Extras:** Tankstellen, Regenradar, Datensicherung, Update-Hinweis.

## 11. Umsetzungsstand (26.12-Build.002b)

| ID | Stand |
|---|---|
| R1–R4 | ✅ Adresssuche, langes Tippen, Routing mit Ausnahme-Dialog, Länge/Fahrzeit |
| R5 | ✅ Favoriten (Stern in der Routenkarte, Auswahl unter der Suche, Löschen in den Einstellungen) |
| R6 | ✅ Zwischenziele (Plus in der Suche, langes Tippen, Tankstelle) |
| R7 | ✅ Tankstellen entlang der Route (Overpass), antippen → als Zwischenziel |
| R8 | ✅ Regenradar als Kartenebene, Regenwarnung für die nächsten 3 Stunden am Start |
| N1–N8 | ✅ inkl. Hintergrundbetrieb mit Benachrichtigung (Foreground Service) |
| N9 | ✅ Lautstärke, „nur wichtige Ansagen“, Ansage testen |
| N10 | ✅ Bildschirm anlassen, abschaltbar |
| D1 | ✅ Automatisch (System), hell, dunkel – Farben aus dem Design System oder dem Hintergrundbild (Material You), eigener dunkler Kartenstil. Offen: Umschalten nach Uhrzeit |
| D2 | ✅ Positionssymbol mit Fahrtrichtung (Pfeil im Kreis oder Roller), Farbe pro Rollerprofil wählbar |
| P1 | ✅ Name und Symbol (Rollerfarbe). Kein Profilbild |
| P2 | ✅ Mehrere Rollerprofile mit eigener Grenze, Variante B, Belag, ruhige Strecken |
| P3, P4, P7 | ✅ Automatische Aufzeichnung bei Navigation, freie Aufzeichnung, Liste, Detail mit Spur, Löschen |
| P5 | ✅ Kennzahlen pro Woche/Monat/Jahr/gesamt, Filter nach Profil, Balkendiagramm km pro Woche |
| P6 | ⚠️ Nur Meterzahl der angenommenen Ausnahme-Abschnitte, keine Markierung in der Spur |
| P8 | ✅ Sicherung/Wiederherstellung als JSON, GPX-Export |
| S1, S2 | ✅ Update in der App (laden und installieren), Hinweise bei fehlendem GPS/Internet |

Offen:
- Ansagen mit Straßennamen (BRouter-Daten enthalten keine Namen).
- Automatische Aktualisierung der Routing-Kacheln (manuell in den Einstellungen möglich).
