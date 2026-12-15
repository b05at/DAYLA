package at.b05.dayla.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Zustand des Dashboards: Einstellungen, Termine, Wetter. Lädt Kalender alle 10 Minuten
 * und das Wetter alle 30 Minuten neu. [scope] muss auf dem Haupt-Thread laufen.
 */
class DaylaState(private val store: Store, private val scope: CoroutineScope) {

    var settings by mutableStateOf(store.load())
        private set
    var events by mutableStateOf<List<Event>>(emptyList())
        private set
    var weather by mutableStateOf<Weather.Now?>(null)
        private set
    /** Fehlermeldungen je Kalender-Schlüssel (für die Einstellungen). */
    var errors by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var weatherError by mutableStateOf<String?>(null)
        private set
    var lastSync by mutableStateOf<LocalDateTime?>(null)
        private set

    private val calMutex = Mutex()
    private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch { loadFromCache() }
        scope.launch {
            while (isActive) {
                refreshCalendars()
                delay(10 * 60_000L)
            }
        }
        scope.launch {
            while (isActive) {
                refreshWeather()
                delay(30 * 60_000L)
            }
        }
    }

    fun update(s: Settings) {
        val placeChanged = s.place != settings.place
        settings = s
        store.save(s)
        scope.launch { refreshCalendars() }
        if (placeChanged) {
            weather = null // keine Werte des alten Orts anzeigen
            scope.launch { refreshWeather() }
        }
    }

    fun refreshNow() {
        scope.launch { refreshCalendars() }
        scope.launch { refreshWeather() }
    }

    private fun window(): Pair<LocalDateTime, LocalDateTime> {
        val today = LocalDate.now()
        return today.minusMonths(2).withDayOfMonth(1).atStartOfDay() to today.plusMonths(13).atStartOfDay()
    }

    /** Ein abzufragender Kalender (CalDAV-Kalender oder ICS-Link). */
    private data class Target(val key: String, val src: CalendarSource, val cal: CalInfo?) {
        val color get() = cal?.color ?: src.color
        val waste get() = cal?.waste ?: src.waste
    }

    private fun targets(s: Settings): List<Target> = s.sources.filter { it.enabled }.flatMap { src ->
        when (src.type) {
            SourceType.ICS -> listOf(Target(src.id, src, null))
            SourceType.CALDAV -> src.calendars.filter { it.enabled }.map { Target("${src.id}|${it.href}", src, it) }
        }
    }

    private suspend fun parseAll(texts: Map<Target, List<String>>): List<Event> = withContext(Dispatchers.Default) {
        val (from, to) = window()
        texts.flatMap { (t, list) ->
            list.flatMap { txt -> runCatching { ICal.parse(txt, from, to, t.color, t.waste) }.getOrDefault(emptyList()) }
        }.sortedWith(compareBy<Event>({ !it.allDay }, { it.start }, { it.title }))
    }

    private suspend fun loadFromCache() {
        val ts = targets(settings)
        val cached = withContext(Dispatchers.IO) { ts.associateWith { store.getCache(it.key) ?: emptyList() } }
        if (events.isEmpty()) events = parseAll(cached)
    }

    suspend fun refreshCalendars() { calMutex.withLock {
        val s = settings
        val (from, to) = window()
        val errs = HashMap<String, String>()
        val result = HashMap<Target, List<String>>()
        for (t in targets(s)) {
            try {
                val texts = when (t.src.type) {
                    SourceType.ICS -> listOf(IcsFeed.fetch(t.src.url, t.src.user, t.src.password))
                    SourceType.CALDAV -> CalDav.fetch(t.cal!!.href, t.src.user, t.src.password, from, to)
                }
                withContext(Dispatchers.IO) { store.putCache(t.key, texts) }
                result[t] = texts
            } catch (e: Exception) {
                errs[t.key] = e.message ?: e.javaClass.simpleName
                result[t] = withContext(Dispatchers.IO) { store.getCache(t.key) } ?: emptyList()
            }
        }
        // Einstellungen könnten sich inzwischen geändert haben – dann gilt der nächste Durchlauf
        if (s == settings) {
            events = parseAll(result)
            errors = errs
            lastSync = LocalDateTime.now()
        }
    } }

    suspend fun refreshWeather() {
        try {
            weather = Weather.load(settings.place)
            weatherError = null
        } catch (e: Exception) {
            weatherError = e.message ?: "Wetter nicht verfügbar"
        }
    }

    /** Nur für die Funktionsskizze: feste Beispieldaten statt Netz. */
    fun showPreview(settings: Settings, events: List<Event>, weather: Weather.Now) {
        this.settings = settings
        this.events = events
        this.weather = weather
    }

    /** Schlüssel für Fehleranzeige in den Einstellungen. */
    companion object {
        fun keyOf(src: CalendarSource, cal: CalInfo?) = if (cal == null) src.id else "${src.id}|${cal.href}"
    }
}
