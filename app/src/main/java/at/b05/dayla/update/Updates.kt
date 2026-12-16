package at.b05.dayla.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import at.b05.dayla.BuildConfig
import at.b05.dayla.MainActivity
import at.b05.dayla.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Updates wie bei HOLOPIX: beim Start still prüfen, alle 6 Stunden im Hintergrund prüfen und bei
 * einer neuen Version benachrichtigen. Installiert wird in den Einstellungen über den System-Installer.
 */
object Updates {
    var update by mutableStateOf<UpdateInfo?>(null)
        private set
    var progress by mutableStateOf<Float?>(null)
        private set
    var message by mutableStateOf<String?>(null)

    const val EXTRA_OPEN_SETTINGS = "open_settings"

    private fun prefs(c: Context) = c.getSharedPreferences("dayla", Context.MODE_PRIVATE)
    fun isAuto(c: Context) = prefs(c).getBoolean("auto_update", true)
    fun setAuto(c: Context, on: Boolean) = prefs(c).edit().putBoolean("auto_update", on).apply()

    suspend fun check(c: Context, silent: Boolean) {
        try {
            update = Updater(c).check()
            message = if (update == null && !silent) "DAYLA ist aktuell (${BuildConfig.VERSION_NAME})" else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!silent) message = e.message ?: "Update-Prüfung fehlgeschlagen"
        }
    }

    suspend fun install(c: Context) {
        val u = update ?: return
        val up = Updater(c)
        if (!up.canInstall()) {
            message = "Bitte „Unbekannte Apps installieren“ für DAYLA erlauben und erneut tippen"
            up.openInstallPermissionSettings()
            return
        }
        progress = 0f
        try {
            up.install(up.download(u) { p -> progress = p })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = "Update fehlgeschlagen: ${e.message}"
        } finally {
            progress = null
        }
    }

    /** Hintergrundprüfung alle 6 Stunden; benachrichtigt einmal je neuer Version. */
    fun startPeriodic(c: Context, scope: CoroutineScope) {
        scope.launch {
            while (isActive) {
                if (isAuto(c)) {
                    try {
                        val info = Updater(c).check()
                        update = info
                        if (info != null && prefs(c).getString("notified", "") != info.version) {
                            notify(c, info)
                            prefs(c).edit().putString("notified", info.version).apply()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
                delay(6 * 3600_000L)
            }
        }
    }

    private fun notify(c: Context, info: UpdateInfo) {
        try {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("dayla_update", "Updates", NotificationManager.IMPORTANCE_DEFAULT))
            val intent = Intent(c, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_SETTINGS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pi = PendingIntent.getActivity(c, 3, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            nm.notify(
                2,
                NotificationCompat.Builder(c, "dayla_update")
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("DAYLA ${info.version} verfügbar")
                    .setContentText("Antippen zum Installieren")
                    .setContentIntent(pi).setAutoCancel(true).build(),
            )
        } catch (_: SecurityException) {
            // Benachrichtigungen nicht erlaubt – Update bleibt in den Einstellungen sichtbar
        }
    }
}
