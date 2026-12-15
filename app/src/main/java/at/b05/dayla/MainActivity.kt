package at.b05.dayla

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import at.b05.dayla.ui.DaylaRoot
import at.b05.dayla.update.AutoUpdate
import at.b05.dayla.update.Updater
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val state = (application as DaylaApp).state

        setContent {
            val open = rememberSaveable { mutableStateOf(state.settings.sources.isEmpty()) }
            BackHandler(enabled = open.value) { open.value = false }
            // Dashboard im Vollbild, Einstellungen mit System-Leisten (Tastatur, Zurück)
            LaunchedEffect(open.value) { systemBars(show = open.value) }
            Box(if (open.value) Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF0B1630)).safeDrawingPadding() else Modifier.fillMaxSize()) {
                DaylaRoot(state, open) { UpdateSection() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as DaylaApp).state.refreshNow()
    }

    private fun systemBars(show: Boolean) {
        val c = WindowCompat.getInsetsController(window, window.decorView)
        if (show) {
            c.show(WindowInsetsCompat.Type.systemBars())
        } else {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/** Version und Updates über GitHub-Releases. */
@Composable
private fun UpdateSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var auto by remember { mutableStateOf(AutoUpdate.isEnabled(ctx)) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp)
    ) {
        Text("DAYLA ${BuildConfig.VERSION_NAME}", fontSize = 16.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Automatisch aktualisieren", modifier = Modifier.weight(1f))
            Switch(checked = auto, onCheckedChange = { auto = it; AutoUpdate.setEnabled(ctx, it) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(enabled = !busy, onClick = {
                busy = true
                status = "Suche nach Updates …"
                scope.launch {
                    try {
                        val u = Updater(ctx)
                        val info = u.check()
                        if (info == null) {
                            status = "DAYLA ist aktuell."
                        } else {
                            status = "Lade ${info.version} …"
                            val f = u.download(info) { p -> status = "Lade ${info.version} … ${(p * 100).toInt()} %" }
                            status = "Installiere ${info.version} …"
                            AutoUpdate.installSession(ctx, f, info.version)
                        }
                    } catch (e: Exception) {
                        status = "Update fehlgeschlagen: ${e.message}"
                    }
                    busy = false
                }
            }) { Text("Nach Updates suchen") }
            Spacer(Modifier.width(12.dp))
            status?.let { Text(it, fontSize = 13.sp) }
        }
        AutoUpdate.pendingConfirm?.let { intent ->
            Button(onClick = { runCatching { ctx.startActivity(intent) } }) {
                Text("Update ${AutoUpdate.pendingVersion ?: ""} installieren")
            }
        }
        AutoUpdate.lastMessage?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
    }
}
