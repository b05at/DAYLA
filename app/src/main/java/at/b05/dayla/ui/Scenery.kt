package at.b05.dayla.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/*
 * Berglandschaften werden gezeichnet statt als Bild mitgeliefert: gestochen scharf in jeder Auflösung
 * und ohne Bildrechte-Fragen.
 */

/** Ein Gebirgszug aus überlagerten „Zacken“, beschrieben relativ zur Breite (0..1). */
private class Ridge(seed: Int, peaks: Int, val minH: Float, val maxH: Float, xFrom: Float = 0f, xTo: Float = 1f) {
    private val p: List<Triple<Float, Float, Float>> // (x, Höhe, Halbbreite)

    init {
        val r = Random(seed)
        p = List(peaks) {
            Triple(xFrom + (xTo - xFrom) * r.nextFloat(), minH + (maxH - minH) * r.nextFloat(), 0.05f + 0.12f * r.nextFloat())
        }
    }

    /** Höhe (0..1 der Bezugshöhe) an Stelle x (0..1). */
    fun h(x: Float): Float {
        var m = 0f
        for ((c, hh, w) in p) {
            val d = abs(x - c) / w
            if (d < 1f) m = max(m, hh * (1f - d))
        }
        // feine Unregelmäßigkeiten am Grat
        return m + 0.012f * sin(x * 97f) + 0.008f * sin(x * 211f + 1.3f)
    }

    fun path(w: Float, baseY: Float, scaleY: Float, x0: Float = 0f, x1: Float = w): Path = Path().apply {
        moveTo(x0, baseY)
        val steps = 160
        for (i in 0..steps) {
            val x = x0 + (x1 - x0) * i / steps
            lineTo(x, baseY - h(x / w) * scaleY)
        }
        lineTo(x1, baseY)
        close()
    }
}

private val headerFar = Ridge(seed = 7, peaks = 9, minH = 0.25f, maxH = 0.62f, xFrom = 0.48f, xTo = 1.0f)
private val headerNear = Ridge(seed = 21, peaks = 8, minH = 0.12f, maxH = 0.38f, xFrom = 0.42f, xTo = 1.0f)

/** Nächtliche Berge oben rechts hinter der Kopfzeile (wie im Entwurf). */
fun DrawScope.drawHeaderMountains(height: Float) {
    val w = size.width
    val base = height
    // Leichtes Leuchten hinter dem Hauptgipfel
    drawCircle(
        Brush.radialGradient(listOf(Color(0x332E4B7E), Color.Transparent), center = Offset(w * 0.72f, base * 0.35f), radius = w * 0.25f),
        radius = w * 0.25f, center = Offset(w * 0.72f, base * 0.35f),
    )
    val far = headerFar.path(w, base, base)
    drawPath(
        far,
        Brush.verticalGradient(
            0f to Color(0xFFDCE4F2), 0.10f to Color(0xFF8C9CBC), 0.32f to Color(0xFF2A3A5C), 1f to Color(0xFF0E1830),
            startY = base - base * 0.66f, endY = base,
        ),
        alpha = 0.55f,
    )
    drawPath(
        headerNear.path(w, base, base),
        Brush.verticalGradient(listOf(Color(0xFF1A2846), Color(0xFF0B1426)), startY = base - base * 0.4f, endY = base),
        alpha = 0.95f,
    )
    // Weicher Übergang in den Hintergrund
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, C.BgTop), startY = base * 0.7f, endY = base),
        topLeft = Offset(0f, base * 0.7f), size = Size(w, base * 0.3f),
    )
}

private val lakeFar = Ridge(seed = 3, peaks = 12, minH = 0.18f, maxH = 0.62f, xFrom = 0.2f, xTo = 0.95f)
private val lakeNear = Ridge(seed = 11, peaks = 10, minH = 0.08f, maxH = 0.3f, xFrom = 0.15f, xTo = 1.0f)

/** Bergsee im Abendlicht für das Müll-Band unten. */
@Composable
fun SunsetLake(modifier: Modifier) {
    val trees = remember {
        val r = Random(42)
        List(46) { Triple(0.70f + 0.31f * r.nextFloat(), 0.10f + 0.22f * r.nextFloat(), 0.012f + 0.01f * r.nextFloat()) }
            .sortedBy { it.second }
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val horizon = h * 0.70f

        // Himmel: Nacht → Violett → warmes Orange am Horizont
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF16203A), 0.45f to Color(0xFF3B3A66), 0.78f to Color(0xFFB0705A), 1f to Color(0xFFF2B062),
                startY = 0f, endY = horizon,
            ),
            size = Size(w, horizon),
        )
        // Sonnenglühen
        val sun = Offset(w * 0.86f, horizon)
        drawCircle(Brush.radialGradient(listOf(Color(0xCCFFD58A), Color(0x00FFB060)), center = sun, radius = h * 0.75f), radius = h * 0.75f, center = sun)

        fun mountains(drawAlpha: Float) {
            drawPath(
                lakeFar.path(w, horizon, horizon * 1.05f),
                Brush.verticalGradient(
                    0f to Color(0xFFF1EEF3), 0.12f to Color(0xFF9FA6C2), 0.36f to Color(0xFF4A557A), 1f to Color(0xFF2A3250),
                    startY = horizon - horizon * 0.66f, endY = horizon,
                ),
                alpha = drawAlpha,
            )
            drawPath(
                lakeNear.path(w, horizon, horizon * 1.05f),
                Brush.verticalGradient(listOf(Color(0xFF243050), Color(0xFF141C30)), startY = horizon - horizon * 0.33f, endY = horizon),
                alpha = drawAlpha,
            )
            // Nadelwald rechts
            for ((x, th, tw) in trees) {
                val cx = x * w
                val top = horizon - th * h
                val half = tw * w
                val tree = Path().apply {
                    moveTo(cx, top)
                    lineTo(cx + half, horizon)
                    lineTo(cx - half, horizon)
                    close()
                }
                drawPath(tree, Color(0xFF0C1420), alpha = drawAlpha)
            }
            // Uferstreifen
            drawRect(Color(0xFF0C1420), topLeft = Offset(w * 0.18f, horizon - h * 0.012f), size = Size(w * 0.82f, h * 0.014f), alpha = drawAlpha)
        }
        mountains(1f)

        // See mit Spiegelung
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF2A2F4C), Color(0xFF0D1426)), startY = horizon, endY = h),
            topLeft = Offset(0f, horizon), size = Size(w, h - horizon),
        )
        clipRect(0f, horizon, w, h) {
            scale(1f, -1f, pivot = Offset(w / 2f, horizon)) { mountains(0.32f) }
            drawCircle(Brush.radialGradient(listOf(Color(0x66FFC478), Color.Transparent), center = sun, radius = h * 0.5f), radius = h * 0.5f, center = sun)
            // Lichtstreifen auf dem Wasser
            for (i in 0 until 7) {
                val y = horizon + (h - horizon) * (0.12f + i * 0.13f)
                val len = w * (0.10f - i * 0.011f)
                drawRect(Color(0x55FFD9A0), topLeft = Offset(sun.x - len / 2, y), size = Size(len, 1.6f))
            }
        }
        // Linke Seite in die Kartenfarbe auslaufen lassen (Platz für den Text)
        drawRect(
            Brush.horizontalGradient(
                0f to Color(0xFF111B31), 0.22f to Color(0xF0111B31), 0.42f to Color(0x66111B31), 0.6f to Color.Transparent,
                startX = 0f, endX = w,
            ),
            size = Size(w, h),
        )
    }
}
