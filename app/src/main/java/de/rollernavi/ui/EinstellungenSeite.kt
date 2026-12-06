// thought up by human, coded by ai
package de.rollernavi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.rollernavi.BuildConfig
import de.rollernavi.daten.RollerFarben
import de.rollernavi.daten.RollerProfil
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EinstellungenSeite(vm: HauptViewModel) {
    var bearbeiten by remember { mutableStateOf<RollerProfil?>(null) }
    LaunchedEffect(Unit) { vm.kartendatenLesen() }
    val listenfarben = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)

    Vollseite("Einstellungen", vm::seiteSchliessen) {
        // --- Scooter profiles (P2) and routing rules (chapter 4) ---
        item { Abschnittstitel("Rollerprofil") }
        items(vm.profile, key = { it.id }) { p ->
            ListItem(
                headlineContent = { Text(p.name) },
                supportingContent = { Text("bis ${p.maxKmh} km/h") },
                leadingContent = {
                    Row {
                        RadioButton(selected = p.id == vm.aktivesProfilId, onClick = null)
                        Spacer(Modifier.size(8.dp))
                        Box(Modifier.size(24.dp).background(Color(p.farbe), CircleShape))
                    }
                },
                trailingContent = {
                    IconButton(onClick = { bearbeiten = p }) { Icon(Icons.Filled.Edit, contentDescription = "Profil ${p.name} bearbeiten") }
                },
                modifier = Modifier.selectable(
                    selected = p.id == vm.aktivesProfilId,
                    role = Role.RadioButton,
                    onClick = { vm.profilAktivieren(p.id) },
                ),
                colors = listenfarben,
            )
        }
        item {
            FilledTonalButton(
                onClick = { bearbeiten = RollerProfil(name = "", maxKmh = 45) },
                modifier = Modifier.padding(horizontal = 16.dp),
            ) { Text("Profil hinzufügen") }
        }
        item {
            val p = vm.profil
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Nur Straßen bis ${p.maxKmh} km/h", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = p.maxKmh.toFloat(),
                    onValueChange = { vm.setzeMaxKmh(it.roundToInt()) },
                    valueRange = 30f..100f,
                    steps = 6,
                )
            }
            Schalter(
                "Variante B",
                p.varianteB,
                "Straßenart und ausgeschilderte Limits statt streng nach km/h. Große Straßen ohne Schild bleiben gesperrt.",
            ) { vm.profilSpeichern(p.copy(varianteB = it)) }
            Schalter("Unbefestigte Wege meiden", p.unbefestigtMeiden) { vm.profilSpeichern(p.copy(unbefestigtMeiden = it)) }
            Schalter("Ruhige Strecken bevorzugen", p.ruhigBevorzugen, "Etwas längere Wege über Nebenstraßen.") {
                vm.profilSpeichern(p.copy(ruhigBevorzugen = it))
            }
        }

        // --- Appearance (D1, D2) ---
        item {
            Abschnittstitel("Darstellung")
            listOf("auto" to "Wie das System", "hell" to "Hell", "dunkel" to "Dunkel").forEach { (wert, text) ->
                Auswahl(text, vm.design == wert) { vm.setzeDesign(wert) }
            }
            if (dynamischeFarbenMoeglich) {
                Schalter("Farben vom Hintergrundbild", vm.dynamischeFarben, "Material You: Die App übernimmt die Farben deines Handys.") {
                    vm.setzeDynamischeFarben(it)
                }
            }
            Text(
                "Positionssymbol",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp),
            )
            Auswahl("Pfeil im Kreis", vm.positionsSymbol == "pfeil") { vm.setzePositionsSymbol("pfeil") }
            Auswahl("Roller von oben", vm.positionsSymbol == "roller", "Dreht sich mit der Fahrtrichtung.") { vm.setzePositionsSymbol("roller") }
        }

        // --- Voice (N3, N9) ---
        item {
            Abschnittstitel("Ansagen")
            Schalter("Sprachansagen", vm.ansagen) { vm.setzeAnsagen(it) }
            Schalter("Nur wichtige Ansagen", vm.nurWichtige, "Nur kurz vor dem Abbiegen, bei Neuberechnung und am Ziel.") {
                vm.setzeNurWichtige(it)
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Lautstärke ${(vm.lautstaerke * 100).roundToInt()} %", style = MaterialTheme.typography.bodyLarge)
                Slider(value = vm.lautstaerke, onValueChange = vm::setzeLautstaerke, valueRange = 0.2f..1f)
                OutlinedButton(onClick = vm::ansageTesten) { Text("Ansage testen") }
            }
        }

        // --- Map (R7, R8, N10) ---
        item {
            Abschnittstitel("Karte und Navigation")
            Schalter("Tankstellen an der Route", vm.tankstellenAn) { vm.setzeTankstellen(it) }
            Schalter("Regenradar", vm.regenradarAn, "Aktuelles Radarbild als Kartenebene.") { vm.setzeRegenradar(it) }
            Schalter("Bildschirm während der Navigation anlassen", vm.bildschirmAn) { vm.setzeBildschirmAn(it) }
        }

        // --- Offline routing data ---
        item {
            Abschnittstitel("Kartendaten fürs Routing")
            Text(
                "Werden einmal geladen und bleiben gespeichert, auch bei Updates. Nur beim Deinstallieren löscht Android sie.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (vm.kartendaten.isEmpty()) {
                ListItem(headlineContent = { Text("Noch keine Kartendaten geladen") }, colors = listenfarben)
            }
        }
        items(vm.kartendaten, key = { it.name }) { k ->
            ListItem(
                headlineContent = { Text(k.name.removeSuffix(".rd5")) },
                supportingContent = {
                    Text("${String.format(Locale.GERMANY, "%.0f MB", k.bytes / 1_000_000.0)} · Stand ${datum(k.stand)}")
                },
                trailingContent = {
                    Row {
                        IconButton(onClick = { vm.kachelAktualisieren(k.name) }, enabled = vm.downloadFortschritt == null) {
                            Icon(Icons.Filled.Refresh, contentDescription = "${k.name} aktualisieren")
                        }
                        IconButton(onClick = { vm.kachelLoeschen(k.name) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "${k.name} löschen")
                        }
                    }
                },
                colors = listenfarben,
            )
        }
        item {
            vm.downloadFortschritt?.let { p ->
                Text(
                    "Wird geladen: ${(p * 100).roundToInt()} %",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // --- Favourites (R5) ---
        item {
            Abschnittstitel("Favoriten")
            if (vm.favoriten.isEmpty()) {
                ListItem(
                    headlineContent = { Text("Noch keine Favoriten") },
                    supportingContent = { Text("Ziel planen und auf den Stern tippen.") },
                    colors = listenfarben,
                )
            }
        }
        items(vm.favoriten, key = { it.name }) { f ->
            ListItem(
                headlineContent = { Text(f.name) },
                leadingContent = { Icon(Icons.Filled.Star, contentDescription = null) },
                trailingContent = {
                    IconButton(onClick = { vm.favoritLoeschen(f) }) { Icon(Icons.Filled.Delete, contentDescription = "Favorit ${f.name} löschen") }
                },
                colors = listenfarben,
            )
        }

        item {
            HorizontalDivider(Modifier.padding(top = 24.dp))
            Text(
                "Roller-Navi ${BuildConfig.VERSION_NAME} · thought up by human, coded by ai",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
            Text(
                "Karten © OpenStreetMap-Mitwirkende, OpenFreeMap · Routing BRouter · Radar RainViewer · Wetter DWD/Bright Sky",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(32.dp))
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
                    label = { Text("Name") },
                    placeholder = { Text("Roller 45") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Bis $kmh km/h")
                Slider(value = kmh.toFloat(), onValueChange = { kmh = it.roundToInt() }, valueRange = 30f..100f, steps = 6)
                Text("Farbe des Positionssymbols")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RollerFarben.liste.forEach { f ->
                        Box(
                            Modifier
                                .size(40.dp)
                                .background(Color(f), CircleShape)
                                .border(
                                    BorderStroke(if (f == farbe) 4.dp else 0.dp, MaterialTheme.colorScheme.onSurface),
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
