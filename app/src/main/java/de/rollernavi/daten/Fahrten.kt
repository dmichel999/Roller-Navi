// thought up by human, coded by ai
package de.rollernavi.daten

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class Trackpunkt(val lat: Double, val lon: Double, val zeit: Long, val kmh: Float)

/** A recorded ride. [punkte] is empty in the overview list and only loaded for the detail view. */
data class Fahrt(
    val id: Long,
    val ende: Long,
    val meter: Double,
    val maxKmh: Float,
    val profil: String,
    val ziel: String?,
    /** Metres driven on sections above the profile limit (accepted exception). */
    val ausnahmeM: Int = 0,
    val punkte: List<Trackpunkt> = emptyList(),
) {
    val dauerSek: Long get() = ((ende - id) / 1000).coerceAtLeast(0)
    val schnittKmh: Double get() = if (dauerSek > 0) meter / dauerSek * 3.6 else 0.0
}

/** Great-circle distance in metres (pure Kotlin, usable in unit tests). */
fun abstandM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * r * asin(sqrt(a))
}

/** Collects track points while riding. Drops GPS jitter and very short rides. */
class Aufzeichnung(private val profil: String, var ziel: String?) {
    private val start = System.currentTimeMillis()
    private val punkte = mutableListOf<Trackpunkt>()
    private var meter = 0.0
    private var maxKmh = 0f
    var ausnahmeM = 0

    fun punkt(lat: Double, lon: Double, kmh: Float, genauigkeitM: Float) {
        if (genauigkeitM > 40f) return
        val letzter = punkte.lastOrNull()
        val zeit = System.currentTimeMillis()
        if (letzter != null) {
            val d = abstandM(letzter.lat, letzter.lon, lat, lon)
            if (d < 5.0) return
            meter += d
        }
        if (kmh in 0f..150f) maxKmh = maxOf(maxKmh, kmh)
        punkte += Trackpunkt(lat, lon, zeit, kmh)
    }

    /** Returns the finished ride, or null if it is too short to keep. */
    fun beenden(): Fahrt? {
        if (meter < 200 || punkte.size < 3) return null
        return Fahrt(start, System.currentTimeMillis(), meter, maxKmh, profil, ziel, ausnahmeM, punkte.toList())
    }
}

/** Stores each ride as a JSON file plus a small index for the list view. */
class Fahrtenbuch(context: Context) {
    private val ordner = File(context.filesDir, "fahrten").apply { mkdirs() }
    private val index = File(ordner, "index.json")

    fun uebersicht(): List<Fahrt> =
        if (index.exists()) FahrtJson.liste(index.readText(), mitPunkten = false).sortedByDescending { it.id } else emptyList()

    fun lade(id: Long): Fahrt? {
        val f = File(ordner, "$id.json")
        return if (f.exists()) FahrtJson.einzeln(JSONObject(f.readText()), mitPunkten = true) else null
    }

    fun speichere(fahrt: Fahrt) {
        File(ordner, "${fahrt.id}.json").writeText(FahrtJson.objekt(fahrt, mitPunkten = true).toString())
        schreibeIndex(uebersicht().filter { it.id != fahrt.id } + fahrt.copy(punkte = emptyList()))
    }

    fun loesche(id: Long) {
        File(ordner, "$id.json").delete()
        schreibeIndex(uebersicht().filter { it.id != id })
    }

    /** All rides including tracks, for backup to a file. */
    fun sicherung(): String = JSONArray(uebersicht().mapNotNull { lade(it.id) }.map { FahrtJson.objekt(it, true) }).toString()

    /** Restores rides from a backup; existing rides with the same id are replaced. Returns the count. */
    fun wiederherstellen(text: String): Int {
        val liste = FahrtJson.liste(text, mitPunkten = true)
        liste.forEach { File(ordner, "${it.id}.json").writeText(FahrtJson.objekt(it, true).toString()) }
        val ids = liste.map { it.id }.toSet()
        schreibeIndex(uebersicht().filter { it.id !in ids } + liste.map { it.copy(punkte = emptyList()) })
        return liste.size
    }

