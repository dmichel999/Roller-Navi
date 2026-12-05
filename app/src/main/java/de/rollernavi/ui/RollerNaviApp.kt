package de.rollernavi.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import de.rollernavi.karte.KartenAnsicht
import de.rollernavi.navigation.Navigator
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun RollerNaviTheme(inhalt: @Composable () -> Unit) {
    val farben = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = farben, content = inhalt)
}

private fun km(meter: Number) = String.format(Locale.GERMANY, "%.1f km", meter.toDouble() / 1000.0)

private fun entfernung(m: Double): String =
    if (m >= 1000) km(m) else "${(m / 10).roundToInt() * 10} m"

@Composable
fun RollerNaviApp(vm: HauptViewModel = viewModel()) {
    val dunkel = isSystemInDarkTheme()

    // Standortzugriff einmal beim Start anfragen
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { ergebnis ->
        if (ergebnis.values.any { it }) vm.standortErlaubt()
    }
    LaunchedEffect(Unit) {
        erlaubnis.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    // Bildschirm während Download und Navigation anlassen
    val ansicht = LocalView.current
    val wach = vm.downloadFortschritt != null || vm.navigiert
    DisposableEffect(wach) {
        ansicht.keepScreenOn = wach
        onDispose { ansicht.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize()) {
        KartenAnsicht(
            modifier = Modifier.fillMaxSize(),
            start = vm.manuellerStart,
            ziel = vm.ziel,
            route = vm.route,
            position = if (vm.navigiert) vm.navStand?.aufRoute ?: vm.position else vm.position,
            peilung = vm.peilung,
            folgen = vm.navigiert,
            dunkel = dunkel,
            onLangTipp = vm::langTipp,
        )

        if (vm.navigiert) {
            NavigationsAnsicht(vm)
        } else {
            PlanungsAnsicht(vm)
        }
    }

    if (vm.einstellungenOffen) EinstellungenDialog(vm)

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
                        ". Je Datei ca. 100–250 MB, WLAN empfohlen. Bitte die App währenddessen geöffnet lassen. " +
                        "Danach rechnet die App offline."
                )
            },
            confirmButton = { TextButton(onClick = vm::kachelnLaden) { Text("Herunterladen") } },
            dismissButton = { TextButton(onClick = vm::kachelnAbbrechen) { Text("Abbrechen") } },
        )
    }
}

// ------------------------------------------------------------------ Planung

@Composable
private fun androidx.compose.foundation.layout.BoxScope.PlanungsAnsicht(vm: HauptViewModel) {
    val fokus = LocalFocusManager.current
    var menuOffen by remember { mutableStateOf(false) }

    Column(
        Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(12.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = vm.suchText,
                    onValueChange = vm::suchTextGeaendert,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Wohin? Adresse suchen") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (vm.suchText.isNotEmpty()) {
                            IconButton(onClick = { vm.routeVerwerfen() }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Suche löschen")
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
                            text = { Text("Einstellungen") },
                            onClick = { menuOffen = false; vm.einstellungenOffen = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Route löschen") },
                            onClick = { menuOffen = false; vm.routeVerwerfen() },
                        )
                    }
                }
            }
            if (vm.treffer.isNotEmpty()) {
                HorizontalDivider()
                vm.treffer.forEach { t ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.trefferGewaehlt(t)
                                fokus.clearFocus()
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(t.titel, style = MaterialTheme.typography.bodyLarge)
                        if (t.details.isNotBlank()) {
                            Text(t.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        val meldung = vm.status
        if (meldung != null || vm.rechnet || vm.downloadFortschritt != null) {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    meldung?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    if (vm.rechnet) LinearProgressIndicator(Modifier.fillMaxWidth())
                    vm.downloadFortschritt?.let { p -> LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth()) }
                }
            }
        } else if (vm.route == null && vm.treffer.isEmpty()) {
            Text(
                "Tipp: Ziel suchen oder lange auf die Karte tippen.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 8.dp),
            )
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
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                vm.zielName?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                Text(
                    "${km(r.laengeM)} · ca. ${r.fahrzeitMin(vm.maxKmh)} min · max. ${vm.maxKmh} km/h",
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (r.ausnahme) {
                    Text(
                        "Enthält ${r.verstoesse.values.sum()} m Ausnahme-Abschnitte (orange)",
                        color = MaterialTheme.colorScheme.error,
                    )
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
    }
}

// ------------------------------------------------------------------ Navigation

@Composable
private fun androidx.compose.foundation.layout.BoxScope.NavigationsAnsicht(vm: HauptViewModel) {
    val stand: Navigator.Stand? = vm.navStand

    Card(
        Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(12.dp)
            .fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            val h = stand?.naechster
            Text(h?.symbol ?: "↑", fontSize = 44.sp, modifier = Modifier.width(64.dp))
            Column {
                Text(
                    if (stand != null && h != null) entfernung(stand.bisHinweisM) else "Standort wird gesucht …",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                h?.let { Text(it.text.replaceFirstChar { c -> c.uppercase() }, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }

    Card(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(12.dp)
            .fillMaxWidth()
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Tempolimit(stand?.tempolimit)
            Column(Modifier.weight(1f)) {
                if (stand != null) {
                    val route = vm.route
                    val restSek = if (route != null && route.laengeM > 0)
                        route.fahrzeitMin(vm.maxKmh) * 60.0 * stand.restM / route.laengeM else 0.0
                    val ankunft = LocalTime.now().plusSeconds(restSek.toLong()).format(DateTimeFormatter.ofPattern("HH:mm"))
                    Text("Ankunft $ankunft", style = MaterialTheme.typography.titleMedium)
                    Text("${km(stand.restM)} · ${(restSek / 60).roundToInt()} min", style = MaterialTheme.typography.bodyMedium)
                }
            }
            OutlinedButton(onClick = vm::navigationBeenden) { Text("Beenden") }
        }
    }
}

@Composable
private fun Tempolimit(kmh: Int?) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        border = BorderStroke(5.dp, Color(0xFFD32F2F)),
        modifier = Modifier.size(56.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(kmh?.toString() ?: "–", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
    }
}

// ------------------------------------------------------------------ Einstellungen

@Composable
private fun EinstellungenDialog(vm: HauptViewModel) {
    AlertDialog(
        onDismissRequest = vm::einstellungenSchliessen,
        title = { Text("Einstellungen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Nur Straßen bis ${vm.maxKmh} km/h", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = vm.maxKmh.toFloat(),
                    onValueChange = { vm.setzeMaxKmh(it.roundToInt()) },
                    valueRange = 30f..100f,
                    steps = 6,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sprachansagen", modifier = Modifier.weight(1f))
                    Switch(checked = vm.ansagen, onCheckedChange = vm::setzeAnsagen)
                }
            }
        },
        confirmButton = { TextButton(onClick = vm::einstellungenSchliessen) { Text("Fertig") } },
    )
}
