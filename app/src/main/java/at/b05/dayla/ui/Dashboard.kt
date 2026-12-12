package at.b05.dayla.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
private val fmtHeaderDate = DateTimeFormatter.ofPattern("EE, d. MMMM yyyy", DE)   // Mo., 26. Mai 2025
private val fmtDayTitle = DateTimeFormatter.ofPattern("EEEE, d. MMMM", DE)       // Montag, 26. Mai
private val fmtMonth = DateTimeFormatter.ofPattern("MMMM yyyy", DE)              // Mai 2025
private val fmtShortDay = DateTimeFormatter.ofPattern("EE, d. MMMM", DE)         // Do., 29. Mai
private val fmtTime = DateTimeFormatter.ofPattern("HH:mm", DE)

private val cardShape = RoundedCornerShape(22.dp)

private fun Modifier.card() = this
    .clip(cardShape)
    .background(C.Card)
    .border(1.dp, C.CardBorder, cardShape)

private fun Modifier.tap(onClick: () -> Unit) = clickable(
    interactionSource = MutableInteractionSource(), indication = null, onClick = onClick,
)

/** Das Dashboard im Entwurfsmaß (1000 dp hoch, siehe [DesignScale]). */
@Composable
fun Dashboard(state: DaylaState, onSettings: () -> Unit) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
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

    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(C.BgTop, C.BgBottom)))) {
        Canvas(Modifier.fillMaxWidth().height(200.dp)) { drawHeaderMountains(size.height) }

        val portrait = LocalPortrait.current
        val calEvents = remember(state.events) { state.events.filter { !it.waste } } // Müll nur in „Als Nächstes“ und im Band
        val calendar: @Composable (Modifier) -> Unit = { m ->
            CalendarCard(
                modifier = m,
                events = calEvents,
                today = today,
                selected = selected,
                month = month,
                portrait = portrait,
                onSelect = { touched(); selected = it; if (YearMonth.from(it) != month) month = YearMonth.from(it) },
                onMonth = { touched(); month = month.plusMonths(it.toLong()) },
            )
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 28.dp)) {
            Header(now, portrait, onToday = { touched(); selected = today; month = YearMonth.from(today) }, onSettings = onSettings)
            Spacer(Modifier.height(30.dp))
            if (portrait) {
                calendar(Modifier.fillMaxWidth().weight(1f))
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth().height(470.dp)) {
                    if (state.settings.upNext) {
                        Column(Modifier.width(400.dp).fillMaxHeight()) { WeatherCard(state, today) }
                        Spacer(Modifier.width(24.dp))
                        UpNextCard(state.events, now, Modifier.weight(1f).fillMaxHeight())
                    } else {
                        Column(Modifier.fillMaxWidth().fillMaxHeight()) { WeatherCard(state, today) }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    calendar(Modifier.weight(1f).fillMaxHeight())
                    Spacer(Modifier.width(24.dp))
                    Column(Modifier.width(336.dp).fillMaxHeight()) {
                        if (state.settings.upNext) {
                            WeatherCard(state, today, compact = true)
                            Spacer(Modifier.height(20.dp))
                            UpNextCard(state.events, now, Modifier.fillMaxWidth().weight(1f))
                        } else {
                            WeatherCard(state, today)
                        }
                    }
                }
            }
            // Müllabfuhr nur am Abholtag einblenden
            val todayWaste = remember(state.events, today) {
                state.events.filter { it.waste && it.occursOn(today) }.distinctBy { it.title }
            }
            if (todayWaste.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                WasteBanner(todayWaste, Modifier.fillMaxWidth().height(116.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- Kopfzeile

@Composable
private fun Header(now: LocalDateTime, portrait: Boolean, onToday: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(116.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            now.format(fmtTime),
            color = C.Text, fontSize = if (portrait) 100.sp else 112.sp, fontWeight = FontWeight.Medium, letterSpacing = (-2).sp,
            maxLines = 1,
        )
        Spacer(Modifier.width(if (portrait) 26.dp else 44.dp))
        Box(Modifier.width(3.dp).height(92.dp).background(C.TextSoft.copy(alpha = 0.8f), RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(if (portrait) 26.dp else 48.dp))
        Text(
            now.format(fmtHeaderDate).replace("..", "."),
            color = C.Text, fontSize = if (portrait) 34.sp else 44.sp, fontWeight = FontWeight.Normal,
            maxLines = if (portrait) 2 else 1, overflow = TextOverflow.Ellipsis, lineHeight = if (portrait) 40.sp else 52.sp,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(16.dp))
        HeaderButton(Icons.Filled.CalendarMonth, onToday)
        Spacer(Modifier.width(28.dp))
        HeaderButton(Icons.Filled.Settings, onSettings)
    }
}

@Composable
private fun HeaderButton(icon: ImageVector, onClick: () -> Unit) {
    Box(Modifier.size(76.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = C.Text, modifier = Modifier.size(56.dp))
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
    portrait: Boolean,
    onSelect: (LocalDate) -> Unit,
    onMonth: (Int) -> Unit,
) {
    val firstCell = month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weeks = ((ChronoUnit.DAYS.between(firstCell, month.atEndOfMonth()) / 7) + 1).toInt()
    val lastCell = firstCell.plusDays(weeks * 7L - 1)

    // Termine je Tag des sichtbaren Rasters
    val byDay: Map<LocalDate, List<Event>> = remember(events, firstCell, weeks) {
        val m = HashMap<LocalDate, MutableList<Event>>()
        for (e in events) {
            var d = maxOf(e.start.toLocalDate(), firstCell)
            val endDay = if (e.end > e.start) e.end.minusNanos(1).toLocalDate() else e.start.toLocalDate()
            val last = minOf(endDay, lastCell)
            while (!d.isAfter(last)) {
                m.getOrPut(d) { ArrayList() } += e
                d = d.plusDays(1)
            }
        }
        m
    }

    val grid: @Composable (Modifier) -> Unit = { m ->
        MonthGrid(m, month, firstCell, weeks, byDay, today, selected, onSelect, onMonth)
    }
    val dayEvents = byDay[selected] ?: events.filter { it.occursOn(selected) }
    if (portrait) {
        Column(modifier.card()) {
            grid(Modifier.fillMaxWidth().weight(1.25f).padding(start = 32.dp, end = 32.dp, top = 22.dp, bottom = 10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
            DayAgenda(selected, dayEvents, Modifier.fillMaxWidth().weight(1f), headerHeight = 66.dp)
        }
    } else {
        Row(modifier.card()) {
            grid(Modifier.weight(1.32f).fillMaxHeight().padding(start = 32.dp, end = 26.dp, top = 22.dp, bottom = 14.dp))
            Box(Modifier.width(1.dp).fillMaxHeight().background(C.Divider))
            DayAgenda(selected, dayEvents, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun MonthGrid(
    modifier: Modifier,
    month: YearMonth,
    firstCell: LocalDate,
    weeks: Int,
    byDay: Map<LocalDate, List<Event>>,
    today: LocalDate,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onMonth: (Int) -> Unit,
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(62.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CalendarMonth, null, tint = C.Text, modifier = Modifier.size(46.dp))
            Spacer(Modifier.width(26.dp))
            Text(
                "Kalender", color = C.Text, fontSize = 34.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Box(Modifier.size(52.dp).clip(CircleShape).clickable { onMonth(-1) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.ChevronLeft, "Vormonat", tint = C.Text, modifier = Modifier.size(44.dp))
            }
            Text(
                month.format(fmtMonth), color = C.Text, fontSize = 27.sp,
                modifier = Modifier.widthIn(min = 190.dp).padding(horizontal = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, softWrap = false,
            )
            Box(Modifier.size(52.dp).clip(CircleShape).clickable { onMonth(1) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.ChevronRight, "Nächster Monat", tint = C.Text, modifier = Modifier.size(44.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            for (d in DayOfWeek.values()) {
                Text(
                    d.getDisplayName(TextStyle.SHORT, DE).take(2), color = C.TextSoft, fontSize = 26.sp,
                    modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
            for (w in 0 until weeks) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    for (i in 0 until 7) {
                        val day = firstCell.plusDays(w * 7L + i)
                        DayCell(
                            day = day,
                            inMonth = YearMonth.from(day) == month,
                            isToday = day == today,
                            isSelected = day == selected,
                            dots = byDay[day].orEmpty().map { it.color }.distinct().take(3),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onSelect(day) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate, inMonth: Boolean, isToday: Boolean, isSelected: Boolean, dots: List<Long>,
    modifier: Modifier, onClick: () -> Unit,
) {
    Column(modifier.tap(onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val shape = RoundedCornerShape(12.dp)
        Box(
            Modifier.size(width = 84.dp, height = 50.dp)
                .then(
                    when {
                        isToday -> Modifier.clip(shape).background(C.Accent)
                        isSelected -> Modifier.border(2.dp, C.Accent.copy(alpha = 0.9f), shape)
                        else -> Modifier
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                day.dayOfMonth.toString(),
                color = when {
                    isToday -> Color.White
                    inMonth -> C.Text
                    else -> C.TextDim
                },
                fontSize = 32.sp,
                fontWeight = if (isToday) FontWeight.Medium else FontWeight.Normal,
            )
        }
        Spacer(Modifier.height(3.dp))
        Row(Modifier.height(10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (c in dots) Box(Modifier.size(10.dp).clip(CircleShape).background(Color(c)))
        }
    }
}

@Composable
private fun DayAgenda(day: LocalDate, events: List<Event>, modifier: Modifier, headerHeight: Dp = 128.dp) {
    val sorted = remember(events) { events.sortedWith(compareBy<Event>({ !it.allDay }, { it.start }, { it.title })) }
    Column(modifier.padding(start = 30.dp, end = 26.dp, top = 22.dp, bottom = 14.dp)) {
        Box(Modifier.fillMaxWidth().height(headerHeight), contentAlignment = Alignment.BottomStart) {
            Text(
                day.format(fmtDayTitle), color = C.Text, fontSize = 33.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
        if (sorted.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Keine Termine", color = C.TextDim, fontSize = 27.sp)
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(sorted) { e ->
                    AgendaItem(e, day)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
                }
            }
        }
    }
}

private fun timeLabel(e: Event, day: LocalDate): String {
    if (e.allDay) {
        val lastDay = e.end.minusNanos(1).toLocalDate()
        return if (lastDay.isAfter(e.start.toLocalDate())) "Ganztägig · bis ${lastDay.format(DateTimeFormatter.ofPattern("d. MMM", DE))}" else "Ganztägig"
    }
    val sDay = e.start.toLocalDate()
    val eDay = if (e.end > e.start) e.end.minusNanos(1).toLocalDate() else sDay
    return when {
        sDay == day && eDay == day -> if (e.end > e.start) "${e.start.format(fmtTime)} – ${e.end.format(fmtTime)}" else e.start.format(fmtTime)
        sDay == day -> "ab ${e.start.format(fmtTime)}"
        eDay == day -> "bis ${e.end.format(fmtTime)}"
        else -> "Ganztägig"
    }
}

@Composable
private fun AgendaItem(e: Event, day: LocalDate) {
    val accent = if (e.waste) wasteColor(e.title, Color(e.color)) else Color(e.color)
    Row(Modifier.fillMaxWidth().height(100.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(9.dp).height(70.dp).clip(RoundedCornerShape(5.dp)).background(accent))
        Spacer(Modifier.width(26.dp))
        Column(Modifier.weight(1f)) {
            Text(timeLabel(e, day), color = C.TextSoft, fontSize = 24.sp, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(e.title, color = C.Text, fontSize = 27.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val icon = eventIcon(e)
        if (icon != null) {
            Spacer(Modifier.width(12.dp))
            Icon(icon, null, tint = if (e.waste) accent else C.TextSoft, modifier = Modifier.size(38.dp))
        }
    }
}

// ---------------------------------------------------------------- Wetter

@Composable
private fun WeatherCard(state: DaylaState, today: LocalDate, compact: Boolean = false) {
    val w = state.weather
    Column(Modifier.fillMaxWidth().card().padding(horizontal = if (compact) 22.dp else 26.dp, vertical = if (compact) 18.dp else 24.dp)) {
        if (w == null) {
            Box(Modifier.fillMaxWidth().height(if (compact) 200.dp else 380.dp), contentAlignment = Alignment.Center) {
                Text(if (state.weatherError != null) "Wetter nicht verfügbar" else "Wetter wird geladen …", color = C.TextDim, fontSize = 24.sp)
            }
        } else if (compact) {
            WeatherCompact(state, w, today)
        } else {
            WeatherContent(state, w, today)
        }
    }
}

@Composable
private fun WeatherContent(state: DaylaState, w: Weather.Now, today: LocalDate) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            WeatherGlyph(w.code, w.isDay, Modifier.size(118.dp))
            Spacer(Modifier.width(14.dp))
            Text("${Math.round(w.temp)}°C", color = C.Text, fontSize = 80.sp, fontWeight = FontWeight.Normal, maxLines = 1)
        }
        Text(
            Weather.describe(w.code), color = C.Text, fontSize = 26.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.LocationOn, null, tint = C.TextSoft, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(6.dp))
            Text(Weather.shortName(state.settings.place), color = C.TextSoft, fontSize = 23.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
        Spacer(Modifier.height(18.dp))
        val next = w.days.filter { it.date.isAfter(today) }.take(3)
        Row(Modifier.fillMaxWidth().height(186.dp)) {
            next.forEachIndexed { i, d ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(C.Divider))
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, DE).take(2), color = C.Text, fontSize = 25.sp)
                    Spacer(Modifier.height(6.dp))
                    WeatherGlyph(d.code, true, Modifier.size(62.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("${Math.round(d.max)}°", color = C.Text, fontSize = 27.sp)
                    Text("${Math.round(d.min)}°", color = C.TextSoft, fontSize = 25.sp)
                }
            }
        }
    }
}

/** Kompaktes Wetter, wenn darunter „Als Nächstes“ angezeigt wird. */
@Composable
private fun WeatherCompact(state: DaylaState, w: Weather.Now, today: LocalDate) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            WeatherGlyph(w.code, w.isDay, Modifier.size(80.dp))
            Spacer(Modifier.width(10.dp))
            Text("${Math.round(w.temp)}°", color = C.Text, fontSize = 58.sp, maxLines = 1)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(Weather.describe(w.code), color = C.Text, fontSize = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 23.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocationOn, null, tint = C.TextSoft, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(Weather.shortName(state.settings.place), color = C.TextSoft, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
        Spacer(Modifier.height(10.dp))
        val next = w.days.filter { it.date.isAfter(today) }.take(3)
        Row(Modifier.fillMaxWidth().height(100.dp)) {
            next.forEachIndexed { i, d ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(C.Divider))
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, DE).take(2), color = C.Text, fontSize = 20.sp)
                    WeatherGlyph(d.code, true, Modifier.size(42.dp))
                    Text("${Math.round(d.max)}° / ${Math.round(d.min)}°", color = C.TextSoft, fontSize = 19.sp, maxLines = 1)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Als Nächstes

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
            .take(8)
    }
    Column(modifier.card().padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 8.dp)) {
        Text("Als Nächstes", color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
        if (list.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Keine anstehenden Termine", color = C.TextDim, fontSize = 21.sp)
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(list) { e ->
                    Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.CenterVertically) {
                        val accent = if (e.waste) wasteColor(e.title, Color(e.color)) else Color(e.color)
                        Box(Modifier.width(7.dp).height(48.dp).clip(RoundedCornerShape(4.dp)).background(accent))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(upNextLabel(e, now), color = C.TextSoft, fontSize = 18.sp, maxLines = 1)
                            Text(e.title, color = C.Text, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (e.waste) {
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Filled.Delete, null, tint = accent, modifier = Modifier.size(28.dp))
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(C.Divider))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Müllabfuhr

private fun relDay(d: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, d)) {
    0L -> "Heute"
    1L -> "Morgen"
    2L -> "Übermorgen"
    else -> d.format(fmtShortDay).replace("..", ".")
}

@Composable
private fun WasteBanner(bins: List<Event>, modifier: Modifier) {
    val color = wasteColor(bins.first().title, Color(bins.first().color))
    Box(
        modifier.clip(cardShape).background(Color(0xFF111B31))
            .border(3.dp, color.copy(alpha = 0.9f), cardShape)
    ) {
        SunsetLake(Modifier.fillMaxSize())
        Row(Modifier.fillMaxSize().padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            val shown = bins.take(3)
            Box(Modifier.width((60 + 26 * (shown.size - 1)).dp).height(64.dp), contentAlignment = Alignment.CenterStart) {
                shown.forEachIndexed { i, e ->
                    Box(Modifier.offset(x = (i * 26).dp)) {
                        BinBadge(wasteColor(e.title, Color(e.color)), filled = true, size = 60.dp)
                    }
                }
            }
            Spacer(Modifier.width(24.dp))
            Column(Modifier.weight(1f)) {
                Text("Müllabfuhr heute", color = C.TextSoft, fontSize = 20.sp)
                Text(
                    bins.joinToString(" · ") { it.title },
                    color = C.Text, fontSize = 34.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(380.dp)) // Landschaft rechts frei lassen
        }
    }
}

@Composable
private fun BinBadge(color: Color, filled: Boolean, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(if (filled) color else color.copy(alpha = 0.18f))
            .border(2.dp, color.copy(alpha = 0.9f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Delete, null, tint = if (filled) Color(0xFF111B31) else color, modifier = Modifier.size(size * 0.55f))
    }
}
