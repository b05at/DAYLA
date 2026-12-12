package at.b05.dayla.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Work
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import at.b05.dayla.core.Event as CalEvent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Passendes Symbol zum Termintitel (Stichworte), sonst null. */
fun eventIcon(e: CalEvent): ImageVector? {
    if (e.waste) return Icons.Filled.Delete
    val t = e.title.lowercase()
    fun has(vararg w: String) = w.any { t.contains(it) }
    return when {
        has("essen", "mittag", "frühstück", "brunch", "dinner", "restaurant", "lunch", "abendessen", "heuriger") -> Icons.Filled.Restaurant
        has("meeting", "online", "teams", "zoom", "webex", "call", "videokonferenz") -> Icons.Filled.Videocam
        has("yoga", "meditation", "pilates") -> Icons.Filled.SelfImprovement
        has("geburtstag", "bday") -> Icons.Filled.Cake
        has("feier", "party", "fest", "hochzeit") -> Icons.Filled.Celebration
        has("arzt", "zahnarzt", "ärztin", "termin dr", "dr.", "kranken", "physio") -> Icons.Filled.LocalHospital
        has("training", "fitness", "gym", "laufen", "sport", "fußball", "tennis") -> Icons.Filled.FitnessCenter
        has("schule", "kurs", "elternabend", "uni", "prüfung") -> Icons.Filled.School
        has("flug", "urlaub", "reise") -> Icons.Filled.Flight
        has("einkauf", "einkaufen", "markt") -> Icons.Filled.ShoppingCart
        has("friseur", "frisör") -> Icons.Filled.ContentCut
        has("tierarzt", "hund", "katze") -> Icons.Filled.Pets
        has("telefon", "anruf") -> Icons.Filled.Phone
        has("auto", "werkstatt", "service", "pickerl", "reifen") -> Icons.Filled.DirectionsCar
        has("konzert", "musik", "probe", "chor") -> Icons.Filled.MusicNote
        has("treffen", "verein", "sitzung", "stammtisch") -> Icons.Filled.Groups
        has("büro", "arbeit", "dienst", "schicht") -> Icons.Filled.Work
        else -> null
    }
}

val FallbackEventIcon: ImageVector get() = Icons.Filled.Event

/**
 * Farbe für Mülltonnen nach Stichwort (österreichische Bezeichnungen). Kein Rot:
 * Altpapier wird blau dargestellt.
 */
fun wasteColor(title: String, fallback: Color): Color {
    val t = title.lowercase()
    return when {
        t.contains("gelb") || t.contains("plastik") || t.contains("verpackung") || t.contains("leicht") -> Color(0xFFFFD23F)
        t.contains("bio") || t.contains("grün") || t.contains("kompost") -> Color(0xFFA1887F)
        t.contains("papier") || t.contains("karton") -> Color(0xFF42A5F5)
        t.contains("glas") -> Color(0xFF4DB6AC)
        t.contains("metall") || t.contains("dosen") -> Color(0xFF90A4AE)
        t.contains("sperr") || t.contains("problem") || t.contains("sonder") -> Color(0xFFB39DDB)
        t.contains("rest") || t.contains("haus") -> Color(0xFFB0BEC5)
        else -> fallback
    }
}

// ---- Wettersymbole (gezeichnet) ----

private enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, STORM }

private fun skyOf(code: Int): Sky = when (code) {
    0, 1 -> Sky.CLEAR
    2 -> Sky.PARTLY
    3 -> Sky.CLOUDY
    45, 48 -> Sky.FOG
    51, 53, 55, 56, 57 -> Sky.DRIZZLE
    61, 63, 65, 66, 67, 80, 81, 82 -> Sky.RAIN
    71, 73, 75, 77, 85, 86 -> Sky.SNOW
    95, 96, 99 -> Sky.STORM
    else -> Sky.CLOUDY
}

