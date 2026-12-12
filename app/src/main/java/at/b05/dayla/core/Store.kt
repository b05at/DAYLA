package at.b05.dayla.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Einstellungen als JSON-Datei im privaten App-Ordner (Android: filesDir, Linux: ~/.config/dayla)
 * und Zwischenspeicher der zuletzt geladenen Kalenderdaten (für einen Start ohne Netz).
 */
class Store(private val dir: File, private val cacheDir: File) {

    private val file get() = File(dir, "settings.json")

    fun load(): Settings = try {
        if (file.exists()) fromJson(JSONObject(file.readText())) else Settings()
    } catch (e: Exception) {
        Settings()
    }

    fun save(s: Settings) {
        dir.mkdirs()
        val tmp = File(dir, "settings.json.tmp")
        tmp.writeText(toJson(s).toString(2))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    // ---- Zwischenspeicher (rohe iCal-Texte je Kalender) ----

    private fun key(id: String): String =
        MessageDigest.getInstance("SHA-1").digest(id.toByteArray()).joinToString("") { "%02x".format(it) }

    fun putCache(id: String, texts: List<String>) {
        try {
            val d = File(cacheDir, "cal").apply { mkdirs() }
            File(d, key(id) + ".json").writeText(JSONArray(texts).toString())
        } catch (_: Exception) {
        }
    }

    fun getCache(id: String): List<String>? = try {
        val f = File(File(cacheDir, "cal"), key(id) + ".json")
        if (!f.exists()) null else JSONArray(f.readText()).let { a -> List(a.length()) { a.getString(it) } }
    } catch (e: Exception) {
        null
    }

    companion object {
        fun toJson(s: Settings): JSONObject = JSONObject().apply {
            put("sources", JSONArray().apply {
                s.sources.forEach { src ->
                    put(JSONObject().apply {
                        put("id", src.id)
                        put("type", src.type.name)
                        put("name", src.name)
                        put("url", src.url)
                        put("user", src.user)
                        put("password", src.password)
                        put("color", src.color)
                        put("waste", src.waste)
                        put("enabled", src.enabled)
                        put("calendars", JSONArray().apply {
                            src.calendars.forEach { c ->
                                put(JSONObject().apply {
                                    put("href", c.href)
                                    put("name", c.name)
                                    put("color", c.color)
                                    put("enabled", c.enabled)
                                    put("waste", c.waste)
                                })
                            }
                        })
                    })
                }
            })
            put("place", JSONObject().apply {
                put("name", s.place.name)
                put("lat", s.place.lat)
                put("lon", s.place.lon)
            })
            put("upNext", s.upNext)
        }

        fun fromJson(o: JSONObject): Settings {
            val sources = mutableListOf<CalendarSource>()
            val arr = o.optJSONArray("sources") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val j = arr.getJSONObject(i)
                val cals = mutableListOf<CalInfo>()
                val ca = j.optJSONArray("calendars") ?: JSONArray()
                for (k in 0 until ca.length()) {
                    val c = ca.getJSONObject(k)
                    cals += CalInfo(
                        href = c.optString("href"),
                        name = c.optString("name"),
                        color = c.optLong("color", Palette.first()),
                        enabled = c.optBoolean("enabled", true),
                        waste = c.optBoolean("waste", false),
                    )
                }
                sources += CalendarSource(
                    id = j.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    type = runCatching { SourceType.valueOf(j.optString("type")) }.getOrDefault(SourceType.ICS),
                    name = j.optString("name"),
                    url = j.optString("url"),
                    user = j.optString("user"),
                    password = j.optString("password"),
                    color = j.optLong("color", Palette.first()),
                    waste = j.optBoolean("waste", false),
                    enabled = j.optBoolean("enabled", true),
                    calendars = cals,
                )
            }
            val p = o.optJSONObject("place")
            val place = if (p != null) WeatherPlace(p.optString("name", "Wien"), p.optDouble("lat", 48.2085), p.optDouble("lon", 16.3721))
            else Settings().place
            return Settings(sources, place, upNext = o.optBoolean("upNext", false))
        }
    }
}
