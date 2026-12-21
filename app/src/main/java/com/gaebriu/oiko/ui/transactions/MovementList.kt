package com.gaebriu.oiko.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.History
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.components.BalanceAvatar
import com.gaebriu.oiko.ui.components.amountBelow
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.dayHeader
import com.gaebriu.oiko.ui.components.groupShape
import com.gaebriu.oiko.ui.theme.BalanceShape
import com.gaebriu.oiko.ui.theme.Numbers
import java.time.LocalDate
import kotlin.math.abs

/**
 * The history, one group per day under a sticky header. [days] comes newest first. With [seenFrom]
 * the rows tell what each transaction did to that balance, and leave its name and shape out.
 */
fun LazyListScope.movementDays(days: Map<LocalDate, List<Movement>>, overview: Overview, seenFrom: Long? = null) {
    for ((day, movements) in days) {
        stickyHeader(key = "day-${day.toEpochDay()}", contentType = "day") {
            Text(
                dayHeader(day),
                // Opaque, because the rows pass under it.
                modifier = Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        itemsIndexed(movements, key = { _, it -> it.id }, contentType = { _, _ -> "movement" }) { index, movement ->
            MovementRow(movement, overview, seenFrom, Modifier.animateItem().clip(groupShape(index, movements.size)))
        }
    }
}

/**
 * The note (or the type, or the two balances of a transfer), the balance and the signed amount.
 * A transfer between currencies shows both amounts under the title. Tapping edits it.
 */
@Composable
private fun MovementRow(movement: Movement, overview: Overview, seenFrom: Long?, modifier: Modifier = Modifier) {
    val actions = LocalActions.current
    val locale = appLocale()
    val colors = MaterialTheme.colorScheme
    val from = overview.find(movement.balanceId)?.balance ?: return
    val to = movement.toBalanceId?.let { overview.find(it)?.balance }
    val type = stringResource(
        when (movement.type) {
            MovementType.IN -> R.string.type_in
            MovementType.OUT -> R.string.type_out
            MovementType.TRANSFER -> R.string.type_transfer
            MovementType.ADJUST -> R.string.type_adjust
        },
    )
    val route = when {
        to == null -> null
        seenFrom == to.id -> stringResource(R.string.transfer_from, from.name)
        seenFrom == from.id -> stringResource(R.string.transfer_to, to.name)
        else -> stringResource(R.string.transfer_between, from.name, to.name)
    }
    val title = movement.note ?: route ?: type
    val where = (route ?: from.name.takeIf { seenFrom == null }).takeIf { it != title }

    val currency = if (to != null && seenFrom == to.id) to.currency else from.currency
    // Between two balances nothing was gained or lost, so a transfer only has a sign when seen from one of them.
    val transferSeenFromOutside = to != null && seenFrom == null
    val effect = if (transferSeenFromOutside) movement.amount else History.effect(movement, seenFrom ?: from.id)
    val amount = MoneyFormat.format(effect, currency, locale, signed = !transferSeenFromOutside)
    val exchange = if (transferSeenFromOutside && to.currency != from.currency) {
        stringResource(R.string.transfer_between, amount, MoneyFormat.format(movement.toAmount ?: 0, to.currency, locale))
    } else {
        null
    }

    val kind = when {
        to == null -> if (where == null) type else "$type, $where"
        transferSeenFromOutside -> stringResource(R.string.transfer_spoken, from.name, to.name)
        else -> "$type, $route"
    }
    // The type already says which way the money went, except in an adjustment.
    val spokenAmount = MoneyFormat.spoken(if (movement.type == MovementType.ADJUST) effect else abs(effect), currency, locale)
    val spoken = listOfNotNull(
        movement.note,
        kind,
        if (exchange == null) spokenAmount
        else stringResource(R.string.transfer_amounts_spoken, spokenAmount, MoneyFormat.spoken(movement.toAmount ?: 0, requireNotNull(to).currency, locale)),
    ).joinToString(", ")

    val amountBelow = amountBelow()
    val value = @Composable {
        if (exchange == null) Text(amount, style = Numbers.list, color = if (effect > 0 && !transferSeenFromOutside) colors.primary else colors.onSurface)
    }

    Row(
        modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer)
            .clickable(onClickLabel = stringResource(R.string.action_edit), role = Role.Button) { actions.edit(movement) }
            .heightIn(min = if (seenFrom == null) 72.dp else 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (seenFrom == null) BalanceAvatar(BalanceShape.of(from.shape), from.name, 40.dp)
        Column(Modifier.weight(1f)) {
            // A note can be cut, but not where a transfer went.
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = if (title == route) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
            for (line in listOfNotNull(where, exchange)) {
                Text(line, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            if (amountBelow) value()
        }
        if (!amountBelow) value()
    }
}
