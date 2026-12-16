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
    val BgTop = Color(0xFF071330)
    val BgBottom = Color(0xFF040A1C)
    // Glaskarten: leicht durchscheinend, oben etwas heller, bläulicher Rand
    val CardTop = Color(0xC81A2D63)
    val Card = Color(0xB80E1B44)
    val CardBorder = Color(0x993A62C8)
    val Tile = Color(0x8C1A2B5E)
    val TileBorder = Color(0x40527BD8)
    val Divider = Color(0x4D5A80D6)
    val Text = Color(0xFFF4F7FF)
    val TextSoft = Color(0xFFAFC2EA)
    val TextDim = Color(0xFF6E83B4)
    val Accent = Color(0xFF1A73E8)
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
            background = Color(0xFF0B1630),
            surface = Color(0xFF101C3C),
            surfaceVariant = Color(0xFF17264D),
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
 * Skaliert den Inhalt auf das Entwurfsmaß des Dashboards (Querformat 760 Einheiten hoch, Hochformat 760 breit).
 * Funktioniert damit auf 8-Zoll-Tablets genauso wie auf großen Linux-Bildschirmen.
 */
@Composable
fun DesignScale(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val base = LocalDensity.current
        val w = maxWidth.value
        val h = maxHeight.value
        // Entwurfsmaß: Querformat 760 Einheiten hoch (mind. 1150 breit), Hochformat 760 breit.
        // So wird alles auf kleinen Tablets groß genug und füllt große Bildschirme ohne Leerraum.
        val portrait = h > w * 1.05f
        val s = (if (portrait) w / 760f else min(h / 760f, w / 1150f)).coerceAtLeast(0.2f)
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
