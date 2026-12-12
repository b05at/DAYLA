package at.b05.dayla.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import at.b05.dayla.core.DaylaState

/**
 * Oberste Ebene (Android und Linux): Dashboard oder Einstellungen.
 * [settingsOpen] liegt beim Aufrufer, damit Android die Zurück-Taste behandeln kann.
 */
@Composable
fun DaylaRoot(
    state: DaylaState,
    settingsOpen: MutableState<Boolean>,
    platformSection: @Composable () -> Unit,
) {
    DaylaTheme {
        if (settingsOpen.value) {
            SettingsScreen(state, onClose = { settingsOpen.value = false }, platformSection = platformSection)
        } else {
            DesignScale {
                Dashboard(state, onSettings = { settingsOpen.value = true })
            }
        }
    }
}
