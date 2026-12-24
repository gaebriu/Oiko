package com.gaebriu.oiko.ui.components

import android.icu.text.DecimalFormatSymbols
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.money.AmountInput
import com.gaebriu.oiko.ui.theme.SmoothCornerShape
import com.gaebriu.oiko.ui.theme.flexStyle

private val KeyStyle = flexStyle(28, 36, 500)

/**
 * The number keys. Each key returns the next input, or null when refused; [onReject] then plays the
 * REJECT haptic and shakes the number. The decimal key shows the locale's separator and switches
 * off for currencies without decimals. Long-press on backspace clears everything.
 */
@Composable
fun Keypad(input: AmountInput, onChange: (AmountInput) -> Unit, onReject: () -> Unit, modifier: Modifier = Modifier, keyHeight: Dp = keyHeight()) {
    val locale = appLocale()
    val separator = remember(locale) { DecimalFormatSymbols.getInstance(locale).decimalSeparatorString }
    fun apply(next: AmountInput?) = if (next == null) onReject() else onChange(next)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in listOf("123", "456", "789")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (d in row) Key(keyHeight, onClick = { apply(input.digit(d)) }) { Text(d.toString(), style = KeyStyle) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Key(keyHeight, onClick = { apply(input.decimal()) }, enabled = input.fractionDigits > 0) { Text(separator, style = KeyStyle) }
            Key(keyHeight, onClick = { apply(input.digit('0')) }) { Text("0", style = KeyStyle) }
            Key(keyHeight, onClick = { apply(input.backspace()) }, onLongClick = { onChange(input.clear()) }, longClickLabel = stringResource(R.string.key_clear)) {
                Icon(painterResource(R.drawable.ic_backspace), stringResource(R.string.key_backspace))
            }
        }
    }
}

/** A pill at rest; while pressed the radius drops to 16 dp and springs back on release. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.Key(
    height: Dp,
    onClick: () -> Unit,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val radius by animateDpAsState(if (pressed) 16.dp else 32.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "key")
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .weight(1f)
            .height(height)
            .clip(SmoothCornerShape(radius))
            .background(colors.surfaceContainerHigh)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                enabled = enabled,
                role = Role.Button,
                onLongClickLabel = longClickLabel,
                onLongClick = onLongClick?.let { { haptic.performHapticFeedback(HapticFeedbackType.LongPress); it() } },
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap); onClick() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f)) {
            content()
        }
    }
}

/** 64 dp, or 48 if the window is not [enough] tall: what is above the keys needs the room. The largest display size leaves less than 700. */
@Composable
fun keyHeight(enough: Dp = 700.dp): Dp = if (LocalWindowInfo.current.containerDpSize.height < enough) 48.dp else 64.dp
