@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package at.b05.dayla.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.dayla.core.DaylaState
import at.b05.dayla.core.CalDav
import at.b05.dayla.core.CalInfo
import at.b05.dayla.core.CalendarSource
import at.b05.dayla.core.ICal
import at.b05.dayla.core.IcsFeed
import at.b05.dayla.core.Palette
import at.b05.dayla.core.SourceType
import at.b05.dayla.core.Weather
import at.b05.dayla.core.WeatherPlace
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Einstellungen (gemeinsam für Android und Linux).
 * [platformSection] zeigt plattformspezifisches (Updates, Version).
 */
@Composable
fun SettingsScreen(state: DaylaState, onClose: () -> Unit, platformSection: @Composable () -> Unit) {
    var editing by remember { mutableStateOf<CalendarSource?>(null) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val e = editing
        if (e != null) {
            SourceEditor(
                initial = e,
                onCancel = { editing = null },
                onSave = { saved ->
                    val list = state.settings.sources
                    val newList = if (list.any { it.id == saved.id }) list.map { if (it.id == saved.id) saved else it } else list + saved
                    state.update(state.settings.copy(sources = newList))
                    editing = null
                },
            )
        } else {
            MainSettings(state, onClose, onEdit = { editing = it }, platformSection = platformSection)
        }
    }
}

