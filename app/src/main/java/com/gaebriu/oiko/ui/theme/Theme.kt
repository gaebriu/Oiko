package com.gaebriu.oiko.ui.theme

import android.animation.ValueAnimator
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val OikoShapes = Shapes(
    extraSmall = SmoothCornerShape(4.dp),
    small = SmoothCornerShape(8.dp),
    medium = SmoothCornerShape(12.dp),
    large = SmoothCornerShape(16.dp),
    largeIncreased = SmoothCornerShape(20.dp),
    extraLarge = SmoothCornerShape(28.dp),
    extraLargeIncreased = SmoothCornerShape(32.dp),
    extraExtraLarge = SmoothCornerShape(48.dp),
)

/** True when the system's "Remove animations" is on (animator duration scale 0). */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Every spec snaps: used when the system asks for no animations. */
private object NoMotion : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
}

@Composable
fun OikoTheme(dark: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    // Followed while the app is open: the setting is one tap away in the quick settings.
    val reduceMotion by produceState(!ValueAnimator.areAnimatorsEnabled()) {
        val listener = ValueAnimator.DurationScaleChangeListener { value = it == 0f }
        ValueAnimator.registerDurationScaleChangeListener(listener)
        awaitDispose { ValueAnimator.unregisterDurationScaleChangeListener(listener) }
    }
    MaterialExpressiveTheme(
        colorScheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context),
        motionScheme = if (reduceMotion) NoMotion else MotionScheme.expressive(),
        shapes = OikoShapes,
        typography = OikoTypography,
    ) {
        CompositionLocalProvider(LocalReduceMotion provides reduceMotion, content = content)
    }
}
