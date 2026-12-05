// thought up by human, coded by ai
package de.rollernavi.routing

import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import kotlin.math.abs
import kotlin.math.roundToInt

/** A part of the route with identical way properties (from the BRouter "messages"). */
data class Abschnitt(
    val punkte: List<LatLng>,
    val laengeM: Int,
    val tags: Map<String, String>,
    /** Why this section breaks the rules, otherwise null. */
    val verstoss: String?,
    /** Index of the first and last point in Route.punkte. */
    val vonIdx: Int = 0,
    val bisIdx: Int = 0,
)

/** Turn instruction from BRouter at point [idx] of the route. */
data class Hinweis(val idx: Int, val befehl: Int, val ausfahrt: Int) {
    /** German text for display and voice, e.g. "links abbiegen". */
    val text: String
        get() = when (befehl) {
            1 -> "geradeaus weiter"
            2 -> "links abbiegen"
            3 -> "leicht links abbiegen"
            4 -> "scharf links abbiegen"
            5 -> "rechts abbiegen"
            6 -> "leicht rechts abbiegen"
            7 -> "scharf rechts abbiegen"
            8 -> "links halten"
            9 -> "rechts halten"
            10, 11, 15 -> "wenden"
            13, 14 -> if (ausfahrt > 0) "im Kreisverkehr die $ausfahrt. Ausfahrt nehmen" else "in den Kreisverkehr fahren"
            17 -> "links ausfahren"
            18 -> "rechts ausfahren"
            100 -> "Ziel erreicht"
            else -> "weiter der Route folgen"
        }

    /** Short arrow symbol for the display. */
    val symbol: String
        get() = when (befehl) {
            2, 4 -> "↰"
            3, 8, 17 -> "↖"
            5, 7 -> "↱"
            6, 9, 18 -> "↗"
            10, 11, 15 -> "↶"
            13, 14 -> "⟳"
            100 -> "⚑"
            else -> "↑"
        }
}

data class Route(
    val punkte: List<LatLng>,
    val laengeM: Int,
    val abschnitte: List<Abschnitt>,
    /** true if the route was only found with the exception (soft_mode). */
    val ausnahme: Boolean,
    val hinweise: List<Hinweis> = emptyList(),
) {
    /** Rule violations: reason -> metres. */
    val verstoesse: Map<String, Int>
        get() = abschnitte.filter { it.verstoss != null }
            .groupBy { it.verstoss!! }
            .mapValues { (_, liste) -> liste.sumOf { it.laengeM } }

    /** Rough riding time in minutes (the BRouter estimate is useless for scooters). */
    fun fahrzeitMin(maxKmh: Int): Int {
        if (abschnitte.isEmpty()) return (laengeM / (maxKmh * 0.6 / 3.6) / 60).roundToInt()
        var sekunden = 0.0
        for (a in abschnitte) {
            val hw = a.tags["highway"] ?: ""
            val standard = if (hw == "residential" || hw == "living_street" || hw == "service") 30 else 50
            val tempo = minOf(maxKmh, Regeln.tempo(a.tags) ?: standard).coerceAtLeast(10)
            sekunden += a.laengeM / (tempo * 0.8 / 3.6)
        }
        return (sekunden / 60).roundToInt().coerceAtLeast(1)
    }
}

/** Same rules as in roller.brf – used for display only, not for routing. */
object Regeln {
    private val freigabe = setOf("yes", "designated", "permissive")

    fun tempo(t: Map<String, String>): Int? {
        val richtung = if (t["reversedirection"] == "yes") t["maxspeed:backward"] else t["maxspeed:forward"]
        val wert = richtung ?: t["maxspeed"]
        wert?.toIntOrNull()?.let { return it }
        return when (wert) {
            "urban", "DE:urban" -> 50
            "rural", "DE:rural" -> 100
            else -> t["zone:maxspeed"]?.filter { it.isDigit() }?.toIntOrNull()
        }
    }

