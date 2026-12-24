package com.gaebriu.oiko.ui.balances

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.BalanceWithValue
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.BalanceRoute
import com.gaebriu.oiko.ui.EditBalanceRoute
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.SettingsRoute
import com.gaebriu.oiko.ui.components.AnimatedAmount
import com.gaebriu.oiko.ui.components.actionsHidden
import com.gaebriu.oiko.ui.components.BalanceAvatar
import com.gaebriu.oiko.ui.components.EmptyState
import com.gaebriu.oiko.ui.components.FitText
import com.gaebriu.oiko.ui.components.RegisterFab
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.largeText
import com.gaebriu.oiko.ui.components.readAfterActions
import com.gaebriu.oiko.ui.components.readAs
import com.gaebriu.oiko.ui.components.shared
import com.gaebriu.oiko.ui.tabInsets
import com.gaebriu.oiko.ui.theme.BalanceShape
import com.gaebriu.oiko.ui.theme.Numbers
import com.gaebriu.oiko.ui.theme.SmoothCornerShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun BalancesScreen(overview: Overview?) {
    val actions = LocalActions.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    val active = overview?.active.orEmpty()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = tabInsets(),
        topBar = {
            if (overview == null || active.isEmpty()) {
                MediumFlexibleTopAppBar(title = { Text(stringResource(R.string.nav_balances), Modifier.semantics { heading() }) }, actions = { SettingsButton() }, scrollBehavior = scrollBehavior)
            } else {
                TotalsBar(overview, scrollBehavior)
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
        if (overview == null) return@Scaffold
        if (overview.balances.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.balances_empty_title),
                body = stringResource(R.string.balances_empty_body),
                modifier = Modifier.padding(padding),
            ) {
                Button(onClick = { actions.open(EditBalanceRoute()) }, contentPadding = ButtonDefaults.MediumContentPadding) {
                    Text(stringResource(R.string.action_create_balance))
                }
            }
        } else {
            BalanceList(overview, listState, padding)
        }
    }
}

/**
 * The total of the main currency (the first balance's) as the title. The bar composes the title
 * twice, expanded and collapsed, and only its text style tells them apart.
 */
