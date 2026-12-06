// thought up by human, coded by ai
package de.rollernavi.daten

import android.content.Context

/** Persistent settings (plain SharedPreferences). */
class Einstellungen(context: Context) {
    private val prefs = context.getSharedPreferences("einstellungen", Context.MODE_PRIVATE)

    private fun bool(key: String, standard: Boolean) = prefs.getBoolean(key, standard)
    private fun setze(key: String, wert: Boolean) = prefs.edit().putBoolean(key, wert).apply()

    /** Old single speed limit from version 0.x, used once to create the first scooter profile. */
    val alteMaxKmh: Int get() = prefs.getInt("max_kmh", 60)

    /** "auto", "hell" or "dunkel". */
    var design: String
        get() = prefs.getString("design", "auto") ?: "auto"
        set(w) = prefs.edit().putString("design", w).apply()

    /** Material You: colours from the wallpaper (Android 12+) instead of the design system. */
    var dynamischeFarben: Boolean get() = bool("dynamische_farben", false); set(w) = setze("dynamische_farben", w)

    /** Position symbol on the map: "pfeil" (arrow in a circle) or "roller" (scooter from above). */
    var positionsSymbol: String
        get() = prefs.getString("positions_symbol", "pfeil") ?: "pfeil"
        set(w) = prefs.edit().putString("positions_symbol", w).apply()

    var ansagen: Boolean get() = bool("ansagen", true); set(w) = setze("ansagen", w)
    var nurWichtige: Boolean get() = bool("nur_wichtige", false); set(w) = setze("nur_wichtige", w)
    var lautstaerke: Float
        get() = prefs.getFloat("lautstaerke", 1f)
        set(w) = prefs.edit().putFloat("lautstaerke", w).apply()
    var bildschirmAn: Boolean get() = bool("bildschirm_an", true); set(w) = setze("bildschirm_an", w)

    var tankstellen: Boolean get() = bool("tankstellen", true); set(w) = setze("tankstellen", w)
    var regenradar: Boolean get() = bool("regenradar", false); set(w) = setze("regenradar", w)

    var aktivesProfil: String?
        get() = prefs.getString("aktives_profil", null)
        set(w) = prefs.edit().putString("aktives_profil", w).apply()
    var profileJson: String?
        get() = prefs.getString("profile", null)
        set(w) = prefs.edit().putString("profile", w).apply()
    var favoritenJson: String?
        get() = prefs.getString("favoriten", null)
        set(w) = prefs.edit().putString("favoriten", w).apply()
    var fahrerName: String
        get() = prefs.getString("fahrer_name", "") ?: ""
        set(w) = prefs.edit().putString("fahrer_name", w).apply()
}
