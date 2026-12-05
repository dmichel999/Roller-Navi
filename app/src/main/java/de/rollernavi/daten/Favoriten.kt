// thought up by human, coded by ai
package de.rollernavi.daten

import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.geometry.LatLng

data class Favorit(val name: String, val lat: Double, val lon: Double) {
    val punkt: LatLng get() = LatLng(lat, lon)
}

object FavoritJson {
    fun schreibe(liste: List<Favorit>): String =
        JSONArray(liste.map { JSONObject().put("name", it.name).put("lat", it.lat).put("lon", it.lon) }).toString()

    fun lies(text: String?): List<Favorit> {
        if (text.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(text)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Favorit(o.getString("name"), o.getDouble("lat"), o.getDouble("lon"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
