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

/** Standort über den Android-LocationManager (GPS und Netzwerk), ohne Google-Dienste. */
class Standort(private val context: Context) {
    private val lm = context.getSystemService(LocationManager::class.java)
    private var beobachter: LocationListener? = null
    private var letzterGps = 0L

    fun erlaubt(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun starte(neuerOrt: (Location) -> Unit) {
        if (!erlaubt() || beobachter != null) return
        val l = LocationListener { ort ->
            // Netzwerk-Orte ignorieren, solange GPS frisch ist
            if (ort.provider == LocationManager.GPS_PROVIDER) letzterGps = System.currentTimeMillis()
            else if (System.currentTimeMillis() - letzterGps < 10_000) return@LocationListener
            neuerOrt(ort)
        }
        beobachter = l
        listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).forEach { anbieter ->
            if (lm.isProviderEnabled(anbieter)) {
                lm.getLastKnownLocation(anbieter)?.let(neuerOrt)
                lm.requestLocationUpdates(anbieter, 1000L, 0f, l, Looper.getMainLooper())
            }
        }
    }

    fun stoppe() {
        beobachter?.let { lm.removeUpdates(it) }
        beobachter = null
    }
}
