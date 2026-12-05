package de.rollernavi.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.rollernavi.routing.Ergebnis
import de.rollernavi.routing.Kacheln
import de.rollernavi.routing.RollerRouter
import de.rollernavi.routing.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng

class HauptViewModel(private val app: Application) : AndroidViewModel(app) {

    var start by mutableStateOf<LatLng?>(null); private set
    var ziel by mutableStateOf<LatLng?>(null); private set
    var maxKmh by mutableIntStateOf(60)
    var route by mutableStateOf<Route?>(null); private set
    var ausnahmeVorschlag by mutableStateOf<Route?>(null); private set
    var status by mutableStateOf("Lange auf die Karte tippen: zuerst Start, dann Ziel."); private set
    var rechnet by mutableStateOf(false); private set
    var fehlendeKacheln by mutableStateOf<List<String>>(emptyList()); private set
    var downloadFortschritt by mutableStateOf<Float?>(null); private set

    private val router = RollerRouter(app)

    fun langTipp(p: LatLng) {
        if (rechnet) return
        if (start == null || ziel != null) {
            start = p
            ziel = null
            route = null
            status = "Start gesetzt. Jetzt lange tippen, um das Ziel zu setzen."
        } else {
            ziel = p
            berechne()
        }
    }

    fun zuruecksetzen() {
        start = null
        ziel = null
        route = null
        ausnahmeVorschlag = null
        status = "Lange auf die Karte tippen: zuerst Start, dann Ziel."
    }

    fun berechne() {
        val von = start ?: return
        val nach = ziel ?: return
        val fehlen = Kacheln.fehlende(app, listOf(von, nach))
        if (fehlen.isNotEmpty()) {
            fehlendeKacheln = fehlen
            status = "Für diese Strecke fehlen noch Kartendaten."
            return
        }
        val grenze = maxKmh
        viewModelScope.launch {
            rechnet = true
            route = null
            status = "Route wird berechnet …"
            val ordner = Kacheln.ordner(app)
            val streng = withContext(Dispatchers.Default) { router.route(von, nach, grenze, soft = false, ordner) }
            when (streng) {
                is Ergebnis.Ok -> {
                    route = streng.route
                    status = "Route ohne Regelverstoß gefunden."
                }
                is Ergebnis.Fehler -> {
                    status = "Keine Route ohne Regelverstoß. Suche Ausnahme …"
                    when (val weich = withContext(Dispatchers.Default) { router.route(von, nach, grenze, soft = true, ordner) }) {
                        is Ergebnis.Ok -> {
                            ausnahmeVorschlag = weich.route
                            status = "Keine Route ohne Regelverstoß gefunden."
                        }
                        is Ergebnis.Fehler -> status = "Keine Route gefunden (${weich.meldung})."
                    }
                }
            }
            rechnet = false
        }
    }

    fun ausnahmeAnnehmen() {
        route = ausnahmeVorschlag
        ausnahmeVorschlag = null
        status = "Route mit Ausnahme. Orange Abschnitte verstoßen gegen deine Regeln."
    }

    fun ausnahmeAblehnen() {
        ausnahmeVorschlag = null
        status = "Route verworfen. Setze ein anderes Ziel oder ändere die Tempo-Grenze."
    }

    fun kachelnAbbrechen() {
        fehlendeKacheln = emptyList()
    }

    fun kachelnLaden() {
        val namen = fehlendeKacheln
        fehlendeKacheln = emptyList()
        val ids = namen.map { Kacheln.starteDownload(app, it) }
        viewModelScope.launch {
            status = "Kartendaten werden geladen …"
            downloadFortschritt = 0f
            while (true) {
                val stand = Kacheln.stand(app, ids)
                if (stand.gesamt > 0) downloadFortschritt = stand.geladen.toFloat() / stand.gesamt
                if (stand.fehler) {
                    status = "Download fehlgeschlagen. Bitte später erneut versuchen."
                    break
                }
                if (stand.fertig) {
                    Kacheln.abschliessen(app)
                    status = "Kartendaten geladen."
                    break
                }
                delay(1000)
            }
            downloadFortschritt = null
            if (Kacheln.fehlende(app, listOfNotNull(start, ziel)).isEmpty()) berechne()
        }
    }
}
