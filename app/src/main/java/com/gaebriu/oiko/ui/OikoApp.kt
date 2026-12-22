package com.gaebriu.oiko.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.Goal
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.ui.balances.BalanceScreen
import com.gaebriu.oiko.ui.balances.BalancesScreen
import com.gaebriu.oiko.ui.balances.EditBalanceScreen
import com.gaebriu.oiko.ui.components.FitText
import com.gaebriu.oiko.ui.goals.EditGoalScreen
import com.gaebriu.oiko.ui.goals.GoalReachedCard
import com.gaebriu.oiko.ui.goals.GoalScreen
import com.gaebriu.oiko.ui.goals.GoalsScreen
import com.gaebriu.oiko.ui.goals.reachedHaptic
import com.gaebriu.oiko.ui.settings.License
import com.gaebriu.oiko.ui.settings.LicenseScreen
import com.gaebriu.oiko.ui.settings.SettingsScreen
import com.gaebriu.oiko.ui.sheets.AdjustSheet
import com.gaebriu.oiko.ui.sheets.EditAdjustSheet
import com.gaebriu.oiko.ui.sheets.MovementSheet
import com.gaebriu.oiko.ui.transactions.TransactionsScreen
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object BalancesRoute : NavKey
@Serializable data object TransactionsRoute : NavKey
@Serializable data object GoalsRoute : NavKey
@Serializable data class BalanceRoute(val id: Long) : NavKey
/** Creates a balance when [id] is null. */
@Serializable data class EditBalanceRoute(val id: Long? = null) : NavKey
@Serializable data class GoalRoute(val id: Long) : NavKey
@Serializable data object SettingsRoute : NavKey
@Serializable data class LicenseRoute(val license: License) : NavKey
/** Creates a goal when [id] is null; [reopen] opens a reached one again. */
@Serializable data class EditGoalRoute(val id: Long? = null, val reopen: Boolean = false) : NavKey

private enum class Tab(val route: NavKey, @StringRes val label: Int, @DrawableRes val icon: Int) {
    Balances(BalancesRoute, R.string.nav_balances, R.drawable.ic_account_balance_wallet),
    Transactions(TransactionsRoute, R.string.nav_transactions, R.drawable.ic_receipt_long),
    Goals(GoalsRoute, R.string.nav_goals, R.drawable.ic_flag),
}

/** An open sheet: a new transaction, or [editing] one. */
private data class SheetRequest(val type: MovementType, val balanceId: Long?, val editing: Movement? = null)

/** What screens ask of the app: moving around, opening the register sheets and offering Undo. */
class AppActions(
    val open: (NavKey) -> Unit,
    /** Removes [route] from the back stack, wherever it is, so a late call never pops another screen. */
    val close: (NavKey) -> Unit,
    /** Opens the register sheet on [type] (ADJUST opens "Acertar saldo"), starting on a balance or the first one. */
    val register: (type: MovementType, balanceId: Long?) -> Unit,
    /** Opens the same sheets filled in, to change or delete a transaction. */
    val edit: (Movement) -> Unit,
    /** Shows [message] with "Undo", which runs [restore]. */
    val undo: (message: String, restore: suspend () -> Unit) -> Unit,
    val snackbar: SnackbarHostState,
)

val LocalActions = staticCompositionLocalOf<AppActions> { error("OikoApp provides the actions") }
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The Short Navigation Bar draws over the screens, so tab screens leave room for it. */
private val TabBarHeight = 64.dp

@Composable
fun tabInsets(): WindowInsets = ScaffoldDefaults.contentWindowInsets.add(WindowInsets(bottom = TabBarHeight))

/**
 * Material fade through between tabs: the old screen is gone before the new one arrives, so two
 * titles never overlap. Tweens, because a spring cannot wait for the other one to finish.
 */
private val fadeThrough = (
    fadeIn(tween(210, delayMillis = 90, easing = LinearOutSlowInEasing)) +
        scaleIn(tween(210, delayMillis = 90, easing = LinearOutSlowInEasing), initialScale = 0.92f)
    ) togetherWith fadeOut(tween(90, easing = FastOutLinearInEasing))

/** Into and out of a balance or a goal: a crossfade, so the shape, name and value fly between the two screens. */
private val crossfade: ContentTransform
    get() = fadeIn(spring(stiffness = 800f)) togetherWith fadeOut(spring(stiffness = 1600f))

private val detailTransitions =
    NavDisplay.transitionSpec { crossfade } +
        NavDisplay.popTransitionSpec { crossfade } +
        NavDisplay.predictivePopTransitionSpec { crossfade }

/** How long the "goal reached" card stays: 4 s, or more if the system's accessibility settings ask for it. */
@Composable
fun rememberCardMillis(): Long {
    val accessibility = LocalAccessibilityManager.current
    return remember(accessibility) { accessibility?.calculateRecommendedTimeoutMillis(4000, containsText = true, containsControls = true) ?: 4000 }
}

