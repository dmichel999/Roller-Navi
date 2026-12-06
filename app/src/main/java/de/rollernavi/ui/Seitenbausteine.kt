// thought up by human, coded by ai
package de.rollernavi.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Full-screen page over the map: Material 3 large top app bar that collapses on scroll. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Vollseite(titel: String, zurueck: () -> Unit, inhalt: LazyListScope.() -> Unit) {
    val verhalten = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(verhalten.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(titel) },
                navigationIcon = {
                    IconButton(onClick = zurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                scrollBehavior = verhalten,
            )
        },
    ) { innen ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = innen) { inhalt() }
    }
}

/** Section header in list pages. */
@Composable
fun Abschnittstitel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp),
    )
}

/** List row with a switch; the whole row toggles (Material 3 settings pattern). */
@Composable
fun Schalter(
    titel: String,
    an: Boolean,
    erklaerung: String? = null,
    symbol: (@Composable () -> Unit)? = null,
    aendern: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(titel) },
        supportingContent = erklaerung?.let { { Text(it) } },
        leadingContent = symbol,
        trailingContent = { Switch(checked = an, onCheckedChange = null) },
        modifier = Modifier.toggleable(value = an, role = Role.Switch, onValueChange = aendern),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
    )
}

/** List row with a radio button for single choice. */
@Composable
fun Auswahl(titel: String, gewaehlt: Boolean, erklaerung: String? = null, waehlen: () -> Unit) {
    ListItem(
        headlineContent = { Text(titel) },
        supportingContent = erklaerung?.let { { Text(it) } },
        leadingContent = { RadioButton(selected = gewaehlt, onClick = null) },
        modifier = Modifier.selectable(selected = gewaehlt, role = Role.RadioButton, onClick = waehlen),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
    )
}

/** Drag handle shown at the top of bottom sheets. */
@Composable
fun Griff() {
    Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
        Surface(
            Modifier.width(32.dp).height(4.dp),
            shape = RoundedCornerShape(2.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        ) {}
    }
}

/** Bottom sheet surface (rounded top corners, tonal elevation) used over the map. */
@Composable
fun Blatt(modifier: Modifier = Modifier, inhalt: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        shadowElevation = 8.dp,
        content = inhalt,
    )
}