@Composable
fun WeatherGlyph(code: Int, isDay: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        when (skyOf(code)) {
            Sky.CLEAR -> if (isDay) sun(Offset(s * 0.5f, s * 0.5f), s * 0.22f) else moon(Offset(s * 0.5f, s * 0.5f), s * 0.28f)
            Sky.PARTLY -> {
                if (isDay) sun(Offset(s * 0.38f, s * 0.36f), s * 0.17f) else moon(Offset(s * 0.38f, s * 0.36f), s * 0.2f)
                cloud(Offset(s * 0.58f, s * 0.62f), s * 0.42f, Color(0xFFF2F5FA))
            }
            Sky.CLOUDY -> {
                cloud(Offset(s * 0.42f, s * 0.48f), s * 0.36f, Color(0xFF9AA8BF))
                cloud(Offset(s * 0.55f, s * 0.6f), s * 0.44f, Color(0xFFE6ECF5))
            }
            Sky.FOG -> {
                cloud(Offset(s * 0.5f, s * 0.42f), s * 0.42f, Color(0xFFC9D2E0))
                for (i in 0..2) {
                    val y = s * (0.68f + i * 0.1f)
                    drawLine(Color(0xFFB8C3D6), Offset(s * 0.18f, y), Offset(s * 0.82f, y), strokeWidth = s * 0.045f, cap = StrokeCap.Round)
                }
            }
            Sky.DRIZZLE, Sky.RAIN -> {
                cloud(Offset(s * 0.5f, s * 0.42f), s * 0.46f, Color(0xFFE6ECF5))
                val n = if (skyOf(code) == Sky.RAIN) 3 else 2
                for (i in 0 until n) drop(Offset(s * (0.34f + i * 0.16f) + (if (n == 2) s * 0.08f else 0f), s * 0.78f), s * 0.07f)
            }
            Sky.SNOW -> {
                cloud(Offset(s * 0.5f, s * 0.42f), s * 0.46f, Color(0xFFE6ECF5))
                for (i in 0 until 3) flake(Offset(s * (0.32f + i * 0.18f), s * 0.8f), s * 0.06f)
            }
            Sky.STORM -> {
                cloud(Offset(s * 0.5f, s * 0.42f), s * 0.46f, Color(0xFFB4BED0))
                val bolt = Path().apply {
                    moveTo(s * 0.52f, s * 0.58f); lineTo(s * 0.40f, s * 0.80f); lineTo(s * 0.50f, s * 0.80f)
                    lineTo(s * 0.44f, s * 0.97f); lineTo(s * 0.64f, s * 0.72f); lineTo(s * 0.54f, s * 0.72f); lineTo(s * 0.60f, s * 0.58f); close()
                }
                drawPath(bolt, C.Sun)
            }
        }
    }
}

private fun DrawScope.sun(c: Offset, r: Float) {
    for (i in 0 until 8) {
        val a = i * PI / 4
        val p1 = Offset(c.x + cos(a).toFloat() * r * 1.35f, c.y + sin(a).toFloat() * r * 1.35f)
        val p2 = Offset(c.x + cos(a).toFloat() * r * 1.75f, c.y + sin(a).toFloat() * r * 1.75f)
        drawLine(C.Sun, p1, p2, strokeWidth = r * 0.22f, cap = StrokeCap.Round)
    }
    drawCircle(C.Sun, r, c)
}

private fun DrawScope.moon(c: Offset, r: Float) {
    drawCircle(Color(0xFFF3E7B5), r, c)
    drawCircle(Color(0xFF142039), r * 0.85f, Offset(c.x + r * 0.45f, c.y - r * 0.3f))
}

private fun DrawScope.cloud(c: Offset, w: Float, color: Color) {
    val h = w * 0.5f
    drawCircle(color, h * 0.55f, Offset(c.x - w * 0.18f, c.y + h * 0.05f))
    drawCircle(color, h * 0.75f, Offset(c.x + w * 0.05f, c.y - h * 0.15f))
    drawCircle(color, h * 0.5f, Offset(c.x + w * 0.3f, c.y + h * 0.1f))
    drawRoundRect(
        color,
        topLeft = Offset(c.x - w * 0.42f, c.y),
        size = androidx.compose.ui.geometry.Size(w * 0.86f, h * 0.6f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.3f),
    )
}

private fun DrawScope.drop(c: Offset, r: Float) {
    val p = Path().apply {
        moveTo(c.x, c.y - r * 1.8f)
        cubicTo(c.x + r * 1.1f, c.y - r * 0.2f, c.x + r * 0.9f, c.y + r, c.x, c.y + r)
        cubicTo(c.x - r * 0.9f, c.y + r, c.x - r * 1.1f, c.y - r * 0.2f, c.x, c.y - r * 1.8f)
        close()
    }
    drawPath(p, Color(0xFF5AAEF5))
}

private fun DrawScope.flake(c: Offset, r: Float) {
    for (i in 0 until 3) {
        val a = i * PI / 3
        val dx = cos(a).toFloat() * r
        val dy = sin(a).toFloat() * r
        drawLine(Color(0xFFDDEBFF), Offset(c.x - dx, c.y - dy), Offset(c.x + dx, c.y + dy), strokeWidth = r * 0.3f, cap = StrokeCap.Round)
    }
}
