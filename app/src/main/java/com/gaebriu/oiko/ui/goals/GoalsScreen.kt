package com.gaebriu.oiko.ui.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.data.GoalWithValue
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.GoalMath
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.EditBalanceRoute
import com.gaebriu.oiko.ui.EditGoalRoute
import com.gaebriu.oiko.ui.GoalRoute
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.components.AnimatedAmount
import com.gaebriu.oiko.ui.components.EmptyState
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.groupShape
import com.gaebriu.oiko.ui.components.readAs
import com.gaebriu.oiko.ui.components.shared
import com.gaebriu.oiko.ui.tabInsets
import com.gaebriu.oiko.ui.theme.Numbers

@Composable
fun GoalsScreen(overview: Overview?) {
    val actions = LocalActions.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = tabInsets(),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(stringResource(R.string.nav_goals), Modifier.semantics { heading() }) },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(actions.snackbar) },
    ) { padding ->
        if (overview == null) return@Scaffold
        if (overview.goals.isEmpty()) {
            val noBalances = overview.active.isEmpty()
            EmptyState(
                title = stringResource(R.string.goals_empty_title),
                body = stringResource(if (noBalances) R.string.goals_empty_body_no_balances else R.string.goals_empty_body),
                modifier = Modifier.padding(padding),
            ) {
                Button(
                    onClick = { actions.open(if (noBalances) EditBalanceRoute() else EditGoalRoute()) },
                    contentPadding = ButtonDefaults.MediumContentPadding,
                ) { Text(stringResource(if (noBalances) R.string.action_create_balance else R.string.action_create_goal)) }
            }
        } else {
            GoalList(overview, padding)
        }
    }
}

@Composable
private fun GoalList(overview: Overview, padding: PaddingValues) {
    val actions = LocalActions.current
    val (reached, open) = overview.goals.partition { it.goal.reachedAt != null }
    val direction = LocalLayoutDirection.current
    LazyColumn(
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction) + 16.dp,
            end = padding.calculateEndPadding(direction) + 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        itemsIndexed(open, key = { _, it -> it.goal.id }) { index, item ->
            OpenGoalRow(item, Modifier.animateItem().clip(groupShape(index, open.size)))
        }
        item(key = "create") {
            if (overview.withoutGoal.isEmpty()) {
                Text(
                    stringResource(R.string.goals_all_taken),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = if (open.isEmpty()) 0.dp else 14.dp).animateItem(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FilledTonalButton(
                    onClick = { actions.open(EditGoalRoute()) },
                    modifier = Modifier.padding(top = if (open.isEmpty()) 0.dp else 14.dp).animateItem(),
                ) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.action_create_goal))
                }
            }
        }
        if (reached.isNotEmpty()) {
            item(key = "reached") {
                Text(
                    stringResource(R.string.goals_reached_group),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 8.dp).animateItem().semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            itemsIndexed(reached, key = { _, it -> it.goal.id }) { index, item ->
                ReachedGoalRow(item, Modifier.animateItem().clip(groupShape(index, reached.size)))
            }
        }
    }
}

/** Name, "840 € de 1200 €", the wavy bar and what is missing. One item for TalkBack. */
@Composable
private fun OpenGoalRow(item: GoalWithValue, modifier: Modifier) {
    val actions = LocalActions.current
    val locale = appLocale()
    val colors = MaterialTheme.colorScheme
    val (goal, balance) = item
    val value = balance.value
    val currency = balance.balance.currency
    val target = MoneyFormat.format(goal.target, currency, locale, short = true)
    val percent = MoneyFormat.percent(GoalMath.percent(value, goal.target), locale)
    val status = goalStatus(goal, value, currency)
    val spoken = stringResource(
        R.string.goal_spoken, goal.name,
        MoneyFormat.spoken(value, currency, locale, short = true),
        MoneyFormat.spoken(goal.target, currency, locale, short = true),
        percent,
    ) + ". " + goalStatus(goal, value, currency, aloud = true)
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer)
            .clickable(role = Role.Button) { actions.open(GoalRoute(goal.id)) }
            .padding(16.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.weight(1f).alignByBaseline()) {
                Text(
                    goal.name,
                    modifier = shared("goal-name-${goal.id}", text = true),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(percent, Modifier.alignByBaseline(), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.Bottom) {
            AnimatedAmount(
                text = MoneyFormat.format(value, currency, locale, short = true),
                value = value,
                spoken = "",
                style = Numbers.list,
                modifier = shared("goal-value-${goal.id}", text = true),
            )
            Text(stringResource(R.string.goal_of, target), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        }
        GoalBar(value, goal.target)
        Text(status, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun ReachedGoalRow(item: GoalWithValue, modifier: Modifier) {
    val actions = LocalActions.current
    val goal = item.goal
    Row(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button) { actions.open(GoalRoute(goal.id)) }
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        GoalSeal(40.dp, shared("goal-seal-${goal.id}"))
        Column {
            Text(goal.name, modifier = shared("goal-name-${goal.id}", text = true), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                goalStatus(goal, item.item.value, item.item.balance.currency),
                Modifier.readAs(goalStatus(goal, item.item.value, item.item.balance.currency, aloud = true)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
