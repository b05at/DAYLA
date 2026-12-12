package at.b05.dayla.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/** Art einer Kalenderquelle. */
enum class SourceType { CALDAV, ICS }

/** Ein einzelner Kalender innerhalb eines CalDAV-Kontos. */
data class CalInfo(
    val href: String,
    val name: String,
    val color: Long,
    val enabled: Boolean = true,
    val waste: Boolean = false,
)

/**
 * Eine Kalenderquelle:
 *  - CALDAV: Konto (Nextcloud, iCloud, Synology, Radicale …) mit einem oder mehreren Kalendern
 *  - ICS: ein abonnierter Kalender per Link – z. B. Google Kalender („Privatadresse im iCal-Format“)
 *    oder der Müllkalender der Gemeinde
 */
data class CalendarSource(
    val id: String = UUID.randomUUID().toString(),
    val type: SourceType,
    val name: String,
    val url: String,
    val user: String = "",
    val password: String = "",
    /** Farbe für ICS-Quellen (CalDAV: je Kalender in [calendars]). */
    val color: Long = Palette.first(),
    val waste: Boolean = false,
    val enabled: Boolean = true,
    val calendars: List<CalInfo> = emptyList(),
)

data class WeatherPlace(val name: String, val lat: Double, val lon: Double)

data class Settings(
    val sources: List<CalendarSource> = emptyList(),
    val place: WeatherPlace = WeatherPlace("Wien", 48.2085, 16.3721),
    /** Zusätzliche Liste „Als Nächstes“ rechts unter dem (dann kompakten) Wetter. */
    val upNext: Boolean = false,
)

/** Ein (bereits aufgelöster) Termin – Wiederholungen sind schon einzelne Einträge. */
data class Event(
    val title: String,
    /** Beginn in lokaler Zeit (bei ganztägigen Terminen 00:00). */
    val start: LocalDateTime,
    /** Ende in lokaler Zeit (exklusiv). */
    val end: LocalDateTime,
    val allDay: Boolean,
    val color: Long,
    val waste: Boolean,
    val location: String = "",
) {
    /** Liegt der Termin (auch teilweise) an diesem Tag? */
    fun occursOn(day: LocalDate): Boolean {
        val dayStart = day.atStartOfDay()
        val dayEnd = day.plusDays(1).atStartOfDay()
        return if (end <= start) start.toLocalDate() == day else start < dayEnd && end > dayStart
    }
}

/**
 * Farben ohne Rot (Rot-Grün-Schwäche): Blau, Türkis, Violett, Gelb, Hellblau, Indigo, Braun, Grau.
 */
val Palette: List<Long> = listOf(
    0xFF1E88E5, 0xFF26A69A, 0xFF9575CD, 0xFFFFC107,
    0xFF4FC3F7, 0xFF5C6BC0, 0xFF8D6E63, 0xFF90A4AE,
)
