// thought up by human, coded by ai
package de.rollernavi.daten

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A scooter profile with its own routing settings and symbol colour. */
data class RollerProfil(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val maxKmh: Int,
    val farbe: Int = RollerFarben.liste.first(),
    val varianteB: Boolean = false,
    val unbefestigtMeiden: Boolean = true,
    val ruhigBevorzugen: Boolean = false,
)

/** Selectable colours for the position symbol (design-system tokens plus categories). */
object RollerFarben {
    val liste: List<Int> = listOf(
        0xFF14919B, 0xFFD9486C, 0xFFFF9C5C, 0xFF6366F1, 0xFF2E8B57, 0xFF1A5B9A, 0xFF8A5CB5, 0xFF0B3B4A,
    ).map { it.toInt() }
}

object ProfilJson {
    fun schreibe(liste: List<RollerProfil>): String = JSONArray(liste.map { p ->
        JSONObject()
            .put("id", p.id).put("name", p.name).put("maxKmh", p.maxKmh).put("farbe", p.farbe)
            .put("varianteB", p.varianteB).put("unbefestigtMeiden", p.unbefestigtMeiden)
            .put("ruhigBevorzugen", p.ruhigBevorzugen)
    }).toString()

    fun lies(text: String?): List<RollerProfil> {
        if (text.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(text)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                RollerProfil(
                    id = o.getString("id"),
                    name = o.optString("name", "Roller"),
                    maxKmh = o.optInt("maxKmh", 60),
                    farbe = o.optInt("farbe", RollerFarben.liste.first()),
                    varianteB = o.optBoolean("varianteB", false),
                    unbefestigtMeiden = o.optBoolean("unbefestigtMeiden", true),
                    ruhigBevorzugen = o.optBoolean("ruhigBevorzugen", false),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
