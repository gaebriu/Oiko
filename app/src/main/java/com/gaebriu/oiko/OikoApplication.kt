package com.gaebriu.oiko

import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.content.res.Configuration
import android.os.SystemClock
import androidx.room.Room
import com.gaebriu.oiko.data.OikoDatabase
import com.gaebriu.oiko.data.OikoRepository
import com.gaebriu.oiko.data.SettingsStore
import com.gaebriu.oiko.lock.AppLock
import com.gaebriu.oiko.widget.redrawWidgets
import com.gaebriu.oiko.widget.refreshWidgets
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class OikoApplication : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.appScope.launch { container.settings.takeThemeBack() }
        // Every change to the data goes through here, whatever screen made it. The first value repairs
        // what the widgets missed while the app was closed, such as a new language.
        container.appScope.launch {
            container.repository.overview.distinctUntilChanged().conflate().collect { refreshWidgets(this@OikoApplication) }
        }
    }

    /** The widgets' texts are written with the language and the font size of the moment. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        container.appScope.launch { redrawWidgets(this@OikoApplication) }
    }
}

/** Hand-made dependency injection: one of each, created on first use. */
class AppContainer(context: Context) {
    private val database = Room.databaseBuilder(context, OikoDatabase::class.java, "oiko.db").build()
    val repository = OikoRepository(database.dao())
    val settings = SettingsStore(context)
    val lock = AppLock(SystemClock::elapsedRealtime) { context.getSystemService(KeyguardManager::class.java).isDeviceSecure }

    /** Texts for the snackbar, from work that ends when the screen that asked for it can be gone or locked. */
    val notices = Channel<Int>(Channel.UNLIMITED)

    /** Writes run here, so closing a sheet or leaving a screen never cancels a save halfway. */
    val appScope = MainScope()
}

val Context.container: AppContainer get() = (applicationContext as OikoApplication).container
