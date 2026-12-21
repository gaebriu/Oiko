package com.gaebriu.oiko.ui.balances

import android.content.res.Resources
import android.icu.util.ULocale
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.EditBalanceRoute
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.initialOf
import com.gaebriu.oiko.ui.sheets.AmountSheet
import com.gaebriu.oiko.ui.theme.BalanceShape
import com.gaebriu.oiko.ui.theme.PolygonShape
import com.gaebriu.oiko.ui.theme.SmoothCornerShape
import com.gaebriu.oiko.ui.theme.flexStyle
import com.gaebriu.oiko.ui.theme.path
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val NameLimit = 40

/** Creates a balance when [id] is null, otherwise edits it. */
@Composable
fun EditBalanceScreen(id: Long?, overview: Overview?) {
    val ov = overview ?: return
    val actions = LocalActions.current
    val route = EditBalanceRoute(id)
    val existing = id?.let { ov.find(it) }
    if (id != null && existing == null) {
        LaunchedEffect(Unit) { actions.close(route) }
        return
    }
    val container = LocalContext.current.container
    val haptic = LocalHapticFeedback.current
    val locale = appLocale()
    val balance = existing?.balance
    var name by rememberSaveable { mutableStateOf(balance?.name.orEmpty()) }
    var currency by rememberSaveable { mutableStateOf(balance?.currency ?: phoneCurrency(locale)) }
    var shape by rememberSaveable {
        mutableStateOf(balance?.shape ?: BalanceShape.choices.firstOrNull { s -> ov.balances.none { it.balance.shape == s.key } }?.key ?: BalanceShape.Circle.key)
    }
    var initial by rememberSaveable { mutableLongStateOf(0L) }
    var nameError by remember { mutableStateOf(false) }
    var pickingCurrency by remember { mutableStateOf(false) }
    var typingInitial by remember { mutableStateOf(false) }
    val locked = id != null && ov.movements.any { it.balanceId == id || it.toBalanceId == id }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    fun save() {
        val clean = name.trim()
        if (clean.isEmpty()) {
            nameError = true
            haptic.performHapticFeedback(HapticFeedbackType.Reject)
            return
        }
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        container.appScope.launch {
            if (balance == null) {
                container.repository.createBalance(clean, currency, shape, initial, LocalDate.now())
            } else {
                container.repository.updateBalance(balance.copy(name = clean, currency = if (locked) balance.currency else currency, shape = shape))
            }
        }
        actions.close(route)
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(stringResource(if (id == null) R.string.new_balance else R.string.edit_balance)) },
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
            MorphingAvatar(BalanceShape.of(shape), name, 96.dp, Modifier.align(Alignment.CenterHorizontally))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(NameLimit); nameError = false },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.name)) },
                isError = nameError,
                supportingText = if (nameError) { { Text(stringResource(R.string.error_name)) } } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            )
            CurrencyField(currency, locked) { pickingCurrency = true }
            ShapeGrid(shape) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                shape = it
            }
            if (id == null) InitialAmountField(initial, currency) { typingInitial = true }
        }
    }

    if (pickingCurrency) {
        CurrencySheet(
            selected = currency,
            inUse = ov.balances.map { it.balance.currency }.distinct(),
            onDismiss = { pickingCurrency = false },
        ) {
            if (it != currency) initial = 0
            currency = it
        }
    }
    if (typingInitial) {
        AmountSheet(
            title = stringResource(R.string.initial_amount),
            currency = currency,
            start = initial,
            current = null,
            confirm = stringResource(R.string.action_use_amount),
            onDismiss = { typingInitial = false },
            onConfirm = { initial = it },
        )
    }
}

/** The currency of the phone's region, then of the app's language, then the euro. */
private fun phoneCurrency(appLocale: ULocale): String =
    listOf(Resources.getSystem().configuration.locales[0], appLocale.toLocale())
        .firstNotNullOfOrNull { runCatching { java.util.Currency.getInstance(it).currencyCode }.getOrNull() } ?: "EUR"

