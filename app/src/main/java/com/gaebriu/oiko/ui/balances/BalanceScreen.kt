package com.gaebriu.oiko.ui.balances

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.BalanceWithValue
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.GoalMath
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.money.MovementFilter
import com.gaebriu.oiko.ui.BalanceRoute
import com.gaebriu.oiko.ui.EditBalanceRoute
import com.gaebriu.oiko.ui.GoalRoute
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.components.AnimatedAmount
import com.gaebriu.oiko.ui.components.BalanceAvatar
import com.gaebriu.oiko.ui.components.CapFont
import com.gaebriu.oiko.ui.components.MenuItem
import com.gaebriu.oiko.ui.components.FitText
import com.gaebriu.oiko.ui.components.actionsHidden
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.readAfterActions
import com.gaebriu.oiko.ui.components.readAs
import com.gaebriu.oiko.ui.components.shared
import com.gaebriu.oiko.ui.theme.BalanceShape
import com.gaebriu.oiko.ui.theme.Numbers
import com.gaebriu.oiko.ui.theme.SmoothCornerShape
import com.gaebriu.oiko.ui.transactions.movementDays
import kotlinx.coroutines.launch

@Composable
fun BalanceScreen(id: Long, overview: Overview?) {
    val actions = LocalActions.current
    val route = BalanceRoute(id)
    // Keeps showing the last state while the screen leaves after a delete.
    val last = remember { mutableStateOf<BalanceWithValue?>(null) }
    val found = overview?.find(id)
    if (found != null) last.value = found
    if (overview != null && found == null) LaunchedEffect(Unit) { actions.close(route) }
    val item = found ?: last.value ?: return
    val balance = item.balance
    val locale = appLocale()
    var menu by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val container = LocalContext.current.container
    val listState = rememberLazyListState()
    val filter = MovementFilter(balanceId = id)
    val days = remember(overview?.movements) { overview?.movements.orEmpty().filter(filter::matches).groupBy { it.date } }

    val scrolledPastTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // Takes over when the name below has scrolled away.
                    AnimatedVisibility(scrolledPastTop, enter = fadeIn(), exit = fadeOut()) {
                        Text(balance.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { actions.close(route) }) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { actions.open(EditBalanceRoute(id)) }) {
                        Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.action_edit))
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more_options))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
                            if (balance.archived) {
                                MenuItem(R.string.action_unarchive, R.drawable.ic_unarchive) {
                                    menu = false
                                    container.appScope.launch { container.repository.updateBalance(balance.copy(archived = false)) }
                                }
                            } else {
                                MenuItem(R.string.action_archive, R.drawable.ic_archive) {
                                    menu = false
                                    if (item.value == 0L) {
                                        container.appScope.launch { container.repository.updateBalance(balance.copy(archived = true)) }
                                    } else {
                                        confirmArchive = true
                                    }
                                }
                            }
                            MenuItem(R.string.action_delete, R.drawable.ic_delete) { menu = false; confirmDelete = true }
                        }
                    }
                },
            )
        },
        // Above the floating toolbar. Deleting this balance's goal comes back here, with its Undo.
        snackbarHost = { SnackbarHost(actions.snackbar, Modifier.padding(bottom = 88.dp)) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            LazyColumn(
                Modifier.readAfterActions().fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = padding.calculateBottomPadding() + 104.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item(key = "top") { BalanceTop(item, overview, empty = days.isEmpty()) }
                if (overview != null) movementDays(days, overview, seenFrom = id)
            }
            // An archived balance takes no transactions, so it has no toolbar.
            if (overview != null) AnimatedVisibility(
                visible = !balance.archived && !listState.actionsHidden,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it },
                exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it },
            ) {
                val pill = CornerSize(50)
                HorizontalFloatingToolbar(
                    expanded = true,
                    modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    // The + button's colors: in surface colors it would blend with the rows under it.
                    colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                    shape = SmoothCornerShape(pill, pill, pill, pill),
                ) {
                    ToolbarAction(R.drawable.ic_south_west, R.string.action_in) { actions.register(MovementType.IN, id) }
                    ToolbarAction(R.drawable.ic_north_east, R.string.action_out) { actions.register(MovementType.OUT, id) }
                    ToolbarAction(R.drawable.ic_swap_horiz, R.string.action_transfer, enabled = overview.active.size >= 2) {
                        actions.register(MovementType.TRANSFER, id)
                    }
                    ToolbarAction(R.drawable.ic_balance, R.string.action_adjust) { actions.register(MovementType.ADJUST, id) }
                }
            }
        }
    }

    if (confirmArchive) {
        AlertDialog(
            onDismissRequest = { confirmArchive = false },
            title = { Text(stringResource(R.string.archive_title, balance.name)) },
            text = {
                Text(
                    stringResource(R.string.archive_body, balance.name, MoneyFormat.format(item.value, balance.currency, locale)),
                    Modifier.readAs(stringResource(R.string.archive_body, balance.name, MoneyFormat.spoken(item.value, balance.currency, locale))),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmArchive = false
                    container.appScope.launch { container.repository.updateBalance(balance.copy(archived = true)) }
                }) { Text(stringResource(R.string.action_archive)) }
            },
            dismissButton = { TextButton(onClick = { confirmArchive = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (confirmDelete && overview != null) DeleteDialog(item, overview) { confirmDelete = false }
}

/** The shape, the name, the value and the goal, above the history. */
@Composable
private fun BalanceTop(item: BalanceWithValue, overview: Overview?, empty: Boolean) {
    val actions = LocalActions.current
    val locale = appLocale()
    val balance = item.balance
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BalanceAvatar(BalanceShape.of(balance.shape), balance.name, 96.dp, shared("shape-${balance.id}"))
        Spacer(Modifier.height(16.dp))
        Text(
            balance.name,
            modifier = shared("name-${balance.id}", text = true).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        AnimatedAmount(
            text = MoneyFormat.format(item.value, balance.currency, locale),
            value = item.value,
            spoken = MoneyFormat.spoken(item.value, balance.currency, locale),
            style = Numbers.hero,
            modifier = shared("value-${balance.id}", text = true),
        )
        overview?.goalOf(balance.id)?.goal?.let { goal ->
            val percent = MoneyFormat.percent(GoalMath.percent(item.value, goal.target), locale)
            TextButton(onClick = { actions.open(GoalRoute(goal.id)) }) {
                Text(
                    if (goal.reachedAt != null) stringResource(R.string.goal_line_reached, goal.name)
                    else stringResource(R.string.goal_line, goal.name, percent),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (balance.archived) {
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.archived_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (empty) {
            Spacer(Modifier.height(32.dp))
            Text(
                stringResource(R.string.transactions_empty_title),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "Apagar Revolut?", with what goes with it and which transfers stay behind as plain transactions. */
@Composable
private fun DeleteDialog(item: BalanceWithValue, overview: Overview, onDismiss: () -> Unit) {
    val actions = LocalActions.current
    val container = LocalContext.current.container
    val balance = item.balance
    val id = balance.id
    val related = overview.movements.filter { it.balanceId == id || it.toBalanceId == id }
    val transfers = related.filter { it.type == MovementType.TRANSFER }
    val gone = related.size - transfers.size
    val counterparts = transfers.map { if (it.balanceId == id) it.toBalanceId else it.balanceId }.distinct()
    val goal = overview.goalOf(id)?.goal
    val lines = buildList {
        when {
            gone > 0 && goal != null -> add(pluralStringResource(R.plurals.delete_movements_goal, gone, gone, goal.name))
            gone > 0 -> add(pluralStringResource(R.plurals.delete_movements, gone, gone))
            goal != null -> add(stringResource(R.string.delete_goal, goal.name))
        }
        if (transfers.isNotEmpty()) {
            val other = counterparts.singleOrNull()?.let { overview.find(it)?.balance?.name }
            add(
                if (other != null) pluralStringResource(R.plurals.delete_transfers, transfers.size, transfers.size, other)
                else pluralStringResource(R.plurals.delete_transfers_many, transfers.size, transfers.size),
            )
        }
    }
    val noteTo = stringResource(R.string.note_transfer_to, balance.name)
    val noteFrom = stringResource(R.string.note_transfer_from, balance.name)
    val deleted = stringResource(R.string.balance_deleted)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_title, balance.name)) },
        text = if (lines.isEmpty()) null else {
            { Text(lines.joinToString("\n\n")) }
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                actions.close(BalanceRoute(id))
                container.appScope.launch {
                    val removed = container.repository.deleteBalance(id, noteTo, noteFrom) ?: return@launch
                    actions.undo(deleted) { container.repository.restore(removed) }
                }
            }) { Text(stringResource(R.string.action_delete)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Icon over a short label. The label grows up to 130%, or 120% with the largest display size, so all four fit in the toolbar. */
@Composable
private fun ToolbarAction(@DrawableRes icon: Int, @StringRes label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    val color = if (enabled) LocalContentColor.current else LocalContentColor.current.copy(alpha = 0.38f)
    // The largest display size leaves 320 dp, where the four only fit closer together.
    val tight = LocalWindowInfo.current.containerDpSize.width < 340.dp
    Column(
        Modifier
            .clip(SmoothCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .widthIn(min = if (tight) 48.dp else 64.dp)
            .padding(horizontal = if (tight) 4.dp else 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = color)
        CapFont(if (tight) 1.2f else 1.3f) {
            FitText(stringResource(label), style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}
