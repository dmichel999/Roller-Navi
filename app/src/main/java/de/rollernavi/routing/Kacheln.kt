package de.rollernavi.routing

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import org.maplibre.android.geometry.LatLng
import java.io.File
import kotlin.math.floor

/** Verwaltung der BRouter-Kartendaten (5x5-Grad-Kacheln, z. B. E5_N45.rd5). */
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

    /** Startet den Download über den Android-DownloadManager. Gibt die Download-ID zurück. */
    fun starteDownload(context: Context, name: String): Long {
        val dm = context.getSystemService(DownloadManager::class.java)
        File(ordner(context), "$name.part").delete()
        val anfrage = DownloadManager.Request(Uri.parse(QUELLE + name))
            .setTitle("Roller-Navi: Kartendaten $name")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, null, "segments4/$name.part")
        return dm.enqueue(anfrage)
    }

    data class Stand(val geladen: Long, val gesamt: Long, val fertig: Boolean, val fehler: Boolean)

    fun stand(context: Context, ids: List<Long>): Stand {
        val dm = context.getSystemService(DownloadManager::class.java)
        var geladen = 0L
        var gesamt = 0L
        var fertig = true
        var fehler = false
        dm.query(DownloadManager.Query().setFilterById(*ids.toLongArray())).use { c ->
            while (c.moveToNext()) {
                geladen += c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)).coerceAtLeast(0)
                gesamt += c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)).coerceAtLeast(0)
                when (c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                    DownloadManager.STATUS_SUCCESSFUL -> Unit
                    DownloadManager.STATUS_FAILED -> fehler = true
                    else -> fertig = false
                }
            }
        }
        return Stand(geladen, gesamt, fertig, fehler)
    }

    /** Fertige .part-Dateien in .rd5 umbenennen. */
    fun abschliessen(context: Context) {
        ordner(context).listFiles { f -> f.name.endsWith(".rd5.part") }?.forEach { teil ->
            teil.renameTo(File(teil.parentFile, teil.name.removeSuffix(".part")))
        }
    }
}
