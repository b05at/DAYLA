package at.b05.dayla

import android.app.Application
import at.b05.dayla.core.DaylaState
import at.b05.dayla.core.Store
import at.b05.dayla.update.Updates
import kotlinx.coroutines.MainScope

class DaylaApp : Application() {
    /** Ein Zustand für die ganze App (überlebt Drehen/Neuaufbau der Activity). */
    val state: DaylaState by lazy { DaylaState(Store(filesDir, cacheDir), MainScope()).also { it.start() } }

    override fun onCreate() {
        super.onCreate()
        Updates.startPeriodic(this, MainScope())
    }
}
