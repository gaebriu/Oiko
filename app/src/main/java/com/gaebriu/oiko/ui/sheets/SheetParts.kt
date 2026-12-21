package com.gaebriu.oiko.ui.sheets

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.SplitButtonShapes
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.data.BalanceWithValue
import com.gaebriu.oiko.data.MovementType
import com.gaebriu.oiko.ui.components.BalanceAvatar
import com.gaebriu.oiko.ui.components.FitText
import com.gaebriu.oiko.ui.components.dayLabel
import com.gaebriu.oiko.ui.theme.BalanceShape
import com.gaebriu.oiko.ui.theme.SmoothCornerShape
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The refused-input reaction: REJECT haptic and a horizontal shake on [offset] (pixels). */
fun CoroutineScope.reject(haptic: HapticFeedback, offset: Animatable<Float, *>) {
    haptic.performHapticFeedback(HapticFeedbackType.Reject)
    launch {
        offset.snapTo(0f)
        offset.animateTo(0f, spring(dampingRatio = 0.25f, stiffness = 1200f), initialVelocity = 1400f)
    }
}

/** A sheet that opens all the way, with no half-open stop. */
@Composable
fun rememberFullSheetState(): SheetState =
    rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))

private val Pill = CornerSize(50)

/** Connected toggle buttons: the chosen type is a pill, the others keep 8 dp inner corners. */
@Composable
fun TypeToggle(selected: MovementType, transferEnabled: Boolean, onSelect: (MovementType) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val options = listOf(
        MovementType.IN to R.string.type_in,
        MovementType.OUT to R.string.type_out,
        MovementType.TRANSFER to R.string.type_transfer,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { index, (type, label) ->
            val checked = type == selected
            val inner by animateDpAsState(if (checked) 24.dp else 8.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "toggle")
            val start = if (index == 0) 24.dp else inner
            val end = if (index == options.lastIndex) 24.dp else inner
            val shape = SmoothCornerShape(CornerSize(start), CornerSize(end), CornerSize(end), CornerSize(start))
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it) { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onSelect(type) } },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                enabled = type != MovementType.TRANSFER || transferEnabled,
                shapes = ToggleButtonShapes(shape, shape, shape),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) { FitText(stringResource(label)) }
        }
    }
}

/** A chip that opens the list of balances: "(M) Mealheiro ▾", or "From Mealheiro ▾" with [prefix]. */
@Composable
fun BalanceChip(selected: BalanceWithValue, options: List<BalanceWithValue>, onSelect: (Long) -> Unit, prefix: String? = null) {
    var open by remember { mutableStateOf(false) }
    val name = selected.balance.name
    Box {
        AssistChip(
            onClick = { open = true },
            label = { Text(if (prefix == null) name else "$prefix $name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { BalanceAvatar(BalanceShape.of(selected.balance.shape), name, 20.dp) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(18.dp)) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            for (option in options) {
                DropdownMenuItem(
                    text = { Text(option.balance.name) },
                    leadingIcon = { BalanceAvatar(BalanceShape.of(option.balance.shape), option.balance.name, 24.dp) },
                    onClick = { open = false; onSelect(option.balance.id) },
                )
            }
        }
    }
}

/** "Hoje ▾"; opens the date picker. Dates travel through the picker as UTC midnight. */
@Composable
fun DateChip(date: LocalDate, onPick: (LocalDate) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    AssistChip(
        onClick = { picking = true },
        label = { Text(dayLabel(date)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_calendar_today), null, Modifier.size(18.dp)) },
    )
    if (picking) {
        // A future date would count in the balance before the money exists, so the picker stops at today.
        val today = LocalDate.now()
        DayPicker(date, stringResource(R.string.date_title), DatePickerDefaults.YearRange.first..today.year, { it <= today }, { picking = false }, onPick)
    }
}

/** The date picker dialog. Only days that pass [selectable], inside [years], can be chosen. */
@Composable
fun DayPicker(
    initial: LocalDate?,
    title: String,
    years: IntRange,
    selectable: (LocalDate) -> Boolean,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        yearRange = years,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = selectable(Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate())
            override fun isSelectableYear(year: Int) = year in years
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    onDismiss()
                },
                enabled = state.selectedDateMillis != null,
            ) { Text(stringResource(R.string.action_choose)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        // Material's own title speaks formally; the app talks to the user as "tu".
        DatePicker(state, title = { Text(title, Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) })
    }
}

/** "Apagar" and "Guardar", for a sheet that edits a transaction. */
@Composable
fun EditButtons(onDelete: () -> Unit, onSave: () -> Unit, saveEnabled: Boolean = true) {
    val shape = SmoothCornerShape(Pill, Pill, Pill, Pill)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onDelete, Modifier.weight(1f).heightIn(min = 56.dp), shape = shape) {
            Icon(painterResource(R.drawable.ic_delete), null, Modifier.padding(end = 8.dp).size(20.dp))
            FitText(stringResource(R.string.action_delete), style = MaterialTheme.typography.titleMedium)
        }
        Button(onSave, Modifier.weight(1f).heightIn(min = 56.dp), enabled = saveEnabled, shape = shape) {
            FitText(stringResource(R.string.action_save), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** "Guardar" with "Guardar e registar outro" in the menu. Squircle shapes, since the defaults are not. */
@Composable
fun SaveSplitButton(onSave: () -> Unit, onSaveAnother: () -> Unit, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    val leading = SmoothCornerShape(Pill, CornerSize(4.dp), CornerSize(4.dp), Pill)
    val leadingPressed = SmoothCornerShape(Pill, CornerSize(12.dp), CornerSize(12.dp), Pill)
    val trailing = SmoothCornerShape(CornerSize(4.dp), Pill, Pill, CornerSize(4.dp))
    val trailingPressed = SmoothCornerShape(CornerSize(12.dp), Pill, Pill, CornerSize(12.dp))
    val round = SmoothCornerShape(Pill, Pill, Pill, Pill)
    SplitButtonLayout(
        modifier = modifier,
        leadingButton = {
            SplitButtonDefaults.LeadingButton(
                onClick = onSave,
                modifier = Modifier.heightIn(min = 56.dp),
                shapes = SplitButtonShapes(leading, leadingPressed, leading),
                contentPadding = PaddingValues(horizontal = 40.dp),
            ) { Text(stringResource(R.string.action_save), style = MaterialTheme.typography.titleMedium) }
        },
        trailingButton = {
            Box {
                SplitButtonDefaults.TrailingButton(
                    checked = menu,
                    onCheckedChange = { menu = it },
                    modifier = Modifier.heightIn(min = 56.dp),
                    shapes = SplitButtonShapes(trailing, trailingPressed, round),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_expand_more),
                        stringResource(R.string.save_options),
                        Modifier.rotate(if (menu) 180f else 0f),
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.action_save_another)) }, onClick = { menu = false; onSaveAnother() })
                }
            }
        },
    )
}
