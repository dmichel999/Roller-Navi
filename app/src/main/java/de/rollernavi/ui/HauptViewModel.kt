package de.rollernavi.ui

import android.app.Application
import android.location.Location
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.rollernavi.daten.Adresssuche
import de.rollernavi.daten.Einstellungen
import de.rollernavi.daten.Treffer
import de.rollernavi.navigation.Navigator
import de.rollernavi.navigation.Sprache
import de.rollernavi.navigation.Standort
import de.rollernavi.routing.Ergebnis
import de.rollernavi.routing.Kacheln
import de.rollernavi.routing.RollerRouter
import de.rollernavi.routing.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng
import kotlin.math.roundToInt

class HauptViewModel(private val app: Application) : AndroidViewModel(app) {

    private val einstellungen = Einstellungen(app)
    private val router = RollerRouter(app)
    private val standort = Standort(app)
    private val sprache = Sprache(app)

    // --- Standort ---
    var position by mutableStateOf<LatLng?>(null); private set
    var peilung by mutableStateOf(0f); private set

    // --- Planung ---
    /** Nur gesetzt, wenn kein eigener Standort verfügbar ist (Start per langem Tippen). */
    var manuellerStart by mutableStateOf<LatLng?>(null); private set
    var ziel by mutableStateOf<LatLng?>(null); private set
    var zielName by mutableStateOf<String?>(null); private set
    var suchText by mutableStateOf(""); private set
    var treffer by mutableStateOf<List<Treffer>>(emptyList()); private set
    private var suchJob: Job? = null

    var route by mutableStateOf<Route?>(null); private set
    var ausnahmeVorschlag by mutableStateOf<Route?>(null); private set
    var status by mutableStateOf<String?>(null); private set
    var rechnet by mutableStateOf(false); private set
    var fehlendeKacheln by mutableStateOf<List<String>>(emptyList()); private set
    var downloadFortschritt by mutableStateOf<Float?>(null); private set

    // --- Einstellungen ---
    var maxKmh by mutableIntStateOf(einstellungen.maxKmh); private set
    var ansagen by mutableStateOf(einstellungen.ansagen); private set
    var einstellungenOffen by mutableStateOf(false)

    // --- Navigation ---
    var navigiert by mutableStateOf(false); private set
    var navStand by mutableStateOf<Navigator.Stand?>(null); private set
    private var navigator: Navigator? = null
    private var angesagtFern = -1
    private var angesagtNah = -1
    private var abseitsZaehler = 0
    private var neuberechnungLaeuft = false

    val start: LatLng? get() = position ?: manuellerStart

    // ---------------------------------------------------------------- Standort

    fun standortErlaubt() {
        standort.starte { ort -> neuerOrt(ort) }
    }

    private fun neuerOrt(ort: Location) {
        val p = LatLng(ort.latitude, ort.longitude)
        position = p
        if (ort.hasBearing() && ort.speed > 1.0f) peilung = ort.bearing
        if (navigiert) navigationsSchritt(p)
    }

    // ---------------------------------------------------------------- Suche

    fun suchTextGeaendert(text: String) {
        suchText = text
        suchJob?.cancel()
        if (text.trim().length < 3) {
            treffer = emptyList()
            return
        }
        suchJob = viewModelScope.launch {
            delay(400)
            treffer = Adresssuche.suche(text.trim(), position ?: ziel)
        }
    }

    fun trefferGewaehlt(t: Treffer) {
        suchText = t.titel
        treffer = emptyList()
        setzeZiel(t.punkt, t.titel)
    }

    fun langTipp(p: LatLng) {
        if (navigiert || rechnet) return
        if (position == null && manuellerStart == null) {
            manuellerStart = p
            status = "Kein Standort verfügbar. Start gesetzt. Jetzt Ziel suchen oder lange tippen."
            return
        }
        setzeZiel(p, "Punkt auf der Karte")
    }

    private fun setzeZiel(p: LatLng, name: String) {
        ziel = p
        zielName = name
        berechne()
    }

    fun routeVerwerfen() {
        ziel = null
        zielName = null
        route = null
        manuellerStart = null
        ausnahmeVorschlag = null
        suchText = ""
        status = null
    }

    // ---------------------------------------------------------------- Routing