@Composable
private fun TotalsBar(overview: Overview, scrollBehavior: TopAppBarScrollBehavior) {
    val locale = appLocale()
    val totals = overview.totals
    val main = totals.first()
    val label = overview.active.singleOrNull()?.balance?.name ?: stringResource(R.string.total)
    val others = totals.drop(1).joinToString(" · ") { MoneyFormat.format(it.minor, it.currency, locale) }
    val othersSpoken = totals.drop(1).joinToString(", ") { MoneyFormat.spoken(it.minor, it.currency, locale) }
    val labelStyle = MaterialTheme.typography.titleMedium
    val subtitleStyle = MaterialTheme.typography.bodyLarge
    // Sized in sp, so the bar grows with the font size instead of cutting the number.
    val expandedHeight = with(LocalDensity.current) {
        val lines = labelStyle.lineHeight.value + Numbers.hero.lineHeight.value + if (others.isEmpty()) 0f else subtitleStyle.lineHeight.value
        64.dp + 20.dp + lines.sp.toDp()
    }
    LargeFlexibleTopAppBar(
        title = {
            val text = MoneyFormat.format(main.minor, main.currency, locale)
            if (LocalTextStyle.current.fontSize > 24.sp) {
                Column {
                    Text(label, style = labelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    AnimatedAmount(text, main.minor, MoneyFormat.spoken(main.minor, main.currency, locale), Numbers.hero)
                }
            } else {
                FitText(text, Modifier.readAs(MoneyFormat.spoken(main.minor, main.currency, locale)), LocalTextStyle.current)
            }
        },
        subtitle = { if (others.isNotEmpty()) FitText(others, Modifier.readAs(othersSpoken), subtitleStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        actions = { SettingsButton() },
        expandedHeight = expandedHeight,
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun SettingsButton() {
    val actions = LocalActions.current
    IconButton(onClick = { actions.open(SettingsRoute) }) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings)) }
}

@Composable
private fun BalanceList(overview: Overview, listState: LazyListState, padding: PaddingValues) {
    val actions = LocalActions.current
    val container = LocalContext.current.container
    val haptic = LocalHapticFeedback.current
    val activeIds = overview.active.map { it.balance.id }
    val byId = overview.balances.associateBy { it.balance.id }

    // While dragging, the list follows this order; it is dropped once the database shows the same one.
    var localOrder by remember { mutableStateOf<List<Long>?>(null) }
    var dragging by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val order = localOrder?.takeIf { it.toSet() == activeIds.toSet() } ?: activeIds
    // The gesture's code outlives a recomposition, so it reads the order of the moment through these.
    val shownOrder by rememberUpdatedState(order)
    val savedOrder by rememberUpdatedState(activeIds)
    LaunchedEffect(activeIds) { if (dragging == null && localOrder == activeIds) localOrder = null }
    val scope = rememberCoroutineScope()
    // The row last dropped, while it slides into its slot.
    var settling by remember { mutableStateOf<Long?>(null) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val settle = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    var archivedOpen by rememberSaveable { mutableStateOf(false) }
    val moveUp = stringResource(R.string.action_move_up)
    val moveDown = stringResource(R.string.action_move_down)

    fun swapIfNeeded() {
        val id = dragging ?: return
        val current = localOrder ?: return
        val visible = listState.layoutInfo.visibleItemsInfo
        val dragged = visible.firstOrNull { it.key == id } ?: return
        val center = dragged.offset + dragOffset + dragged.size / 2f
        val target = visible.firstOrNull { it.key != id && it.key in current && center >= it.offset && center <= it.offset + it.size } ?: return
        val from = current.indexOf(id)
        val to = current.indexOf(target.key as Long)
        localOrder = current.toMutableList().apply { add(to, removeAt(from)) }
        // The row moves to its new slot under the finger, so the drag offset gives that distance back.
        val newOffset = if (to > from) target.offset + target.size - dragged.size else target.offset
        dragOffset -= newOffset - dragged.offset
        haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }

    fun drop() {
        val final = localOrder
        if (final != null && final != savedOrder) container.appScope.launch { container.repository.reorder(final) }
        settling = dragging
        dragging = null
        settleJob = scope.launch {
            animate(dragOffset, 0f, animationSpec = settle) { value, _ -> dragOffset = value }
            settling = null
        }
    }

    /** The way to change the order without dragging, for TalkBack and switches. */
    fun moveActions(id: Long, index: Int): List<CustomAccessibilityAction> {
        fun move(label: String, to: Int) = CustomAccessibilityAction(label) {
            container.appScope.launch { container.repository.reorder(shownOrder.toMutableList().apply { remove(id); add(to, id) }) }
            true
        }
        return listOfNotNull(if (index > 0) move(moveUp, index - 1) else null, if (index < order.lastIndex) move(moveDown, index + 1) else null)
    }

    val direction = LocalLayoutDirection.current
    LazyColumn(
        Modifier.readAfterActions(),
        state = listState,
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction) + 16.dp,
            end = padding.calculateEndPadding(direction) + 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            // Room for the 80 dp FAB, so the last row can scroll clear of it.
            bottom = padding.calculateBottomPadding() + 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // shortcut: no auto-scroll while dragging near the edges; add it if lists outgrow the screen.
        itemsIndexed(order, key = { _, id -> id }) { index, id ->
            val item = byId[id] ?: return@itemsIndexed
            val lifted = dragging == id
            val moved = lifted || settling == id
            BalanceRow(
                item = item,
                index = index,
                count = order.size,
                lifted = lifted,
                // A long press lifts the row; letting go without moving must not open it as well.
                onClick = { if (dragging == null) actions.open(BalanceRoute(id)) },
                modifier = Modifier
                    .zIndex(if (moved) 1f else 0f)
                    .graphicsLayer { translationY = if (moved) dragOffset else 0f }
                    .animateItem(placementSpec = if (moved) null else MaterialTheme.motionScheme.defaultSpatialSpec())
                    .semantics { customActions = moveActions(id, index) }
                    .pointerInput(id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                settleJob?.cancel()
                                settling = null
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                localOrder = shownOrder
                                dragging = id
                                dragOffset = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dragOffset += amount.y
                                swapIfNeeded()
                            },
                            onDragEnd = { drop() },
                            onDragCancel = { drop() },
                        )
                    },
            )
        }
        item(key = "create") {
            FilledTonalButton(
                onClick = { actions.open(EditBalanceRoute()) },
                modifier = Modifier.padding(top = 14.dp).animateItem(),
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.action_create_balance))
            }
        }
        val archived = overview.archived
        if (archived.isNotEmpty()) {
            item(key = "archived") {
                ArchivedHeader(archived.size, archivedOpen, Modifier.padding(top = 22.dp).animateItem()) { archivedOpen = !archivedOpen }
            }
            if (archivedOpen) {
                itemsIndexed(archived, key = { _, it -> "archived-${it.balance.id}" }) { index, item ->
                    BalanceRow(item, index, archived.size, lifted = false, onClick = { actions.open(BalanceRoute(item.balance.id)) }, modifier = Modifier.animateItem())
                }
            }
        }
    }
}

/** One balance: shape with the initial, name and value. TalkBack reads it as one item, "Mealheiro, 86,20 euros". */
@Composable
fun BalanceRow(item: BalanceWithValue, index: Int, count: Int, lifted: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val balance = item.balance
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val top by animateDpAsState(if (lifted) 20.dp else if (index == 0) 28.dp else 6.dp, spatial, label = "top")
    val bottom by animateDpAsState(if (lifted) 20.dp else if (index == count - 1) 28.dp else 6.dp, spatial, label = "bottom")
    // Two surface tones up when lifted, without a coloured shadow.
    val color by animateColorAsState(
        if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
        MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "row",
    )
    val amountBelow = largeText()
    val value = @Composable {
        AnimatedAmount(
            text = MoneyFormat.format(item.value, balance.currency, locale),
            value = item.value,
            spoken = MoneyFormat.spoken(item.value, balance.currency, locale),
            style = Numbers.list,
            modifier = shared("value-${balance.id}", text = true),
        )
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(SmoothCornerShape(top, bottom))
            .background(color)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BalanceAvatar(BalanceShape.of(balance.shape), balance.name, 40.dp, shared("shape-${balance.id}"))
        Column(Modifier.weight(1f)) {
            Text(
                balance.name,
                modifier = shared("name-${balance.id}", text = true),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (amountBelow) value()
        }
        if (!amountBelow) value()
    }
}

@Composable
private fun ArchivedHeader(count: Int, open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val turn by animateFloatAsState(if (open) 180f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "chevron")
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onClick)
            // Only for TalkBack to say whether it is open.
            .semantics { if (open) collapse { onClick(); true } else expand { onClick(); true } }
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.archived_group, count), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Icon(
            painterResource(R.drawable.ic_expand_more),
            contentDescription = null,
            modifier = Modifier.rotate(turn),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
