// thought up by human, coded by ai
package de.rollernavi.navigation

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat

/** Location via the Android LocationManager (GPS and network), without Google services. */
class Standort(private val context: Context) {
    private val lm = context.getSystemService(LocationManager::class.java)
    private var beobachter: LocationListener? = null
    private var letzterGps = 0L

    fun erlaubt(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun gpsAn(): Boolean = lm.isProviderEnabled(LocationManager.GPS_PROVIDER)

    val laeuft: Boolean get() = beobachter != null

    @SuppressLint("MissingPermission")
    fun starte(neuerOrt: (Location) -> Unit) {
        if (!erlaubt() || beobachter != null) return
        val l = LocationListener { ort ->
            // Ignore network fixes while GPS is fresh
            if (ort.provider == LocationManager.GPS_PROVIDER) letzterGps = System.currentTimeMillis()
            else if (System.currentTimeMillis() - letzterGps < 10_000) return@LocationListener
            neuerOrt(ort)
        }
        beobachter = l
        // Register both providers even if one is off now, so switching GPS on later works
        listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).forEach { anbieter ->
            if (lm.allProviders.contains(anbieter)) {
                if (lm.isProviderEnabled(anbieter)) lm.getLastKnownLocation(anbieter)?.let(neuerOrt)
                lm.requestLocationUpdates(anbieter, 1000L, 0f, l, Looper.getMainLooper())
            }
        }
    }

    fun stoppe() {
        beobachter?.let { lm.removeUpdates(it) }
        beobachter = null
    }
}
