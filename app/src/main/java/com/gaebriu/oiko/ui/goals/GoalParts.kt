package com.gaebriu.oiko.ui.goals

import android.content.Context
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.VibratorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.gaebriu.oiko.R
import com.gaebriu.oiko.data.Goal
import com.gaebriu.oiko.money.GoalMath
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.longDate
import com.gaebriu.oiko.ui.components.monthLabel
import com.gaebriu.oiko.ui.components.readAs
import com.gaebriu.oiko.ui.components.scaledFrom
import com.gaebriu.oiko.ui.theme.BalanceShape
import com.gaebriu.oiko.ui.theme.LocalReduceMotion
import com.gaebriu.oiko.ui.theme.path
import java.time.LocalDate
import kotlinx.coroutines.delay

/**
 * How the wave tells the state: calm and in primary, then taller, tighter, twice as fast and in
 * tertiary from 90%. It lies flat only at the target (Material flattens it from 95%, which would
 * silence it exactly when it matters).
 */
private class Wave(val near: Boolean, val length: Dp, val speed: Dp, val color: Color) {
    val amplitude: (Float) -> Float = { if (it >= 1f) 0f else if (near) 1f else 0.6f }
}

@Composable
private fun waveOf(near: Boolean): Wave {
    val colors = MaterialTheme.colorScheme
    val color by animateColorAsState(if (near) colors.tertiary else colors.primary, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "wave")
    val speed = if (LocalReduceMotion.current) 0.dp else if (near) 80.dp else 40.dp
    return Wave(near, if (near) 28.dp else 40.dp, speed, color)
}

@Composable
private fun strokeOf(width: Dp): Stroke = with(LocalDensity.current) { remember(this, width) { Stroke(width.toPx(), cap = StrokeCap.Round) } }

/** A goal's bar in the list. 14 dp tall with a 4 dp stroke, so the wave rises 3 dp, or 5 dp when near. */
@Composable
fun GoalBar(value: Long, target: Long, modifier: Modifier = Modifier) {
    val wave = waveOf(GoalMath.isNear(value, target))
    val progress by animateFloatAsState(GoalMath.fraction(value, target), MaterialTheme.motionScheme.defaultSpatialSpec(), label = "bar")
    LinearWavyProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(14.dp).clearAndSetSemantics {},
        color = wave.color,
        stroke = strokeOf(4.dp),
        trackStroke = strokeOf(4.dp),
        amplitude = wave.amplitude,
        wavelength = wave.length,
        waveSpeed = wave.speed,
    )
}

/**
 * The ring of the goal screen. Its waves are longer than the bar's, to leave room for the thicker
 * stroke. With [reached] the wave lies flat while the ring fills, in tertiary like the seal that follows.
 */
@Composable
fun GoalRing(progress: () -> Float, near: Boolean, reached: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val wave = waveOf(near || reached)
    // Keeps the last wavelength while flattening: a change there would jump.
    val tight = remember { booleanArrayOf(near) }
    if (!reached) tight[0] = near
    // Material 3 1.5.0 draws a partial amplitude as a plain circle until the amplitude has animated
    // once, so the ring starts flat and rises into its wave.
    var awake by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        awake = true
    }
    CircularWavyProgressIndicator(
        progress = { progress().coerceIn(0f, 1f) },
        modifier = modifier.size(size).clearAndSetSemantics {},
        color = wave.color,
        stroke = strokeOf(8.dp),
        trackStroke = strokeOf(8.dp),
        gapSize = 8.dp,
        amplitude = { if (awake && !reached) wave.amplitude(it) else 0f },
        wavelength = if (tight[0]) 36.dp else 50.dp,
        waveSpeed = wave.speed,
    )
}

/** CONFIRM, then a short thud on phones whose motor can play it. Follows the system's touch feedback setting. */
suspend fun reachedHaptic(haptic: HapticFeedback, context: Context) {
    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
    val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
    if (!vibrator.areAllPrimitivesSupported(Composition.PRIMITIVE_THUD)) return
    delay(150) // a new vibration would cut CONFIRM short
    vibrator.vibrate(
        VibrationEffect.startComposition().addPrimitive(Composition.PRIMITIVE_THUD).compose(),
        VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH),
    )
}

private val sealMorph by lazy { Morph(BalanceShape.Circle.polygon, BalanceShape.SoftBurst.polygon) }

/** Draws the goal's shape behind the content: a circle at 0, the SoftBurst seal at 1. */
fun Modifier.sealBackground(progress: () -> Float, color: () -> Color): Modifier =
    drawBehind { drawPath(sealMorph.path(progress().coerceIn(0f, 1f), size), color()) }

/** The finished seal, with a check. Decorative for TalkBack. */
@Composable
fun GoalSeal(size: Dp, modifier: Modifier = Modifier, progress: () -> Float = { 1f }) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.size(size).sealBackground(progress) { colors.tertiary }, contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.scaledFrom(size).size(size * 0.45f), tint = colors.onTertiary)
    }
}

/** "Faltam 340 € · 85 € por mês até março", or whichever line fits the goal's state. [aloud] writes the amounts out, for TalkBack. */
@Composable
fun goalStatus(goal: Goal, value: Long, currency: String, aloud: Boolean = false): String {
    val locale = appLocale()
    val today = LocalDate.now()
    val missing = (goal.target - value).coerceAtLeast(0)
    val deadline = goal.deadline
    fun money(minor: Long) = if (aloud) MoneyFormat.spoken(minor, currency, locale, short = true) else MoneyFormat.format(minor, currency, locale, short = true)
    if (goal.reachedAt != null) return stringResource(R.string.goal_reached, money(goal.target))
    if (deadline == null) return stringResource(R.string.goal_missing, money(missing))
    if (deadline < today) return stringResource(R.string.goal_deadline_passed, longDate(deadline, locale))
    val months = GoalMath.monthsLeft(today, deadline)
    // In the last month "340 € a month" would only repeat what is missing, so it gives the day instead.
    if (months == 1) return stringResource(R.string.goal_missing_by, money(missing), longDate(deadline, locale))
    return stringResource(R.string.goal_missing_monthly, money(missing), money(GoalMath.perMonth(missing, months)), monthLabel(deadline, locale))
}

/** Shown over whatever screen is open when a goal gets to its target. Opens the goal when tapped. */
@Composable
fun GoalReachedCard(goal: Goal, currency: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val seal = remember(goal.id) { Animatable(0f) }
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(goal.id) {
        delay(300) // lets the card slide in first, so the morph is seen
        seal.animateTo(1f, spatial)
    }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer,
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GoalSeal(56.dp, progress = { seal.value })
            Column(Modifier.weight(1f)) {
                Text(goal.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(goalStatus(goal, goal.target, currency), Modifier.readAs(goalStatus(goal, goal.target, currency, aloud = true)), style = MaterialTheme.typography.titleMediumEmphasized)
            }
        }
    }
}
