// thought up by human, coded by ai
package de.rollernavi.ui

import android.app.Application
import android.location.Location
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.rollernavi.BuildConfig
import de.rollernavi.daten.Adresssuche
import de.rollernavi.daten.Aktualisierung
import de.rollernavi.daten.Aufzeichnung
import de.rollernavi.daten.Einstellungen
import de.rollernavi.daten.Fahrt
import de.rollernavi.daten.Fahrtenbuch
import de.rollernavi.daten.Favorit
import de.rollernavi.daten.FavoritJson
import de.rollernavi.daten.Netz
import de.rollernavi.daten.NeueVersion
import de.rollernavi.daten.ProfilJson
import de.rollernavi.daten.RollerProfil
import de.rollernavi.daten.Tankstelle
import de.rollernavi.daten.Tankstellen
import de.rollernavi.daten.Treffer
import de.rollernavi.daten.Wetter
import de.rollernavi.daten.abstandM
import de.rollernavi.daten.alsGpx
import de.rollernavi.navigation.FahrtDienst
import de.rollernavi.navigation.Navigator
import de.rollernavi.navigation.Sprache
import de.rollernavi.navigation.Standort
import de.rollernavi.routing.Ergebnis
import de.rollernavi.routing.KachelInfo
import de.rollernavi.routing.Kacheln
import de.rollernavi.routing.Optionen
import de.rollernavi.routing.RollerRouter
import de.rollernavi.routing.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng
import java.util.Locale
import kotlin.math.roundToInt

enum class Seite { KARTE, EINSTELLUNGEN, PROFIL }

class HauptViewModel(private val app: Application) : AndroidViewModel(app) {

    private val einstellungen = Einstellungen(app)
    private val router = RollerRouter(app)
    private val standort = Standort(app)
    private val sprache = Sprache(app)
    private val fahrtenbuch = Fahrtenbuch(app)

    // --- Location and device state ---
    var position by mutableStateOf<LatLng?>(null); private set
    var peilung by mutableStateOf(0f); private set
    var gpsAus by mutableStateOf(false); private set
    var offline by mutableStateOf(false); private set
    var updateVersion by mutableStateOf<NeueVersion?>(null); private set
    var updateFortschritt by mutableStateOf<Float?>(null); private set
    /** Incremented to centre the map on the own position. */
    var zentrieren by mutableStateOf(0); private set

    // --- Planning ---
    /** Only set when no own location is available (start chosen by long press). */
    var manuellerStart by mutableStateOf<LatLng?>(null); private set
    var ziel by mutableStateOf<LatLng?>(null); private set
    var zielName by mutableStateOf<String?>(null); private set
    var zwischenziele by mutableStateOf<List<Favorit>>(emptyList()); private set
    var suchText by mutableStateOf(""); private set
    var treffer by mutableStateOf<List<Treffer>>(emptyList()); private set
    private var suchJob: Job? = null
    /** Long press while a destination exists: ask what to do with the point. */
    var langTippPunkt by mutableStateOf<LatLng?>(null); private set

    var route by mutableStateOf<Route?>(null); private set
    var ausnahmeVorschlag by mutableStateOf<Route?>(null); private set
    var status by mutableStateOf<String?>(null); private set
    var rechnet by mutableStateOf(false); private set
    var fehlendeKacheln by mutableStateOf<List<String>>(emptyList()); private set
    var downloadFortschritt by mutableStateOf<Float?>(null); private set
    var tankstellen by mutableStateOf<List<Tankstelle>>(emptyList()); private set
    var gewaehlteTankstelle by mutableStateOf<Tankstelle?>(null); private set
    var regenHinweis by mutableStateOf<String?>(null); private set
    var radarUrl by mutableStateOf<String?>(null); private set
    private var radarJob: Job? = null