@Composable
private fun Page(title: String, onBack: () -> Unit, backLabel: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, backLabel) }
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            TextButton(onClick = onBack) { Text(backLabel) }
        }
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 860.dp).fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun Box2(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

/** Farbauswahl: alle Farben direkt sichtbar, ein Tipp wählt (kein Rot wegen Rot-Grün-Schwäche). */
@Composable
private fun ColorPalette(selected: Long, onPick: (Long) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Farbe", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(2.dp))
        for (c in Palette) {
            val sel = c == selected
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                    .border(if (sel) 3.dp else 1.dp, if (sel) Color.White else Color(0x33FFFFFF), CircleShape)
                    .clickable { onPick(c) },
                contentAlignment = Alignment.Center,
            ) {
                if (sel) Icon(Icons.Filled.Check, "gewählt", tint = Color(0xFF0B1426), modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun MainSettings(
    state: DaylaState,
    onClose: () -> Unit,
    onEdit: (CalendarSource) -> Unit,
    platformSection: @Composable () -> Unit,
) {
    val s = state.settings
    fun updateSource(src: CalendarSource) = state.update(s.copy(sources = s.sources.map { if (it.id == src.id) src else it }))

    Page("Einstellungen", onClose, "Fertig") {
        Section("Kalender")
        if (s.sources.isEmpty()) {
            Text(
                "Noch kein Kalender verbunden. Füge ein CalDAV-Konto (z. B. Nextcloud, iCloud, Synology) oder einen " +
                    "Google Kalender bzw. Müllkalender per iCal-Link hinzu.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        for (src in s.sources) {
            Box2 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(src.name.ifBlank { "Kalender" }, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        Text(
                            if (src.type == SourceType.CALDAV) "CalDAV · ${src.user.ifBlank { src.url }}" else "iCal-Link",
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        )
                    }
                    Switch(checked = src.enabled, onCheckedChange = { updateSource(src.copy(enabled = it)) })
                    IconButton(onClick = { onEdit(src) }) { Icon(Icons.Filled.Edit, "Bearbeiten") }
                    IconButton(onClick = { state.update(s.copy(sources = s.sources.filter { it.id != src.id })) }) {
                        Icon(Icons.Filled.Delete, "Entfernen")
                    }
                }
                if (src.type == SourceType.ICS) {
                    ColorPalette(src.color, { updateSource(src.copy(color = it)) })
                    FilterChip(
                        selected = src.waste, onClick = { updateSource(src.copy(waste = !src.waste)) },
                        label = { Text("Müllkalender") },
                    )
                    state.errors[DaylaState.keyOf(src, null)]?.let { ErrorText(it) }
                } else {
                    if (src.calendars.isEmpty()) Text("Keine Kalender gefunden – Bearbeiten → Verbinden.", fontSize = 14.sp)
                    for (cal in src.calendars) {
                        CalendarRow(
                            cal = cal,
                            error = state.errors[DaylaState.keyOf(src, cal)],
                            onChange = { c -> updateSource(src.copy(calendars = src.calendars.map { if (it.href == c.href) c else it })) },
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onEdit(CalendarSource(type = SourceType.CALDAV, name = "", url = "")) }) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("CalDAV-Konto")
            }
            Button(onClick = { onEdit(CalendarSource(type = SourceType.ICS, name = "", url = "", color = Palette[(s.sources.size + 1) % Palette.size])) }) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Google / iCal-Link")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { state.refreshNow() }) {
                Icon(Icons.Filled.Refresh, null); Spacer(Modifier.width(6.dp)); Text("Jetzt aktualisieren")
            }
            Spacer(Modifier.width(12.dp))
            state.lastSync?.let {
                Text("Zuletzt: ${it.format(DateTimeFormatter.ofPattern("HH:mm"))} · ${state.events.size} Termine", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Section("Anzeige")
        Box2 {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("„Als Nächstes“-Liste", fontSize = 16.sp)
                    Text(
                        "Zeigt rechts unter dem Wetter die nächsten Termine. Der Kalender bleibt unverändert.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = s.upNext, onCheckedChange = { state.update(s.copy(upNext = it)) })
            }
        }

        Section("Wetter")
        WeatherPlaceEditor(state)

        Section("App")
        platformSection()
    }
}

@Composable
private fun ErrorText(msg: String) {
    Text("⚠ $msg", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
}

@Composable
private fun CalendarRow(cal: CalInfo, error: String?, onChange: (CalInfo) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = cal.enabled, onCheckedChange = { onChange(cal.copy(enabled = it)) })
            Box(Modifier.size(14.dp).clip(CircleShape).background(Color(cal.color)))
            Spacer(Modifier.width(10.dp))
            Text(cal.name, modifier = Modifier.weight(1f), maxLines = 1)
            FilterChip(selected = cal.waste, onClick = { onChange(cal.copy(waste = !cal.waste)) }, label = { Text("Müll") })
        }
        if (cal.enabled) ColorPalette(cal.color, { onChange(cal.copy(color = it)) }, Modifier.padding(start = 48.dp, bottom = 6.dp))
        error?.let { Box(Modifier.padding(start = 48.dp)) { ErrorText(it) } }
    }
}

@Composable
private fun WeatherPlaceEditor(state: DaylaState) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<WeatherPlace>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun choose(p: WeatherPlace) {
        state.update(state.settings.copy(place = p))
        msg = null
    }

    /** Suchen; bei [apply] wird der beste Treffer sofort übernommen (Alternativen bleiben wählbar). */
    fun runSearch(apply: Boolean, debounce: Boolean) {
        val q = query.trim()
        job?.cancel()
        if (q.length < 2) { results = emptyList(); return }
        job = scope.launch {
            if (debounce) delay(600)
            busy = true
            try {
                val r = Weather.search(q)
                results = r
                msg = if (r.isEmpty()) "Kein Ort gefunden – nur den Ortsnamen eingeben, z. B. „Oberpullendorf“" else null
                if (apply && r.isNotEmpty()) choose(r.first())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                msg = "Suche fehlgeschlagen: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    Box2 {
        Text("Aktueller Ort: ${state.settings.place.name}", fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                query,
                { query = it; runSearch(apply = false, debounce = true) },
                label = { Text("Ort suchen") }, singleLine = true, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch(apply = true, debounce = false) }),
            )
            Spacer(Modifier.width(10.dp))
            Button(enabled = query.isNotBlank(), onClick = { runSearch(apply = true, debounce = false) }) { Text("Übernehmen") }
            if (busy) {
                Spacer(Modifier.width(10.dp))
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        }
        msg?.let { ErrorText(it) }
        for (p in results) {
            val current = p == state.settings.place
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(if (current) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable { choose(p) }
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(p.name, modifier = Modifier.weight(1f))
                if (current) Text("✓ gewählt", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
            }
        }
        Text("Wetterdaten: Open-Meteo (kostenlos, ohne Konto)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------- Quelle bearbeiten

@Composable
private fun SourceEditor(initial: CalendarSource, onCancel: () -> Unit, onSave: (CalendarSource) -> Unit) {
    val scope = rememberCoroutineScope()
    val isDav = initial.type == SourceType.CALDAV
    var name by remember { mutableStateOf(initial.name) }
    var url by remember { mutableStateOf(initial.url) }
    var user by remember { mutableStateOf(initial.user) }
    var pass by remember { mutableStateOf(initial.password) }
    var waste by remember { mutableStateOf(initial.waste) }
    var calendars by remember { mutableStateOf(initial.calendars) }
    var busy by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Page(if (isDav) "CalDAV-Konto" else "Google Kalender / iCal-Link", onCancel, "Abbrechen") {
        if (isDav) {
            Text(
                "Server-Adresse des CalDAV-Kontos, z. B. https://cloud.example.at (Nextcloud), https://caldav.icloud.com " +
                    "(iCloud, mit app-spezifischem Passwort) oder direkt die Adresse eines Kalenders.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
            )
        } else {
            Text(
                "Google Kalender: im Browser auf calendar.google.com → Einstellungen → links den Kalender wählen → " +
                    "„Privatadresse im iCal-Format“ kopieren und hier einfügen.\n" +
                    "Müllkalender: den iCal-/ICS-Link deiner Gemeinde bzw. des Müllverbands einfügen und „Müllkalender“ aktivieren.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
            )
        }
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            url, { url = it }, label = { Text(if (isDav) "Server-Adresse" else "iCal-Link (https:// oder webcal://)") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        OutlinedTextField(
            user, { user = it }, label = { Text(if (isDav) "Benutzername" else "Benutzername (meist leer)") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            pass, { pass = it }, label = { Text(if (isDav) "Passwort / App-Passwort" else "Passwort (meist leer)") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        if (!isDav) {
            FilterChip(selected = waste, onClick = { waste = !waste }, label = { Text("Müllkalender (wird unten hervorgehoben)") })
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(enabled = url.isNotBlank() && !busy, onClick = {
                busy = true; error = null; info = null
                scope.launch {
                    try {
                        if (isDav) {
                            val found = CalDav.discover(url, user, pass)
                            // Bisherige Auswahl/Farben beibehalten
                            calendars = found.map { f -> initial.calendars.firstOrNull { it.href == f.href }?.copy(name = f.name) ?: f }
                            info = if (found.isEmpty()) "Verbunden, aber keine Terminkalender gefunden" else "${found.size} Kalender gefunden"
                        } else {
                            val text = IcsFeed.fetch(url, user, pass)
                            val today = LocalDate.now()
                            val n = ICal.parse(text, today.minusMonths(1).atStartOfDay(), today.plusMonths(12).atStartOfDay(), 0L, false).size
                            info = "Kalender gefunden: $n Termine im nächsten Jahr"
                            if (name.isBlank()) {
                                Regex("X-WR-CALNAME:(.*)").find(text)?.groupValues?.get(1)?.trim()?.let { name = ICal.unescape(it) }
                            }
                        }
                    } catch (e: Exception) {
                        error = e.message ?: e.javaClass.simpleName
                    }
                    busy = false
                }
            }) { Text(if (isDav) "Verbinden & Kalender suchen" else "Link prüfen") }
            Spacer(Modifier.width(12.dp))
            if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        error?.let { ErrorText(it) }

        if (isDav && calendars.isNotEmpty()) {
            HorizontalDivider()
            Text("Kalender anzeigen · „Müll“ markiert den Müllkalender", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            for (cal in calendars) {
                CalendarRow(cal, null) { c -> calendars = calendars.map { if (it.href == c.href) c else it } }
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            enabled = url.isNotBlank() && (!isDav || calendars.isNotEmpty()),
            onClick = {
                onSave(
                    initial.copy(
                        name = name.ifBlank { if (isDav) hostOf(url) else "Kalender" },
                        url = url.trim(), user = user.trim(), password = pass,
                        waste = waste, calendars = calendars,
                    )
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Speichern") }
        if (isDav && calendars.isEmpty()) {
            Text("Zum Speichern zuerst „Verbinden & Kalender suchen“.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun hostOf(url: String): String =
    CalDav.normalize(url).substringAfter("://").substringBefore('/').ifBlank { "CalDAV" }