    fun verstoss(t: Map<String, String>, maxKmh: Int): String? {
        val hw = t["highway"] ?: ""
        val anlieger = listOf("access", "vehicle", "motor_vehicle").any { t[it] == "destination" } &&
            t["motor_vehicle"] !in freigabe && t["moped"] !in setOf("yes", "designated")
        if (anlieger) return "Anliegerstraße"
        val v = tempo(t)
        val gross = hw.startsWith("trunk") || hw.startsWith("primary") || hw.startsWith("secondary")
        if (v == null && gross) return "Große Straße ohne Tempoangabe"
        if (v != null && v > maxKmh) return "Tempo $v km/h"
        return null
    }
}

object RouteParser {
    /** Parses the BRouter GeoJSON (FormatJson). */
    fun parse(json: String, maxKmh: Int, ausnahme: Boolean): Route {
        val feature = JSONObject(json).getJSONArray("features").getJSONObject(0)
        val coords = feature.getJSONObject("geometry").getJSONArray("coordinates")
        val punkte = (0 until coords.length()).map {
            val c = coords.getJSONArray(it)
            LatLng(c.getDouble(1), c.getDouble(0))
        }
        val props = feature.getJSONObject("properties")
        val laenge = props.optString("track-length", "0").toIntOrNull() ?: 0
        val messages = props.optJSONArray("messages")
        val abschnitte = if (messages != null && messages.length() > 1) {
            abschnitte(messages, punkte, maxKmh)
        } else emptyList()
        val hinweise = mutableListOf<Hinweis>()
        props.optJSONArray("voicehints")?.let { vh ->
            for (i in 0 until vh.length()) {
                val h = vh.getJSONArray(i)
                val idx = h.optInt(0, -1)
                if (idx in punkte.indices) hinweise += Hinweis(idx, h.optInt(1, 1), h.optInt(2, 0))
            }
        }
        if (punkte.isNotEmpty()) hinweise += Hinweis(punkte.lastIndex, 100, 0)
        return Route(punkte, laenge, abschnitte, ausnahme, hinweise.sortedBy { it.idx })
    }

    private fun abschnitte(messages: JSONArray, punkte: List<LatLng>, maxKmh: Int): List<Abschnitt> {
        val kopf = messages.getJSONArray(0)
        val spalten = (0 until kopf.length()).associateBy { kopf.getString(it) }
        val iLon = spalten["Longitude"] ?: return emptyList()
        val iLat = spalten["Latitude"] ?: return emptyList()
        val iDist = spalten["Distance"] ?: return emptyList()
        val iTags = spalten["WayTags"] ?: return emptyList()

        val liste = mutableListOf<Abschnitt>()
        var startIdx = 0
        for (i in 1 until messages.length()) {
            val zeile = messages.getJSONArray(i)
            val lon = zeile.get(iLon).toString().toDouble() / 1e6
            val lat = zeile.get(iLat).toString().toDouble() / 1e6
            // Find the end point of this section in the point list
            var ende = startIdx
            var besteAbw = Double.MAX_VALUE
            for (k in startIdx until punkte.size) {
                val abw = abs(punkte[k].longitude - lon) + abs(punkte[k].latitude - lat)
                if (abw < besteAbw) {
                    besteAbw = abw; ende = k
                }
                if (abw < 4e-6) break
            }
            val tags = zeile.get(iTags).toString().split(' ')
                .mapNotNull { teil -> teil.indexOf('=').takeIf { it > 0 }?.let { teil.substring(0, it) to teil.substring(it + 1) } }
                .toMap()
            val dist = zeile.get(iDist).toString().toIntOrNull() ?: 0
            liste += Abschnitt(
                punkte.subList(startIdx, ende + 1).toList(), dist, tags, Regeln.verstoss(tags, maxKmh),
                vonIdx = startIdx, bisIdx = ende,
            )
            startIdx = ende
        }
        return liste
    }
}