    // --- Pages and settings ---
    var seite by mutableStateOf(Seite.KARTE)
    var design by mutableStateOf(einstellungen.design); private set
    var dynamischeFarben by mutableStateOf(einstellungen.dynamischeFarben); private set
    var positionsSymbol by mutableStateOf(einstellungen.positionsSymbol); private set
    var kartendaten by mutableStateOf<List<KachelInfo>>(emptyList()); private set
    var ansagen by mutableStateOf(einstellungen.ansagen); private set
    var nurWichtige by mutableStateOf(einstellungen.nurWichtige); private set
    var lautstaerke by mutableStateOf(einstellungen.lautstaerke); private set
    var bildschirmAn by mutableStateOf(einstellungen.bildschirmAn); private set
    var tankstellenAn by mutableStateOf(einstellungen.tankstellen); private set
    var regenradarAn by mutableStateOf(einstellungen.regenradar); private set
    var fahrerName by mutableStateOf(einstellungen.fahrerName); private set
    var profile by mutableStateOf<List<RollerProfil>>(emptyList()); private set
    var aktivesProfilId by mutableStateOf(""); private set
    var favoriten by mutableStateOf(FavoritJson.lies(einstellungen.favoritenJson)); private set
    private var routingGeaendert = false

    val profil: RollerProfil get() = profile.firstOrNull { it.id == aktivesProfilId } ?: profile.first()
    val maxKmh: Int get() = profil.maxKmh

    // --- Navigation and recording ---
    var navigiert by mutableStateOf(false); private set
    var navStand by mutableStateOf<Navigator.Stand?>(null); private set
    var freieAufzeichnung by mutableStateOf(false); private set
    private var aufzeichnung: Aufzeichnung? = null
    private var navigator: Navigator? = null
    private var angesagtFern = -1
    private var angesagtNah = -1
    private var abseitsZaehler = 0
    private var neuberechnungLaeuft = false
    private var letzteMeldung = ""

    // --- Rides ---
    var fahrten by mutableStateOf<List<Fahrt>>(emptyList()); private set
    var angezeigteFahrt by mutableStateOf<Fahrt?>(null); private set

    val start: LatLng? get() = position ?: manuellerStart
    val aufzeichnungLaeuft: Boolean get() = navigiert || freieAufzeichnung

    init {
        var liste = ProfilJson.lies(einstellungen.profileJson)
        if (liste.isEmpty()) {
            liste = listOf(RollerProfil(name = "Mein Roller", maxKmh = einstellungen.alteMaxKmh))
            einstellungen.profileJson = ProfilJson.schreibe(liste)
        }
        profile = liste
        aktivesProfilId = einstellungen.aktivesProfil?.takeIf { id -> liste.any { it.id == id } } ?: liste.first().id

        viewModelScope.launch(Dispatchers.IO) {
            val geladen = fahrtenbuch.uebersicht()
            withContext(Dispatchers.Main) { fahrten = geladen }
        }
        viewModelScope.launch { updateVersion = Aktualisierung.neuereVersion(BuildConfig.VERSION_NAME) }
        viewModelScope.launch {
            while (true) {
                pruefeDienste()
                delay(5_000)
            }
        }
        if (regenradarAn) starteRadar()
    }

    // ---------------------------------------------------------------- Location

    fun standortErlaubt() {
        standort.starte { ort -> neuerOrt(ort) }
    }

    private fun pruefeDienste() {
        // Picks up a permission granted later, e.g. via the system settings
        if (!standort.laeuft && standort.erlaubt()) standortErlaubt()
        gpsAus = standort.erlaubt() && !standort.gpsAn()
        offline = !Netz.online(app)
    }

    private fun neuerOrt(ort: Location) {
        val p = LatLng(ort.latitude, ort.longitude)
        position = p
        if (ort.hasBearing() && ort.speed > 1.0f) peilung = ort.bearing
        aufzeichnung?.punkt(
            ort.latitude, ort.longitude,
            if (ort.hasSpeed()) ort.speed * 3.6f else 0f,
            if (ort.hasAccuracy()) ort.accuracy else 0f,
        )
        if (navigiert) navigationsSchritt(p)
    }

    // ---------------------------------------------------------------- Search

