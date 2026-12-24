package com.gaebriu.oiko.widget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.glance.action.ActionParameters
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gaebriu.oiko.MainActivity
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.Goal
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.setOikoContent
import com.gaebriu.oiko.ui.ReachedCardHost
import com.gaebriu.oiko.ui.goals.reachedHaptic
import com.gaebriu.oiko.ui.rememberCardMillis
import com.gaebriu.oiko.ui.sheets.MovementSheet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The widgets' +: the register sheet over the home screen, in a transparent activity. It never shows what a balance has. */
class RegisterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val balanceId = intent.getLongExtra(balanceKey.name, 0).takeIf { it != 0L }
        setOikoContent { RegisterOverHome(balanceId, onDone = ::finish, onOpenApp = ::openApp) }
    }

    companion object {
        /** Set by a goal's widget: money in, on that goal's balance. */
        val balanceKey = ActionParameters.Key<Long>("balance")
    }
}

/** Opens the app from one of the widgets' own activities, which close. */
fun Activity.openApp() {
    startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    finish()
}

@Composable
private fun RegisterOverHome(balanceId: Long?, onDone: () -> Unit, onOpenApp: () -> Unit) {
    val context = LocalContext.current
    val container = context.container
    val overview = container.repository.overview.collectAsStateWithLifecycle(initialValue = null).value ?: return
    var sheet by rememberSaveable { mutableStateOf(true) }
    var saving by remember { mutableStateOf<Job?>(null) }
    var reached by remember { mutableStateOf<Goal?>(null) }

    if (sheet) {
        // The widget can be older than the data: the last balance may be gone by now.
        if (overview.active.isEmpty()) {
            LaunchedEffect(Unit) { onOpenApp() }
            return
        }
        MovementSheet(
            type = if (balanceId == null) MovementType.OUT else MovementType.IN,
            balanceId = balanceId?.takeIf { id -> overview.active.any { it.balance.id == id } },
            overview = overview,
            onDismiss = { sheet = false },
        ) { movement -> saving = container.appScope.launch { container.repository.addMovement(movement) } }
        return
    }

    val haptic = LocalHapticFeedback.current
    val cardMillis = rememberCardMillis()
    LaunchedEffect(Unit) {
        saving?.join() // a goal this one reached is in the queue once it is saved
        while (true) {
            reached = container.repository.reachedGoals.tryReceive().getOrNull() ?: break
            launch { reachedHaptic(haptic, context) }
            delay(cardMillis)
            reached = null
            delay(300) // the card slides away
        }
        onDone()
    }
    // The card floats over the home screen, so a tap next to it only gets it out of the way.
    val close = stringResource(R.string.action_close)
    Box(
        Modifier.fillMaxSize().semantics { contentDescription = close }.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDone,
        ),
    ) { ReachedCardHost(reached, overview) { onOpenApp() } }
}
