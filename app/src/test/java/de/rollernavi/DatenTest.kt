// thought up by human, coded by ai
package de.rollernavi

import de.rollernavi.daten.Aktualisierung
import de.rollernavi.daten.Fahrt
import de.rollernavi.daten.FahrtJson
import de.rollernavi.daten.ProfilJson
import de.rollernavi.daten.RollerProfil
import de.rollernavi.daten.Statistik
import de.rollernavi.daten.Trackpunkt
import de.rollernavi.daten.abstandM
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class DatenTest {
    @Test
    fun versionsvergleich() {
        assertEquals(7, Aktualisierung.buildNummer("26.12-Build.007b"))
        assertNull(Aktualisierung.buildNummer("0.2.0"))
        assertTrue(Aktualisierung.istNeuer("26.12-Build.002b", "26.12-Build.001b"))
        assertTrue(Aktualisierung.istNeuer("27.01-Build.010", "26.12-Build.009b"))
        assertFalse(Aktualisierung.istNeuer("26.12-Build.001b", "26.12-Build.001b"))
        assertFalse(Aktualisierung.istNeuer("0.2.0", "26.12-Build.001b"))
    }

    @Test
    fun abstand() {
        // One degree of latitude is about 111 km
        assertEquals(111_195.0, abstandM(48.0, 8.0, 49.0, 8.0), 50.0)
    }

    @Test
    fun profilJsonHinUndZurueck() {
        val liste = listOf(RollerProfil(name = "Roller 45", maxKmh = 45, varianteB = true), RollerProfil(name = "Roller 60", maxKmh = 60))
        assertEquals(liste, ProfilJson.lies(ProfilJson.schreibe(liste)))
        assertTrue(ProfilJson.lies("kaputt").isEmpty())
    }

    @Test
    fun fahrtJsonHinUndZurueck() {
        val f = Fahrt(1_000L, 61_000L, 1500.0, 52.5f, "Roller 60", null, 120, listOf(Trackpunkt(48.1, 7.9, 1_000L, 30f)))
        val zurueck = FahrtJson.einzeln(FahrtJson.objekt(f, mitPunkten = true), mitPunkten = true)
        assertEquals(f, zurueck)
        assertEquals(90.0, f.schnittKmh, 0.01)
    }

    @Test
    fun statistikNachZeitraum() {
        val zone = ZoneOffset.UTC
        val heute = LocalDate.of(2026, 12, 9) // Wednesday
        val montag = LocalDate.of(2026, 12, 7).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(montag, Statistik.beginn(Statistik.Zeitraum.WOCHE, heute, zone))
        val fahrten = listOf(
            Fahrt(montag + 3_600_000, montag + 7_200_000, 10_000.0, 55f, "A", null),
            Fahrt(montag - 86_400_000, montag - 82_800_000, 5_000.0, 40f, "B", null),
        )
        val woche = Statistik.summe(fahrten, montag)
        assertEquals(1, woche.fahrten)
        assertEquals(10_000.0, woche.meter, 0.1)
        assertEquals(2, Statistik.summe(fahrten, 0L).fahrten)
        assertEquals(1, Statistik.summe(fahrten, 0L, profil = "B").fahrten)
        assertEquals(listOf(5.0, 10.0), Statistik.kmProWoche(fahrten, 2, heute, zone))
    }
}
