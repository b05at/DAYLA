package at.b05.dayla.core

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/**
 * Kleiner iCalendar-Leser (RFC 5545) für VEVENTs inkl. Wiederholungen (RRULE mit FREQ, INTERVAL,
 * COUNT, UNTIL, BYDAY, BYMONTHDAY, BYMONTH, BYSETPOS), EXDATE und geänderten Einzelterminen
 * (RECURRENCE-ID). Liefert Termine in der lokalen Zeitzone des Geräts.
 */
object ICal {

    data class Prop(val name: String, val params: Map<String, String>, val value: String)

    private class RawEvent(val props: MutableList<Prop> = mutableListOf()) {
        fun first(n: String) = props.firstOrNull { it.name == n }
        fun all(n: String) = props.filter { it.name == n }
    }

    /** Zeitpunkt aus dem iCal-Text: Datum (ganztägig) oder Datum+Uhrzeit in einer Zone. */
    data class IDate(val local: LocalDateTime, val zone: ZoneId, val dateOnly: Boolean) {
        fun toLocal(target: ZoneId): LocalDateTime =
            if (dateOnly) local else local.atZone(zone).withZoneSameInstant(target).toLocalDateTime()
    }

    fun unfold(text: String): List<String> {
        val out = ArrayList<String>()
        for (raw in text.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            if ((raw.startsWith(" ") || raw.startsWith("\t")) && out.isNotEmpty()) {
                out[out.size - 1] = out[out.size - 1] + raw.substring(1)
            } else if (raw.isNotEmpty()) {
                out += raw
            }
        }
        return out
    }

    fun parseLine(line: String): Prop? {
        // Name und Parameter enden am ersten ":" außerhalb von Anführungszeichen
        var inQ = false
        var colon = -1
        for (i in line.indices) {
            val c = line[i]
            if (c == '"') inQ = !inQ
            else if (c == ':' && !inQ) { colon = i; break }
        }
        if (colon < 0) return null
        val head = line.substring(0, colon)
        val value = line.substring(colon + 1)
        val parts = splitOutsideQuotes(head, ';')
        val name = parts.first().uppercase()
        val params = HashMap<String, String>()
        for (p in parts.drop(1)) {
            val eq = p.indexOf('=')
            if (eq > 0) params[p.substring(0, eq).uppercase()] = p.substring(eq + 1).trim('"')
        }
        return Prop(name, params, value)
    }