    fun suchTextGeaendert(text: String) {
        suchText = text
        suchJob?.cancel()
        if (text.trim().length < 3) {
            treffer = emptyList()
            return
        }
        suchJob = viewModelScope.launch {
            delay(400)
            val ergebnis = Adresssuche.suche(text.trim(), position ?: ziel)
            if (ergebnis == null) {
                status = "Adresssuche nicht erreichbar. Ist Internet an? Alternativ lange auf die Karte tippen."
                treffer = emptyList()
            } else {
                if (status?.startsWith("Adresssuche") == true) status = null
                treffer = ergebnis
            }
        }
    }

    fun trefferGewaehlt(t: Treffer) {
        suchText = t.titel
        treffer = emptyList()
        setzeZiel(t.punkt, t.titel)
    }

    fun trefferAlsZwischenziel(t: Treffer) {
        suchText = ""
        treffer = emptyList()
        zwischenzielHinzufuegen(t.punkt, t.titel)
    }

    fun langTipp(p: LatLng) {
        if (navigiert || rechnet) return
        angezeigteFahrt = null
        when {
            position == null && manuellerStart == null -> {
                manuellerStart = p
                status = "Kein Standort verfügbar. Start gesetzt. Jetzt Ziel suchen oder lange tippen."
            }
            ziel == null -> setzeZiel(p, "Punkt auf der Karte")
            else -> langTippPunkt = p
        }
    }

    fun langTippAlsZiel() {
        val p = langTippPunkt ?: return
        langTippPunkt = null
        zwischenziele = emptyList()
        setzeZiel(p, "Punkt auf der Karte")
    }

    fun langTippAlsZwischenziel() {
        val p = langTippPunkt ?: return
        langTippPunkt = null
        zwischenzielHinzufuegen(p, "Zwischenziel")
    }

    fun langTippAbbrechen() {
        langTippPunkt = null
    }

    private fun zwischenzielHinzufuegen(p: LatLng, name: String) {
        zwischenziele = zwischenziele + Favorit(name, p.latitude, p.longitude)
        berechne()
    }

    fun zwischenzieleLoeschen() {
        zwischenziele = emptyList()
        berechne()
    }

    private fun setzeZiel(p: LatLng, name: String) {
        angezeigteFahrt = null
        ziel = p
        zielName = name
        berechne()
    }

    fun routeVerwerfen() {
        ziel = null
        zielName = null
        zwischenziele = emptyList()
        route = null
        manuellerStart = null
        ausnahmeVorschlag = null
        tankstellen = emptyList()
        gewaehlteTankstelle = null
        regenHinweis = null
        suchText = ""
        status = null
    }

    // ---------------------------------------------------------------- Favourites

    fun favoritGewaehlt(f: Favorit) {
        suchText = f.name
        treffer = emptyList()
        setzeZiel(f.punkt, f.name)
    }

    fun favoritSpeichern(name: String) {
        val p = ziel ?: return
        val sauber = name.trim().take(40).ifBlank { "Favorit" }
        favoriten = favoriten.filter { it.name != sauber } + Favorit(sauber, p.latitude, p.longitude)
        einstellungen.favoritenJson = FavoritJson.schreibe(favoriten)
        status = "„$sauber“ als Favorit gespeichert."
    }

    fun favoritLoeschen(f: Favorit) {
        favoriten = favoriten - f
        einstellungen.favoritenJson = FavoritJson.schreibe(favoriten)
    }

    // ---------------------------------------------------------------- Routing

    private fun routenPunkte(von: LatLng): List<LatLng> =
        listOf(von) + zwischenziele.map { it.punkt } + listOfNotNull(ziel)

