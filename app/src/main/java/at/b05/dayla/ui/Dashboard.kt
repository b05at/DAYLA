package at.b05.dayla.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.dayla.core.DaylaState
import at.b05.dayla.core.Event
import at.b05.dayla.core.Weather
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val DE = Locale.GERMAN
private val fmtHeaderDate = DateTimeFormatter.ofPattern("EE, d. MMMM yyyy", DE)   // Mo., 14. Dezember 2026
private val fmtDayTitle = DateTimeFormatter.ofPattern("EE, d. MMMM", DE)         // Mo., 14. Dezember
private val fmtMonth = DateTimeFormatter.ofPattern("MMMM yyyy", DE)              // Dezember 2026
private val fmtShortDay = DateTimeFormatter.ofPattern("EE, d. MMM", DE)          // Do., 17. Dez.
private val fmtTime = DateTimeFormatter.ofPattern("HH:mm", DE)

private val cardShape = RoundedCornerShape(24.dp)
private val tileShape = RoundedCornerShape(14.dp)

/** Glaskarte: leicht durchscheinend, oben heller, bläulicher Rand. */
private fun Modifier.glass(shape: androidx.compose.ui.graphics.Shape = cardShape, border: Color = C.CardBorder) = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(C.CardTop, C.Card)))
    .border(1.5.dp, border, shape)

private fun Modifier.tap(onClick: () -> Unit) = clickable(
    interactionSource = MutableInteractionSource(), indication = null, onClick = onClick,
)

/** Feste Maße des Entwurfs (Querformat 760 Einheiten hoch, siehe [DesignScale]). */
private object L {
    val side = 18.dp
    val top = 16.dp
    val bottom = 16.dp
    val gap = 14.dp
    val header = 92.dp
    val band = 70.dp
    val weather = 150.dp
}

/**
 * Das Dashboard. [fixedNow] nur für die Funktionsskizze (feste Uhrzeit).
 */
@Composable
fun Dashboard(state: DaylaState, onSettings: () -> Unit, fixedNow: LocalDateTime? = null) {
    var now by remember { mutableStateOf(fixedNow ?: LocalDateTime.now()) }
    LaunchedEffect(fixedNow) {
        if (fixedNow != null) return@LaunchedEffect
        while (true) {
            now = LocalDateTime.now()
            // Anzeige nur in Minuten → bis zur nächsten vollen Minute warten
            delay(60_000L - now.second * 1000L - now.nano / 1_000_000 + 50)
        }
    }
    val today = now.toLocalDate()

    var selected by remember { mutableStateOf(today) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var lastTouch by remember { mutableLongStateOf(0L) }
    var shownToday by remember { mutableStateOf(today) }

    // Nach 2 Minuten ohne Berührung und um Mitternacht zurück auf „heute“
    LaunchedEffect(now.minute, today) {
        val idle = System.currentTimeMillis() - lastTouch > 120_000
        if (today != shownToday || (idle && (selected != today || month != YearMonth.from(today)))) {
            selected = today
            month = YearMonth.from(today)
            shownToday = today
        }
    }
    fun touched() { lastTouch = System.currentTimeMillis() }

    val portrait = LocalPortrait.current
    // Müll erscheint nicht im Kalender, nur in „Als Nächstes“ und im Band
    val calEvents = remember(state.events) { state.events.filter { !it.waste } }
    val todayWaste = remember(state.events, today) {
        state.events.filter { it.waste && it.occursOn(today) }.distinctBy { it.title }
    }
    val upNext = state.settings.upNext
    val dayEvents = remember(calEvents, selected) {
        calEvents.filter { it.occursOn(selected) }.sortedWith(compareBy<Event>({ !it.allDay }, { it.start }, { it.title }))
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val u = if (portrait) size.width / 760f else size.height / 760f
            // Berge hinter der (durchscheinenden) Kopfzeile, See ganz unten
            drawBackdrop(mountainBase = (L.top.value + L.header.value) * u, lakeTop = size.height - 70f * u)
        }

        Column(Modifier.fillMaxSize().padding(start = L.side, end = L.side, top = L.top, bottom = L.bottom)) {
            HeaderCard(now, portrait, onToday = { touched(); selected = today; month = YearMonth.from(today) }, onSettings = onSettings)
            Spacer(Modifier.height(L.gap))

            val calendar: @Composable (Modifier) -> Unit = { m ->
                CalendarCard(
                    modifier = m, events = calEvents, today = today, selected = selected, month = month,
                    onSelect = { touched(); selected = it; if (YearMonth.from(it) != month) month = YearMonth.from(it) },
                    onMonth = { touched(); month = month.plusMonths(it.toLong()) },
                )
            }

            if (portrait) {
                calendar(Modifier.fillMaxWidth().weight(1.15f))
                Spacer(Modifier.height(L.gap))
                WeatherCard(state, today, Modifier.fillMaxWidth().height(L.weather))
                Spacer(Modifier.height(L.gap))
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    AgendaCard(selected, dayEvents, Modifier.weight(1f).fillMaxHeight(), fill = true)
                    if (upNext) {
                        Spacer(Modifier.width(L.gap))
                        UpNextCard(state.events, now, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    calendar(Modifier.weight(1.2f).fillMaxHeight())
                    Spacer(Modifier.width(L.gap))
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        WeatherCard(state, today, Modifier.fillMaxWidth().height(L.weather))
                        Spacer(Modifier.height(L.gap))
                        if (upNext) {
                            // Tag nur so hoch wie nötig, der Rest gehört „Als Nächstes“
                            AgendaCard(selected, dayEvents, Modifier.fillMaxWidth(), fill = false)
                            Spacer(Modifier.height(L.gap))
                            UpNextCard(state.events, now, Modifier.fillMaxWidth().weight(1f))
                        } else {
                            AgendaCard(selected, dayEvents, Modifier.fillMaxWidth().weight(1f), fill = true)
                        }
                    }
                }
            }

            // Müllabfuhr nur am Abholtag
            if (todayWaste.isNotEmpty()) {
                Spacer(Modifier.height(L.gap))
                WasteBand(todayWaste, Modifier.fillMaxWidth().height(L.band))
            }
        }
    }
}

