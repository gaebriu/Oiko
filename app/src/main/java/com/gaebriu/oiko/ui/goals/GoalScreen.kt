package com.gaebriu.oiko.ui.goals

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.GoalWithValue
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.GoalMath
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.EditGoalRoute
import com.gaebriu.oiko.ui.GoalRoute
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.components.AnimatedAmount
import com.gaebriu.oiko.ui.components.BalanceAvatar
import com.gaebriu.oiko.ui.components.MenuItem
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.longDate
import com.gaebriu.oiko.ui.components.readAs
import com.gaebriu.oiko.ui.components.scaledFrom
import com.gaebriu.oiko.ui.components.shared
import com.gaebriu.oiko.ui.theme.BalanceShape
import com.gaebriu.oiko.ui.theme.Numbers
import com.gaebriu.oiko.ui.theme.SmoothCornerShape
import com.gaebriu.oiko.ui.theme.flexStyle
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

private val RingSize = 240.dp

/** One goal. [covered] is true while a sheet is over the screen, so the reached moment waits for it to close. */
@Composable
fun GoalScreen(id: Long, overview: Overview?, covered: Boolean) {
    val actions = LocalActions.current
    val route = GoalRoute(id)
    // Keeps showing the last state while the screen leaves after a delete.
    val last = remember { mutableStateOf<GoalWithValue?>(null) }
    val found = overview?.goals?.firstOrNull { it.goal.id == id }
    if (found != null) last.value = found
    if (overview != null && found == null) LaunchedEffect(Unit) { actions.close(route) }
    val (goal, item) = found ?: last.value ?: return
    val balance = item.balance
    val locale = appLocale()
    val container = LocalContext.current.container
    val reached = goal.reachedAt != null
    var menu by remember { mutableStateOf(false) }
    val deleted = stringResource(R.string.goal_deleted)

    fun reopen() {
        // Past the target already, it would be reached again on the spot: the form asks for a higher one.
        if (item.value >= goal.target) actions.open(EditGoalRoute(id, reopen = true))
        else container.appScope.launch { container.repository.updateGoal(goal.copy(reachedAt = null)) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = { actions.close(route) }) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { actions.open(EditGoalRoute(id)) }) {
                        Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.action_edit))
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more_options))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
                            if (reached) MenuItem(R.string.reopen_goal, R.drawable.ic_flag) { menu = false; reopen() }
                            MenuItem(R.string.action_delete, R.drawable.ic_delete) {
                                menu = false
                                actions.close(route)
                                container.appScope.launch {
                                    container.repository.deleteGoal(goal)
                                    actions.undo(deleted) { container.repository.restoreGoal(goal) }
                                }
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GoalFigure(GoalMath.fraction(item.value, goal.target), GoalMath.percent(item.value, goal.target), GoalMath.isNear(item.value, goal.target), reached, covered, shared("goal-seal-$id"))
            Spacer(Modifier.height(24.dp))
            Text(
                goal.name,
                modifier = shared("goal-name-$id", text = true).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            AnimatedAmount(
                text = MoneyFormat.format(item.value, balance.currency, locale, short = true),
                value = item.value,
                spoken = MoneyFormat.spoken(item.value, balance.currency, locale, short = true),
                style = Numbers.hero,
                modifier = shared("goal-value-$id", text = true),
            )
            if (!reached) {
                Text(
                    stringResource(R.string.goal_of, MoneyFormat.format(goal.target, balance.currency, locale, short = true)),
                    Modifier.readAs(stringResource(R.string.goal_of, MoneyFormat.spoken(goal.target, balance.currency, locale, short = true))),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                goalStatus(goal, item.value, balance.currency),
                Modifier.readAs(goalStatus(goal, item.value, balance.currency, aloud = true)),
                style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading),
                textAlign = TextAlign.Center,
            )
            goal.reachedAt?.let {
                Text(
                    longDate(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate(), locale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BalanceAvatar(BalanceShape.of(balance.shape), balance.name, 24.dp)
                Text(balance.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // An archived balance takes no transactions.
            if (!reached && !balance.archived) {
                Spacer(Modifier.height(32.dp))
                val pill = CornerSize(50)
                Button(
                    onClick = { actions.register(MovementType.IN, balance.id) },
                    modifier = Modifier.heightIn(min = 56.dp),
                    shape = SmoothCornerShape(pill, pill, pill, pill),
                ) {
                    Icon(painterResource(R.drawable.ic_south_west), contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.action_add_money), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/**
 * The ring with the percentage. When the goal is reached with this screen open, the ring fills and
 * lies flat, then the circle inside grows into the SoftBurst seal, with the CONFIRM haptic.
 * [modifier] goes on that inner shape, the one that flies to the list.
 */
@Composable
private fun GoalFigure(fraction: Float, percent: Int, near: Boolean, reached: Boolean, covered: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val locale = appLocale()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val progress = remember { Animatable(if (reached) 1f else fraction) }
    val seal = remember { Animatable(if (reached) 1f else 0f) }
    LaunchedEffect(fraction, reached, covered) {
        if (covered) return@LaunchedEffect
        if (!reached) seal.animateTo(0f, spatial)
        progress.animateTo(if (reached) 1f else fraction, spatial)
        if (reached && seal.value < 1f) {
            launch { reachedHaptic(haptic, context) }
            seal.animateTo(1f, spatial)
        }
    }
    Box(Modifier.size(RingSize), contentAlignment = Alignment.Center) {
        // Gone once sealed, so its wave does not keep running out of sight.
        if (seal.value < 1f) GoalRing({ progress.value }, near, reached, RingSize, Modifier.graphicsLayer { alpha = 1f - seal.value.coerceIn(0f, 1f) })
        Box(
            modifier
                .size(RingSize)
                .graphicsLayer { val s = 0.7f + 0.3f * seal.value; scaleX = s; scaleY = s }
                .sealBackground({ seal.value }) { lerp(colors.surfaceContainer, colors.tertiary, seal.value.coerceIn(0f, 1f)) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.scaledFrom(RingSize).size(96.dp).graphicsLayer { alpha = seal.value.coerceIn(0f, 1f); scaleX = seal.value; scaleY = seal.value },
                tint = colors.onTertiary,
            )
        }
        val density = LocalDensity.current
        Text(
            MoneyFormat.percent(percent, locale),
            modifier = Modifier.graphicsLayer { alpha = 1f - seal.value.coerceIn(0f, 1f) },
            // Sized from the ring, not from the font scale: it must stay inside.
            style = with(density) { flexStyle(44, 52, 560).copy(fontSize = 44.dp.toSp(), lineHeight = 52.dp.toSp()) },
        )
    }
}
