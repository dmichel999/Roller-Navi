// thought up by human, coded by ai
package de.rollernavi.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import de.rollernavi.daten.Aktualisierung
import de.rollernavi.daten.Fahrt
import kotlin.math.roundToInt

@Composable
fun BoxScope.PlanungsAnsicht(vm: HauptViewModel) {
    Column(
        Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(12.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Suchfeld(vm)
        Hinweise(vm)
        if (vm.suchText.isEmpty() && vm.route == null && vm.treffer.isEmpty() && vm.favoriten.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                vm.favoriten.forEach { f ->
                    FilledTonalButton(onClick = { vm.favoritGewaehlt(f) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Icon(Icons.Filled.Star, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(f.name)
                    }
                }
            }
        }
        StatusKarte(vm)
    }

    val unten = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(12.dp)
        .fillMaxWidth()
    val fahrt = vm.angezeigteFahrt
    val tank = vm.gewaehlteTankstelle
    when {
        fahrt != null -> FahrtKarte(vm, fahrt, unten)
        tank != null -> Card(unten) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tankstelle: ${tank.name}", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = vm::tankstelleAlsZwischenziel) { Text("Als Zwischenziel") }
                    OutlinedButton(onClick = vm::tankstelleSchliessen) { Text("Schließen") }
                }
            }
        }
        vm.route != null -> RoutenKarte(vm, unten)
    }
}

@Composable
private fun Suchfeld(vm: HauptViewModel) {
    val fokus = LocalFocusManager.current
    var menuOffen by remember { mutableStateOf(false) }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = vm.suchText,
                onValueChange = vm::suchTextGeaendert,
                modifier = Modifier.weight(1f),
                placeholder = { Text(if (vm.ziel != null) "Weiteres Ziel suchen" else "Wohin? Adresse suchen") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (vm.suchText.isNotEmpty()) {
                        IconButton(onClick = { vm.routeVerwerfen() }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Suche und Route löschen")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    vm.treffer.firstOrNull()?.let { vm.trefferGewaehlt(it) }
                    fokus.clearFocus()
                }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            Box {
                IconButton(onClick = { menuOffen = true }) {
                    Icon(Icons.Filled.Menu, contentDescription = "Menü")
                }
                DropdownMenu(expanded = menuOffen, onDismissRequest = { menuOffen = false }) {
                    DropdownMenuItem(
                        text = { Text("Profil und Fahrten") },
                        onClick = { menuOffen = false; vm.seite = Seite.PROFIL },
                    )
                    DropdownMenuItem(
                        text = { Text("Einstellungen") },
                        onClick = { menuOffen = false; vm.seite = Seite.EINSTELLUNGEN },
                    )
                    DropdownMenuItem(
                        text = { Text(if (vm.freieAufzeichnung) "Aufzeichnung beenden" else "Fahrt aufzeichnen (ohne Ziel)") },
                        onClick = { menuOffen = false; vm.aufzeichnungUmschalten() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (vm.regenradarAn) "Regenradar ausblenden" else "Regenradar zeigen") },
                        onClick = { menuOffen = false; vm.setzeRegenradar(!vm.regenradarAn) },
                    )
                    if (vm.ziel != null) {
                        DropdownMenuItem(
                            text = { Text("Route löschen") },
                            onClick = { menuOffen = false; vm.routeVerwerfen() },
                        )
                    }
                }
            }
        }
        if (vm.treffer.isNotEmpty()) {
            HorizontalDivider()
            vm.treffer.forEach { t ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            vm.trefferGewaehlt(t)
                            fokus.clearFocus()
                        }
                        .padding(start = 16.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.titel, style = MaterialTheme.typography.bodyLarge)
                        if (t.details.isNotBlank()) {
                            Text(t.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (vm.ziel != null) {
                        IconButton(onClick = { vm.trefferAlsZwischenziel(t); fokus.clearFocus() }) {
                            Icon(Icons.Filled.Add, contentDescription = "Als Zwischenziel")
                        }
                    }
                }
            }
        }
    }
}

/** Device notices: no GPS, no internet, recording, app update. */
@Composable
private fun Hinweise(vm: HauptViewModel) {
    val links = LocalUriHandler.current
    if (vm.gpsAus) HinweisZeile("GPS ist ausgeschaltet. Für Standort und Navigation bitte einschalten.")
    if (vm.offline) HinweisZeile("Kein Internet. Suche, Tankstellen und Regenradar gehen gerade nicht; Routing läuft offline.")
    if (vm.freieAufzeichnung) HinweisZeile("● Fahrt wird aufgezeichnet", warnung = false)
    vm.updateVersion?.let { v ->
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Neue Version $v verfügbar", modifier = Modifier.weight(1f))
                TextButton(onClick = { links.openUri(Aktualisierung.SEITE) }) { Text("Laden") }
            }
        }
    }
}