    private fun splitOutsideQuotes(s: String, sep: Char): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQ = false
        for (c in s) {
            when {
                c == '"' -> { inQ = !inQ; sb.append(c) }
                c == sep && !inQ -> { out += sb.toString(); sb.setLength(0) }
                else -> sb.append(c)
            }
        }
        out += sb.toString()
        return out
    }

    fun unescape(v: String): String = buildString {
        var i = 0
        while (i < v.length) {
            val c = v[i]
            if (c == '\\' && i + 1 < v.length) {
                when (val n = v[i + 1]) {
                    'n', 'N' -> append(' ')
                    else -> append(n)
                }
                i += 2
            } else {
                append(c); i++
            }
        }
    }.trim()

    private val DT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val D = DateTimeFormatter.ofPattern("yyyyMMdd")

    fun zoneOf(tzid: String?, fallback: ZoneId): ZoneId {
        if (tzid.isNullOrBlank()) return fallback
        val t = tzid.trim().removePrefix("/")
        runCatching { return ZoneId.of(t) }
        // Häufige Windows-/Outlook-Namen
        val win = mapOf(
            "W. Europe Standard Time" to "Europe/Vienna",
            "Central Europe Standard Time" to "Europe/Budapest",
            "Romance Standard Time" to "Europe/Paris",
            "Central European Standard Time" to "Europe/Warsaw",
            "GMT Standard Time" to "Europe/London",
            "UTC" to "UTC",
        )
        win[t]?.let { return ZoneId.of(it) }
        // z. B. "/citadel.org/20190101_1/Europe/Vienna"
        val tail = t.split('/').takeLast(2).joinToString("/")
        return runCatching { ZoneId.of(tail) }.getOrDefault(fallback)
    }

    fun parseDate(value: String, params: Map<String, String>, local: ZoneId): IDate? {
        val v = value.trim()
        return try {
            if (params["VALUE"].equals("DATE", true) || (v.length == 8 && v.all { it.isDigit() })) {
                IDate(LocalDate.parse(v.take(8), D).atStartOfDay(), local, true)
            } else if (v.endsWith("Z")) {
                IDate(LocalDateTime.parse(v.dropLast(1).take(15), DT), ZoneOffset.UTC, false)
            } else {
                IDate(LocalDateTime.parse(v.take(15), DT), zoneOf(params["TZID"], local), false)
            }
        } catch (e: Exception) {
            null
        }
    }

    /** ISO-8601-Dauer wie P1D, PT1H30M, -PT15M. */
    fun parseDuration(v: String): Duration? = try {
        val neg = v.startsWith("-")
        val s = v.removePrefix("-").removePrefix("+")
        var d = Duration.ZERO
        val m = Regex("P(?:(\\d+)W)?(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?").matchEntire(s)
        if (m == null) null else {
            val g = m.groupValues
            g[1].toLongOrNull()?.let { d = d.plusDays(it * 7) }
            g[2].toLongOrNull()?.let { d = d.plusDays(it) }
            g[3].toLongOrNull()?.let { d = d.plusHours(it) }
            g[4].toLongOrNull()?.let { d = d.plusMinutes(it) }
            g[5].toLongOrNull()?.let { d = d.plusSeconds(it) }
            if (neg) d.negated() else d
        }
    } catch (e: Exception) {
        null
    }

    /**
     * Alle Termine aus einem iCal-Text, die das Fenster [from, to) berühren.
     */
    fun parse(
        text: String,
        from: LocalDateTime,
        to: LocalDateTime,
        color: Long,
        waste: Boolean,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<Event> {
        val raws = ArrayList<RawEvent>()
        var cur: RawEvent? = null
        var depth = 0 // Verschachtelte Komponenten (VALARM) überspringen
        for (line in unfold(text)) {
            val up = line.uppercase()
            if (up.startsWith("BEGIN:")) {
                if (up == "BEGIN:VEVENT" && cur == null) { cur = RawEvent(); depth = 0 }
                else if (cur != null) depth++
                continue
            }
            if (up.startsWith("END:")) {
                if (up == "END:VEVENT" && cur != null && depth == 0) { raws += cur; cur = null }
                else if (cur != null && depth > 0) depth--
                continue
            }
            if (cur != null && depth == 0) parseLine(line)?.let { cur.props += it }
        }

        // Geänderte Einzeltermine (RECURRENCE-ID) je UID sammeln
        val overrides = HashMap<String, MutableSet<LocalDateTime>>()
        for (r in raws) {
            val rid = r.first("RECURRENCE-ID") ?: continue
            val uid = r.first("UID")?.value ?: continue
            val d = parseDate(rid.value, rid.params, zone) ?: continue
            overrides.getOrPut(uid) { HashSet() } += d.toLocal(zone)
        }

        val out = ArrayList<Event>()
        for (r in raws) {
            if (r.first("STATUS")?.value.equals("CANCELLED", true)) continue
            val dtStartP = r.first("DTSTART") ?: continue
            val start = parseDate(dtStartP.value, dtStartP.params, zone) ?: continue
            val title = r.first("SUMMARY")?.value?.let(::unescape)?.ifBlank { null } ?: "(Ohne Titel)"
            val location = r.first("LOCATION")?.value?.let(::unescape) ?: ""

            // Dauer bestimmen
            val endP = r.first("DTEND")
            val endD = endP?.let { parseDate(it.value, it.params, zone) }
            val duration: Duration = when {
                endD != null -> Duration.between(start.local.atZone(start.zone), endD.local.atZone(endD.zone))
                r.first("DURATION") != null -> parseDuration(r.first("DURATION")!!.value) ?: Duration.ZERO
                start.dateOnly -> Duration.ofDays(1)
                else -> Duration.ZERO
            }.let { if (it.isNegative) Duration.ZERO else it }

            val rrule = r.first("RRULE")?.value
            val isOverride = r.first("RECURRENCE-ID") != null

            fun emit(occStartInZone: LocalDateTime) {
                val s: LocalDateTime
                val e: LocalDateTime
                if (start.dateOnly) {
                    s = occStartInZone
                    e = occStartInZone.plus(duration)
                } else {
                    val zs = occStartInZone.atZone(start.zone)
                    s = zs.withZoneSameInstant(zone).toLocalDateTime()
                    e = zs.plus(duration).withZoneSameInstant(zone).toLocalDateTime()
                }
                val touches = if (e <= s) s >= from && s < to else s < to && e > from
                if (touches) out += Event(title, s, e, start.dateOnly, color, waste, location)
            }

            if (rrule == null || isOverride) {
                emit(start.local)
                continue
            }

            // Ausnahmen in der Zone des Termins (zum Vergleich mit den Vorkommen)
            val exdates = HashSet<LocalDateTime>()
            for (ex in r.all("EXDATE")) {
                for (v in ex.value.split(',')) {
                    val d = parseDate(v, ex.params, start.zone) ?: continue
                    exdates += if (start.dateOnly || d.dateOnly) d.local
                    else d.local.atZone(d.zone).withZoneSameInstant(start.zone).toLocalDateTime()
                }
            }
            val ov = r.first("UID")?.value?.let { overrides[it] } ?: emptySet()

            // Fenster in die Zone des Termins umrechnen (großzügig für die Dauer)
            val windowEnd = to.atZone(zone).withZoneSameInstant(start.zone).toLocalDateTime().plusDays(1)
            val windowStart = from.atZone(zone).withZoneSameInstant(start.zone).toLocalDateTime().minus(duration).minusDays(1)

            for (occ in Recurrence.expand(rrule, start, windowEnd)) {
                if (occ < windowStart) continue
                val day = occ.toLocalDate()
                if (occ in exdates || (start.dateOnly && day.atStartOfDay() in exdates)) continue
                val occInLocal = if (start.dateOnly) occ else occ.atZone(start.zone).withZoneSameInstant(zone).toLocalDateTime()
                if (occInLocal in ov || occ in ov) continue
                emit(occ)
            }
        }
        return out
    }
}

