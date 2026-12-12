package at.b05.dayla.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlin.math.min

/** Farben des Dashboards (dunkel, ohne Rot). */
object C {
    val BgTop = Color(0xFF0B1426)
    val BgBottom = Color(0xFF0A1020)
    val Card = Color(0xD9142039)
    val CardBorder = Color(0x33A9BCE0)
    val Divider = Color(0x2EA9BCE0)
    val Text = Color(0xFFF4F7FC)
    val TextSoft = Color(0xFFC9D3E6)
    val TextDim = Color(0xFF7D8AA6)
    val Accent = Color(0xFF1E7BE0)
    val Sun = Color(0xFFFFC928)
}

@Composable
fun DaylaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF5AA9F5),
            onPrimary = Color(0xFF00213F),
            primaryContainer = Color(0xFF1E4A7A),
            onPrimaryContainer = Color(0xFFD6E8FF),
            secondary = Color(0xFF8FB8E8),
            background = C.BgTop,
            surface = Color(0xFF111B31),
            surfaceVariant = Color(0xFF1A2640),
            onSurface = C.Text,
            onSurfaceVariant = C.TextSoft,
            outline = Color(0xFF4A5A7A),
            // Fehler in Gelb statt Rot (Rot-Grün-Schwäche)
            error = Color(0xFFFFC94D),
            onError = Color(0xFF2A2000),
        ),
        content = content,
    )
}

/**
 * Skaliert den Inhalt so, dass die Bildschirmhöhe 1000 dp entspricht (Entwurfsmaß des Dashboards).
 * Funktioniert damit auf 8-Zoll-Tablets genauso wie auf großen Linux-Bildschirmen.
 */
@Composable
fun DesignScale(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val base = LocalDensity.current
        val w = maxWidth.value
        val h = maxHeight.value
        // Hochformat: 1000 dp Breite, Inhalt untereinander. Querformat: 1000 dp Höhe,
        // bei schmalen Bildschirmen (4:3) mindestens 1300 dp Breite – der Rest wächst mit.
        val portrait = h > w * 1.05f
        val s = (if (portrait) w / 1000f else min(h / 1000f, w / 1300f)).coerceAtLeast(0.2f)
        CompositionLocalProvider(
            LocalDensity provides Density(base.density * s, 1f),
            LocalPortrait provides portrait,
        ) {
            content()
        }
    }
}

/** true, wenn das Dashboard im Hochformat dargestellt wird. */
val LocalPortrait = staticCompositionLocalOf { false }
