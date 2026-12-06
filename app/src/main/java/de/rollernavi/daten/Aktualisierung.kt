// thought up by human, coded by ai
package de.rollernavi.daten

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Newer release on GitHub with the direct APK download link. */
data class NeueVersion(val version: String, val apkUrl: String?)

/**
 * Checks GitHub for a newer release (S1) and installs it from inside the app,
 * so phones whose browser stalls on APK downloads still get updates.
 */
object Aktualisierung {
    const val SEITE = "https://github.com/dmichel999/Roller-Navi/releases/latest"
    private const val API = "https://api.github.com/repos/dmichel999/Roller-Navi/releases/latest"

    /** Build counter from a version like "26.12-Build.007b", null for old 0.x versions. */
    fun buildNummer(version: String): Int? = Regex("""Build\.(\d+)""").find(version)?.groupValues?.get(1)?.toIntOrNull()

    fun istNeuer(kandidat: String, aktuell: String): Boolean {
        val k = buildNummer(kandidat) ?: return false
        val a = buildNummer(aktuell) ?: return true
        return k > a
    }

    suspend fun neuereVersion(aktuell: String): NeueVersion? = try {
        val o = JSONObject(Netz.text(API))
        val tag = o.getString("tag_name").removePrefix("v")
        val assets = o.optJSONArray("assets")
        val apk = (0 until (assets?.length() ?: 0))
            .map { assets!!.getJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".apk") }
            ?.optString("browser_download_url")
        if (istNeuer(tag, aktuell)) NeueVersion(tag, apk) else null
    } catch (e: Exception) {
        null
    }

    /** Downloads the APK into the app cache; [fortschritt] gets 0..1. */
    suspend fun ladeApk(context: Context, url: String, fortschritt: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val ordner = File(context.cacheDir, "updates").apply { mkdirs() }
        ordner.listFiles()?.forEach { it.delete() }
        val ziel = File(ordner, "RollerNavi-update.apk")
        val v = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            if (v.responseCode != 200) throw IOException("HTTP ${v.responseCode}")
            val gesamt = v.contentLengthLong
            var geladen = 0L
            v.inputStream.use { ein ->
                ziel.outputStream().use { aus ->
                    val puffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val n = ein.read(puffer)
                        if (n < 0) break
                        aus.write(puffer, 0, n)
                        geladen += n
                        if (gesamt > 0) fortschritt(geladen.toFloat() / gesamt)
                    }
                }
            }
            if (gesamt > 0 && ziel.length() != gesamt) throw IOException("Download unvollständig")
            ziel
        } finally {
            v.disconnect()
        }
    }

    /** Hands the APK to the Android installer (asks once to allow installs from this app). */
    fun installieren(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.dateien", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