    fun berechne() {
        val von = start
        if (ziel == null) return
        if (von == null) {
            status = "Warte auf Standort … Alternativ lange auf die Karte tippen, um den Start zu setzen."
            return
        }
        val punkte = routenPunkte(von)
        val fehlen = Kacheln.fehlende(app, punkte)
        if (fehlen.isNotEmpty()) {
            if (offline) {
                status = "Für diese Strecke fehlen Kartendaten. Zum Herunterladen wird Internet gebraucht."
                return
            }
            fehlendeKacheln = fehlen
            return
        }
        viewModelScope.launch {
            rechnet = true
            route = null
            tankstellen = emptyList()
            gewaehlteTankstelle = null
            status = "Route wird berechnet …"
            when (val e = rechne(punkte)) {
                is Ergebnis.Ok -> {
                    status = null
                    if (e.route.ausnahme) ausnahmeVorschlag = e.route else routeFertig(e.route)
                }
                is Ergebnis.Fehler -> status = "Keine Route gefunden (${e.meldung})."
            }
            rechnet = false
        }
    }

    private fun routeFertig(r: Route) {
        route = r
        if (tankstellenAn) ladeTankstellen(r)
        start?.let { s -> viewModelScope.launch { regenHinweis = Wetter.regenHinweis(s) } }
    }

    /** Strict first, then with the exception (soft mode). */
    private suspend fun rechne(punkte: List<LatLng>): Ergebnis = withContext(Dispatchers.Default) {
        val ordner = Kacheln.ordner(app)
        val p = profil
        val o = Optionen(p.maxKmh, p.varianteB, p.unbefestigtMeiden, p.ruhigBevorzugen)
        when (val streng = router.route(punkte, o, soft = false, ordner)) {
            is Ergebnis.Ok -> streng
            is Ergebnis.Fehler -> router.route(punkte, o, soft = true, ordner)
        }
    }

    fun ausnahmeAnnehmen() {
        val r = ausnahmeVorschlag ?: return
        ausnahmeVorschlag = null
        if (navigiert) {
            aufzeichnung?.let { it.ausnahmeM += r.verstoesse.values.sum() }
            starteNavigator(r)
        } else {
            routeFertig(r)
        }
    }

    fun ausnahmeAblehnen() {
        ausnahmeVorschlag = null
        if (!navigiert) status = "Route verworfen. Wähle ein anderes Ziel oder ändere die Tempo-Grenze in den Einstellungen."
    }

    private fun ladeTankstellen(r: Route) {
        viewModelScope.launch {
            val liste = Tankstellen.entlang(r.punkte, r.laengeM)
            if (route !== r) return@launch
            if (liste == null) status = "Tankstellen konnten nicht geladen werden (kein Internet?)."
            else tankstellen = liste
        }
    }

    fun tankstelleGetippt(name: String) {
        gewaehlteTankstelle = tankstellen.firstOrNull { it.name == name }
    }

    fun tankstelleSchliessen() {
        gewaehlteTankstelle = null
    }

    fun tankstelleAlsZwischenziel() {
        val t = gewaehlteTankstelle ?: return
        gewaehlteTankstelle = null
        zwischenzielHinzufuegen(t.punkt, t.name)
    }

    // ---------------------------------------------------------------- Map data

    fun kachelnAbbrechen() {
        fehlendeKacheln = emptyList()
    }

    fun kachelnLaden() {
        val namen = fehlendeKacheln
        fehlendeKacheln = emptyList()
        ladeKacheln(namen, danachRechnen = true)
    }

    private fun ladeKacheln(namen: List<String>, danachRechnen: Boolean) {
        if (downloadFortschritt != null) return
        viewModelScope.launch {
            downloadFortschritt = 0f
            try {
                namen.forEachIndexed { i, name ->
                    Kacheln.lade(app, name) { geladen, gesamt ->
                        viewModelScope.launch {
                            if (gesamt > 0) downloadFortschritt = geladen.toFloat() / gesamt
                            status = "Kartendaten ${i + 1}/${namen.size}: ${geladen / 1_000_000} von ${gesamt / 1_000_000} MB …"
                        }
                    }
                }
                status = "Kartendaten geladen."
            } catch (e: Exception) {
                status = "Download fehlgeschlagen: ${e.message}. Ziel erneut wählen, um fortzusetzen."
            }
            downloadFortschritt = null
            kartendatenLesen()
            val von = start
            if (danachRechnen && von != null && ziel != null && Kacheln.fehlende(app, routenPunkte(von)).isEmpty()) berechne()
        }
    }

