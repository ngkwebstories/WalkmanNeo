package com.walkman.neo

import android.app.Application
import com.walkman.neo.data.db.AppDatabase
import com.walkman.neo.data.prefs.AppSettings
import com.walkman.neo.data.repository.LibraryRepository
import com.walkman.neo.data.scanner.Mp3Scanner
import com.walkman.neo.playback.PlayerController
import com.walkman.neo.playback.SleepTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class WalkmanApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Manual DI container shared by the Activity, ViewModels and PlaybackService (same process). */
class AppContainer(val app: Application) {
    val settings = AppSettings(app)
    val database = AppDatabase.build(app)
    val repository = LibraryRepository(app, database, Mp3Scanner(app), settings)
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val sleepTimer = SleepTimer(mainScope)
    val playerController = PlayerController(app, settings)
}