// ---------------------------------------------------------------- Kopfzeile

@Composable
private fun HeaderCard(now: LocalDateTime, portrait: Boolean, onToday: () -> Unit, onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(L.header).glass().padding(start = 26.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            now.format(fmtTime), color = C.Text, fontSize = if (portrait) 62.sp else 70.sp,
            fontWeight = FontWeight.Medium, letterSpacing = (-1).sp, maxLines = 1,
        )
        Spacer(Modifier.width(22.dp))
        Box(Modifier.width(3.dp).height(54.dp).background(C.TextSoft.copy(alpha = 0.85f), RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(22.dp))
        Text(
            now.format(fmtHeaderDate).replace("..", "."),
            color = C.Text, fontSize = if (portrait) 26.sp else 32.sp, maxLines = if (portrait) 2 else 1,
            lineHeight = if (portrait) 30.sp else 38.sp, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        SquareButton(Icons.Filled.Apps, "Heute", 64.dp, onToday)
        Spacer(Modifier.width(12.dp))
        SquareButton(Icons.Filled.Settings, "Einstellungen", 64.dp, onSettings)
    }
}

@Composable
private fun SquareButton(icon: ImageVector, label: String, size: Dp, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(size).clip(shape).background(C.Tile).border(1.5.dp, C.CardBorder, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = C.Text, modifier = Modifier.size(size * 0.55f))
    }
}

// ---------------------------------------------------------------- Kalender