    fun berechne() {
        val von = start
        val nach = ziel ?: return
        if (von == null) {
            status = "Warte auf Standort … Alternativ lange auf die Karte tippen, um den Start zu setzen."
            return
        }
        val fehlen = Kacheln.fehlende(app, listOf(von, nach))
        if (fehlen.isNotEmpty()) {
            fehlendeKacheln = fehlen
            return
        }
        viewModelScope.launch {
            rechnet = true
            route = null
            status = "Route wird berechnet …"
            when (val e = rechne(von, nach)) {
                is Ergebnis.Ok -> {
                    if (e.route.ausnahme) {
                        ausnahmeVorschlag = e.route
                        status = null
                    } else {
                        route = e.route
                        status = null
                    }
                }
                is Ergebnis.Fehler -> status = "Keine Route gefunden (${e.meldung})."
            }
            rechnet = false
        }
    }

    /** Erst streng, sonst mit Ausnahme. */
    private suspend fun rechne(von: LatLng, nach: LatLng): Ergebnis = withContext(Dispatchers.Default) {
        val ordner = Kacheln.ordner(app)
        when (val streng = router.route(von, nach, maxKmh, soft = false, ordner)) {
            is Ergebnis.Ok -> streng
            is Ergebnis.Fehler -> router.route(von, nach, maxKmh, soft = true, ordner)
        }
    }

    fun ausnahmeAnnehmen() {
        val r = ausnahmeVorschlag ?: return
        ausnahmeVorschlag = null
        if (navigiert) starteNavigator(r) else route = r
    }

    fun ausnahmeAblehnen() {
        ausnahmeVorschlag = null
        if (!navigiert) status = "Route verworfen. Wähle ein anderes Ziel oder ändere die Tempo-Grenze im Menü."
    }

    // ---------------------------------------------------------------- Kartendaten

    fun kachelnAbbrechen() {
        fehlendeKacheln = emptyList()
    }

    fun kachelnLaden() {
        val namen = fehlendeKacheln
        fehlendeKacheln = emptyList()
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
            if (Kacheln.fehlende(app, listOfNotNull(start, ziel)).isEmpty()) berechne()
        }
    }

    // ---------------------------------------------------------------- Einstellungen

    fun setzeMaxKmh(wert: Int) {
        maxKmh = wert
        einstellungen.maxKmh = wert
    }

    fun setzeAnsagen(an: Boolean) {
        ansagen = an
        einstellungen.ansagen = an
    }

    fun einstellungenSchliessen() {
        einstellungenOffen = false
        // Mit neuer Grenze neu rechnen, falls schon eine Route da ist
        if (!navigiert && ziel != null && route != null) berechne()
    }

    // ---------------------------------------------------------------- Navigation

    fun navigationStarten() {
        val r = route ?: return
        if (position == null) {
            status = "Für die Navigation wird dein Standort gebraucht. Bitte Standortzugriff erlauben und GPS einschalten."
            return
        }
        navigiert = true
        starteNavigator(r)
        sage("Navigation gestartet.")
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
    }

    private fun navigationsSchritt(p: LatLng) {
        val nav = navigator ?: return
        val stand = nav.aktualisiere(p)
        navStand = stand

        if (stand.restM < 25) {
            sage("Sie haben Ihr Ziel erreicht.")
            navigationBeenden()
            routeVerwerfen()
            return
        }

        // Ansagen: einmal von weitem, einmal kurz vorher
        stand.naechster?.let { h ->
            val d = stand.bisHinweisM
            if (d < 40 && angesagtNah != h.idx) {
                angesagtNah = h.idx
                angesagtFern = h.idx
                sage("Jetzt ${h.text}.")
            } else if (d in 40.0..300.0 && angesagtFern != h.idx) {
                angesagtFern = h.idx
                sage("In ${rundeMeter(d)} Metern ${h.text}.")
            }
        }

        // Von der Route abgekommen: neu berechnen
        if (stand.abweichungM > 50) abseitsZaehler++ else abseitsZaehler = 0
        if (abseitsZaehler >= 3 && !neuberechnungLaeuft) neuBerechnenUnterwegs(p)
    }

    private fun neuBerechnenUnterwegs(p: LatLng) {
        val nach = ziel ?: return
        neuberechnungLaeuft = true
        sage("Route wird neu berechnet.")
        viewModelScope.launch {
            when (val e = rechne(p, nach)) {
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

    private fun sage(text: String) {
        if (ansagen) sprache.sage(text)
    }

    private fun rundeMeter(d: Double): Int =
        if (d < 100) ((d / 10).roundToInt() * 10) else ((d / 50).roundToInt() * 50)

    override fun onCleared() {
        standort.stoppe()
        sprache.beende()
    }
}
