package com.gaebriu.oiko.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.Goal
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.EditGoalRoute
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.components.BalanceAvatar
import com.gaebriu.oiko.ui.components.FitText
import com.gaebriu.oiko.ui.components.NameLimit
import com.gaebriu.oiko.ui.components.PickerField
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.longDate
import com.gaebriu.oiko.ui.sheets.AmountSheet
import com.gaebriu.oiko.ui.sheets.DayPicker
import com.gaebriu.oiko.ui.theme.BalanceShape
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Creates a goal when [id] is null, otherwise edits it. [reopen] also opens a reached goal again,
 * with a new target. A reached goal that stays reached only changes its name.
 */
@Composable
fun EditGoalScreen(id: Long?, reopen: Boolean, overview: Overview?) {
    val ov = overview ?: return
    val actions = LocalActions.current
    val route = EditGoalRoute(id, reopen)
    val goal = id?.let { ov.goals.firstOrNull { g -> g.goal.id == id }?.goal }
    if (id != null && goal == null) {
        LaunchedEffect(Unit) { actions.close(route) }
        return
    }
    var balanceId by rememberSaveable { mutableLongStateOf(goal?.balanceId ?: ov.withoutGoal.firstOrNull()?.balance?.id ?: 0L) }
    val item = ov.find(balanceId)
    if (item == null) {
        LaunchedEffect(Unit) { actions.close(route) }
        return
    }
    val container = LocalContext.current.container
    val haptic = LocalHapticFeedback.current
    val locale = appLocale()
    val currency = item.balance.currency
    var name by rememberSaveable { mutableStateOf(goal?.name.orEmpty()) }
    var target by rememberSaveable { mutableLongStateOf(goal?.target ?: 0L) }
    var deadline by rememberSaveable { mutableStateOf(goal?.deadline?.toEpochDay()) }
    val nameNeeded = stringResource(R.string.error_name)
    var nameError by remember { mutableStateOf(false) }
    // Reopening starts from a target the balance already passed, so the reason shows from the start.
    var targetError by remember { mutableStateOf(reopen) }
    var pickingBalance by remember { mutableStateOf(false) }
    var typingTarget by remember { mutableStateOf(false) }
    var pickingDeadline by remember { mutableStateOf(false) }
    val nameOnly = goal?.reachedAt != null && !reopen
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    fun save() {
        val clean = name.trim()
        nameError = clean.isEmpty()
        targetError = !nameOnly && (target <= 0 || target <= item.value)
        if (nameError || targetError) {
            haptic.performHapticFeedback(HapticFeedbackType.Reject)
            return
        }
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        val day = deadline?.let(LocalDate::ofEpochDay)
        container.appScope.launch {
            when {
                goal == null -> container.repository.createGoal(Goal(name = clean, target = target, balanceId = balanceId, deadline = day, position = 0, createdAt = 0))
                nameOnly -> container.repository.updateGoal(goal.copy(name = clean))
                else -> container.repository.updateGoal(goal.copy(name = clean, target = target, deadline = day, reachedAt = null))
            }
        }
        actions.close(route)
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { FitText(stringResource(if (id == null) R.string.new_goal else if (reopen) R.string.reopen_goal else R.string.edit_goal), Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = { actions.close(route) }) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_cancel))
                    }
                },
                actions = { TextButton(onClick = ::save) { Text(stringResource(R.string.action_save)) } },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(NameLimit); nameError = false },
                modifier = Modifier.fillMaxWidth().semantics { if (nameError) error(nameNeeded) },
                label = { Text(stringResource(R.string.name)) },
                isError = nameError,
                supportingText = if (nameError) { { Text(nameNeeded) } } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            )
            if (nameOnly) return@Column
            if (goal == null) {
                Box {
                    PickerField(
                        label = stringResource(R.string.balance),
                        value = item.balance.name,
                        onClick = { pickingBalance = true },
                        enabled = ov.withoutGoal.size > 1,
                        support = stringResource(R.string.goal_balance_hint),
                        icon = if (ov.withoutGoal.size > 1) R.drawable.ic_expand_more else null,
                    )
                    DropdownMenu(expanded = pickingBalance, onDismissRequest = { pickingBalance = false }, shape = MaterialTheme.shapes.large) {
                        for (option in ov.withoutGoal) {
                            DropdownMenuItem(
                                text = { Text(option.balance.name) },
                                modifier = Modifier.semantics { selected = option.balance.id == balanceId },
                                leadingIcon = { BalanceAvatar(BalanceShape.of(option.balance.shape), option.balance.name, 24.dp) },
                                onClick = {
                                    pickingBalance = false
                                    // The typed target is in the old currency's minor units.
                                    if (option.balance.currency != currency) target = 0
                                    balanceId = option.balance.id
                                    targetError = false
                                },
                            )
                        }
                    }
                }
            }
            PickerField(
                label = stringResource(R.string.target),
                value = MoneyFormat.format(target, currency, locale),
                spoken = MoneyFormat.spoken(target, currency, locale),
                onClick = { typingTarget = true },
                support = when {
                    !targetError -> null
                    target <= 0 -> stringResource(R.string.error_amount)
                    else -> stringResource(R.string.error_target, MoneyFormat.format(item.value, currency, locale))
                },
                isError = targetError,
            )
            PickerField(
                label = stringResource(R.string.deadline),
                value = deadline?.let { longDate(LocalDate.ofEpochDay(it), locale) } ?: stringResource(R.string.deadline_none),
                onClick = { pickingDeadline = true },
                trailing = if (deadline == null) {
                    { Icon(painterResource(R.drawable.ic_calendar_today), contentDescription = null, modifier = Modifier.padding(end = 8.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    { IconButton(onClick = { deadline = null }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.deadline_clear)) } }
                },
            )
        }
    }

    if (typingTarget) {
        AmountSheet(
            title = stringResource(R.string.target),
            currency = currency,
            start = target,
            current = null,
            confirm = stringResource(R.string.action_use_amount),
            onDismiss = { typingTarget = false },
            onConfirm = { target = it; targetError = false },
        )
    }
    if (pickingDeadline) {
        val today = LocalDate.now()
        DayPicker(
            // Starts a month from now without a deadline, or with one already past, whose year the picker may refuse.
            initial = deadline?.let(LocalDate::ofEpochDay)?.takeIf { it >= today } ?: today.plusMonths(1),
            title = stringResource(R.string.deadline_title),
            years = today.year..today.year + 50,
            selectable = { it >= today },
            onDismiss = { pickingDeadline = false },
            onPick = { deadline = it.toEpochDay() },
        )
    }
}
