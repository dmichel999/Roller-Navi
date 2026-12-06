// thought up by human, coded by ai
package de.rollernavi.ui

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Colours taken from the private design system (css/design-tokens.css), light and dark
private val Hell = lightColorScheme(
    primary = Color(0xFF14919B), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1894A7), onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF0B3B4A), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD0E9EB), onSecondaryContainer = Color(0xFF0B3B4A),
    tertiary = Color(0xFF6366F1), onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF7FAFB), onBackground = Color(0xFF0B3B4A),
    surface = Color(0xFFF7FAFB), onSurface = Color(0xFF0B3B4A),
    surfaceVariant = Color(0xFFE8F4F5), onSurfaceVariant = Color(0xFF4E4E4E),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF7FAFB),
    surfaceContainer = Color(0xFFEDF2F3), surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFFFFFFF),
    outline = Color(0xFF6D8992), outlineVariant = Color(0xFFCED8DB),
    error = Color(0xFFD9486C), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBEDF0), onErrorContainer = Color(0xFF6D2436),
)

private val Dunkel = darkColorScheme(
    primary = Color(0xFF38D7F0), onPrimary = Color(0xFF0A484E),
    primaryContainer = Color(0xFF083A3E), onPrimaryContainer = Color(0xFFBDF2FA),
    secondary = Color(0xFF64E0F3), onSecondary = Color(0xFF0A484E),
    secondaryContainer = Color(0xFF0A484E), onSecondaryContainer = Color(0xFFE7EBED),
    tertiary = Color(0xFFA5A7F7), onTertiary = Color(0xFF1E1F48),
    background = Color(0xFF010607), onBackground = Color(0xFFE7EBED),
    surface = Color(0xFF010607), onSurface = Color(0xFFE7EBED),
    surfaceVariant = Color(0xFF082934), onSurfaceVariant = Color(0xFFB6C4C9),
    surfaceContainerLowest = Color(0xFF010607), surfaceContainerLow = Color(0xFF020C0F),
    surfaceContainer = Color(0xFF031216), surfaceContainerHigh = Color(0xFF082934),
    surfaceContainerHighest = Color(0xFF031216),
    outline = Color(0xFF859DA4), outlineVariant = Color(0xFF234F5C),
    error = Color(0xFFDD5A7B), onError = Color(0xFF411620),
    errorContainer = Color(0xFF6D2436), onErrorContainer = Color(0xFFF4C8D3),
)

/** Whether wallpaper colours (Material You) are available on this device. */
val dynamischeFarbenMoeglich: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
fun RollerNaviTheme(dunkel: Boolean, dynamisch: Boolean, inhalt: @Composable () -> Unit) {
    val context = LocalContext.current
    val farben = when {
        dynamisch && dynamischeFarbenMoeglich -> if (dunkel) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dunkel -> Dunkel
        else -> Hell
    }
    MaterialTheme(colorScheme = farben, content = inhalt)
}
