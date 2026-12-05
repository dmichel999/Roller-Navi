// thought up by human, coded by ai
package de.rollernavi.daten

import org.json.JSONObject
import org.maplibre.android.geometry.LatLng
import java.net.URLEncoder
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Rain radar tiles (RainViewer) and rain forecast (Bright Sky, data from the German weather service DWD). */
object Wetter {

    /** Tile URL template of the latest radar image, or null if unavailable. */
    suspend fun radarKacheln(): String? = try {
        val o = JSONObject(Netz.text("https://api.rainviewer.com/public/weather-maps.json"))
        val vergangen = o.getJSONObject("radar").getJSONArray("past")
        val pfad = vergangen.getJSONObject(vergangen.length() - 1).getString("path")
        "${o.getString("host")}$pfad/256/{z}/{x}/{y}/2/1_1.png"
    } catch (e: Exception) {
        null
    }

    /** Short German warning if rain is expected at [p] within the next [stunden] hours, else null. */
    suspend fun regenHinweis(p: LatLng, stunden: Long = 3): String? = try {
        val jetzt = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.HOURS)
        val von = URLEncoder.encode(jetzt.toString(), "UTF-8")
        val bis = URLEncoder.encode(jetzt.plusHours(stunden).toString(), "UTF-8")
        val url = "https://api.brightsky.dev/weather?lat=${p.latitude}&lon=${p.longitude}&date=$von&last_date=$bis"
        val liste = JSONObject(Netz.text(url)).getJSONArray("weather")
        val uhr = DateTimeFormatter.ofPattern("HH:mm")
        var hinweis: String? = null
        for (i in 0 until liste.length()) {
            val w = liste.getJSONObject(i)
            val mm = w.optDouble("precipitation", 0.0)
            if (!mm.isNaN() && mm >= 0.2) {
                val zeit = OffsetDateTime.parse(w.getString("timestamp")).atZoneSameInstant(ZoneId.systemDefault())
                hinweis = if (i == 0) "Regen in der nächsten Stunde erwartet (${"%.1f".format(mm)} mm)."
                else "Regen ab etwa ${zeit.format(uhr)} Uhr erwartet (${"%.1f".format(mm)} mm)."
                break
            }
        }
        hinweis
    } catch (e: Exception) {
        null
    }
}
