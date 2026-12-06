// thought up by human, coded by ai
package de.rollernavi.routing

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.floor

/**
 * Manages the BRouter map data (5x5 degree tiles, e.g. E5_N45.rd5).
 *
 * The download runs inside the app (not via the Android DownloadManager) so the end
 * is detected reliably. An interrupted download resumes on the next attempt.
 */
/** A downloaded routing tile for the settings overview. */
data class KachelInfo(val name: String, val bytes: Long, val stand: Long)

object Kacheln {
    private const val QUELLE = "https://brouter.de/brouter/segments4/"

    fun ordner(context: Context): File =
        File(context.getExternalFilesDir(null), "segments4").apply { mkdirs() }

    fun name(p: LatLng): String {
        val x = floor(p.longitude / 5).toInt() * 5
        val y = floor(p.latitude / 5).toInt() * 5
        val ost = if (x < 0) "W${-x}" else "E$x"
        val nord = if (y < 0) "S${-y}" else "N$y"
        return "${ost}_$nord.rd5"
    }

    fun fehlende(context: Context, punkte: List<LatLng>): List<String> {
        val dir = ordner(context)
        return punkte.map { name(it) }.distinct().filter { !File(dir, it).exists() }
    }

    /** Tiles stored on the phone. They stay until the app is uninstalled or the user deletes them. */
    fun vorhandene(context: Context): List<KachelInfo> =
        ordner(context).listFiles { f -> f.name.endsWith(".rd5") }
            ?.map { KachelInfo(it.name, it.length(), it.lastModified()) }
            ?.sortedBy { it.name } ?: emptyList()

    fun loesche(context: Context, name: String) {
        File(ordner(context), name).delete()
        File(ordner(context), "$name.part").delete()
    }

    /**
     * Downloads one tile (also replaces an existing one when updating). [fortschritt] receives (loaded, total) in bytes.
     * Throws an IOException if something goes wrong.
     */
    suspend fun lade(context: Context, name: String, fortschritt: (Long, Long) -> Unit) = withContext(Dispatchers.IO) {
        val dir = ordner(context)
        val ziel = File(dir, name)
        val teil = File(dir, "$name.part")

        // Remove leftovers of older attempts (e.g. from the DownloadManager in version 0.1.0)
        dir.listFiles { f -> f.name.startsWith(name) && f != teil && f != ziel }?.forEach { it.delete() }

        var vorhanden = if (teil.exists()) teil.length() else 0L
        val verbindung = (URL(QUELLE + name).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            if (vorhanden > 0) setRequestProperty("Range", "bytes=$vorhanden-")
        }
        try {
            val gesamt: Long
            val anhaengen: Boolean
            when (val code = verbindung.responseCode) {
                HttpURLConnection.HTTP_PARTIAL -> {
                    gesamt = vorhanden + verbindung.contentLengthLong
                    anhaengen = true
                }
                HttpURLConnection.HTTP_OK -> {
                    vorhanden = 0
                    gesamt = verbindung.contentLengthLong
                    anhaengen = false
                }
                416 -> {
                    // Range not satisfiable: the partial file is already complete
                    if (!teil.renameTo(ziel)) throw IOException("Datei konnte nicht umbenannt werden")
                    return@withContext
                }
                else -> throw IOException("Server antwortet mit HTTP $code")
            }

            var geladen = vorhanden
            var letzteMeldung = 0L
            fortschritt(geladen, gesamt)
            verbindung.inputStream.use { ein ->
                FileOutputStream(teil, anhaengen).use { aus ->
                    val puffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val n = ein.read(puffer)
                        if (n < 0) break
                        aus.write(puffer, 0, n)
                        geladen += n
                        val jetzt = System.currentTimeMillis()
                        if (jetzt - letzteMeldung > 300) {
                            fortschritt(geladen, gesamt)
                            letzteMeldung = jetzt
                        }
                    }
                }
            }
            fortschritt(geladen, gesamt)

            if (gesamt > 0 && teil.length() != gesamt) {
                throw IOException("Download unvollständig (${teil.length()} von $gesamt Bytes). Bitte erneut versuchen.")
            }
            if (!teil.renameTo(ziel)) throw IOException("Datei konnte nicht umbenannt werden")
        } finally {
            verbindung.disconnect()
        }
    }
}
