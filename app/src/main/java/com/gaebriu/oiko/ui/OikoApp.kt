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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.ui.balances.BalanceScreen
import com.gaebriu.oiko.ui.balances.BalancesScreen
import com.gaebriu.oiko.ui.balances.EditBalanceScreen
import com.gaebriu.oiko.ui.components.FitText
import com.gaebriu.oiko.ui.goals.GoalsScreen
import com.gaebriu.oiko.ui.sheets.AdjustSheet
import com.gaebriu.oiko.ui.sheets.MovementSheet
import com.gaebriu.oiko.ui.transactions.TransactionsScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable data object BalancesRoute : NavKey
@Serializable data object TransactionsRoute : NavKey
@Serializable data object GoalsRoute : NavKey
@Serializable data class BalanceRoute(val id: Long) : NavKey
/** Creates a balance when [id] is null. */
@Serializable data class EditBalanceRoute(val id: Long? = null) : NavKey

private enum class Tab(val route: NavKey, @StringRes val label: Int, @DrawableRes val icon: Int) {
    Balances(BalancesRoute, R.string.nav_balances, R.drawable.ic_account_balance_wallet),
    Transactions(TransactionsRoute, R.string.nav_transactions, R.drawable.ic_receipt_long),
    Goals(GoalsRoute, R.string.nav_goals, R.drawable.ic_flag),
}

/** What screens ask of the app: moving around, opening the register sheets and offering Undo. */
class AppActions(
    val open: (NavKey) -> Unit,
    /** Removes [route] from the back stack, wherever it is, so a late call never pops another screen. */
    val close: (NavKey) -> Unit,
    /** Opens the register sheet on [type] (ADJUST opens "Acertar saldo"), starting on a balance or the first one. */
    val register: (type: MovementType, balanceId: Long?) -> Unit,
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

/** Into and out of a balance: a crossfade, so the shape, name and value fly between the two screens. */
private val crossfade: ContentTransform
    get() = fadeIn(spring(stiffness = 800f)) togetherWith fadeOut(spring(stiffness = 1600f))

private val detailTransitions =
    NavDisplay.transitionSpec { crossfade } +
        NavDisplay.popTransitionSpec { crossfade } +
        NavDisplay.predictivePopTransitionSpec { crossfade }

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
    var sheet by remember { mutableStateOf<Pair<MovementType, Long?>?>(null) }
    val undoLabel = stringResource(R.string.action_undo)
    val actions = remember(backStack, undoLabel) {
        AppActions(
            open = { backStack.add(it) },
            close = { backStack.remove(it) },
            register = { type, id -> sheet = type to id },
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
                            entry<GoalsRoute> { GoalsScreen() }
                            entry<BalanceRoute>(metadata = detailTransitions) { BalanceScreen(it.id, overview) }
                            entry<EditBalanceRoute>(metadata = detailTransitions) { EditBalanceScreen(it.id, overview) }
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

        val open = sheet
        val current = overview
        if (open != null && current != null && current.active.isNotEmpty()) {
            val (type, balanceId) = open
            val close = { sheet = null }
            if (type == MovementType.ADJUST) {
                AdjustSheet(balanceId, current, onDismiss = close) { id, delta ->
                    container.appScope.launch {
                        repository.addMovement(Movement(type = MovementType.ADJUST, balanceId = id, amount = delta, date = LocalDate.now(), createdAt = 0))
                    }
                }
            } else {
                MovementSheet(type, balanceId, current, onDismiss = close) { movement ->
                    container.appScope.launch { repository.addMovement(movement) }
                }
            }
        }
    }
}