@Composable
private fun CalendarCard(
    modifier: Modifier,
    events: List<Event>,
    today: LocalDate,
    selected: LocalDate,
    month: YearMonth,
    onSelect: (LocalDate) -> Unit,
    onMonth: (Int) -> Unit,
) {
    val firstCell = month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weeks = ((ChronoUnit.DAYS.between(firstCell, month.atEndOfMonth()) / 7) + 1).toInt()
    val lastCell = firstCell.plusDays(weeks * 7L - 1)

    // Farben der Termine je Tag des sichtbaren Rasters
    val dots: Map<LocalDate, List<Long>> = remember(events, firstCell, weeks) {
        val m = HashMap<LocalDate, MutableList<Long>>()
        for (e in events) {
            var d = maxOf(e.start.toLocalDate(), firstCell)
            val endDay = if (e.end > e.start) e.end.minusNanos(1).toLocalDate() else e.start.toLocalDate()
            val last = minOf(endDay, lastCell)
            while (!d.isAfter(last)) {
                val l = m.getOrPut(d) { ArrayList() }
                if (e.color !in l) l += e.color
                d = d.plusDays(1)
            }
        }
        m
    }

    Column(modifier.glass().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Kalender", color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Text(month.format(fmtMonth), color = C.Text, fontSize = 23.sp, maxLines = 1, softWrap = false)
            Spacer(Modifier.width(14.dp))
            SquareButton(Icons.Filled.ChevronLeft, "Vormonat", 46.dp) { onMonth(-1) }
            Spacer(Modifier.width(8.dp))
            SquareButton(Icons.Filled.ChevronRight, "Nächster Monat", 46.dp) { onMonth(1) }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
        Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            for (d in DayOfWeek.values()) {
                Text(
                    d.getDisplayName(TextStyle.SHORT, DE).take(2), color = C.TextSoft, fontSize = 18.sp,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                )
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f)) {
            for (w in 0 until weeks) {
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    for (i in 0 until 7) {
                        val day = firstCell.plusDays(w * 7L + i)
                        DayTile(
                            day = day,
                            inMonth = YearMonth.from(day) == month,
                            isToday = day == today,
                            isSelected = day == selected,
                            dots = dots[day].orEmpty().take(3),
                            onClick = { onSelect(day) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.DayTile(
    day: LocalDate, inMonth: Boolean, isToday: Boolean, isSelected: Boolean, dots: List<Long>, onClick: () -> Unit,
) {
    Box(Modifier.weight(1f).fillMaxHeight().padding(3.dp)) {
        Box(
            Modifier.fillMaxSize().clip(tileShape)
                .background(
                    when {
                        isToday -> C.Accent
                        inMonth -> C.Tile
                        else -> C.Tile.copy(alpha = 0.3f)
                    }
                )
                .border(
                    if (isSelected && !isToday) 2.dp else 1.dp,
                    if (isSelected && !isToday) C.Accent else if (isToday) Color.Transparent else C.TileBorder,
                    tileShape,
                )
                .tap(onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                day.dayOfMonth.toString(),
                color = when {
                    isToday -> Color.White
                    inMonth -> C.Text
                    else -> C.TextDim
                },
                fontSize = 26.sp,
                fontWeight = if (isToday) FontWeight.Medium else FontWeight.Normal,
            )
            if (dots.isNotEmpty()) {
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (c in dots) {
                        Box(
                            Modifier.width(if (dots.size == 1) 16.dp else 8.dp).height(6.dp).clip(RoundedCornerShape(3.dp))
                                .background(if (isToday) Color.White else Color(c))
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Gewählter Tag

private fun agendaLabel(e: Event, day: LocalDate): String {
    if (e.allDay) return "Ganztägig"
    val sDay = e.start.toLocalDate()
    val eDay = if (e.end > e.start) e.end.minusNanos(1).toLocalDate() else sDay
    return when {
        sDay == day -> e.start.format(fmtTime)
        eDay == day -> "bis ${e.end.format(fmtTime)}"
        else -> "Ganztägig"
    }
}

@Composable
private fun AgendaRow(e: Event, day: LocalDate) {
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(e.color)))
        Spacer(Modifier.width(10.dp))
        Text(agendaLabel(e, day), color = C.TextSoft, fontSize = 20.sp, maxLines = 1, modifier = Modifier.widthIn(min = 58.dp))
        Spacer(Modifier.width(12.dp))
        Text(e.title, color = C.Text, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        eventIcon(e)?.let {
            Spacer(Modifier.width(6.dp))
            Icon(it, null, tint = C.TextSoft, modifier = Modifier.size(24.dp))
        }
    }
}

/**
 * Termine des gewählten Tags. [fill] = Karte füllt den Platz (scrollbar);
 * sonst nur so hoch wie nötig (max. 4 Termine, dann „+ n weitere“).
 */
@Composable
private fun AgendaCard(day: LocalDate, events: List<Event>, modifier: Modifier, fill: Boolean) {
    Column(modifier.glass().padding(start = 18.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth().height(38.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CalendarMonth, null, tint = C.Text, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                day.format(fmtDayTitle).replace("..", "."), color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(C.Divider))
        when {
            events.isEmpty() -> {
                Box(
                    if (fill) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().height(36.dp),
                    contentAlignment = if (fill) Alignment.Center else Alignment.CenterStart,
                ) {
                    Text("Keine Termine", color = C.TextDim, fontSize = 19.sp)
                }
            }
            fill -> {
                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    items(events) { e -> AgendaRow(e, day) }
                }
            }
            else -> {
                for (e in events.take(4)) AgendaRow(e, day)
                if (events.size > 4) {
                    Text("+ ${events.size - 4} weitere", color = C.TextSoft, fontSize = 17.sp, modifier = Modifier.padding(start = 22.dp, top = 2.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Wetter

private fun signed(t: Double): String {
    val r = Math.round(t)
    return if (r > 0) "+$r°" else "$r°"
}

/** Wetter in einer Zeile: jetzt links, die nächsten 3 Tage rechts. */
@Composable
private fun WeatherCard(state: DaylaState, today: LocalDate, modifier: Modifier) {
    val w = state.weather
    Row(modifier.glass().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (w == null) {
            Text(
                if (state.weatherError != null) "Wetter nicht verfügbar" else "Wetter wird geladen …",
                color = C.TextDim, fontSize = 20.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
            )
        } else {
            WeatherNow(state, w, today)
        }
    }
}

@Composable
private fun RowScope.WeatherNow(state: DaylaState, w: Weather.Now, today: LocalDate) {
        WeatherGlyph(w.code, w.isDay, Modifier.size(84.dp), animated = true)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("${Math.round(w.temp)}°", color = C.Text, fontSize = 58.sp, fontWeight = FontWeight.Medium, maxLines = 1, lineHeight = 62.sp)
            Text(Weather.describe(w.code), color = C.Text, fontSize = 17.sp, maxLines = 2, lineHeight = 20.sp, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, null, tint = C.TextSoft, modifier = Modifier.size(16.dp))
                Text(
                    Weather.shortName(state.settings.place), color = C.TextSoft, fontSize = 15.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp),
                )
            }
        }
        val next = w.days.filter { it.date.isAfter(today) }.take(3)
        Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 8.dp).background(C.Divider))
        for (d in next) {
            Column(Modifier.width(66.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, DE).take(2), color = C.Text, fontSize = 18.sp)
                WeatherGlyph(d.code, true, Modifier.size(44.dp), animated = true)
                Text(signed(d.max), color = C.Text, fontSize = 20.sp, maxLines = 1)
            }
        }
}

// ---------------------------------------------------------------- Als Nächstes

private fun relDay(d: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, d)) {
    0L -> "Heute"
    1L -> "Morgen"
    2L -> "Übermorgen"
    else -> d.format(fmtShortDay).replace("..", ".")
}

private fun upNextLabel(e: Event, now: LocalDateTime): String {
    val today = now.toLocalDate()
    if (e.allDay) {
        val d = if (e.start.toLocalDate().isBefore(today)) today else e.start.toLocalDate()
        return "${relDay(d, today)} · ganztägig"
    }
    if (e.start <= now && e.end > now) return "Jetzt · bis ${e.end.format(fmtTime)}"
    return "${relDay(e.start.toLocalDate(), today)} · ${e.start.format(fmtTime)}"
}

/** Die nächsten Termine über alle Tage, inkl. Müllabfuhr. */
@Composable
private fun UpNextCard(events: List<Event>, now: LocalDateTime, modifier: Modifier) {
    val list = remember(events, now) {
        events.filter { if (it.end > it.start) it.end > now else it.start >= now }
            .sortedWith(compareBy<Event>({ it.start }, { !it.allDay }, { it.title }))
            .take(12)
    }
    Column(modifier.glass().padding(start = 18.dp, end = 16.dp, top = 10.dp, bottom = 6.dp)) {
        Text("Als Nächstes", color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Medium, modifier = Modifier.height(36.dp).padding(top = 4.dp))
        if (list.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Keine anstehenden Termine", color = C.TextDim, fontSize = 19.sp)
            }
        } else {
            // Nur so viele Einträge, wie ganz hineinpassen (nichts halb abgeschnitten)
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val fit = (maxHeight / 54.dp).toInt().coerceAtLeast(1)
                Column {
                    for (e in list.take(fit)) {
                        val accent = if (e.waste) wasteColor(e.title, Color(e.color)) else Color(e.color)
                        Row(Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(5.dp).height(38.dp).clip(RoundedCornerShape(3.dp)).background(accent))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(upNextLabel(e, now), color = C.TextSoft, fontSize = 15.sp, maxLines = 1, lineHeight = 18.sp)
                                Text(e.title, color = C.Text, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 24.sp)
                            }
                            if (e.waste) {
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Filled.Delete, null, tint = accent, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Müllabfuhr

@Composable
private fun WasteBand(bins: List<Event>, modifier: Modifier) {
    val color = wasteColor(bins.first().title, Color(bins.first().color))
    Row(
        modifier.glass(border = color.copy(alpha = 0.85f)).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Delete, null, tint = color, modifier = Modifier.size(38.dp))
        Spacer(Modifier.width(18.dp))
        Text("Müllabfuhr heute:", color = C.TextSoft, fontSize = 24.sp, maxLines = 1)
        Spacer(Modifier.width(10.dp))
        Text(
            bins.joinToString(" · ") { it.title }, color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        for (e in bins.take(4)) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(18.dp).clip(CircleShape).background(wasteColor(e.title, Color(e.color))))
        }
    }
}