@Composable
private fun CurrencyField(code: String, locked: Boolean, onClick: () -> Unit) {
    val locale = appLocale()
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .border(1.dp, if (locked) colors.outlineVariant else colors.outline, shape)
                .clickable(enabled = !locked, role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.currency), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(
                    remember(code, locale) { currencyLabel(code, locale) },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (locked) colors.onSurfaceVariant else colors.onSurface,
                )
            }
            if (!locked) Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null, tint = colors.onSurfaceVariant)
        }
        if (locked) {
            Text(
                stringResource(R.string.currency_locked),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun ShapeGrid(selected: String, onPick: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.shape), style = MaterialTheme.typography.titleSmall)
        for (row in BalanceShape.choices.chunked(4)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (shape in row) {
                    val isSelected = shape.key == selected
                    val label = stringResource(shape.label)
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(SmoothCornerShape(20.dp))
                            .background(if (isSelected) colors.primaryContainer else colors.surface)
                            .selectable(selected = isSelected, role = Role.RadioButton) { onPick(shape.key) }
                            .semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(44.dp).background(if (isSelected) colors.primary else colors.secondaryContainer, PolygonShape(shape.polygon)))
                    }
                }
            }
        }
    }
}

@Composable
private fun InitialAmountField(initial: Long, currency: String, onClick: () -> Unit) {
    val locale = appLocale()
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .border(1.dp, colors.outline, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.initial_amount), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(MoneyFormat.format(initial, currency, locale), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Text(
            stringResource(R.string.initial_amount_hint),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

/** The preview: morphs from the old shape to the new one with the spatial spring. Decorative for TalkBack. */
@Composable
private fun MorphingAvatar(shape: BalanceShape, name: String, size: Dp, modifier: Modifier = Modifier) {
    var from by remember { mutableStateOf(shape) }
    var to by remember { mutableStateOf(shape) }
    val progress = remember { Animatable(1f) }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(shape) {
        if (shape == to) return@LaunchedEffect
        from = to
        to = shape
        progress.snapTo(0f)
        progress.animateTo(1f, spatial)
    }
    val morph = remember(from, to) { Morph(from.polygon, to.polygon) }
    val color = MaterialTheme.colorScheme.secondaryContainer
    Box(
        modifier
            .size(size)
            .clearAndSetSemantics {}
            .drawBehind { drawPath(morph.path(progress.value.coerceIn(0f, 1f), this.size), color) },
        contentAlignment = Alignment.Center,
    ) {
        val letter = size.value * 0.42f
        Text(
            initialOf(name),
            style = flexStyle(letter.toInt(), (letter * 1.2f).toInt(), 600).copy(fontSize = letter.sp),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

private val BalanceShape.label: Int
    get() = when (this) {
        BalanceShape.Circle -> R.string.shape_circle
        BalanceShape.Square -> R.string.shape_square
        BalanceShape.Slanted -> R.string.shape_slanted
        BalanceShape.Arch -> R.string.shape_arch
        BalanceShape.Pill -> R.string.shape_pill
        BalanceShape.Oval -> R.string.shape_oval
        BalanceShape.Diamond -> R.string.shape_diamond
        BalanceShape.Gem -> R.string.shape_gem
        BalanceShape.Pentagon -> R.string.shape_pentagon
        BalanceShape.Sunny -> R.string.shape_sunny
        BalanceShape.Cookie4 -> R.string.shape_cookie4
        BalanceShape.Cookie6 -> R.string.shape_cookie6
        BalanceShape.Clover4 -> R.string.shape_clover4
        BalanceShape.Flower -> R.string.shape_flower
        BalanceShape.Puffy -> R.string.shape_puffy
        BalanceShape.Ghostish -> R.string.shape_ghostish
        BalanceShape.SoftBurst -> R.string.shape_softburst
    }
