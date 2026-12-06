// thought up by human, coded by ai
package de.rollernavi.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import de.rollernavi.karte.KartenAnsicht
import org.maplibre.android.geometry.LatLng

/** Root composable: map plus planning/navigation overlays, pages and dialogs. */
@Composable
fun RollerNaviApp(vm: HauptViewModel = viewModel()) {
    val dunkel = when (vm.design) {
        "hell" -> false
        "dunkel" -> true
        else -> isSystemInDarkTheme()
    }

    RollerNaviTheme(dunkel, vm.dynamischeFarben) {
        // Status bar icons follow the app theme, not only the system setting
        val ansichtFenster = LocalView.current
        val activity = ansichtFenster.context as? Activity
        SideEffect {
            activity?.window?.let { w -> WindowCompat.getInsetsController(w, ansichtFenster).isAppearanceLightStatusBars = !dunkel }
        }
        // Ask for location (and notifications on Android 13+) once at start
        val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { e ->
            if (e[Manifest.permission.ACCESS_FINE_LOCATION] == true || e[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
                vm.standortErlaubt()
            }
        }
        LaunchedEffect(Unit) {
            val liste = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) liste += Manifest.permission.POST_NOTIFICATIONS
            erlaubnis.launch(liste.toTypedArray())
        }

        // Keep the screen on during downloads and (if enabled) navigation
        val ansicht = LocalView.current
        val wach = vm.downloadFortschritt != null || (vm.navigiert && vm.bildschirmAn)
        DisposableEffect(wach) {
            ansicht.keepScreenOn = wach
            onDispose { ansicht.keepScreenOn = false }
        }

        BackHandler(enabled = vm.seite != Seite.KARTE) { vm.seiteSchliessen() }
        BackHandler(enabled = vm.seite == Seite.KARTE && vm.angezeigteFahrt != null) { vm.fahrtSchliessen() }

        Box(Modifier.fillMaxSize()) {
            val fahrt = vm.angezeigteFahrt
            KartenAnsicht(
                modifier = Modifier.fillMaxSize(),
                start = vm.manuellerStart,
                ziel = vm.ziel,
                zwischen = vm.zwischenziele.map { it.punkt },
                route = vm.route,
                position = if (vm.navigiert) vm.navStand?.aufRoute ?: vm.position else vm.position,
                peilung = vm.peilung,
                folgen = vm.navigiert,
                dunkel = dunkel,
                rollerFarbe = vm.profil.farbe,
                positionsSymbol = vm.positionsSymbol,
                zentrieren = vm.zentrieren,
                tankstellen = vm.tankstellen,
                spur = fahrt?.punkte?.map { LatLng(it.lat, it.lon) },
                radarUrl = vm.radarUrl,
                onLangTipp = vm::langTipp,
                onTankstelleTipp = vm::tankstelleGetippt,
            )

            if (vm.navigiert) NavigationsAnsicht(vm) else PlanungsAnsicht(vm)

            when (vm.seite) {
                Seite.EINSTELLUNGEN -> EinstellungenSeite(vm)
                Seite.PROFIL -> ProfilSeite(vm)
                Seite.KARTE -> Unit
            }
        }

        Dialoge(vm)
    }
}

@Composable
private fun Dialoge(vm: HauptViewModel) {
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

    if (vm.langTippPunkt != null) {
        AlertDialog(
            onDismissRequest = vm::langTippAbbrechen,
            title = { Text("Punkt auf der Karte") },
            text = { Text("Was soll mit diesem Punkt passieren?") },
            confirmButton = { TextButton(onClick = vm::langTippAlsZwischenziel) { Text("Als Zwischenziel") } },
            dismissButton = {
                Column {
                    TextButton(onClick = vm::langTippAlsZiel) { Text("Neues Ziel") }
                    TextButton(onClick = vm::langTippAbbrechen) { Text("Abbrechen") }
                }
            },
        )
    }
}
