// thought up by human, coded by ai
package de.rollernavi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.rollernavi.navigation.Navigator
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun BoxScope.NavigationsAnsicht(vm: HauptViewModel) {
    val stand: Navigator.Stand? = vm.navStand

    Column(
        Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(12.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Card(Modifier.fillMaxWidth()) {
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
        if (vm.gpsAus) {
            Card { Text("GPS ist ausgeschaltet!", modifier = Modifier.padding(10.dp), color = MaterialTheme.colorScheme.error) }
        }
        vm.status?.let { Card { Text(it, modifier = Modifier.padding(10.dp)) } }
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
                    if (vm.zwischenziele.isNotEmpty()) {
                        Text("Nächstes Zwischenziel: ${vm.zwischenziele.first().name}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            OutlinedButton(onClick = vm::navigationBeenden) { Text("Beenden") }
        }
    }
}

/** Speed limit of the current road as a traffic sign (N8). */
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
