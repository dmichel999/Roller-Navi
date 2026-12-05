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
 * Verwaltung der BRouter-Kartendaten (5x5-Grad-Kacheln, z. B. E5_N45.rd5).
 *
 * Der Download läuft direkt in der App (nicht über den Android-DownloadManager),
 * damit das Ende zuverlässig erkannt wird. Ein abgebrochener Download wird beim
 * nächsten Versuch fortgesetzt.
 */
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

    /**
     * Lädt eine Kachel herunter. [fortschritt] bekommt (geladen, gesamt) in Bytes.
     * Wirft eine IOException, wenn etwas schiefgeht.
     */
    suspend fun lade(context: Context, name: String, fortschritt: (Long, Long) -> Unit) = withContext(Dispatchers.IO) {
        val dir = ordner(context)
        val ziel = File(dir, name)
        val teil = File(dir, "$name.part")

        // Reste älterer Versuche (z. B. vom DownloadManager in Version 0.1.0) entfernen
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
                    // Range nicht erfüllbar: Teil-Datei ist schon vollständig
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
