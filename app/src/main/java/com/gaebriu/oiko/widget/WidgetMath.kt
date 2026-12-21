package com.gaebriu.oiko.widget

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Sizes in dp and sp that both widgets share. */
object WidgetMath {
    const val PADDING = 12f
    const val BUTTON = 48f

    /** How many balances fit above the + button, from 1 to 4. */
    fun rows(height: Float, fontScale: Float): Int =
        ((height - 2 * PADDING - BUTTON) / rowHeight(fontScale)).toInt().coerceIn(1, 4)

    fun rowHeight(fontScale: Float): Float = 8f + 20f * fontScale

    /** The first of [sizes], which go from large to small, whose text fits in [width]; the last one if none does. */
    fun fit(width: Float, sizes: List<Int>, measure: (Int) -> Float): Int = sizes.firstOrNull { measure(it) <= width } ?: sizes.last()
}

/** Part of the ring, in degrees clockwise from the top. */
data class Sweep(val start: Float, val end: Float)

/** The geometry of the widget's wavy ring. Every length is in the same unit. */
class RingMath(size: Float, private val stroke: Float, private val gap: Float, private val amplitude: Float, wavelength: Float) {
    private val base = size / 2 - stroke / 2 - amplitude
    /** A whole number of waves, so the last one meets the first. */
    private val waves = (2 * PI * base / wavelength).roundToInt()

    private fun degrees(length: Float) = (length / base * 180 / PI).toFloat()

    /** The filled part. Below the target it always leaves the ring open. */
    fun wave(fraction: Float): Sweep? = if (fraction <= 0f) null else Sweep(0f, (360f * fraction).coerceAtMost(360f - degrees(stroke * 1.5f)))

    /** What is missing, with a gap at both ends. Round caps stick out half a stroke on each side. */
    fun track(fraction: Float): Sweep? {
        if (fraction <= 0f) return Sweep(0f, 360f)
        val space = degrees(gap + stroke)
        return Sweep(360f * fraction + space, 360f - space).takeIf { it.end > it.start }
    }

    val trackRadius: Float get() = base

    fun radius(degrees: Float): Float = base + amplitude * sin(degrees / 180 * PI * waves).toFloat()
}