    // ---------------------------------------------------------------- Settings

    fun setzeDesign(w: String) {
        design = w; einstellungen.design = w
    }

    fun setzeDynamischeFarben(an: Boolean) {
        dynamischeFarben = an; einstellungen.dynamischeFarben = an
    }

    fun setzePositionsSymbol(w: String) {
        positionsSymbol = w; einstellungen.positionsSymbol = w
    }

    fun zentriere() {
        if (position == null) status = "Noch kein Standort. Ist GPS an?" else zentrieren++
    }

    fun kartendatenLesen() {
        kartendaten = Kacheln.vorhandene(app)
    }

    fun kachelAktualisieren(name: String) {
        if (offline) {
            status = "Zum Aktualisieren wird Internet gebraucht."
            return
        }
        ladeKacheln(listOf(name), danachRechnen = false)
    }

    fun kachelLoeschen(name: String) {
        Kacheln.loesche(app, name)
        kartendatenLesen()
    }

    fun updateInstallieren() {
        val neu = updateVersion ?: return
        val url = neu.apkUrl ?: return
        if (updateFortschritt != null) return
        viewModelScope.launch {
            updateFortschritt = 0f
            try {
                val apk = Aktualisierung.ladeApk(app, url) { p -> viewModelScope.launch { updateFortschritt = p } }
                updateFortschritt = null
                Aktualisierung.installieren(app, apk)
            } catch (e: Exception) {
                updateFortschritt = null
                status = "Update konnte nicht geladen werden (${e.message}). Später erneut versuchen."
            }
        }
    }

    fun setzeAnsagen(an: Boolean) {
        ansagen = an; einstellungen.ansagen = an
    }

    fun setzeNurWichtige(an: Boolean) {
        nurWichtige = an; einstellungen.nurWichtige = an
    }

    fun setzeLautstaerke(w: Float) {
        lautstaerke = w; einstellungen.lautstaerke = w
    }

    fun ansageTesten() {
        sprache.sage("In 200 Metern rechts abbiegen.", lautstaerke)
    }

    fun setzeBildschirmAn(an: Boolean) {
        bildschirmAn = an; einstellungen.bildschirmAn = an
    }

    fun setzeFahrerName(name: String) {
        fahrerName = name.take(40); einstellungen.fahrerName = fahrerName
    }

    fun setzeTankstellen(an: Boolean) {
        tankstellenAn = an; einstellungen.tankstellen = an
        if (!an) tankstellen = emptyList() else route?.let { ladeTankstellen(it) }
    }

    fun setzeRegenradar(an: Boolean) {
        regenradarAn = an; einstellungen.regenradar = an
        if (an) starteRadar() else {
            radarJob?.cancel()
            radarUrl = null
        }
    }

    private fun starteRadar() {
        radarJob?.cancel()
        radarJob = viewModelScope.launch {
            while (true) {
                val url = Wetter.radarKacheln()
                if (url == null) status = "Regenradar gerade nicht erreichbar."
                radarUrl = url
                delay(10 * 60_000L)
            }
        }
    }

    fun profilAktivieren(id: String) {
        if (id == aktivesProfilId) return
        aktivesProfilId = id
        einstellungen.aktivesProfil = id
        routingGeaendert = true
    }

    fun profilSpeichern(p: RollerProfil) {
        val alt = profile.firstOrNull { it.id == p.id }
        profile = if (alt != null) profile.map { if (it.id == p.id) p else it } else profile + p
        einstellungen.profileJson = ProfilJson.schreibe(profile)
        if (p.id == aktivesProfilId && alt != null && alt.copy(name = p.name, farbe = p.farbe) != p) routingGeaendert = true
    }

