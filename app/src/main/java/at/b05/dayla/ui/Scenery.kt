package at.b05.dayla.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/*
 * Hintergrund des Dashboards: nächtliche, blaue Berge oben und ein ruhiger See unten.
 * Gezeichnet statt als Bild mitgeliefert – scharf in jeder Auflösung, ohne Bildrechte-Fragen.
 */

/** Ein Gebirgszug aus überlagerten „Zacken“, beschrieben relativ zur Breite (0..1). */
private class Ridge(seed: Int, peaks: Int, val minH: Float, val maxH: Float, xFrom: Float = 0f, xTo: Float = 1f) {
    private val p: List<Triple<Float, Float, Float>> // (x, Höhe, Halbbreite)

    init {
        val r = kotlin.random.Random(seed)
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

    fun path(w: Float, baseY: Float, scaleY: Float): Path = Path().apply {
        moveTo(0f, baseY)
        val steps = 200
        for (i in 0..steps) {
            val x = w * i / steps
            lineTo(x, baseY - h(x / w) * scaleY)
        }
        lineTo(w, baseY)
        close()
    }
}

private val farRidge = Ridge(seed = 7, peaks = 14, minH = 0.30f, maxH = 0.86f, xFrom = 0.30f, xTo = 1.02f)
private val midRidge = Ridge(seed = 21, peaks = 10, minH = 0.14f, maxH = 0.42f, xFrom = 0.30f, xTo = 1.02f)
private val nearRidge = Ridge(seed = 33, peaks = 14, minH = 0.05f, maxH = 0.22f, xFrom = -0.02f, xTo = 1.02f)

/** Zeichnet den ganzen Hintergrund. [mountainBase] = Unterkante der Berge, [lakeTop] = Oberkante des Sees. */
fun DrawScope.drawBackdrop(mountainBase: Float, lakeTop: Float) {
    val w = size.width
    val h = size.height

    drawRect(Brush.verticalGradient(listOf(C.BgTop, Color(0xFF06102A), C.BgBottom)), size = size)

    // Mondlicht hinter dem Hauptgipfel
    val glow = Offset(w * 0.66f, mountainBase * 0.3f)
    drawCircle(Brush.radialGradient(listOf(Color(0x66406FD8), Color.Transparent), center = glow, radius = w * 0.32f), radius = w * 0.32f, center = glow)

    fun mountains(alpha: Float) {
        drawPath(
            farRidge.path(w, mountainBase, mountainBase),
            Brush.verticalGradient(
                0f to Color(0xFFF2F6FF), 0.10f to Color(0xFFB4C6F0), 0.30f to Color(0xFF4A6CC2), 0.65f to Color(0xFF1A3070), 1f to Color(0xFF0C1A44),
                startY = mountainBase * 0.12f, endY = mountainBase,
            ),
            alpha = alpha,
        )
        drawPath(
            midRidge.path(w, mountainBase, mountainBase),
            Brush.verticalGradient(listOf(Color(0xFF203C86), Color(0xFF0A1638)), startY = mountainBase * 0.55f, endY = mountainBase),
            alpha = 0.95f * alpha,
        )
        drawPath(
            nearRidge.path(w, mountainBase, mountainBase),
            Brush.verticalGradient(listOf(Color(0xFF0E1E4C), Color(0xFF071330)), startY = mountainBase * 0.75f, endY = mountainBase),
            alpha = alpha,
        )
    }
    mountains(1f)
    // Weicher Übergang in den Hintergrund
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF071330)), startY = mountainBase * 0.78f, endY = mountainBase * 1.15f),
        topLeft = Offset(0f, mountainBase * 0.78f), size = Size(w, mountainBase * 0.4f),
    )

    // See unten mit Spiegelung der Berge
    if (lakeTop < h) {
        val lakeH = h - lakeTop
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF0A1A44), Color(0xFF040A1C)), startY = lakeTop, endY = h),
            topLeft = Offset(0f, lakeTop), size = Size(w, lakeH),
        )
        clipRect(0f, lakeTop, w, h) {
            // gespiegelte, flach gestauchte Berge
            scale(1f, -lakeH / mountainBase * 1.2f, pivot = Offset(w / 2f, lakeTop)) {
                translate(0f, lakeTop - mountainBase) { mountains(0.28f) }
            }
            for (i in 0 until 9) {
                val y = lakeTop + lakeH * (0.12f + i * 0.1f)
                val x0 = w * ((i * 0.137f) % 0.6f)
                drawRect(Color(0x2297B4F2), topLeft = Offset(x0, y), size = Size(w * (0.18f + (i % 3) * 0.06f), 1.5f))
            }
        }
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF071330), Color.Transparent), startY = lakeTop, endY = lakeTop + lakeH * 0.35f),
            topLeft = Offset(0f, lakeTop), size = Size(w, lakeH * 0.35f),
        )
    }
}
