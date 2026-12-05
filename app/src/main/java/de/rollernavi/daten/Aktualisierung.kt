// thought up by human, coded by ai
package de.rollernavi.daten

import org.json.JSONObject

/** Checks GitHub for a newer release (S1). */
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

    /** Version string of a newer release, or null. */
    suspend fun neuereVersion(aktuell: String): String? = try {
        val tag = JSONObject(Netz.text(API)).getString("tag_name").removePrefix("v")
        tag.takeIf { istNeuer(it, aktuell) }
    } catch (e: Exception) {
        null
    }
}
