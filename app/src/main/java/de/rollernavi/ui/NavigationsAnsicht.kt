// thought up by human, coded by ai
package de.rollernavi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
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
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        ) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                val h = stand?.naechster
                Text(h?.symbol ?: "↑", fontSize = 44.sp, modifier = Modifier.width(64.dp))
                Column {
                    Text(
                        if (stand != null && h != null) entfernung(stand.bisHinweisM) else "Standort wird gesucht …",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    h?.let { Text(it.text.replaceFirstChar { c -> c.uppercase() }, style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
        if (vm.gpsAus) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) { Text("GPS ist ausgeschaltet!", modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) }
        }
        vm.status?.let {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) { Text(it, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) }
        }
    }

    Blatt(Modifier.align(Alignment.BottomCenter)) {
        Row(
            Modifier.navigationBarsPadding().padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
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
                    Text("${(restSek / 60).roundToInt()} min", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text("${km(stand.restM)} · Ankunft $ankunft", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (vm.zwischenziele.isNotEmpty()) {
                        Text("Nächstes Zwischenziel: ${vm.zwischenziele.first().name}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            FilledTonalButton(
                onClick = vm::navigationBeenden,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                modifier = Modifier.height(48.dp),
            ) { Text("Beenden") }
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
