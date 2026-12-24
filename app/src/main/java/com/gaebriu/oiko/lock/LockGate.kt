package com.gaebriu.oiko.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import com.gaebriu.oiko.R
import com.gaebriu.oiko.ui.components.announced

/**
 * The app, or the lock screen in its place. While locked the app is not even composed: its sheets and menus are
 * windows of their own, which a cover could not hide. What it saves (the open screen, a form) is back after unlocking.
 */
@Composable
fun LockGate(lock: AppLock, shut: Boolean, content: @Composable () -> Unit) {
    val saved = rememberSaveableStateHolder()
    if (shut) LockScreen(lock) else saved.SaveableStateProvider("app", content)
}

@Composable
private fun LockScreen(lock: AppLock) {
    val context = LocalContext.current
    val title = stringResource(R.string.lock_prompt)
    var error by remember { mutableStateOf<String?>(null) }
    fun ask() {
        error = null
        authenticate(context, lock, title, onError = { error = it })
    }

    // Opens by itself once each time the app comes on screen. Not on every resume: cancelling would open it again.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            lifecycle.withResumed { if (!lock.prompting) ask() }
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_launcher_monochrome),
                    contentDescription = null,
                    // Launchers crop an icon to the middle 72 of its 108 units. The scale does the same here.
                    modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.extraLargeIncreased).size(112.dp).scale(108f / 72f),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(stringResource(R.string.lock_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Button(::ask, contentPadding = ButtonDefaults.MediumContentPadding) { Text(stringResource(R.string.action_unlock)) }
                error?.let { Text(it, Modifier.announced(), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
            }
        }
    }
}
