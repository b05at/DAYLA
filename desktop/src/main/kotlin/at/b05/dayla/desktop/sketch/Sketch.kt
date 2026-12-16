package at.b05.dayla.desktop.sketch

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.dayla.core.CalendarSource
import at.b05.dayla.core.DaylaState
import at.b05.dayla.core.Event
import at.b05.dayla.core.Palette
import at.b05.dayla.core.Settings
import at.b05.dayla.core.SourceType
import at.b05.dayla.core.Store
import at.b05.dayla.core.Weather
import at.b05.dayla.core.WeatherPlace
import at.b05.dayla.ui.C
import at.b05.dayla.ui.Dashboard
import at.b05.dayla.ui.DaylaTheme
import at.b05.dayla.ui.DesignScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.system.exitProcess

/*
 * Erzeugt bei jedem Build die Funktionsskizze docs/skizze.png – gerendert aus dem echten
 * Dashboard-Code mit Beispieldaten, dazu nummerierte Markierungen und eine Legende.
 * Aufruf: ./gradlew :desktop:renderSketch
 */

private const val W = 2560
private const val H = 1180
private const val DASH_W = 1600
private const val DASH_H = 1000
private const val TOP = 120
private const val LEFT = 40

/** Nummer-Markierungen (Position im 1600×1000-Dashboard) und Legende. */
private data class Mark(val n: Int, val x: Int, val y: Int, val title: String, val text: String)

private val marks = listOf(
    Mark(1, 11, 8, "Uhr und Datum", "groß und ohne Begrüßung"),
    Mark(2, 1361, 8, "Heute · Einstellungen", "Kalender springt auf heute · Kalender, Wetter, Anzeige, Updates"),
    Mark(3, 11, 147, "Monatskalender", "Tag antippen, ‹ › wechselt den Monat; Striche = Termine in Kalenderfarbe; nach 2 Minuten zurück auf heute"),
    Mark(4, 866, 147, "Wetter", "jetzt + 3 Tage, Open-Meteo, Ort frei wählbar"),
    Mark(5, 866, 363, "Gewählter Tag", "nur so hoch wie nötig – bis 4 Termine, dann „+ n weitere“"),
    Mark(6, 866, 628, "Als Nächstes (optional)", "füllt den restlichen Platz: nächste Termine inkl. Müllabfuhr"),
    Mark(7, 11, 874, "Müllabfuhr", "nur am Abholtag sichtbar, Farbe je Tonne (ohne Rot)"),
)

private val more = listOf(
    "Kalender: CalDAV (Nextcloud, iCloud, Synology …), Google über die iCal-Adresse, ICS-Links",
    "Jeder Kalender als „Müll“ markierbar – Müll erscheint nicht im Monatskalender",
    "Kalenderfarben mit einem Tipp wählbar",
    "Ohne Netz: zuletzt geladene Termine bleiben sichtbar",
    "Passt sich jeder Bildschirmgröße an (Tablet bis Monitor), eigenes Hochformat-Layout",
    "Android (APK) und Linux (.deb/.rpm); Updates über GitHub-Releases mit Hinweis",
)

private fun demoState(now: LocalDateTime): DaylaState {
    val tmp = Files.createTempDirectory("dayla-sketch").toFile()
    val state = DaylaState(Store(tmp, tmp), CoroutineScope(Dispatchers.Unconfined))
    val d = now.toLocalDate()
    fun at(day: LocalDate, h: Int, m: Int = 0) = day.atTime(h, m)
    fun ev(title: String, s: LocalDateTime, e: LocalDateTime, color: Long, allDay: Boolean = false, waste: Boolean = false) =
        Event(title, s, e, allDay, color, waste)
    fun allDay(title: String, day: LocalDate, color: Long, waste: Boolean = false) =
        ev(title, day.atStartOfDay(), day.plusDays(1).atStartOfDay(), color, allDay = true, waste = waste)

    val events = listOf(
        ev("Mittagessen mit Anna", at(d, 11, 30), at(d, 13), Palette[0]),
        ev("Online-Meeting", at(d, 15), at(d, 16), Palette[1]),
        ev("Yoga", at(d, 19), at(d, 21), Palette[2]),
        allDay("Geburtstag Oma", d.plusDays(1), Palette[3]),
        ev("Elternabend", at(d.plusDays(3), 18), at(d.plusDays(3), 20), Palette[0]),
        ev("Zahnarzt", at(d.plusDays(4), 9), at(d.plusDays(4), 10), Palette[4]),
        ev("Friseur", at(d.minusDays(3), 10), at(d.minusDays(3), 11), Palette[4]),
        ev("Training", at(d.plusDays(7), 18), at(d.plusDays(7), 19), Palette[1]),
        allDay("Gelber Sack", d, Palette[7], waste = true),
        allDay("Restmüll", d.plusDays(5), Palette[7], waste = true),
        allDay("Biotonne", d.plusDays(9), Palette[7], waste = true),
    )
    val weather = Weather.Now(
        temp = 3.0, code = 2, isDay = true,
        days = listOf(
            Weather.Day(d, 2, 4.0, -1.0),
            Weather.Day(d.plusDays(1), 3, 12.0, 4.0),
            Weather.Day(d.plusDays(2), 61, 8.0, 3.0),
            Weather.Day(d.plusDays(3), 0, 10.0, 1.0),
        ),
    )
    val settings = Settings(
        sources = listOf(CalendarSource(type = SourceType.ICS, name = "Müll", url = "https://example.org/muell.ics", waste = true)),
        place = WeatherPlace("Wien", 48.2085, 16.3721),
        upNext = true,
    )
    state.showPreview(settings, events, weather)
    return state
}

