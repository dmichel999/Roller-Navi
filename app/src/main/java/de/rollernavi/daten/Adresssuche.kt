// thought up by human, coded by ai
package de.rollernavi.daten

import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import java.net.URLEncoder

data class Treffer(val titel: String, val details: String, val punkt: LatLng)

/** Address search via Photon (OpenStreetMap data, online). */
object Adresssuche {
    private const val QUELLE = "https://photon.komoot.io/api/"

    /** Returns null if the service could not be reached. */
    suspend fun suche(text: String, nahe: LatLng?): List<Treffer>? {
        val q = URLEncoder.encode(text, "UTF-8")
        val bias = nahe?.let { "&lat=${it.latitude}&lon=${it.longitude}" } ?: ""
        return try {
            val features = JSONObject(Netz.text("$QUELLE?q=$q&lang=de&limit=6$bias", zeitMs = 10_000)).getJSONArray("features")
            (0 until features.length()).map { i ->
                val f = features.getJSONObject(i)
                val c = f.getJSONObject("geometry").getJSONArray("coordinates")
                val p = f.getJSONObject("properties")
                val strasse = listOf(p.optString("street"), p.optString("housenumber")).filter { it.isNotBlank() }.joinToString(" ")
                val name = p.optString("name")
                val titel = when {
                    name.isNotBlank() && strasse.isNotBlank() && name != p.optString("street") -> "$name, $strasse"
                    name.isNotBlank() -> name
                    strasse.isNotBlank() -> strasse
                    else -> p.optString("city", "Ort")
                }
                val details = listOf(p.optString("postcode"), p.optString("city"), p.optString("district"))
                    .filter { it.isNotBlank() }.distinct().joinToString(" ")
                Treffer(titel, details, LatLng(c.getDouble(1), c.getDouble(0)))
            }
        } catch (e: Exception) {
            null
        }
    }
}
