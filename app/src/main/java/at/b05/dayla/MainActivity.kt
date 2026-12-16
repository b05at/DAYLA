package at.b05.dayla

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import at.b05.dayla.ui.DaylaRoot
import at.b05.dayla.update.Updates
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var settingsOpen: MutableState<Boolean>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val state = (application as DaylaApp).state
        val open = mutableStateOf(state.settings.sources.isEmpty() || intent.getBooleanExtra(Updates.EXTRA_OPEN_SETTINGS, false))
        settingsOpen = open

        // Wie bei HOLOPIX: beim Start still nach Updates suchen
        if (Updates.isAuto(this)) lifecycleScope.launch { Updates.check(this@MainActivity, silent = true) }
        // Benachrichtigungen für Update-Hinweise (Android 13+)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        setContent {
            BackHandler(enabled = open.value) { open.value = false }
            // Dashboard im Vollbild, Einstellungen mit System-Leisten (Tastatur, Zurück)
            LaunchedEffect(open.value) { systemBars(show = open.value) }
            Box(if (open.value) Modifier.fillMaxSize().background(Color(0xFF0B1630)).safeDrawingPadding() else Modifier.fillMaxSize()) {
                DaylaRoot(state, open) { UpdateSection() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(Updates.EXTRA_OPEN_SETTINGS, false)) settingsOpen?.value = true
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

/** Updates wie bei HOLOPIX: automatisch prüfen, „Jetzt prüfen“, „Version x installieren“. */
@Composable
private fun UpdateSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var auto by remember { mutableStateOf(Updates.isAuto(ctx)) }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Installierte Version: ${BuildConfig.VERSION_NAME} · Quelle: github.com/${BuildConfig.UPDATE_REPO}/releases",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Automatisch nach Updates suchen", modifier = Modifier.weight(1f))
            Switch(checked = auto, onCheckedChange = { auto = it; Updates.setAuto(ctx, it) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { scope.launch { Updates.check(ctx, silent = false) } }) { Text("Jetzt prüfen") }
            Updates.update?.let { u ->
                Button(enabled = Updates.progress == null, onClick = { scope.launch { Updates.install(ctx) } }) {
                    Text("Version ${u.version} installieren")
                }
            }
        }
        Updates.progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
        Updates.message?.let { Text(it, fontSize = 13.sp) }
    }
}
