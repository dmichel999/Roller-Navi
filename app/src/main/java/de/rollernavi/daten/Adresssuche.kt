package de.rollernavi.daten

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Treffer(val titel: String, val details: String, val punkt: LatLng)

/** Adresssuche über Photon (OpenStreetMap-Daten, online). */
object Adresssuche {
    private const val QUELLE = "https://photon.komoot.io/api/"

    suspend fun suche(text: String, nahe: LatLng?): List<Treffer> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(text, "UTF-8")
        val bias = nahe?.let { "&lat=${it.latitude}&lon=${it.longitude}" } ?: ""
        val verbindung = (URL("$QUELLE?q=$q&lang=de&limit=6$bias").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "RollerNavi/0.2 (Android)")
        }
        try {
            if (verbindung.responseCode != 200) return@withContext emptyList()
            val json = verbindung.inputStream.bufferedReader().use { it.readText() }
            val features = JSONObject(json).getJSONArray("features")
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
            emptyList()
        } finally {
            verbindung.disconnect()
        }
    }
}
