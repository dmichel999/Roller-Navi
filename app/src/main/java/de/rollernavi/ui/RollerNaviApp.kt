package de.rollernavi.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import de.rollernavi.karte.KartenAnsicht
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun RollerNaviTheme(inhalt: @Composable () -> Unit) {
    val farben = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = farben, content = inhalt)
}

private fun km(meter: Int) = String.format(Locale.GERMANY, "%.1f km", meter / 1000.0)

@Composable
fun RollerNaviApp(vm: HauptViewModel = viewModel()) {
    val dunkel = isSystemInDarkTheme()

    // Bildschirm während des Downloads anlassen, damit Android ihn nicht unterbricht
    val ansicht = LocalView.current
    val laedt = vm.downloadFortschritt != null
    DisposableEffect(laedt) {
        ansicht.keepScreenOn = laedt
        onDispose { ansicht.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize()) {
        KartenAnsicht(
            modifier = Modifier.fillMaxSize(),
            start = vm.start,
            ziel = vm.ziel,
            route = vm.route,
            dunkel = dunkel,
            onLangTipp = vm::langTipp,
        )

        Card(
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(12.dp)
                .fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Nur Straßen bis ${vm.maxKmh} km/h", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = vm.maxKmh.toFloat(),
                    onValueChange = { vm.maxKmh = it.roundToInt() },
                    valueRange = 30f..100f,
                    steps = 6,
                )
                Text(vm.status, style = MaterialTheme.typography.bodyMedium)
                if (vm.rechnet) LinearProgressIndicator(Modifier.fillMaxWidth())
                vm.downloadFortschritt?.let { p -> LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth()) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = vm::berechne, enabled = vm.start != null && vm.ziel != null && !vm.rechnet) {
                        Text("Neu berechnen")
                    }
                    OutlinedButton(onClick = vm::zuruecksetzen) { Text("Zurücksetzen") }
                }
            }
        }

        vm.route?.let { r ->
            Card(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "${km(r.laengeM)} · ca. ${r.fahrzeitMin(vm.maxKmh)} min",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (r.ausnahme) {
                        val meter = r.verstoesse.values.sum()
                        Text(
                            "Enthält $meter m Ausnahme-Abschnitte (orange)",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }

    vm.ausnahmeVorschlag?.let { r ->
        AlertDialog(
            onDismissRequest = vm::ausnahmeAblehnen,
            title = { Text("Keine Route ohne Regelverstoß") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Es gibt nur eine Route, die diese Abschnitte nutzt:")
                    r.verstoesse.forEach { (grund, meter) -> Text("• $grund: $meter m") }
                    Text("Gesamtstrecke: ${km(r.laengeM)}")
                }
            },
            confirmButton = { TextButton(onClick = vm::ausnahmeAnnehmen) { Text("Trotzdem fahren") } },
            dismissButton = { TextButton(onClick = vm::ausnahmeAblehnen) { Text("Abbrechen") } },
        )
    }

    if (vm.fehlendeKacheln.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = vm::kachelnAbbrechen,
            title = { Text("Kartendaten herunterladen?") },
            text = {
                Text(
                    "Für diese Strecke fehlen Kartendaten fürs Routing: " +
                        vm.fehlendeKacheln.joinToString() +
                        ". Je Datei ca. 100–250 MB, WLAN empfohlen. Bitte die App während des Downloads " +
                        "geöffnet lassen. Danach rechnet die App offline."
                )
            },
            confirmButton = { TextButton(onClick = vm::kachelnLaden) { Text("Herunterladen") } },
            dismissButton = { TextButton(onClick = vm::kachelnAbbrechen) { Text("Abbrechen") } },
        )
    }
}
