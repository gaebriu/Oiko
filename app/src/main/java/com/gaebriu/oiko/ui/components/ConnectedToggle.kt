package com.gaebriu.oiko.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.ui.theme.SmoothCornerShape

/** Connected toggle buttons, one chosen: it is a pill, the others keep 8 dp inner corners. */
@Composable
fun <T> ConnectedToggle(options: List<Pair<T, Int>>, selected: T, enabled: (T) -> Boolean = { true }, onSelect: (T) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { index, (option, @StringRes label) ->
            val checked = option == selected
            val inner by animateDpAsState(if (checked) 24.dp else 8.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "toggle")
            val start = if (index == 0) 24.dp else inner
            val end = if (index == options.lastIndex) 24.dp else inner
            val shape = SmoothCornerShape(CornerSize(start), CornerSize(end), CornerSize(end), CornerSize(start))
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it) { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick); onSelect(option) } },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                enabled = enabled(option),
                shapes = ToggleButtonShapes(shape, shape, shape),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) { FitText(stringResource(label)) }
        }
    }
}
