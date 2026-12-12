package at.b05.dayla.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory

/**
 * CalDAV (RFC 4791): Kalender eines Kontos finden und Termine eines Zeitraums laden.
 * Getestet gegen die üblichen Server-Arten (Nextcloud/SabreDAV, iCloud, Radicale, Synology, Baïkal).
 */
object CalDav {

    private val XML = "application/xml; charset=utf-8".toMediaType()

    class DavResponse(val href: String, val props: Element?, val status: Int)

    /** Führt eine WebDAV-Anfrage aus und folgt Weiterleitungen, ohne die Methode zu ändern. */
    private suspend fun dav(method: String, url: String, auth: String?, depth: String, body: String): Pair<String, String> =
        withContext(Dispatchers.IO) {
            var u = url
            repeat(6) {
                val rb = Request.Builder().url(u)
                    .method(method, body.toRequestBody(XML))
                    .header("Depth", depth)
                    .header("User-Agent", Http.USER_AGENT)
                    .header("Content-Type", "application/xml; charset=utf-8")
                auth?.let { rb.header("Authorization", it) }
                Http.davClient.newCall(rb.build()).execute().use { r ->
                    if (r.code in 300..399) {
                        val loc = r.header("Location") ?: throw IOException("Weiterleitung ohne Ziel")
                        u = r.request.url.resolve(loc)?.toString() ?: throw IOException("Ungültige Weiterleitung")
                        return@use
                    }
                    if (r.code == 401) throw HttpException(401, "Anmeldung fehlgeschlagen (Benutzer/Passwort prüfen)")
                    if (r.code == 404) throw HttpException(404, "Adresse nicht gefunden")
                    if (!r.isSuccessful) throw HttpException(r.code, "Server antwortet mit HTTP ${r.code}")
                    return@withContext u to (r.body?.string() ?: "")
                }
            }
            throw IOException("Zu viele Weiterleitungen")
        }

    // ---- XML ----

    private fun local(n: Node): String = n.localName ?: n.nodeName.substringAfter(':')

    private fun children(e: Node?, name: String): List<Element> {
        if (e == null) return emptyList()
        val out = ArrayList<Element>()
        val nl = e.childNodes
        for (i in 0 until nl.length) {
            val c = nl.item(i)
            if (c is Element && local(c).equals(name, true)) out += c
        }
        return out
    }

    private fun child(e: Node?, name: String): Element? = children(e, name).firstOrNull()

    private fun descendant(e: Node?, name: String): Element? {
        if (e == null) return null
        val nl = e.childNodes
        for (i in 0 until nl.length) {
            val c = nl.item(i)
            if (c is Element) {
                if (local(c).equals(name, true)) return c
                descendant(c, name)?.let { return it }
            }
        }
        return null
    }

    fun parseMultistatus(xml: String): List<DavResponse> {
        val f = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        val doc = f.newDocumentBuilder().parse(xml.byteInputStream(Charsets.UTF_8))
        val root = doc.documentElement
        return children(root, "response").map { resp ->
            val href = child(resp, "href")?.textContent?.trim() ?: ""
            // Den propstat mit Status 200 bevorzugen
            val stats = children(resp, "propstat")
            val ok = stats.firstOrNull { (child(it, "status")?.textContent ?: "").contains(" 200") } ?: stats.firstOrNull()
            val code = Regex(" (\\d{3})").find(child(ok, "status")?.textContent ?: child(resp, "status")?.textContent ?: "")
                ?.groupValues?.get(1)?.toIntOrNull() ?: 200
            DavResponse(href, child(ok, "prop"), code)
        }
    }

    private fun abs(base: String, href: String): String =
        base.toHttpUrlOrNull()?.resolve(href)?.toString() ?: href

    // ---- Discovery ----

    private const val PROPFIND_START = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:" xmlns:c="urn:ietf:params:xml:ns:caldav">
  <d:prop><d:current-user-principal/><d:resourcetype/><c:calendar-home-set/></d:prop>
</d:propfind>"""

    private const val PROPFIND_HOME = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:" xmlns:c="urn:ietf:params:xml:ns:caldav">
  <d:prop><c:calendar-home-set/></d:prop>
</d:propfind>"""