    fun profilLoeschen(id: String) {
        if (profile.size <= 1) return
        profile = profile.filter { it.id != id }
        einstellungen.profileJson = ProfilJson.schreibe(profile)
        if (aktivesProfilId == id) profilAktivieren(profile.first().id)
    }

    fun setzeMaxKmh(w: Int) = profilSpeichern(profil.copy(maxKmh = w))

    fun seiteSchliessen() {
        seite = Seite.KARTE
        // Recalculate with the new settings if a route is planned
        if (routingGeaendert && !navigiert && ziel != null) berechne()
        routingGeaendert = false
    }

    // ---------------------------------------------------------------- Navigation

    fun navigationStarten() {
        val r = route ?: return
        if (position == null) {
            status = "Für die Navigation wird dein Standort gebraucht. Bitte Standortzugriff erlauben und GPS einschalten."
            return
        }
        navigiert = true
        angezeigteFahrt = null
        gewaehlteTankstelle = null
        val a = aufzeichnung ?: Aufzeichnung(profil.name, zielName).also { aufzeichnung = it }
        a.ziel = zielName
        if (r.ausnahme) a.ausnahmeM += r.verstoesse.values.sum()
        starteNavigator(r)
        FahrtDienst.starte(app, "Navigation nach ${zielName ?: "Ziel"}")
        sage("Navigation gestartet.", wichtig = false)
        regenHinweis?.let { sage(it, wichtig = false) }
    }

    private fun starteNavigator(r: Route) {
        route = r
        navigator = Navigator(r)
        angesagtFern = -1
        angesagtNah = -1
        abseitsZaehler = 0
        position?.let { navigationsSchritt(it) }
    }

    fun navigationBeenden() {
        navigiert = false
        navigator = null
        navStand = null
        letzteMeldung = ""
        if (freieAufzeichnung) FahrtDienst.aktualisiere(app, "Fahrt wird aufgezeichnet") else beendeAufzeichnung()
    }

    private fun navigationsSchritt(p: LatLng) {
        val nav = navigator ?: return
        val stand = nav.aktualisiere(p)
        navStand = stand

        if (stand.restM < 25) {
            sage("Sie haben Ihr Ziel erreicht.", wichtig = true)
            navigationBeenden()
            routeVerwerfen()
            return
        }

        // Waypoint reached: drop it so a later recalculation does not lead back
        zwischenziele.firstOrNull()?.let { z ->
            if (abstandM(p.latitude, p.longitude, z.lat, z.lon) < 40) {
                zwischenziele = zwischenziele.drop(1)
                sage("Zwischenziel erreicht.", wichtig = true)
            }
        }

        // Announcements: once from afar, once shortly before
        stand.naechster?.let { h ->
            val d = stand.bisHinweisM
            if (d < 40 && angesagtNah != h.idx) {
                angesagtNah = h.idx
                angesagtFern = h.idx
                sage("Jetzt ${h.text}.", wichtig = true)
            } else if (d in 40.0..300.0 && angesagtFern != h.idx) {
                angesagtFern = h.idx
                sage("In ${rundeMeter(d)} Metern ${h.text}.", wichtig = false)
            }
            val meldung = "In ${if (d >= 1000) String.format(Locale.GERMANY, "%.1f km", d / 1000) else "${rundeMeter(d)} m"} ${h.text}"
            if (meldung != letzteMeldung) {
                letzteMeldung = meldung
                FahrtDienst.aktualisiere(app, meldung)
            }
        }

        // Off the route: recalculate
        if (stand.abweichungM > 50) abseitsZaehler++ else abseitsZaehler = 0
        if (abseitsZaehler >= 3 && !neuberechnungLaeuft) neuBerechnenUnterwegs(p)
    }

    private fun neuBerechnenUnterwegs(p: LatLng) {
        if (ziel == null) return
        neuberechnungLaeuft = true
        sage("Route wird neu berechnet.", wichtig = true)
        viewModelScope.launch {
            when (val e = rechne(routenPunkte(p))) {
                is Ergebnis.Ok -> {
                    if (e.route.ausnahme && route?.ausnahme != true) ausnahmeVorschlag = e.route
                    else if (navigiert) starteNavigator(e.route)
                }
                is Ergebnis.Fehler -> status = "Neuberechnung fehlgeschlagen (${e.meldung})."
            }
            abseitsZaehler = 0
            neuberechnungLaeuft = false
        }
    }

