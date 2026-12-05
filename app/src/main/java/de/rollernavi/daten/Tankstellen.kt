// thought up by human, coded by ai
package de.rollernavi.daten

import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import java.net.URLEncoder
import java.util.Locale

data class Tankstelle(val name: String, val punkt: LatLng)

/** Fuel stations along a route via the Overpass API (OpenStreetMap, online). */
object Tankstellen {
    private const val QUELLE = "https://overpass-api.de/api/interpreter"
    private const val MAX_STUETZPUNKTE = 150

    /** Returns null if the service could not be reached. */
    suspend fun entlang(route: List<LatLng>, laengeM: Int): List<Tankstelle>? {
        if (route.size < 2) return emptyList()
        val abstand = maxOf(400.0, laengeM.toDouble() / MAX_STUETZPUNKTE)
        val stuetz = ausduennen(route, abstand)
        val linie = stuetz.joinToString(",") { String.format(Locale.US, "%.5f,%.5f", it.latitude, it.longitude) }
        val abfrage = "[out:json][timeout:25];nwr[amenity=fuel](around:250,$linie);out center 80;"
        return try {
            val json = JSONObject(Netz.text(QUELLE, "data=" + URLEncoder.encode(abfrage, "UTF-8"), zeitMs = 30_000))
            val el = json.getJSONArray("elements")
            (0 until el.length()).mapNotNull { i ->
                val e = el.getJSONObject(i)
                val ort = e.optJSONObject("center") ?: e
                if (!ort.has("lat")) return@mapNotNull null
                val tags = e.optJSONObject("tags")
                val name = tags?.optString("name").orEmpty()
                val marke = tags?.optString("brand").orEmpty()
                val titel = when {
                    name.isNotBlank() && marke.isNotBlank() && !name.contains(marke, ignoreCase = true) -> "$marke $name"
                    name.isNotBlank() -> name
                    marke.isNotBlank() -> marke
                    else -> "Tankstelle"
                }
                Tankstelle(titel, LatLng(ort.getDouble("lat"), ort.getDouble("lon")))
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Keeps roughly one point every [abstandM] metres, always including both ends. */
    fun ausduennen(punkte: List<LatLng>, abstandM: Double): List<LatLng> {
        val aus = mutableListOf(punkte.first())
        var seit = 0.0
        for (i in 1 until punkte.size) {
            val a = punkte[i - 1]
            val b = punkte[i]
            seit += abstandM(a.latitude, a.longitude, b.latitude, b.longitude)
            if (seit >= abstandM) {
                aus += b
                seit = 0.0
            }
        }
        if (aus.last() != punkte.last()) aus += punkte.last()
        return aus
    }
}
