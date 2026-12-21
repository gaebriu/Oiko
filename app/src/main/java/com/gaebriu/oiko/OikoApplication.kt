package com.gaebriu.oiko

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.gaebriu.oiko.data.OikoDatabase
import com.gaebriu.oiko.data.OikoRepository
import com.gaebriu.oiko.data.SettingsStore
import kotlinx.coroutines.MainScope

class OikoApplication : Application() {
    val container by lazy { AppContainer(this) }
}

/** Hand-made dependency injection: one of each, created on first use. */
class AppContainer(context: Context) {
    private val database = Room.databaseBuilder(context, OikoDatabase::class.java, "oiko.db").build()
    val repository = OikoRepository(database.dao())
    val settings = SettingsStore(context)

    /** Writes run here, so closing a sheet or leaving a screen never cancels a save halfway. */
    val appScope = MainScope()
}

val Context.container: AppContainer get() = (applicationContext as OikoApplication).container