    // ---------------------------------------------------------------- Ride recording

    fun aufzeichnungUmschalten() {
        if (freieAufzeichnung) {
            freieAufzeichnung = false
            if (!navigiert) beendeAufzeichnung()
            return
        }
        if (position == null) {
            status = "Für die Aufzeichnung wird dein Standort gebraucht."
            return
        }
        freieAufzeichnung = true
        if (aufzeichnung == null) aufzeichnung = Aufzeichnung(profil.name, null)
        if (!navigiert) FahrtDienst.starte(app, "Fahrt wird aufgezeichnet")
    }

    private fun beendeAufzeichnung() {
        val f = aufzeichnung?.beenden()
        aufzeichnung = null
        FahrtDienst.stoppe(app)
        if (f == null) return
        viewModelScope.launch(Dispatchers.IO) {
            fahrtenbuch.speichere(f)
            val liste = fahrtenbuch.uebersicht()
            withContext(Dispatchers.Main) {
                fahrten = liste
                status = "Fahrt gespeichert: ${String.format(Locale.GERMANY, "%.1f km", f.meter / 1000)}."
            }
        }
    }

    fun fahrtAnzeigen(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val f = fahrtenbuch.lade(id)
            withContext(Dispatchers.Main) {
                angezeigteFahrt = f
                if (f != null) seite = Seite.KARTE
            }
        }
    }

    fun fahrtSchliessen() {
        angezeigteFahrt = null
    }

    fun fahrtLoeschen(id: Long) {
        fahrtenbuch.loesche(id)
        fahrten = fahrtenbuch.uebersicht()
        if (angezeigteFahrt?.id == id) angezeigteFahrt = null
    }

    fun gpxExportieren(ziel: Uri) {
        val f = angezeigteFahrt ?: return
        schreibe(ziel, f.alsGpx(), "GPX-Datei gespeichert.")
    }

    fun fahrtenSichern(ziel: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val text = fahrtenbuch.sicherung()
            withContext(Dispatchers.Main) { schreibe(ziel, text, "Sicherung gespeichert (${fahrten.size} Fahrten).") }
        }
    }

    fun fahrtenWiederherstellen(quelle: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val meldung = try {
                val text = app.contentResolver.openInputStream(quelle)?.use { it.bufferedReader().readText() } ?: ""
                "${fahrtenbuch.wiederherstellen(text)} Fahrten wiederhergestellt."
            } catch (e: Exception) {
                "Wiederherstellen fehlgeschlagen: Datei ist keine Roller-Navi-Sicherung."
            }
            val liste = fahrtenbuch.uebersicht()
            withContext(Dispatchers.Main) {
                fahrten = liste
                status = meldung
            }
        }
    }

    private fun schreibe(ziel: Uri, text: String, erfolg: String) {
        status = try {
            app.contentResolver.openOutputStream(ziel)?.use { it.write(text.toByteArray()) }
            erfolg
        } catch (e: Exception) {
            "Speichern fehlgeschlagen: ${e.message}"
        }
    }

    fun statusSchliessen() {
        status = null
    }

    // ---------------------------------------------------------------- Helpers

    private fun sage(text: String, wichtig: Boolean) {
        if (!ansagen || (nurWichtige && !wichtig)) return
        sprache.sage(text, lautstaerke)
    }

    private fun rundeMeter(d: Double): Int =
        if (d < 100) ((d / 10).roundToInt() * 10) else ((d / 50).roundToInt() * 50)

    override fun onCleared() {
        aufzeichnung?.beenden()?.let { fahrtenbuch.speichere(it) }
        FahrtDienst.stoppe(app)
        standort.stoppe()
        sprache.beende()
    }
}