/** The "goal reached" card, at the top of whatever screen is open. */
@Composable
fun ReachedCardHost(goal: Goal?, overview: Overview?, onOpen: (Long) -> Unit) {
    // Keeps the goal while the card slides away.
    var shown by remember { mutableStateOf(goal) }
    if (goal != null) shown = goal
    AnimatedVisibility(
        visible = goal != null,
        enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { -it },
        exit = slideOutVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { -it },
    ) {
        val current = shown ?: return@AnimatedVisibility
        val currency = overview?.find(current.balanceId)?.balance?.currency ?: return@AnimatedVisibility
        GoalReachedCard(current, currency, onClick = { onOpen(current.id) }, Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

@Composable
fun OikoApp() {
    val container = LocalContext.current.container
    val repository = container.repository
    val overview by repository.overview.collectAsStateWithLifecycle(initialValue = null)
    val backStack = rememberNavBackStack(BalancesRoute)
    val currentTab = Tab.entries.firstOrNull { it.route == backStack.lastOrNull() }
    // The bar keeps the last tab lit while it slides away under a balance.
    var litTab by remember { mutableStateOf(Tab.Balances) }
    if (currentTab != null) litTab = currentTab

    val snackbar = remember { SnackbarHostState() }
    // shortcut: an open sheet closes if the activity is recreated (theme or font change); make it saveable if that bites.
    var sheet by remember { mutableStateOf<SheetRequest?>(null) }
    val undoLabel = stringResource(R.string.action_undo)
    val actions = remember(backStack, undoLabel) {
        AppActions(
            // A route is only once in the stack: a double tap, or the card of a goal already open below, brings it up.
            open = {
                // Undoing a transaction after its balance changed currency would bring back a wrong amount.
                if (it is EditBalanceRoute) snackbar.currentSnackbarData?.dismiss()
                backStack.remove(it)
                backStack.add(it)
            },
            close = { backStack.remove(it) },
            register = { type, id -> sheet = SheetRequest(type, id) },
            edit = { sheet = SheetRequest(it.type, it.balanceId, it) },
            undo = { message, restore ->
                container.appScope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(message, undoLabel, duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) restore()
                }
            },
            snackbar = snackbar,
        )
    }

    val resources = LocalResources.current
    LaunchedEffect(resources) { for (notice in container.notices) snackbar.showSnackbar(resources.getString(notice)) }

    var reached by remember { mutableStateOf<Goal?>(null) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val cardMillis = rememberCardMillis()
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        // Only while the app is on screen: a goal reached from outside waits in the queue.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            for (goal in repository.reachedGoals) {
                try {
                    snapshotFlow { sheet }.first { it == null } // a sheet would hide the card
                } catch (e: CancellationException) {
                    repository.reachedGoals.trySend(goal) // left the app with the sheet open: back in the queue
                    throw e
                }
                if (backStack.lastOrNull() == GoalRoute(goal.id)) continue // that screen plays the moment itself
                try {
                    reached = goal
                    launch { reachedHaptic(haptic, context) }
                    delay(cardMillis)
                } finally {
                    reached = null
                }
            }
        }
    }

    CompositionLocalProvider(LocalActions provides actions) {
        Box(Modifier.fillMaxSize()) {
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedScope provides this) {
                    NavDisplay(
                        backStack = backStack,
                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
                        transitionSpec = { fadeThrough },
                        popTransitionSpec = { fadeThrough },
                        predictivePopTransitionSpec = { fadeThrough },
                        entryProvider = entryProvider {
                            entry<BalancesRoute> { BalancesScreen(overview) }
                            entry<TransactionsRoute> { TransactionsScreen(overview) }
                            entry<GoalsRoute> { GoalsScreen(overview) }
                            entry<BalanceRoute>(metadata = detailTransitions) { BalanceScreen(it.id, overview) }
                            entry<EditBalanceRoute>(metadata = detailTransitions) { EditBalanceScreen(it.id, overview) }
                            entry<GoalRoute>(metadata = detailTransitions) { GoalScreen(it.id, overview, covered = sheet != null) }
                            entry<EditGoalRoute>(metadata = detailTransitions) { EditGoalScreen(it.id, it.reopen, overview) }
                            entry<SettingsRoute>(metadata = detailTransitions) { SettingsScreen() }
                            entry<LicenseRoute>(metadata = detailTransitions) { LicenseScreen(it.license) }
                        },
                    )
                }
            }
            AnimatedVisibility(
                visible = currentTab != null,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it },
                exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it },
            ) {
                ShortNavigationBar {
                    Tab.entries.forEach { tab ->
                        ShortNavigationBarItem(
                            selected = tab == litTab,
                            onClick = {
                                snackbar.currentSnackbarData?.dismiss()
                                // Balances is home: other tabs sit on top of it, so Back always returns there.
                                while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                if (tab != Tab.Balances) backStack.add(tab.route)
                            },
                            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                            label = { FitText(stringResource(tab.label)) },
                        )
                    }
                }
            }
        }

        ReachedCardHost(reached, overview) { reached = null; actions.open(GoalRoute(it)) }

        val open = sheet
        val current = overview
        if (open != null && current != null && (open.editing != null || current.active.isNotEmpty())) {
            val (type, balanceId, editing) = open
            val close = { sheet = null }
            val deleted = stringResource(R.string.movement_deleted)
            val save = { movement: Movement ->
                container.appScope.launch { if (editing == null) repository.addMovement(movement) else repository.updateMovement(movement) }
                Unit
            }
            val delete = {
                if (editing != null) container.appScope.launch {
                    repository.deleteMovement(editing)
                    actions.undo(deleted) { repository.restoreMovement(editing) }
                }
                Unit
            }
            if (editing != null && type == MovementType.ADJUST) {
                EditAdjustSheet(editing, current, onDismiss = close, onDelete = delete, onSave = save)
            } else if (type == MovementType.ADJUST) {
                AdjustSheet(balanceId, current, onDismiss = close) { id, delta ->
                    save(Movement(type = MovementType.ADJUST, balanceId = id, amount = delta, date = LocalDate.now(), createdAt = 0))
                }
            } else {
                MovementSheet(type, balanceId, current, onDismiss = close, editing = editing, onDelete = delete, onSave = save)
            }
        }
    }
}
