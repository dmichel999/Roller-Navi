// thought up by human, coded by ai
package de.rollernavi.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

fun km(meter: Number): String = String.format(Locale.GERMANY, "%.1f km", meter.toDouble() / 1000.0)

fun entfernung(m: Double): String = if (m >= 1000) km(m) else "${(m / 10).roundToInt() * 10} m"

fun dauer(sekunden: Long): String {
    val min = (sekunden / 60).toInt()
    return if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"
}

private val datumFormat = DateTimeFormatter.ofPattern("EE dd.MM.yyyy, HH:mm", Locale.GERMANY)

fun datum(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(datumFormat)
