package com.gaebriu.oiko

import android.content.res.Resources
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.gaebriu.oiko.data.Settings
import com.gaebriu.oiko.data.ThemeMode
import com.gaebriu.oiko.lock.LockGate
import com.gaebriu.oiko.ui.OikoApp
import com.gaebriu.oiko.ui.theme.OikoTheme
import com.gaebriu.oiko.widget.publishWidgetPreviews
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = container
        val lock = container.lock
        if (savedInstanceState == null) lock.opened()
        // Keep the system splash until the settings and the first overview are read, so the first frame
        // already shows the balances instead of an empty screen that fills a moment later.
        var ready = false
        // Whether the last composition was the lock screen. Coming back after a while, the window would first
        // draw what it had before; nothing is drawn until the two agree.
        var composedShut = false
        var enabled = false
        lifecycleScope.launch {
            container.settings.settings.first()
            container.repository.overview.first()
            ready = true
        }
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean = ready && composedShut == lock.shut(enabled)
        })
        lifecycleScope.launch {
            container.settings.settings.collect {
                enabled = it.lockEnabled
                // The card in the recent apps shows the balances, so it is blank while the lock is on.
                setRecentsScreenshotEnabled(!enabled)
                // Android draws the next start before the app can say its theme.
                splashScreen.setSplashScreenTheme(
                    when (it.theme) {
                        ThemeMode.SYSTEM -> Resources.ID_NULL
                        ThemeMode.LIGHT -> R.style.Theme_Oiko_Light
                        ThemeMode.DARK -> R.style.Theme_Oiko_Dark
                    },
                )
            }
        }
        setOikoContent { settings ->
            val shut = lock.shut(settings.lockEnabled)
            SideEffect { composedShut = shut; enabled = settings.lockEnabled }
            LockGate(lock, shut) { OikoApp() }
        }
        // Only decoration for the system's widget list: a phone that refuses it must not close the app.
        container.appScope.launch { runCatching { publishWidgetPreviews(applicationContext) }.onFailure { Log.w("Oiko", "Widget previews", it) } }
    }

    override fun onStart() {
        container.lock.returned()
        super.onStart()
    }

    override fun onStop() {
        super.onStop()
        container.lock.left()
    }
}

/** Sets [content] in the app's theme, light or dark as chosen in the settings. */
fun ComponentActivity.setOikoContent(content: @Composable (Settings) -> Unit) = setContent {
    val settings = container.settings.settings.collectAsStateWithLifecycle(initialValue = null).value ?: return@setContent
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    // The first style set here is used again when the phone changes mode, so it has to ask for the theme of that moment.
    val currentDark by rememberUpdatedState(dark)
    DisposableEffect(dark) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { currentDark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose {}
    }
    OikoTheme(dark) { content(settings) }
}