/** Auflösung von RRULEs. Arbeitet in der Wandzeit der Terminzone (Sommerzeit bleibt korrekt). */
object Recurrence {

    private val DAYS = mapOf(
        "MO" to DayOfWeek.MONDAY, "TU" to DayOfWeek.TUESDAY, "WE" to DayOfWeek.WEDNESDAY,
        "TH" to DayOfWeek.THURSDAY, "FR" to DayOfWeek.FRIDAY, "SA" to DayOfWeek.SATURDAY, "SU" to DayOfWeek.SUNDAY,
    )

    data class ByDay(val n: Int, val day: DayOfWeek)

    fun expand(rule: String, start: ICal.IDate, windowEnd: LocalDateTime): List<LocalDateTime> {
        val p = rule.split(';').mapNotNull {
            val i = it.indexOf('='); if (i > 0) it.substring(0, i).uppercase() to it.substring(i + 1) else null
        }.toMap()
        val freq = p["FREQ"]?.uppercase() ?: return listOf(start.local)
        val interval = p["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val count = p["COUNT"]?.toIntOrNull()
        val until: LocalDateTime? = p["UNTIL"]?.let { u ->
            val d = ICal.parseDate(u, emptyMap(), start.zone) ?: return@let null
            when {
                d.dateOnly -> d.local.plusDays(1).minusNanos(1) // ganzer Tag inklusive
                else -> d.local.atZone(d.zone).withZoneSameInstant(start.zone).toLocalDateTime()
            }
        }
        val byDay = p["BYDAY"]?.split(',')?.mapNotNull { s ->
            val t = s.trim().uppercase()
            val dow = DAYS[t.takeLast(2)] ?: return@mapNotNull null
            ByDay(t.dropLast(2).toIntOrNull() ?: 0, dow)
        }.orEmpty()
        val byMonthDay = p["BYMONTHDAY"]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()
        val byMonth = p["BYMONTH"]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()
        val bySetPos = p["BYSETPOS"]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()

        val dt0 = start.local
        val time = dt0.toLocalTime()
        val out = ArrayList<LocalDateTime>()
        var produced = 0
        val limitEnd = if (until != null && until < windowEnd) until else windowEnd

        fun daysInMonth(ym: YearMonth): List<LocalDate> {
            val res = ArrayList<LocalDate>()
            if (byDay.isNotEmpty()) {
                for (bd in byDay) {
                    val all = (1..ym.lengthOfMonth()).map { ym.atDay(it) }.filter { it.dayOfWeek == bd.day }
                    when {
                        bd.n == 0 -> res += all
                        bd.n > 0 -> all.getOrNull(bd.n - 1)?.let { res += it }
                        else -> all.getOrNull(all.size + bd.n)?.let { res += it }
                    }
                }
                if (byMonthDay.isNotEmpty()) {
                    val md = byMonthDay.map { if (it > 0) it else ym.lengthOfMonth() + it + 1 }
                    res.retainAll { it.dayOfMonth in md }
                }
            } else if (byMonthDay.isNotEmpty()) {
                for (d in byMonthDay) {
                    val day = if (d > 0) d else ym.lengthOfMonth() + d + 1
                    if (day in 1..ym.lengthOfMonth()) res += ym.atDay(day)
                }
            } else {
                if (dt0.dayOfMonth <= ym.lengthOfMonth()) res += ym.atDay(dt0.dayOfMonth)
            }
            return res
        }

        fun applySetPos(list: List<LocalDate>): List<LocalDate> {
            if (bySetPos.isEmpty()) return list
            val s = list.sorted()
            return bySetPos.mapNotNull { if (it > 0) s.getOrNull(it - 1) else s.getOrNull(s.size + it) }
        }

        var k = 0L
        loop@ while (k < 20000) {
            val candidates: List<LocalDate> = when (freq) {
                "DAILY" -> {
                    val d = dt0.toLocalDate().plusDays(k * interval)
                    if (d.atTime(time) > limitEnd) break@loop
                    listOf(d).filter { (byDay.isEmpty() || byDay.any { b -> b.day == it.dayOfWeek }) && (byMonth.isEmpty() || it.monthValue in byMonth) }
                }
                "WEEKLY" -> {
                    val weekStart = dt0.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(k * interval)
                    if (weekStart.atTime(time) > limitEnd) break@loop
                    val days = if (byDay.isEmpty()) listOf(dt0.dayOfWeek) else byDay.map { it.day }
                    applySetPos(days.distinct().map { weekStart.plusDays((it.value - 1).toLong()) })
                        .filter { byMonth.isEmpty() || it.monthValue in byMonth }
                }
                "MONTHLY" -> {
                    val ym = YearMonth.from(dt0).plusMonths(k * interval)
                    if (ym.atDay(1).atStartOfDay() > limitEnd) break@loop
                    if (byMonth.isNotEmpty() && ym.monthValue !in byMonth) emptyList() else applySetPos(daysInMonth(ym))
                }
                "YEARLY" -> {
                    val year = dt0.year + k * interval
                    if (LocalDate.of(year.toInt(), 1, 1).atStartOfDay() > limitEnd) break@loop
                    val months = if (byMonth.isNotEmpty()) byMonth else listOf(dt0.monthValue)
                    val res = ArrayList<LocalDate>()
                    for (m in months) res += daysInMonth(YearMonth.of(year.toInt(), m))
                    applySetPos(res)
                }
                else -> return listOf(dt0)
            }
            for (d in candidates.sorted()) {
                val occ = d.atTime(time)
                if (occ < dt0) continue
                if (until != null && occ > until) break@loop
                if (count != null && produced >= count) break@loop
                produced++
                if (occ > windowEnd) break@loop
                out += occ
            }
            if (count != null && produced >= count) break
            k++
        }
        // DTSTART zählt immer als erstes Vorkommen, auch wenn es nicht zur Regel passt
        if (out.isEmpty() || out.first() != dt0) {
            if (dt0 <= windowEnd && (count == null || count > 0) && dt0 !in out) out.add(0, dt0)
        }
        return out
    }
}