    private fun schreibeIndex(liste: List<Fahrt>) {
        index.writeText(JSONArray(liste.map { FahrtJson.objekt(it, false) }).toString())
    }
}

object FahrtJson {
    fun objekt(f: Fahrt, mitPunkten: Boolean): JSONObject {
        val o = JSONObject()
            .put("id", f.id).put("ende", f.ende).put("meter", f.meter).put("maxKmh", f.maxKmh.toDouble())
            .put("profil", f.profil).put("ziel", f.ziel ?: "").put("ausnahmeM", f.ausnahmeM)
        if (mitPunkten) {
            o.put("punkte", JSONArray(f.punkte.map { JSONArray().put(it.lat).put(it.lon).put(it.zeit).put(it.kmh.toDouble()) }))
        }
        return o
    }

    fun einzeln(o: JSONObject, mitPunkten: Boolean): Fahrt {
        val punkte = if (mitPunkten) o.optJSONArray("punkte")?.let { a ->
            (0 until a.length()).map { i ->
                val p = a.getJSONArray(i)
                Trackpunkt(p.getDouble(0), p.getDouble(1), p.getLong(2), p.getDouble(3).toFloat())
            }
        } ?: emptyList() else emptyList()
        return Fahrt(
            id = o.getLong("id"),
            ende = o.getLong("ende"),
            meter = o.getDouble("meter"),
            maxKmh = o.optDouble("maxKmh", 0.0).toFloat(),
            profil = o.optString("profil", ""),
            ziel = o.optString("ziel", "").ifBlank { null },
            ausnahmeM = o.optInt("ausnahmeM", 0),
            punkte = punkte,
        )
    }

    fun liste(text: String, mitPunkten: Boolean): List<Fahrt> {
        val a = JSONArray(text)
        return (0 until a.length()).map { einzeln(a.getJSONObject(it), mitPunkten) }
    }
}

/** GPX 1.1 export of a ride. */
fun Fahrt.alsGpx(): String = buildString {
    append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
    append("""<gpx version="1.1" creator="Roller-Navi" xmlns="http://www.topografix.com/GPX/1/1">""").append('\n')
    append("<trk><name>Fahrt ${Instant.ofEpochMilli(id)}</name><trkseg>\n")
    punkte.forEach { p ->
        append("""<trkpt lat="${p.lat}" lon="${p.lon}"><time>${Instant.ofEpochMilli(p.zeit)}</time></trkpt>""").append('\n')
    }
    append("</trkseg></trk></gpx>\n")
}

/** Totals per period for the statistics on the profile page. */
object Statistik {
    data class Summe(val fahrten: Int, val meter: Double, val sekunden: Long, val maxKmh: Float)

    enum class Zeitraum(val titel: String) { WOCHE("Diese Woche"), MONAT("Dieser Monat"), JAHR("Dieses Jahr"), GESAMT("Gesamt") }

    fun beginn(z: Zeitraum, heute: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Long {
        val tag = when (z) {
            Zeitraum.WOCHE -> heute.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            Zeitraum.MONAT -> heute.withDayOfMonth(1)
            Zeitraum.JAHR -> heute.withDayOfYear(1)
            Zeitraum.GESAMT -> return 0L
        }
        return tag.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun summe(fahrten: List<Fahrt>, ab: Long, profil: String? = null): Summe {
        val auswahl = fahrten.filter { it.id >= ab && (profil == null || it.profil == profil) }
        return Summe(
            auswahl.size,
            auswahl.sumOf { it.meter },
            auswahl.sumOf { it.dauerSek },
            auswahl.maxOfOrNull { it.maxKmh } ?: 0f,
        )
    }

    /** Kilometres per week for the last [anzahl] weeks (oldest first), for the bar chart. */
    fun kmProWoche(fahrten: List<Fahrt>, anzahl: Int, heute: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): List<Double> {
        val montag = heute.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (anzahl - 1 downTo 0).map { w ->
            val von = montag.minusWeeks(w.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
            val bis = montag.minusWeeks(w.toLong() - 1).atStartOfDay(zone).toInstant().toEpochMilli()
            fahrten.filter { it.id in von until bis }.sumOf { it.meter } / 1000.0
        }
    }
}
