// thought up by human, coded by ai
package de.rollernavi.navigation

import de.rollernavi.routing.Hinweis
import de.rollernavi.routing.Regeln
import de.rollernavi.routing.Route
import org.maplibre.android.geometry.LatLng
import kotlin.math.cos
import kotlin.math.hypot

/** Tracks the own position along a route. */
class Navigator(val route: Route) {

    data class Stand(
        /** Distance travelled along the route in metres. */
        val entlangM: Double,
        /** Distance of the position from the route in metres. */
        val abweichungM: Double,
        val naechster: Hinweis?,
        val bisHinweisM: Double,
        val restM: Double,
        val tempolimit: Int?,
        /** Position snapped to the route (for the map). */
        val aufRoute: LatLng,
    )

    private val punkte = route.punkte
    private val kum = DoubleArray(punkte.size)
    private var fortschritt = 0

    init {
        for (i in 1 until punkte.size) kum[i] = kum[i - 1] + meter(punkte[i - 1], punkte[i])
    }

    val gesamtM: Double get() = if (kum.isEmpty()) 0.0 else kum.last()

    fun aktualisiere(p: LatLng): Stand {
        var (bestIdx, bestT, bestD) = suche(p, maxOf(0, fortschritt - 5), minOf(punkte.size - 2, fortschritt + 300))
        if (bestD > 80) {
            // Far away from the expected segment: search the whole route
            val g = suche(p, 0, punkte.size - 2)
            bestIdx = g.first; bestT = g.second; bestD = g.third
        }
        fortschritt = bestIdx
        val segLaenge = if (bestIdx + 1 < punkte.size) kum[bestIdx + 1] - kum[bestIdx] else 0.0
        val entlang = kum[bestIdx] + bestT * segLaenge

        val naechster = route.hinweise.firstOrNull { it.befehl != 1 && kum[it.idx] > entlang + 3 }
        val bisHinweis = naechster?.let { kum[it.idx] - entlang } ?: 0.0
        val abschnitt = route.abschnitte.firstOrNull { bestIdx >= it.vonIdx && bestIdx < it.bisIdx }
        val a = punkte[bestIdx]
        val b = punkte[minOf(bestIdx + 1, punkte.lastIndex)]
        val aufRoute = LatLng(a.latitude + (b.latitude - a.latitude) * bestT, a.longitude + (b.longitude - a.longitude) * bestT)

        return Stand(
            entlangM = entlang,
            abweichungM = bestD,
            naechster = naechster,
            bisHinweisM = bisHinweis,
            restM = (gesamtM - entlang).coerceAtLeast(0.0),
            tempolimit = abschnitt?.let { Regeln.tempo(it.tags) },
            aufRoute = aufRoute,
        )
    }

    /** Returns (segment index, fraction 0..1, distance in m) of the nearest route segment. */
    private fun suche(p: LatLng, von: Int, bis: Int): Triple<Int, Double, Double> {
        if (punkte.size < 2) return Triple(0, 0.0, if (punkte.isEmpty()) 0.0 else meter(p, punkte[0]))
        var best = Triple(von, 0.0, Double.MAX_VALUE)
        val kx = cos(Math.toRadians(p.latitude)) * 111_320.0
        val ky = 110_540.0
        for (i in von..bis) {
            val a = punkte[i]
            val b = punkte[i + 1]
            val ax = (a.longitude - p.longitude) * kx
            val ay = (a.latitude - p.latitude) * ky
            val bx = (b.longitude - p.longitude) * kx
            val by = (b.latitude - p.latitude) * ky
            val dx = bx - ax
            val dy = by - ay
            val l2 = dx * dx + dy * dy
            val t = if (l2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / l2).coerceIn(0.0, 1.0)
            val d = hypot(ax + t * dx, ay + t * dy)
            if (d < best.third) best = Triple(i, t, d)
        }
        return best
    }

    companion object {
        fun meter(a: LatLng, b: LatLng): Double {
            val kx = cos(Math.toRadians((a.latitude + b.latitude) / 2)) * 111_320.0
            return hypot((b.longitude - a.longitude) * kx, (b.latitude - a.latitude) * 110_540.0)
        }
    }
}