@Composable
private fun HinweisZeile(text: String, warnung: Boolean = true) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (warnung) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
            contentColor = if (warnung) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        )
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (warnung) {
                Icon(Icons.Filled.Warning, contentDescription = null)
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun StatusKarte(vm: HauptViewModel) {
    val meldung = vm.status
    if (meldung != null || vm.rechnet || vm.downloadFortschritt != null) {
        Card {
            Row(Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    meldung?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    if (vm.rechnet) LinearProgressIndicator(Modifier.fillMaxWidth())
                    vm.downloadFortschritt?.let { p -> LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth()) }
                }
                if (!vm.rechnet && vm.downloadFortschritt == null) {
                    IconButton(onClick = vm::statusSchliessen) { Icon(Icons.Filled.Close, contentDescription = "Meldung schließen") }
                }
            }
        }
    } else if (vm.route == null && vm.treffer.isEmpty() && vm.angezeigteFahrt == null) {
        Text(
            "Tipp: Ziel suchen oder lange auf die Karte tippen.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun RoutenKarte(vm: HauptViewModel, modifier: Modifier) {
    val r = vm.route ?: return
    var merken by remember { mutableStateOf(false) }
    Card(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(vm.zielName ?: "Ziel", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { merken = true }) { Icon(Icons.Filled.Star, contentDescription = "Ziel als Favorit merken") }
            }
            if (vm.zwischenziele.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Über: " + vm.zwischenziele.joinToString { it.name },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = vm::zwischenzieleLoeschen) { Text("Entfernen") }
                }
            }
            Text(
                "${km(r.laengeM)} · ca. ${r.fahrzeitMin(vm.maxKmh)} min · ${vm.profil.name}, max. ${vm.maxKmh} km/h",
                style = MaterialTheme.typography.bodyLarge,
            )
            if (r.ausnahme) {
                Text("Enthält ${r.verstoesse.values.sum()} m Ausnahme-Abschnitte (orange)", color = MaterialTheme.colorScheme.error)
            }
            vm.regenHinweis?.let { Text("☂ $it", color = MaterialTheme.colorScheme.error) }
            if (vm.tankstellen.isNotEmpty()) {
                Text("⛽ ${vm.tankstellen.size} Tankstellen an der Route (auf einen Punkt tippen)", style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = vm::navigationStarten, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Navigation starten")
                }
                OutlinedButton(onClick = vm::routeVerwerfen) { Text("Abbrechen") }
            }
        }
    }

    if (merken) {
        var name by remember { mutableStateOf(vm.zielName ?: "") }
        AlertDialog(
            onDismissRequest = { merken = false },
            title = { Text("Ziel als Favorit merken") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("Name, z. B. Zuhause") }, singleLine = true)
            },
            confirmButton = { TextButton(onClick = { vm.favoritSpeichern(name); merken = false }) { Text("Speichern") } },
            dismissButton = { TextButton(onClick = { merken = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun FahrtKarte(vm: HauptViewModel, f: Fahrt, modifier: Modifier) {
    val gpx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gpx+xml")) { uri ->
        uri?.let(vm::gpxExportieren)
    }
    var loeschen by remember { mutableStateOf(false) }
    Card(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(datum(f.id), style = MaterialTheme.typography.titleMedium)
            Text(f.ziel ?: "Fahrt ohne Ziel", style = MaterialTheme.typography.bodyMedium)
            Text(
                "${km(f.meter)} · ${dauer(f.dauerSek)} · Ø ${f.schnittKmh.roundToInt()} km/h · max. ${f.maxKmh.roundToInt()} km/h",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text("Profil: ${f.profil}", style = MaterialTheme.typography.bodySmall)
            if (f.ausnahmeM > 0) Text("Davon ca. ${f.ausnahmeM} m auf Ausnahme-Abschnitten", color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { gpx.launch("Fahrt-${f.id}.gpx") }) { Text("GPX") }
                OutlinedButton(onClick = { loeschen = true }) { Text("Löschen") }
                Spacer(Modifier.weight(1f))
                Button(onClick = vm::fahrtSchliessen) { Text("Schließen") }
            }
        }
    }
    if (loeschen) {
        AlertDialog(
            onDismissRequest = { loeschen = false },
            title = { Text("Fahrt löschen?") },
            text = { Text("Die Fahrt vom ${datum(f.id)} wird endgültig gelöscht.") },
            confirmButton = { TextButton(onClick = { loeschen = false; vm.fahrtLoeschen(f.id) }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { loeschen = false }) { Text("Abbrechen") } },
        )
    }
}
