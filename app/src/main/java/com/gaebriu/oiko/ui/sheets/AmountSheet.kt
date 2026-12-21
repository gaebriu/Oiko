package com.gaebriu.oiko.ui.sheets

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.AmountInput
import com.gaebriu.oiko.money.Money
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.components.AnimatedAmount
import com.gaebriu.oiko.ui.components.Keypad
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.theme.Numbers
import com.gaebriu.oiko.ui.theme.SmoothCornerShape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
 * A keypad sheet for one amount. With [current] it explains the adjustment and refuses an amount
 * equal to it; without it, it just returns the amount (the starting amount of a new balance).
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
) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val locale = appLocale()
    val colors = MaterialTheme.colorScheme
    var input by remember { mutableStateOf(AmountInput.of(start, Money.fractionDigits(currency))) }
    val shake = remember { Animatable(0f) }
    val unchanged = current != null && input.minor == current

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (header != null) {
                Spacer(Modifier.height(12.dp))
                header()
            }
            Spacer(Modifier.height(24.dp))
            AnimatedAmount(
                text = MoneyFormat.typing(input, currency, locale),
                value = input.minor,
                spoken = stringResource(R.string.amount_spoken, MoneyFormat.spoken(input.minor, currency, locale)),
                style = Numbers.register,
                modifier = Modifier.offset { IntOffset(shake.value.roundToInt(), 0) },
                color = if (input.text.isEmpty()) colors.onSurfaceVariant else colors.onSurface,
                anchorEnd = false,
                announce = true,
            )
            if (current != null) {
                val delta = input.minor - current
                Text(
                    if (delta == 0L) stringResource(R.string.adjust_same)
                    else stringResource(R.string.adjust_delta, MoneyFormat.format(delta, currency, locale, signed = true)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
            Keypad(input, onChange = { input = it }, onReject = { scope.reject(haptic, shake) })
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    onConfirm(input.minor)
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                },
                enabled = !unchanged,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = SmoothCornerShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50)),
            ) { Text(confirm, style = MaterialTheme.typography.titleMedium) }
        }
    }
}
