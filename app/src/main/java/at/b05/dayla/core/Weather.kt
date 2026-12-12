package at.b05.dayla.core

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.time.LocalDate

/** Wetter von Open-Meteo (kostenlos, ohne Schlüssel). */
object Weather {

    data class Day(val date: LocalDate, val code: Int, val max: Double, val min: Double)
    data class Now(val temp: Double, val code: Int, val isDay: Boolean, val days: List<Day>)

    suspend fun load(place: WeatherPlace): Now {
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", place.lat.toString())
            .addQueryParameter("longitude", place.lon.toString())
            .addQueryParameter("current", "temperature_2m,weather_code,is_day")
            .addQueryParameter("daily", "weather_code,temperature_2m_max,temperature_2m_min")
            .addQueryParameter("timezone", "auto")
            .addQueryParameter("forecast_days", "5")
            .build()
        val o = JSONObject(Request.Builder().url(url).build().fetch())
        val c = o.getJSONObject("current")
        val d = o.getJSONObject("daily")
        val t = d.getJSONArray("time")
        val codes = d.getJSONArray("weather_code")
        val mx = d.getJSONArray("temperature_2m_max")
        val mn = d.getJSONArray("temperature_2m_min")
        val days = (0 until t.length()).map {
            Day(LocalDate.parse(t.getString(it)), codes.optInt(it), mx.optDouble(it), mn.optDouble(it))
        }
        return Now(c.optDouble("temperature_2m"), c.optInt("weather_code"), c.optInt("is_day", 1) == 1, days)
    }

    /**
     * Ortssuche für die Einstellungen. Die Open-Meteo-Suche findet nur reine Ortsnamen –
     * Eingaben wie „7350 Oberpullendorf, Burgenland“ werden deshalb schrittweise vereinfacht.
     */
    suspend fun search(input: String): List<WeatherPlace> {
        val q = input.trim()
        val tries = LinkedHashSet<String>()
        tries += q
        tries += q.substringBefore(',').trim()
        val words = q.split(',', ' ', ';', '/').map { it.trim() }.filter { it.length >= 2 && !it.all(Char::isDigit) }
        tries += words.joinToString(" ")
        tries += words.sortedByDescending { it.length }
        for (t in tries) {
            if (t.length < 2) continue
            val r = searchRaw(t)
            if (r.isNotEmpty()) return r
        }
        return emptyList()
    }

    private suspend fun searchRaw(name: String): List<WeatherPlace> {
        val url = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("name", name)
            .addQueryParameter("count", "8")
            .addQueryParameter("language", "de")
            .build()
        val o = JSONObject(Request.Builder().url(url).build().fetch())
        val arr = o.optJSONArray("results") ?: return emptyList()
        return (0 until arr.length()).map {
            val r = arr.getJSONObject(it)
            val region = listOf(r.optString("admin1"), r.optString("country")).filter { s -> s.isNotBlank() }.joinToString(", ")
            WeatherPlace(
                name = r.optString("name") + if (region.isNotBlank()) " ($region)" else "",
                lat = r.optDouble("latitude"),
                lon = r.optDouble("longitude"),
            )
        }
    }

    /** Kurzname ohne Region für die Anzeige. */
    fun shortName(p: WeatherPlace) = p.name.substringBefore(" (")

    fun describe(code: Int): String = when (code) {
        0 -> "Klar"
        1 -> "Überwiegend klar"
        2 -> "Teilweise bewölkt"
        3 -> "Bedeckt"
        45, 48 -> "Nebel"
        51, 53, 55 -> "Nieselregen"
        56, 57 -> "Gefrierender Niesel"
        61, 63 -> "Regen"
        65 -> "Starker Regen"
        66, 67 -> "Gefrierender Regen"
        71, 73 -> "Schneefall"
        75 -> "Starker Schneefall"
        77 -> "Schneegriesel"
        80, 81 -> "Regenschauer"
        82 -> "Heftige Schauer"
        85, 86 -> "Schneeschauer"
        95 -> "Gewitter"
        96, 99 -> "Gewitter mit Hagel"
        else -> "—"
    }
}
