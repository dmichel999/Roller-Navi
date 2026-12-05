package de.rollernavi.routing

import android.content.Context
import btools.router.FormatJson
import btools.router.RoutingContext
import btools.router.RoutingEngine
import btools.router.RoutingParamCollector
import org.maplibre.android.geometry.LatLng
import java.io.File

sealed interface Ergebnis {
    data class Ok(val route: Route) : Ergebnis
    data class Fehler(val meldung: String) : Ergebnis
}

/**
 * Berechnet Routen offline mit der eingebauten BRouter-Bibliothek.
 * Für jede Kombination aus Tempo-Grenze und Modus wird eine eigene Profildatei
 * geschrieben, damit BRouter kein zwischengespeichertes Profil mit alten Werten nutzt.
 */
class RollerRouter(private val context: Context) {

    private val profilOrdner = File(context.filesDir, "profile")

    private fun profilDatei(maxKmh: Int, soft: Boolean): File {
        profilOrdner.mkdirs()
        val lookups = File(profilOrdner, "lookups.dat")
        val vorlage = context.assets.open("roller.brf").bufferedReader().use { it.readText() }
        // lookups.dat und Profile bei jedem App-Start einmal frisch schreiben (Version könnte sich geändert haben)
        if (!frischGeschrieben) {
            context.assets.open("lookups.dat").use { ein -> lookups.outputStream().use { ein.copyTo(it) } }
            profilOrdner.listFiles { f -> f.name.endsWith(".brf") }?.forEach { it.delete() }
            frischGeschrieben = true
        }
        val datei = File(profilOrdner, "roller_${maxKmh}_${if (soft) "ausnahme" else "streng"}.brf")
        if (!datei.exists()) {
            val text = vorlage
                .ersetzeWert("max_kmh", maxKmh.toString())
                .ersetzeWert("soft_mode", soft.toString())
                // Modus 9: Abbiegehinweise ("voicehints") im GeoJSON
                .ersetzeWert("turnInstructionMode", "9")
            datei.writeText(text)
        }
        return datei
    }

    private fun String.ersetzeWert(name: String, wert: String): String =
        Regex("""(assign\s+$name\s*=\s*)\S+""").replace(this) { it.groupValues[1] + wert }

    fun route(von: LatLng, nach: LatLng, maxKmh: Int, soft: Boolean, segmentOrdner: File): Ergebnis {
        return try {
            val rc = RoutingContext()
            rc.localFunction = profilDatei(maxKmh, soft).absolutePath
            val sammler = RoutingParamCollector()
            val punkte = sammler.getWayPointList("${von.longitude},${von.latitude}|${nach.longitude},${nach.latitude}")
            sammler.setParams(rc, punkte, HashMap())

            val engine = RoutingEngine(null, null, segmentOrdner, punkte, rc, RoutingEngine.BROUTER_ENGINEMODE_ROUTING)
            engine.quite = true
            engine.doRun(60_000L)

            engine.errorMessage?.let { return Ergebnis.Fehler(it) }
            val track = engine.foundTrack ?: return Ergebnis.Fehler("Keine Route gefunden")
            val json = FormatJson(rc).format(track)
            Ergebnis.Ok(RouteParser.parse(json, maxKmh, ausnahme = soft))
        } catch (e: Exception) {
            Ergebnis.Fehler(e.message ?: e.javaClass.simpleName)
        }
    }

    companion object {
        @Volatile
        private var frischGeschrieben = false
    }
}
