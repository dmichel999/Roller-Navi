// thought up by human, coded by ai
package de.rollernavi.daten

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import de.rollernavi.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Small HTTP helper shared by all online services (address search, fuel stations, weather, updates). */
object Netz {
    private val agent = "RollerNavi/${BuildConfig.VERSION_NAME} (Android)"

    /** GET (or POST with a form body) and return the response text; throws IOException on failure. */
    suspend fun text(url: String, formular: String? = null, zeitMs: Int = 15_000): String = withContext(Dispatchers.IO) {
        val v = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = zeitMs
            readTimeout = zeitMs
            setRequestProperty("User-Agent", agent)
            setRequestProperty("Accept", "application/json")
            if (formular != null) {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                outputStream.use { it.write(formular.toByteArray()) }
            }
        }
        try {
            if (v.responseCode !in 200..299) throw IOException("HTTP ${v.responseCode}")
            v.inputStream.bufferedReader().use { it.readText() }
        } finally {
            v.disconnect()
        }
    }

    fun online(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
