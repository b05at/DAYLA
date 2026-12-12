package at.b05.dayla.desktop

import java.io.File
import java.util.concurrent.TimeUnit

/** Kleine Hilfen für Shell-Befehle. */
object Sh {
    private val path = (System.getenv("PATH") ?: "/usr/bin:/bin").split(':')
    fun has(cmd: String): Boolean = path.any { File(it, cmd).canExecute() }

    /** Befehl ausführen, Ausgabe zurückgeben (null bei Fehler, Zeitüberschreitung oder Exit-Code ≠ 0). */
    fun run(vararg cmd: String, timeoutMs: Long = 3000): String? = try {
        val p = ProcessBuilder(*cmd).redirectErrorStream(false).start()
        p.outputStream.close()
        val out = p.inputStream.bufferedReader().readText()
        if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) { p.destroyForcibly(); null }
        else if (p.exitValue() != 0) null else out.trim()
    } catch (e: Exception) {
        null
    }

    fun spawn(vararg cmd: String): Process? = try {
        ProcessBuilder(*cmd).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()
    } catch (e: Exception) { null }
}

/** XDG-Ordner: ~/.config/dayla, ~/.cache/dayla */
object Dirs {
    private val home = System.getProperty("user.home")
    private fun xdg(env: String, def: String) = File(System.getenv(env)?.takeIf { it.isNotBlank() } ?: "$home/$def", "dayla").apply { mkdirs() }
    val config: File get() = xdg("XDG_CONFIG_HOME", ".config")
    val cache: File get() = xdg("XDG_CACHE_HOME", ".cache")
}

/** Autostart über ~/.config/autostart/dayla.desktop */
object Autostart {
    private val file: File
        get() = File(System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() } ?: (System.getProperty("user.home") + "/.config"), "autostart/dayla.desktop")

    val enabled: Boolean get() = file.exists()

    fun set(on: Boolean) {
        if (!on) { file.delete(); return }
        file.parentFile.mkdirs()
        val exec = System.getProperty("dayla.launcher") ?: "/usr/bin/dayla"
        file.writeText(
            """
            [Desktop Entry]
            Type=Application
            Name=DAYLA
            Comment=Kalender-Dashboard
            Exec=$exec
            Icon=dayla
            Terminal=false
            X-GNOME-Autostart-enabled=true
            """.trimIndent() + "\n"
        )
    }
}
