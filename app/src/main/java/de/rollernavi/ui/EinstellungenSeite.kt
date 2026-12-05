// thought up by human, coded by ai
package de.rollernavi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.unit.dp
import de.rollernavi.BuildConfig
import de.rollernavi.daten.RollerFarben
import de.rollernavi.daten.RollerProfil
import kotlin.math.roundToInt

@Composable
fun EinstellungenSeite(vm: HauptViewModel) {
    var bearbeiten by remember { mutableStateOf<RollerProfil?>(null) }

    Vollseite("Einstellungen", vm::seiteSchliessen) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
        ) {
            // --- Scooter profiles (P2) and routing rules (chapter 4) ---
            Abschnittstitel("Rollerprofil")
            vm.profile.forEach { p ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = p.id == vm.aktivesProfilId, onClick = { vm.profilAktivieren(p.id) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = p.id == vm.aktivesProfilId, onClick = { vm.profilAktivieren(p.id) })
                    Box(Modifier.size(18.dp).background(Color(p.farbe), CircleShape))
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.bodyLarge)
                        Text("bis ${p.maxKmh} km/h", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { bearbeiten = p }) { Icon(Icons.Filled.Edit, contentDescription = "Profil ${p.name} bearbeiten") }
                }
            }
            OutlinedButton(onClick = { bearbeiten = RollerProfil(name = "", maxKmh = 45) }) { Text("Profil hinzufügen") }

            val p = vm.profil
            Text(
                "Nur Straßen bis ${p.maxKmh} km/h",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 12.dp),
            )
            Slider(
                value = p.maxKmh.toFloat(),
                onValueChange = { vm.setzeMaxKmh(it.roundToInt()) },
                valueRange = 30f..100f,
                steps = 6,
            )
            Schalter(
                "Variante B",
                p.varianteB,
                "Straßenart und ausgeschilderte Limits statt streng nach km/h. Große Straßen ohne Schild bleiben gesperrt.",
            ) { vm.profilSpeichern(p.copy(varianteB = it)) }
            Schalter("Unbefestigte Wege meiden", p.unbefestigtMeiden) { vm.profilSpeichern(p.copy(unbefestigtMeiden = it)) }
            Schalter("Ruhige Strecken bevorzugen", p.ruhigBevorzugen, "Etwas längere Wege über Nebenstraßen.") {
                vm.profilSpeichern(p.copy(ruhigBevorzugen = it))
            }

            // --- Appearance (D1) ---
            Abschnittstitel("Darstellung")
            listOf("auto" to "Automatisch (wie das Handy)", "hell" to "Hell", "dunkel" to "Dunkel").forEach { (wert, text) ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = vm.design == wert, onClick = { vm.setzeDesign(wert) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = vm.design == wert, onClick = { vm.setzeDesign(wert) })
                    Text(text)
                }
            }

            // --- Voice (N3, N9) ---
            Abschnittstitel("Ansagen")
            Schalter("Sprachansagen", vm.ansagen) { vm.setzeAnsagen(it) }
            Schalter("Nur wichtige Ansagen", vm.nurWichtige, "Nur kurz vor dem Abbiegen, bei Neuberechnung und am Ziel.") {
                vm.setzeNurWichtige(it)
            }
            Text("Lautstärke ${(vm.lautstaerke * 100).roundToInt()} %", style = MaterialTheme.typography.bodyLarge)
            Slider(value = vm.lautstaerke, onValueChange = vm::setzeLautstaerke, valueRange = 0.2f..1f)
            OutlinedButton(onClick = vm::ansageTesten) { Text("Ansage testen") }

            // --- Map (R7, R8, N10) ---
            Abschnittstitel("Karte und Navigation")
            Schalter("Tankstellen an der Route", vm.tankstellenAn) { vm.setzeTankstellen(it) }
            Schalter("Regenradar", vm.regenradarAn, "Aktuelles Radarbild als Kartenebene.") { vm.setzeRegenradar(it) }
            Schalter("Bildschirm während der Navigation anlassen", vm.bildschirmAn) { vm.setzeBildschirmAn(it) }

            // --- Favourites (R5) ---
            Abschnittstitel("Favoriten")
            if (vm.favoriten.isEmpty()) {
                Text(
                    "Noch keine Favoriten. Ziel planen und auf den Stern tippen.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            vm.favoriten.forEach { f ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(f.name, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.favoritLoeschen(f) }) { Icon(Icons.Filled.Delete, contentDescription = "Favorit ${f.name} löschen") }
                }
            }

            HorizontalDivider(Modifier.padding(top = 24.dp))
            Text(
                "Roller-Navi ${BuildConfig.VERSION_NAME} · thought up by human, coded by ai",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            Text(
                "Karten © OpenStreetMap-Mitwirkende, OpenFreeMap · Routing BRouter · Radar RainViewer · Wetter DWD/Bright Sky",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    bearbeiten?.let { p ->
        ProfilDialog(
            profil = p,
            loeschbar = vm.profile.size > 1 && vm.profile.any { it.id == p.id },
            speichern = { vm.profilSpeichern(it); bearbeiten = null },
            loeschen = { vm.profilLoeschen(p.id); bearbeiten = null },
            abbrechen = { bearbeiten = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfilDialog(
    profil: RollerProfil,
    loeschbar: Boolean,
    speichern: (RollerProfil) -> Unit,
    loeschen: () -> Unit,
    abbrechen: () -> Unit,
) {
    var name by remember { mutableStateOf(profil.name) }
    var farbe by remember { mutableStateOf(profil.farbe) }
    var kmh by remember { mutableStateOf(profil.maxKmh) }
    AlertDialog(
        onDismissRequest = abbrechen,
        title = { Text(if (profil.name.isEmpty()) "Neues Rollerprofil" else "Profil bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    label = { Text("Name, z. B. Roller 45") },
                    singleLine = true,
                )
                Text("Bis $kmh km/h")
                Slider(value = kmh.toFloat(), onValueChange = { kmh = it.roundToInt() }, valueRange = 30f..100f, steps = 6)
                Text("Farbe des Roller-Symbols")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RollerFarben.liste.forEach { f ->
                        Box(
                            Modifier
                                .size(36.dp)
                                .background(Color(f), CircleShape)
                                .border(
                                    BorderStroke(if (f == farbe) 4.dp else 1.dp, MaterialTheme.colorScheme.onSurface),
                                    CircleShape,
                                )
                                .clickable { farbe = f }
                        )
                    }
                }
                if (loeschbar) {
                    TextButton(onClick = loeschen) { Text("Profil löschen", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                speichern(profil.copy(name = name.trim().ifBlank { "Roller" }, farbe = farbe, maxKmh = kmh))
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = abbrechen) { Text("Abbrechen") } },
    )
}
