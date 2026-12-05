package de.rollernavi.daten

import android.content.Context

/** Dauerhaft gespeicherte Einstellungen (einfach über SharedPreferences). */
class Einstellungen(context: Context) {
    private val prefs = context.getSharedPreferences("einstellungen", Context.MODE_PRIVATE)

    var maxKmh: Int
        get() = prefs.getInt("max_kmh", 60)
        set(wert) = prefs.edit().putInt("max_kmh", wert).apply()

    var ansagen: Boolean
        get() = prefs.getBoolean("ansagen", true)
        set(wert) = prefs.edit().putBoolean("ansagen", wert).apply()
}
