// thought up by human, coded by ai
package de.rollernavi.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import de.rollernavi.R
import de.rollernavi.daten.Fahrt
import de.rollernavi.daten.Statistik
import kotlin.math.roundToInt

/** Profile page: name, statistics, weekly chart, ride list, backup (P1, P3–P8). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilSeite(vm: HauptViewModel) {
    var zeitraum by remember { mutableStateOf(Statistik.Zeitraum.MONAT) }
    var profilFilter by remember { mutableStateOf<String?>(null) }
    var loeschen by remember { mutableStateOf<Fahrt?>(null) }
    val sichern = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(vm::fahrtenSichern)
    }
    val laden = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::fahrtenWiederherstellen)
    }
    val gefiltert = vm.fahrten.filter { profilFilter == null || it.profil == profilFilter }

    Vollseite("Profil und Fahrten", vm::seiteSchliessen) {
        LazyColumn(
            Modifier.padding(horizontal = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(56.dp).background(Color(vm.profil.farbe), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ic_roller_glyph), contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                    Spacer(Modifier.size(12.dp))
                    OutlinedTextField(
                        value = vm.fahrerName,
                        onValueChange = vm::setzeFahrerName,
                        label = { Text("Dein Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Abschnittstitel("Statistik")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Statistik.Zeitraum.entries.forEach { z ->
                        FilterChip(selected = zeitraum == z, onClick = { zeitraum = z }, label = { Text(z.titel) })
                    }
                }
                if (vm.profile.size > 1) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = profilFilter == null, onClick = { profilFilter = null }, label = { Text("Alle Roller") })
                        vm.profile.forEach { p ->
                            FilterChip(selected = profilFilter == p.name, onClick = { profilFilter = p.name }, label = { Text(p.name) })
                        }
                    }
                }
                val s = Statistik.summe(vm.fahrten, Statistik.beginn(zeitraum), profilFilter)
                Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Kennzahl("Fahrten", "${s.fahrten}", Modifier.weight(1f))
                        Kennzahl("Strecke", km(s.meter), Modifier.weight(1f))
                        Kennzahl("Fahrzeit", dauer(s.sekunden), Modifier.weight(1f))
                        Kennzahl("Max.", "${s.maxKmh.roundToInt()} km/h", Modifier.weight(1f))
                    }
                }
                Text("Kilometer pro Woche (letzte 8 Wochen)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                Wochendiagramm(Statistik.kmProWoche(gefiltert, 8))
            }

            item {
                Abschnittstitel("Fahrten")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = vm::aufzeichnungUmschalten) {
                        Text(if (vm.freieAufzeichnung) "Aufzeichnung beenden" else "Fahrt aufzeichnen")
                    }
                }
                Text(
                    "Jede Navigation wird automatisch aufgezeichnet. Fahrten unter 200 m werden nicht gespeichert.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (gefiltert.isEmpty()) Text("Noch keine Fahrten.", modifier = Modifier.padding(top = 8.dp))
            }

            items(gefiltert, key = { it.id }) { f ->
                Card(Modifier.fillMaxWidth().clickable { vm.fahrtAnzeigen(f.id) }) {
                    Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(datum(f.id), style = MaterialTheme.typography.titleSmall)
                            Text(f.ziel ?: "Fahrt ohne Ziel", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${km(f.meter)} · ${dauer(f.dauerSek)} · Ø ${f.schnittKmh.roundToInt()} km/h · ${f.profil}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        IconButton(onClick = { loeschen = f }) { Icon(Icons.Filled.Delete, contentDescription = "Fahrt löschen") }
                    }
                }
            }

            item {
                Abschnittstitel("Sicherung")
                Text(
                    "Alle Fahrten als Datei sichern, z. B. vor einem Handywechsel, und später wiederherstellen.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { sichern.launch("RollerNavi-Fahrten.json") }) { Text("Sichern") }
                    OutlinedButton(onClick = { laden.launch(arrayOf("application/json", "application/octet-stream", "*/*")) }) {
                        Text("Wiederherstellen")
                    }
                }
                vm.status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    loeschen?.let { f ->
        AlertDialog(
            onDismissRequest = { loeschen = null },
            title = { Text("Fahrt löschen?") },
            text = { Text("Die Fahrt vom ${datum(f.id)} (${km(f.meter)}) wird endgültig gelöscht.") },
            confirmButton = { TextButton(onClick = { vm.fahrtLoeschen(f.id); loeschen = null }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { loeschen = null }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun Kennzahl(titel: String, wert: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(wert, style = MaterialTheme.typography.titleMedium)
        Text(titel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Simple bar chart, oldest week left, current week right. */
@Composable
private fun Wochendiagramm(werte: List<Double>) {
    val max = (werte.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    Row(
        Modifier.fillMaxWidth().height(110.dp).padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        werte.forEachIndexed { i, w ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text(if (w >= 0.05) "%.0f".format(w) else "", style = MaterialTheme.typography.labelSmall)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((70 * (w / max)).dp.coerceAtLeast(2.dp))
                        .background(
                            if (i == werte.lastIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                        )
                )
                Text(if (i == werte.lastIndex) "jetzt" else "-${werte.lastIndex - i}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
