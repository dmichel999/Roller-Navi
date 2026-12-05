// thought up by human, coded by ai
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

/** Routing settings of the active scooter profile. */
data class Optionen(
    val maxKmh: Int,
    val varianteB: Boolean = false,
    val unbefestigtMeiden: Boolean = true,
    val ruhigBevorzugen: Boolean = false,
)

/**
 * Offline routing with the embedded BRouter library.
 * Every combination of options gets its own profile file so BRouter never reuses
 * a cached profile with old values.
 */
class RollerRouter(private val context: Context) {

    private val profilOrdner = File(context.filesDir, "profile")

    private fun profilDatei(o: Optionen, soft: Boolean): File {
        profilOrdner.mkdirs()
        val lookups = File(profilOrdner, "lookups.dat")
        // Rewrite lookups.dat and profiles once per app start (the app version may have changed)
        if (!frischGeschrieben) {
            context.assets.open("lookups.dat").use { ein -> lookups.outputStream().use { ein.copyTo(it) } }
            profilOrdner.listFiles { f -> f.name.endsWith(".brf") }?.forEach { it.delete() }
            frischGeschrieben = true
        }
        fun b(w: Boolean) = if (w) "1" else "0"
        val name = "roller_${o.maxKmh}_${b(o.varianteB)}${b(o.unbefestigtMeiden)}${b(o.ruhigBevorzugen)}_${if (soft) "ausnahme" else "streng"}.brf"
        val datei = File(profilOrdner, name)
        if (!datei.exists()) {
            val vorlage = context.assets.open("roller.brf").bufferedReader().use { it.readText() }
            val text = vorlage
                .ersetzeWert("max_kmh", o.maxKmh.toString())
                .ersetzeWert("soft_mode", soft.toString())
                .ersetzeWert("variante_b", o.varianteB.toString())
                .ersetzeWert("avoid_unpaved", o.unbefestigtMeiden.toString())
                .ersetzeWert("prefer_quiet", o.ruhigBevorzugen.toString())
                // Mode 9: turn instructions ("voicehints") in the GeoJSON
                .ersetzeWert("turnInstructionMode", "9")
            datei.writeText(text)
        }
        return datei
    }

    private fun String.ersetzeWert(name: String, wert: String): String =
        Regex("""(assign\s+$name\s*=\s*)\S+""").replace(this) { it.groupValues[1] + wert }

    /** Route through all [punkte] (start, optional waypoints, destination). */
    fun route(punkte: List<LatLng>, o: Optionen, soft: Boolean, segmentOrdner: File): Ergebnis {
        if (punkte.size < 2) return Ergebnis.Fehler("Zu wenige Punkte")
        return try {
            val rc = RoutingContext()
            rc.localFunction = profilDatei(o, soft).absolutePath
            val sammler = RoutingParamCollector()
            val wps = sammler.getWayPointList(punkte.joinToString("|") { "${it.longitude},${it.latitude}" })
            sammler.setParams(rc, wps, HashMap())

            val engine = RoutingEngine(null, null, segmentOrdner, wps, rc, RoutingEngine.BROUTER_ENGINEMODE_ROUTING)
            engine.quite = true
            engine.doRun(90_000L)

            engine.errorMessage?.let { return Ergebnis.Fehler(it) }
            val track = engine.foundTrack ?: return Ergebnis.Fehler("Keine Route gefunden")
            val json = FormatJson(rc).format(track)
            Ergebnis.Ok(RouteParser.parse(json, o.maxKmh, ausnahme = soft))
        } catch (e: Exception) {
            Ergebnis.Fehler(e.message ?: e.javaClass.simpleName)
        }
    }

    companion object {
        @Volatile
        private var frischGeschrieben = false
    }
}
