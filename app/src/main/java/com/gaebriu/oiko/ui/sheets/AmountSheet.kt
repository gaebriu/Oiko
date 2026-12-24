package com.gaebriu.oiko.ui.sheets

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.AmountInput
import com.gaebriu.oiko.money.History
import com.gaebriu.oiko.money.Money
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.components.AnimatedAmount
import com.gaebriu.oiko.ui.components.Keypad
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.longDate
import com.gaebriu.oiko.ui.components.readAs
import com.gaebriu.oiko.ui.theme.Numbers
import com.gaebriu.oiko.ui.theme.SmoothCornerShape
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * "Acertar saldo": the real amount is typed over the current one and the adjustment is the
 * difference. Starts on [balanceId], or on the first active balance with a picker when it is null.
 */
@Composable
fun AdjustSheet(balanceId: Long?, overview: Overview, onDismiss: () -> Unit, onAdjust: (balanceId: Long, delta: Long) -> Unit) {
    val active = overview.active
    var selectedId by remember { mutableLongStateOf(balanceId ?: active.first().balance.id) }
    val item = active.firstOrNull { it.balance.id == selectedId } ?: active.first()
    key(item.balance.id) {
        AmountSheet(
            title = stringResource(R.string.adjust_title),
            currency = item.balance.currency,
            start = item.value,
            current = item.value,
            confirm = stringResource(R.string.action_save),
            onDismiss = onDismiss,
            onConfirm = { onAdjust(item.balance.id, it - item.value) },
            header = if (balanceId != null || active.size < 2) null else {
                { BalanceChip(item, active, { selectedId = it }) }
            },
        )
    }
}

/**
 * Edits an adjustment the way it was made: by what the balance was worth after it. The keypad has
 * no minus key, and this way an adjustment can still change sign.
 */
@Composable
fun EditAdjustSheet(movement: Movement, overview: Overview, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Movement) -> Unit) {
    val balance = overview.find(movement.balanceId)?.balance ?: return
    val after = remember { History.valueAfter(movement, balance.id, overview.movements) }
    val before = after - movement.amount
    AmountSheet(
        title = stringResource(R.string.edit_adjust_title),
        currency = balance.currency,
        start = after,
        current = before,
        sameText = R.string.adjust_zero,
        confirm = stringResource(R.string.action_save),
        onDismiss = onDismiss,
        onConfirm = { onSave(movement.copy(amount = it - before)) },
        header = {
            Text(
                stringResource(R.string.edit_adjust_hint, balance.name, longDate(movement.date, appLocale())),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        },
        onDelete = onDelete,
    )
}

/**
 * A keypad sheet for one amount. With [current] it explains the adjustment and refuses an amount
 * equal to it, with [sameText]; without it, it just returns the amount (the starting amount of a new
 * balance). With [onDelete] it also offers to delete.
 */
@Composable
fun AmountSheet(
    title: String,
    currency: String,
    start: Long,
    current: Long?,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
    header: (@Composable () -> Unit)? = null,
    @StringRes sameText: Int = R.string.adjust_same,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val locale = appLocale()
    val colors = MaterialTheme.colorScheme
    val untouched = remember { AmountInput.of(start, Money.fractionDigits(currency)) }
    var input by remember { mutableStateOf(untouched) }
    // A negative start leaves the keypad empty, and that must not count as typing zero.
    val amount = if (input == untouched) start else input.minor
    val shake = remember { Animatable(0f) }
    val unchanged = current != null && amount == current

    OikoSheet(onDismiss, sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // On a short screen or with a large font this part scrolls, so the keypad and the buttons are always in reach.
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                if (header != null) {
                    Spacer(Modifier.height(12.dp))
                    header()
                }
                Spacer(Modifier.height(24.dp))
                AnimatedAmount(
                    text = if (amount < 0) MoneyFormat.format(amount, currency, locale) else MoneyFormat.typing(input, currency, locale),
                    value = amount,
                    spoken = stringResource(R.string.amount_spoken, MoneyFormat.spoken(amount, currency, locale)),
                    style = Numbers.register,
                    modifier = Modifier.offset { IntOffset(shake.value.roundToInt(), 0) },
                    color = if (input.text.isEmpty()) colors.onSurfaceVariant else colors.onSurface,
                    anchorEnd = false,
                    announce = true,
                )
                if (current != null) {
                    val delta = amount - current
                    Text(
                        if (delta == 0L) stringResource(sameText)
                        else stringResource(R.string.adjust_delta, MoneyFormat.format(delta, currency, locale, signed = true)),
                        if (delta == 0L) Modifier
                        else Modifier.readAs(stringResource(R.string.adjust_delta, (if (delta > 0) "+" else "") + MoneyFormat.spoken(delta, currency, locale))),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Keypad(input, onChange = { input = it }, onReject = { scope.reject(haptic, shake) })
            Spacer(Modifier.height(16.dp))
            fun close() { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
            fun save() {
                onConfirm(amount)
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                close()
            }
            if (onDelete != null) EditButtons(onDelete = { onDelete(); close() }, onSave = ::save, saveEnabled = !unchanged)
            else Button(
                onClick = ::save,
                enabled = !unchanged,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = SmoothCornerShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50)),
            ) { Text(confirm, style = MaterialTheme.typography.titleMedium) }
        }
    }
}
