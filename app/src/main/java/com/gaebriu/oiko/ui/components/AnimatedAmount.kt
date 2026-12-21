package com.gaebriu.oiko.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.gaebriu.oiko.ui.theme.FlexWeightStep
import com.gaebriu.oiko.ui.theme.LocalReduceMotion
import kotlin.math.roundToInt

/**
 * A money amount whose digits roll: each column moves up when the value rises and down when it
 * falls, unchanged digits stay still, and the weight breathes from the style's weight to 700 and
 * back. Fits on one line by [fitFor]. TalkBack reads [spoken] instead of the columns.
 *
 * [anchorEnd] keeps the columns lined up from the right (stored values, whose decimals stay put);
 * the keypad uses false, so typing a digit adds a column on the right without moving the others.
 */
@Composable
fun AnimatedAmount(
    text: String,
    value: Long,
    spoken: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    anchorEnd: Boolean = true,
    announce: Boolean = false,
) {
    val measurer = rememberTextMeasurer()
    var maxWidth by remember { mutableIntStateOf(Constraints.Infinity) }
    val baseWeight = style.fontWeight?.weight ?: 400
    val fit = remember(text, style, maxWidth) { fitFor(text, style, maxWidth, measurer) }

    val lastValue = remember { longArrayOf(value) }
    val rising = remember(value) { (value >= lastValue[0]).also { lastValue[0] = value } }

    val reduceMotion = LocalReduceMotion.current
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val weight = remember { Animatable(baseWeight.toFloat()) }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (started && !reduceMotion) {
            weight.animateTo(700f, effects)
            weight.animateTo(baseWeight.toFloat(), effects)
        }
        started = true
    }
    // Steps of 20, so a breath creates a handful of typefaces instead of one per frame.
    val steppedWeight by remember { derivedStateOf { (weight.value / FlexWeightStep).roundToInt() * FlexWeightStep } }
    // Read through State inside each column: AnimatedContent keeps the content lambda a character
    // arrived with, so a captured style would leave unchanged characters at an old weight.
    val shown = rememberUpdatedState(style.flex(steppedWeight, fit))
    val tint = rememberUpdatedState(color)
    // A lone letter gets a taller line than a lone digit (69 against 60 px for "U" and "3" at 18 sp),
    // so every column takes the whole string's baseline and height, as a single Text would.
    val line = remember(text, shown.value) { measurer.measure(text, shown.value, maxLines = 1, softWrap = false) }
    val lineBox = rememberUpdatedState(line.firstBaseline.roundToInt() to line.size.height)

    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val grow = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()

    // The sign and currency keep their own keys, so a digit added before " €" slides in on its own
    // instead of the symbol fading out of one column and into the next ("12 €€" mid-fade).
    val first = text.indexOfFirst { it.isDigit() }
    var last = text.indexOfLast { it.isDigit() }
    if (last >= 0 && text.getOrNull(last + 1).let { it == ',' || it == '.' }) last++ // "12," while typing
    fun columnKey(index: Int): Any = when {
        first < 0 -> index
        index < first -> "p$index"
        index > last -> "s${text.length - index}"
        anchorEnd -> "b${last - index}"
        else -> "b${index - first}"
    }
    val fade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    Row(
        modifier
            .layout { measurable, constraints ->
                maxWidth = constraints.maxWidth
                val placeable = measurable.measure(constraints.copy(minWidth = 0))
                layout(placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth), placeable.height) {
                    placeable.place(0, 0)
                }
            }
            .clearAndSetSemantics {
                contentDescription = spoken
                if (announce) liveRegion = LiveRegionMode.Polite
            },
    ) {
        text.forEachIndexed { index, char ->
            key(columnKey(index)) {
                // Columns that arrive after the first frame roll in and widen the row, like a digit would.
                val arrival = remember { MutableTransitionState(!started || reduceMotion) }.apply { targetState = true }
                AnimatedVisibility(
                    visibleState = arrival,
                    modifier = Modifier.clipToBounds(),
                    enter = slideInVertically(spatial) { it } + fadeIn(fade) + expandHorizontally(grow, expandFrom = Alignment.Start),
                    exit = ExitTransition.None,
                ) {
                    AnimatedContent(
                        targetState = char,
                        modifier = Modifier.clipToBounds(),
                        transitionSpec = {
                            if (initialState.isDigit() && targetState.isDigit()) {
                                val direction = if (rising) 1 else -1
                                (slideInVertically(spatial) { it * direction } + fadeIn(fade)) togetherWith
                                    (slideOutVertically(spatial) { -it * direction } + fadeOut(fade))
                            } else {
                                fadeIn(fade) togetherWith fadeOut(fade)
                            } using SizeTransform(clip = false)
                        },
                        label = "digit",
                    ) { c ->
                        Text(
                            c.toString(),
                            style = shown.value,
                            color = tint.value,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val (base, height) = lineBox.value
                                layout(placeable.width, height) { placeable.place(0, base - placeable[FirstBaseline]) }
                            },
                        )
                    }
                }
            }
        }
    }
}
