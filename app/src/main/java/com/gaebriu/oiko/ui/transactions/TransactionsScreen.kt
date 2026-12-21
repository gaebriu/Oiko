package com.gaebriu.oiko.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.components.BalanceAvatar
import com.gaebriu.oiko.ui.components.EmptyState
import com.gaebriu.oiko.ui.components.RegisterFab
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.dayLabel
import com.gaebriu.oiko.ui.components.groupShape
import com.gaebriu.oiko.ui.tabInsets
import com.gaebriu.oiko.ui.theme.BalanceShape
import com.gaebriu.oiko.ui.theme.Numbers

@Composable
fun TransactionsScreen(overview: Overview?) {
    val actions = LocalActions.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    val active = overview?.active.orEmpty()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = tabInsets(),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(stringResource(R.string.nav_transactions)) },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            RegisterFab(
                visible = active.isNotEmpty() && !listState.lastScrolledForward,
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
        val direction = LocalLayoutDirection.current
        // shortcut: one flat list, newest first; phase 4 groups it by day, with filters and editing.
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(direction) + 16.dp,
                end = padding.calculateEndPadding(direction) + 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(current.movements, key = { _, it -> it.id }) { index, movement ->
                MovementRow(movement, current, Modifier.clip(groupShape(index, current.movements.size)).animateItem())
            }
        }
    }
}

/** Title (the note, or the type), the balance and the day, and the signed amount. */
@Composable
private fun MovementRow(movement: Movement, overview: Overview, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val colors = MaterialTheme.colorScheme
    val from = overview.find(movement.balanceId)?.balance ?: return
    val to = movement.toBalanceId?.let { overview.find(it)?.balance }
    val title = movement.note ?: stringResource(
        when (movement.type) {
            MovementType.IN -> R.string.type_in
            MovementType.OUT -> R.string.type_out
            MovementType.TRANSFER -> R.string.type_transfer
            MovementType.ADJUST -> R.string.type_adjust
        },
    )
    val where = if (to != null) stringResource(R.string.transfer_between, from.name, to.name) else from.name
    val amount = when (movement.type) {
        MovementType.IN, MovementType.ADJUST -> MoneyFormat.format(movement.amount, from.currency, locale, signed = true)
        MovementType.OUT -> MoneyFormat.format(-movement.amount, from.currency, locale)
        MovementType.TRANSFER -> {
            val sent = MoneyFormat.format(movement.amount, from.currency, locale)
            // Two lines for two currencies, so the pair never squeezes the title.
            if (to != null && to.currency != from.currency) "$sent\n→ ${MoneyFormat.format(movement.toAmount ?: 0, to.currency, locale)}" else sent
        }
    }
    val positive = movement.type == MovementType.IN || (movement.type == MovementType.ADJUST && movement.amount > 0)
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer)
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BalanceAvatar(BalanceShape.of(from.shape), from.name, 40.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "$where · ${dayLabel(movement.date)}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(amount, style = Numbers.list, color = if (positive) colors.primary else colors.onSurface, textAlign = TextAlign.End)
    }
}
