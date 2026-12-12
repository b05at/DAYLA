package at.b05.dayla.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import at.b05.dayla.core.DaylaState
import at.b05.dayla.core.Store
import at.b05.dayla.ui.DaylaRoot
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import javax.imageio.ImageIO
import kotlin.system.exitProcess

private fun appIcon(): BitmapPainter? = try {
    Updater::class.java.getResourceAsStream("/dayla.png")?.use { BitmapPainter(ImageIO.read(it).toComposeImageBitmap()) }
} catch (e: Throwable) { null }

/**
 * DAYLA für Linux. Startet im Vollbild (F11 wechselt, Esc verlässt Vollbild/Einstellungen, Strg+Q beendet).
 * Mit `--window` startet es im Fenster.
 */
fun main(args: Array<String>) {
    System.setProperty("awt.useSystemAAFontSettings", "on")
    val state = DaylaState(Store(Dirs.config, Dirs.cache), MainScope())
    val icon = appIcon()

    application {
        LaunchedEffect(Unit) { state.start() }
        val settingsOpen = remember { mutableStateOf(state.settings.sources.isEmpty()) }
        val ws = rememberWindowState(
            placement = if ("--window" in args) WindowPlacement.Floating else WindowPlacement.Fullscreen,
            size = DpSize(1500.dp, 1000.dp),
        )
        Window(
            onCloseRequest = ::exitApplication,
            state = ws,
            title = "DAYLA",
            icon = icon,
            onPreviewKeyEvent = { e ->
                if (e.type != KeyEventType.KeyDown) false else when {
                    e.key == Key.F11 -> {
                        ws.placement = if (ws.placement == WindowPlacement.Fullscreen) WindowPlacement.Floating else WindowPlacement.Fullscreen
                        true
                    }
                    e.key == Key.Escape && settingsOpen.value -> { settingsOpen.value = false; true }
                    e.key == Key.Escape && ws.placement == WindowPlacement.Fullscreen -> { ws.placement = WindowPlacement.Floating; true }
                    e.key == Key.Q && e.isCtrlPressed -> { exitApplication(); true }
                    e.key == Key.F5 -> { state.refreshNow(); true }
                    else -> false
                }
            },
        ) {
            DaylaRoot(state, settingsOpen) { LinuxSection() }
        }
    }
}

/** Version, Autostart und Updates (GitHub-Releases, Installation per pkexec). */
@Composable
private fun LinuxSection() {
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<Updater.Info?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var autostart by remember { mutableStateOf(Autostart.enabled) }

    LaunchedEffect(Unit) {
        try {
            info = Updater.check()
        } catch (_: Exception) {
        }
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp)
    ) {
        Text("DAYLA ${Updater.current}", fontSize = 16.sp)
        Text("F11 Vollbild · Esc zurück · F5 aktualisieren · Strg+Q beenden", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Beim Anmelden starten", modifier = Modifier.weight(1f))
            Switch(checked = autostart, onCheckedChange = { runCatching { Autostart.set(it) }; autostart = Autostart.enabled })
        }
        val i = info
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (i != null) {
                Button(enabled = progress == null, onClick = {
                    progress = 0f
                    status = "Lade ${i.version} …"
                    scope.launch {
                        val err = Updater.install(i) { p -> progress = p }
                        progress = null
                        if (err == null) {
                            status = "Installiert – DAYLA startet neu …"
                            Sh.spawn(System.getProperty("dayla.launcher") ?: "/usr/bin/dayla")
                            exitProcess(0)
                        } else {
                            status = err
                        }
                    }
                }) { Text("Update ${i.version} installieren") }
            } else {
                OutlinedButton(onClick = {
                    status = "Suche nach Updates …"
                    scope.launch {
                        status = try {
                            info = Updater.check()
                            if (info == null) "DAYLA ist aktuell." else null
                        } catch (e: Exception) {
                            "Suche fehlgeschlagen: ${e.message}"
                        }
                    }
                }) { Text("Nach Updates suchen") }
            }
            Spacer(Modifier.width(12.dp))
            status?.let { Text(it, fontSize = 13.sp) }
        }
        progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
    }
}