@Composable
private fun Badge(n: Int, size: Int = 46) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Color(0xFFFFC928)).border(3.dp, Color(0xFF071330), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("$n", color = Color(0xFF071330), fontSize = (size * 0.5f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SketchContent(state: DaylaState, version: String, now: LocalDateTime) {
    DaylaTheme {
        Box(Modifier.fillMaxSize().background(Color(0xFF050B1C))) {
            Column(Modifier.padding(start = LEFT.dp, top = 36.dp)) {
                Text("DAYLA – Funktionsskizze", color = C.Text, fontSize = 40.sp, fontWeight = FontWeight.Medium)
                Text("Version $version · automatisch aus dem App-Code erzeugt (Beispieldaten)", color = C.TextSoft, fontSize = 20.sp)
            }

            // Dashboard im Querformat mit Markierungen
            Box(Modifier.offset(LEFT.dp, TOP.dp).size(DASH_W.dp, DASH_H.dp).clip(RoundedCornerShape(18.dp))) {
                DesignScale { Dashboard(state, onSettings = {}, fixedNow = now) }
            }
            for (m in marks) {
                Box(Modifier.offset((LEFT + m.x).dp, (TOP + m.y).dp)) { Badge(m.n) }
            }

            // Legende + Hochformat
            val rx = LEFT + DASH_W + 50
            Column(Modifier.offset(rx.dp, TOP.dp).width((W - rx - 40).dp)) {
                for (m in marks) {
                    Row(Modifier.padding(bottom = 16.dp)) {
                        Badge(m.n, 38)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(m.title, color = C.Text, fontSize = 23.sp, fontWeight = FontWeight.Medium)
                            Text(m.text, color = C.TextSoft, fontSize = 18.sp, lineHeight = 23.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
                Spacer(Modifier.height(14.dp))
                Row {
                    Column(Modifier.weight(1f).padding(end = 20.dp)) {
                        Text("Außerdem", color = C.Text, fontSize = 23.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(6.dp))
                        for (t in more) {
                            Text("•  $t", color = C.TextSoft, fontSize = 17.sp, lineHeight = 22.sp, modifier = Modifier.padding(bottom = 6.dp))
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(280.dp, 448.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, C.CardBorder, RoundedCornerShape(12.dp))) {
                            DesignScale { Dashboard(state, onSettings = {}, fixedNow = now) }
                        }
                        Text("Hochformat", color = C.TextSoft, fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val out = File(args.getOrElse(0) { "docs/skizze.png" })
    val version = args.getOrElse(1) { "dev" }
    val now = LocalDate.now().atTime(LocalTime.of(11, 0))
    val state = demoState(now)

    val scene = ImageComposeScene(width = W, height = H, density = Density(1f)) {
        SketchContent(state, version, now)
    }
    scene.render(0L)
    val image = scene.render(100_000_000L)
    val data = image.encodeToData(EncodedImageFormat.PNG) ?: error("PNG konnte nicht erzeugt werden")
    out.absoluteFile.parentFile.mkdirs()
    out.writeBytes(data.bytes)
    scene.close()
    println("Funktionsskizze geschrieben: ${out.absolutePath}")
    exitProcess(0)
}
