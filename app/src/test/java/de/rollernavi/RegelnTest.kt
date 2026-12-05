// thought up by human, coded by ai
package de.rollernavi

import de.rollernavi.routing.Hinweis
import de.rollernavi.routing.Regeln
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Display rules must match the routing profile (chapter 4 of the specification). */
class RegelnTest {
    @Test
    fun tempoAusSchildUndZone() {
        assertEquals(30, Regeln.tempo(mapOf("maxspeed" to "30")))
        assertEquals(50, Regeln.tempo(mapOf("maxspeed" to "DE:urban")))
        assertEquals(100, Regeln.tempo(mapOf("maxspeed" to "DE:rural")))
        assertEquals(20, Regeln.tempo(mapOf("zone:maxspeed" to "DE:20")))
        assertEquals(70, Regeln.tempo(mapOf("maxspeed" to "100", "maxspeed:forward" to "70")))
        assertNull(Regeln.tempo(mapOf("highway" to "residential")))
    }

    @Test
    fun verstoesse() {
        assertEquals("Tempo 70 km/h", Regeln.verstoss(mapOf("highway" to "tertiary", "maxspeed" to "70"), 60))
        assertNull(Regeln.verstoss(mapOf("highway" to "tertiary", "maxspeed" to "50"), 60))
        assertEquals("Große Straße ohne Tempoangabe", Regeln.verstoss(mapOf("highway" to "primary"), 60))
        assertEquals("Anliegerstraße", Regeln.verstoss(mapOf("highway" to "residential", "motor_vehicle" to "destination"), 60))
        assertNull(Regeln.verstoss(mapOf("highway" to "residential", "motor_vehicle" to "destination", "moped" to "yes"), 60))
    }

    @Test
    fun hinweisTexte() {
        assertEquals("links abbiegen", Hinweis(0, 2, 0).text)
        assertEquals("im Kreisverkehr die 2. Ausfahrt nehmen", Hinweis(0, 13, 2).text)
        assertEquals("Ziel erreicht", Hinweis(0, 100, 0).text)
    }
}
