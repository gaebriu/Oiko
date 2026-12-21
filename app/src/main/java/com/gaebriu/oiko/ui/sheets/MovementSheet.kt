package com.gaebriu.oiko.ui.sheets

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.data.Movement
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.AmountInput
import com.gaebriu.oiko.money.ExchangeRate
import com.gaebriu.oiko.money.Money
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.components.AnimatedAmount
import com.gaebriu.oiko.ui.components.Keypad
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.theme.Numbers
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * The sheet that registers money in, money out or a transfer. [type] and [balanceId] are where it
 * starts. Needs at least one active balance in [overview].
 */
@Composable
fun MovementSheet(type: MovementType, balanceId: Long?, overview: Overview, onDismiss: () -> Unit, onSave: (Movement) -> Unit) {
    val active = overview.active
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val locale = appLocale()
    fun close() { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }

    var kind by remember { mutableStateOf(type) }
    var fromId by remember { mutableLongStateOf(balanceId ?: active.first().balance.id) }
    var toId by remember { mutableStateOf(active.firstOrNull { it.balance.id != fromId }?.balance?.id) }
    val from = active.firstOrNull { it.balance.id == fromId } ?: active.first()
    val to = active.firstOrNull { it.balance.id == toId }
    val transfer = kind == MovementType.TRANSFER
    val crossCurrency = transfer && to != null && to.balance.currency != from.balance.currency

    var sent by remember { mutableStateOf(AmountInput(fractionDigits = Money.fractionDigits(from.balance.currency))) }
    val toCurrency = to?.balance?.currency ?: from.balance.currency
    var received by remember(toCurrency) { mutableStateOf(AmountInput(fractionDigits = Money.fractionDigits(toCurrency))) }
    var typingReceived by remember { mutableStateOf(false) }
    val onReceived = crossCurrency && typingReceived
    var date by remember { mutableStateOf(LocalDate.now()) }
    var note by remember { mutableStateOf("") }
    var writingNote by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    fun pickFrom(id: Long) {
        fromId = id
        sent = sent.withFractionDigits(Money.fractionDigits(active.first { it.balance.id == id }.balance.currency))
        error = null
    }
    val shake = remember { Animatable(0f) }

    fun refuse(message: Int? = null) {
        if (message != null) error = message
        scope.reject(haptic, shake)
    }

    fun save(another: Boolean) {
        val amount = sent.minor
        if (amount <= 0) { typingReceived = false; refuse(R.string.error_amount); return }
        val cleanNote = note.trim().ifEmpty { null }
        val movement = if (transfer) {
            if (to == null || to.balance.id == from.balance.id) { refuse(R.string.error_same_balance); return }
            val toAmount = if (crossCurrency) received.minor else amount
            if (toAmount <= 0) { typingReceived = true; refuse(R.string.error_amount); return }
            Movement(type = MovementType.TRANSFER, balanceId = from.balance.id, amount = amount, toBalanceId = to.balance.id,
                toAmount = toAmount, date = date, note = cleanNote, createdAt = 0)
        } else {
            Movement(type = kind, balanceId = from.balance.id, amount = amount, date = date, note = cleanNote, createdAt = 0)
        }
        onSave(movement)
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        if (another) {
            sent = sent.clear(); received = received.clear(); note = ""; error = null; typingReceived = false
        } else {
            close()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TypeToggle(kind, transferEnabled = active.size >= 2) { kind = it; error = null }
            Spacer(Modifier.height(24.dp))

            Column(
                Modifier.offset { IntOffset(shake.value.roundToInt(), 0) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (crossCurrency) {
                    TypedAmount(sent, from.balance.currency, stringResource(R.string.sent), focused = !onReceived, compact = true) { typingReceived = false }
                    Spacer(Modifier.height(8.dp))
                    TypedAmount(received, toCurrency, stringResource(R.string.received), focused = onReceived, compact = true) { typingReceived = true }
                    val rate = ExchangeRate.of(sent.minor, sent.fractionDigits, received.minor, received.fractionDigits)
                    Text(
                        rate?.let { MoneyFormat.rate(it, from.balance.currency, toCurrency, locale) } ?: " ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    TypedAmount(sent, from.balance.currency, null, focused = true, compact = false) {}
                }
            }
            Text(
                error?.let { stringResource(it) } ?: " ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))

            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                if (transfer) {
                    BalanceChip(from, active, ::pickFrom, prefix = stringResource(R.string.from))
                    BalanceChip(to ?: from, active, { toId = it; error = null }, prefix = stringResource(R.string.to))
                } else {
                    BalanceChip(from, active, ::pickFrom)
                }
                DateChip(date) { date = it }
                AssistChip(
                    onClick = { writingNote = true },
                    label = { Text(note.ifBlank { stringResource(R.string.note) }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_notes), null, Modifier.size(18.dp)) },
                )
            }
            Spacer(Modifier.height(16.dp))

            if (writingNote) {
                NoteField(note, { note = it }) { writingNote = false }
            } else {
                Keypad(
                    input = if (onReceived) received else sent,
                    onChange = { if (onReceived) received = it else sent = it; error = null },
                    onReject = { refuse() },
                )
            }
            Spacer(Modifier.height(16.dp))
            SaveSplitButton(onSave = { save(false) }, onSaveAnother = { save(true) })
        }
    }
}

/** The amount being typed. [label] and [compact] are for the two numbers of a transfer between currencies. */
@Composable
private fun TypedAmount(input: AmountInput, currency: String, label: String?, focused: Boolean, compact: Boolean, onClick: () -> Unit) {
    val locale = appLocale()
    val colors = MaterialTheme.colorScheme
    val spoken = stringResource(R.string.amount_spoken, MoneyFormat.spoken(input.minor, currency, locale))
    Column(Modifier.clickable(enabled = compact, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        if (label != null) Text(label, style = MaterialTheme.typography.labelLarge, color = if (focused) colors.primary else colors.onSurfaceVariant)
        AnimatedAmount(
            text = MoneyFormat.typing(input, currency, locale),
            value = input.minor,
            spoken = if (label == null) spoken else "$label, $spoken",
            style = if (compact) Numbers.pair else Numbers.register,
            color = if (input.text.isEmpty() || !focused) colors.onSurfaceVariant else colors.onSurface,
            anchorEnd = false,
            announce = focused,
        )
    }
}

@Composable
private fun NoteField(note: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    OutlinedTextField(
        value = note,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        label = { Text(stringResource(R.string.note)) },
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            IconButton(onClick = onDone) { Icon(painterResource(R.drawable.ic_check), stringResource(R.string.action_done)) }
        },
    )
}
