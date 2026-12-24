package com.gaebriu.oiko.ui.transactions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.MovementFilter
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.components.BalanceAvatar
import com.gaebriu.oiko.ui.components.EmptyState
import com.gaebriu.oiko.ui.components.RegisterFab
import com.gaebriu.oiko.ui.components.actionsHidden
import com.gaebriu.oiko.ui.components.readAfterActions
import com.gaebriu.oiko.ui.tabInsets
import com.gaebriu.oiko.ui.theme.BalanceShape
import kotlinx.coroutines.launch

@Composable
fun TransactionsScreen(overview: Overview?) {
    val actions = LocalActions.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val active = overview?.active.orEmpty()
    var type by rememberSaveable { mutableStateOf<MovementType?>(null) }
    var balanceId by rememberSaveable { mutableStateOf<Long?>(null) }
    // A balance deleted meanwhile no longer filters anything.
    val filter = MovementFilter(type, balanceId?.takeIf { overview?.find(it) != null })
    fun show(new: MovementFilter) {
        type = new.type
        balanceId = new.balanceId
        scope.launch { listState.scrollToItem(0) }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = tabInsets(),
        topBar = {
            Column {
                MediumFlexibleTopAppBar(
                    title = { Text(stringResource(R.string.nav_transactions), Modifier.semantics { heading() }) },
                    // Stays in surface, so the bar, the filters and the day headers are one piece.
                    colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surface),
                    scrollBehavior = scrollBehavior,
                )
                if (overview != null && overview.movements.isNotEmpty()) Filters(filter, overview, ::show)
            }
        },
        floatingActionButton = {
            RegisterFab(
                visible = active.isNotEmpty() && !listState.actionsHidden,
                transferEnabled = active.size >= 2,
            ) { actions.register(it, null) }
        },
        snackbarHost = { SnackbarHost(actions.snackbar) },
    ) { padding ->
        val current = overview ?: return@Scaffold
        if (current.movements.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.transactions_empty_title),
                body = stringResource(
                    if (current.balances.isEmpty()) R.string.transactions_empty_body_no_balances
                    else R.string.transactions_empty_body,
                ),
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        val days = remember(current.movements, filter) { current.movements.filter(filter::matches).groupBy { it.date } }
        if (days.isEmpty()) {
            EmptyState(title = stringResource(R.string.transactions_none_found), body = null, modifier = Modifier.padding(padding)) {
                FilledTonalButton(onClick = { show(MovementFilter()) }, contentPadding = ButtonDefaults.MediumContentPadding) {
                    Text(stringResource(R.string.action_clear_filters))
                }
            }
            return@Scaffold
        }
        val direction = LocalLayoutDirection.current
        LazyColumn(
            // The top padding is outside the list, so the headers stop under the filters.
            modifier = Modifier.readAfterActions().padding(top = padding.calculateTopPadding()),
            state = listState,
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(direction) + 16.dp,
                end = padding.calculateEndPadding(direction) + 16.dp,
                bottom = padding.calculateBottomPadding() + 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // The list holds on to its first item. Without this one that would be a day, and the first
            // transaction of a new day would land out of sight above it.
            item(key = "top") { Spacer(Modifier) }
            movementDays(days, current, seenFrom = filter.balanceId)
        }
    }
}

private val TypeFilters = listOf(
    null to R.string.filter_all,
    MovementType.IN to R.string.filter_in,
    MovementType.OUT to R.string.filter_out,
    MovementType.TRANSFER to R.string.filter_transfer,
    MovementType.ADJUST to R.string.filter_adjust,
)

/** One row of chips: the balance, in a menu, and then the type, one at a time. */
@Composable
private fun Filters(filter: MovementFilter, overview: Overview, onChange: (MovementFilter) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BalanceFilter(filter.balanceId, overview) { onChange(filter.copy(balanceId = it)) }
        for ((type, label) in TypeFilters) {
            FilterChip(
                selected = type == filter.type,
                onClick = {
                    if (type != filter.type) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onChange(filter.copy(type = type))
                },
                modifier = Modifier.semantics { role = Role.RadioButton },
                label = { Text(stringResource(label)) },
            )
        }
    }
}

/** "Saldo ▾", or the chosen balance. Archived ones are here too: their history still counts. */
@Composable
private fun BalanceFilter(selectedId: Long?, overview: Overview, onSelect: (Long?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selected = overview.find(selectedId)?.balance
    Box {
        FilterChip(
            selected = selected != null,
            onClick = { open = true },
            modifier = Modifier.semantics { role = Role.DropdownList },
            label = { Text(selected?.name ?: stringResource(R.string.balance)) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(18.dp)) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.all_balances)) },
                modifier = Modifier.semantics { this.selected = selected == null },
                onClick = { open = false; onSelect(null) },
            )
            for ((balance) in overview.active + overview.archived) {
                DropdownMenuItem(
                    text = { Text(balance.name) },
                    modifier = Modifier.semantics { this.selected = balance.id == selected?.id },
                    leadingIcon = { BalanceAvatar(BalanceShape.of(balance.shape), balance.name, 24.dp) },
                    onClick = { open = false; onSelect(balance.id) },
                )
            }
        }
    }
}