    private const val PROPFIND_CALS = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:" xmlns:c="urn:ietf:params:xml:ns:caldav" xmlns:a="http://apple.com/ns/ical/">
  <d:prop><d:resourcetype/><d:displayname/><a:calendar-color/><c:supported-calendar-component-set/></d:prop>
</d:propfind>"""

    /** Sucht alle Terminkalender des Kontos. [url] darf Server-, Principal- oder Kalender-Adresse sein. */
    suspend fun discover(url: String, user: String, password: String): List<CalInfo> {
        val auth = Http.basic(user, password)
        val start = normalize(url)

        val (base1, xml1) = try {
            dav("PROPFIND", start, auth, "0", PROPFIND_START)
        } catch (e: HttpException) {
            // Nur Servername angegeben → /.well-known/caldav versuchen
            if (e.code == 404 || e.code == 405) {
                val wk = start.toHttpUrlOrNull()?.resolve("/.well-known/caldav")?.toString() ?: throw e
                dav("PROPFIND", wk, auth, "0", PROPFIND_START)
            } else throw e
        }
        val r1 = parseMultistatus(xml1).firstOrNull()

        // Direkt eine Kalender-Adresse?
        if (r1 != null && child(child(r1.props, "resourcetype"), "calendar") != null) {
            val cals = listCalendars(base1, auth, "0")
            if (cals.isNotEmpty()) return cals
        }

        var home = descendant(child(r1?.props, "calendar-home-set"), "href")?.textContent?.trim()
        if (home == null) {
            val principal = descendant(child(r1?.props, "current-user-principal"), "href")?.textContent?.trim()
                ?: throw IOException("Kein CalDAV-Konto unter dieser Adresse gefunden")
            val (b2, xml2) = dav("PROPFIND", abs(base1, principal), auth, "0", PROPFIND_HOME)
            home = descendant(child(parseMultistatus(xml2).firstOrNull()?.props, "calendar-home-set"), "href")?.textContent?.trim()
                ?.let { abs(b2, it) }
                ?: throw IOException("Keine Kalender-Sammlung gefunden")
        } else {
            home = abs(base1, home)
        }
        return listCalendars(home, auth, "1")
    }

    private suspend fun listCalendars(url: String, auth: String?, depth: String): List<CalInfo> {
        val (base, xml) = dav("PROPFIND", url, auth, depth, PROPFIND_CALS)
        var i = 0
        return parseMultistatus(xml).mapNotNull { r ->
            val props = r.props ?: return@mapNotNull null
            if (child(child(props, "resourcetype"), "calendar") == null) return@mapNotNull null
            // Nur Kalender mit Terminen (keine reinen Aufgabenlisten)
            val comps = children(child(props, "supported-calendar-component-set"), "comp").map { it.getAttribute("name").uppercase() }
            if (comps.isNotEmpty() && "VEVENT" !in comps) return@mapNotNull null
            val name = child(props, "displayname")?.textContent?.trim()?.ifBlank { null }
                ?: r.href.trimEnd('/').substringAfterLast('/')
            val color = parseColor(child(props, "calendar-color")?.textContent) ?: Palette[i % Palette.size]
            i++
            CalInfo(href = abs(base, r.href), name = name, color = color)
        }
    }

    /** "#RRGGBB" oder "#RRGGBBAA" → ARGB */
    fun parseColor(s: String?): Long? {
        val h = s?.trim()?.removePrefix("#") ?: return null
        if (h.length != 6 && h.length != 8) return null
        val rgb = h.take(6).toLongOrNull(16) ?: return null
        return 0xFF000000 or rgb
    }

    fun normalize(url: String): String {
        var u = url.trim()
        if (u.startsWith("webcal://", true)) u = "https://" + u.substring(9)
        if (u.startsWith("webcals://", true)) u = "https://" + u.substring(10)
        if (!u.contains("://")) u = "https://$u"
        return u
    }

    // ---- Termine laden ----

    private val UTC_FMT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")

    /** Lädt die iCal-Texte aller Termine im Zeitraum. */
    suspend fun fetch(calUrl: String, user: String, password: String, from: LocalDateTime, to: LocalDateTime): List<String> {
        val z = ZoneId.systemDefault()
        val s = from.atZone(z).withZoneSameInstant(ZoneOffset.UTC).format(UTC_FMT)
        val e = to.atZone(z).withZoneSameInstant(ZoneOffset.UTC).format(UTC_FMT)
        val body = """<?xml version="1.0" encoding="utf-8"?>
<c:calendar-query xmlns:d="DAV:" xmlns:c="urn:ietf:params:xml:ns:caldav">
  <d:prop><c:calendar-data/></d:prop>
  <c:filter><c:comp-filter name="VCALENDAR"><c:comp-filter name="VEVENT"><c:time-range start="$s" end="$e"/></c:comp-filter></c:comp-filter></c:filter>
</c:calendar-query>"""
        val (_, xml) = dav("REPORT", calUrl, Http.basic(user, password), "1", body)
        return parseMultistatus(xml).mapNotNull { child(it.props, "calendar-data")?.textContent?.takeIf { t -> t.isNotBlank() } }
    }
}

/** Abonnierte Kalender per Link (Google „Privatadresse im iCal-Format“, Müllkalender der Gemeinde …). */
object IcsFeed {
    suspend fun fetch(url: String, user: String, password: String): String {
        val rb = Request.Builder().url(CalDav.normalize(url)).header("User-Agent", Http.USER_AGENT)
        Http.basic(user, password)?.let { rb.header("Authorization", it) }
        val text = rb.build().fetch()
        if (!text.contains("BEGIN:VCALENDAR", ignoreCase = true)) throw IOException("Unter dem Link liegt kein Kalender (iCal)")
        return text
    }
}
