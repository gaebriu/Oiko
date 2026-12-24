package com.gaebriu.oiko.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.Goal
import com.gaebriu.oiko.setOikoContent
import com.gaebriu.oiko.ui.components.BalanceAvatar
import com.gaebriu.oiko.ui.components.EmptyState
import com.gaebriu.oiko.ui.components.groupShape
import com.gaebriu.oiko.ui.theme.BalanceShape
import kotlinx.coroutines.launch

/** Asks which goal an "Objetivo" widget follows: when it is added, when its goal is gone, or from the widget's settings. */
class GoalWidgetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, result) // leaving without choosing does not add the widget
        setOikoContent {
            ChooseGoal(
                onChoose = { goal ->
                    lifecycleScope.launch {
                        val glanceId = GlanceAppWidgetManager(this@GoalWidgetActivity).getGlanceIdBy(id)
                        updateAppWidgetState(this@GoalWidgetActivity, glanceId) { it[GoalWidget.goalKey] = goal.id }
                        GoalWidget().update(this@GoalWidgetActivity, glanceId)
                        setResult(RESULT_OK, result)
                        finish()
                    }
                },
                onOpenApp = ::openApp,
            )
        }
    }

    companion object {
        fun intent(context: Context, appWidgetId: Int): Intent =
            Intent(context, GoalWidgetActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }
}

/** The goals and their balances, without amounts, like everything the widgets open. */
@Composable
private fun ChooseGoal(onChoose: (Goal) -> Unit, onOpenApp: () -> Unit) {
    val overview = LocalContext.current.container.repository.overview.collectAsStateWithLifecycle(initialValue = null).value
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { MediumFlexibleTopAppBar(title = { Text(stringResource(R.string.widget_choose_goal), Modifier.semantics { heading() }) }, scrollBehavior = scrollBehavior) },
    ) { padding ->
        if (overview == null) return@Scaffold
        if (overview.goals.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.goals_empty_title),
                body = stringResource(R.string.widget_goal_empty),
                modifier = Modifier.padding(padding),
            ) {
                Button(onOpenApp, contentPadding = ButtonDefaults.MediumContentPadding) { Text(stringResource(R.string.action_open_app)) }
            }
            return@Scaffold
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(overview.goals, key = { _, it -> it.goal.id }) { index, (goal, item) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(groupShape(index, overview.goals.size))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable(role = Role.Button) { onChoose(goal) }
                        .heightIn(min = 72.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    BalanceAvatar(BalanceShape.of(item.balance.shape), item.balance.name, 40.dp)
                    Column {
                        Text(goal.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            item.balance.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
