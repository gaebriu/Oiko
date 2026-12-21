package com.gaebriu.oiko.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.gaebriu.oiko.R

private val families = HashMap<Long, FontFamily>()

/**
 * Google Sans Flex at one point of its variable axes. Each combination is its own typeface, so
 * callers that animate the weight step it (see FlexWeightStep) to keep this cache small.
 */
fun flexFamily(weight: Int, width: Int = 100, opticalSize: Int = 18): FontFamily {
    val key = (weight.toLong() shl 32) or (width.toLong() shl 16) or opticalSize.toLong()
    return families.getOrPut(key) {
        FontFamily(
            Font(
                R.font.google_sans_flex,
                weight = FontWeight(weight),
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(weight),
                    FontVariation.width(width.toFloat()),
                    FontVariation.Setting("opsz", opticalSize.toFloat()),
                ),
            ),
        )
    }
}

const val FlexWeightStep = 20

/** A text style in Google Sans Flex with tabular figures, so numbers never jump when they change. */
fun flexStyle(size: Int, lineHeight: Int, weight: Int, letterSpacing: Float = 0f, width: Int = 100) = TextStyle(
    fontFamily = flexFamily(weight, width, opticalSize = size.coerceIn(6, 144)),
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
    fontFeatureSettings = "tnum",
    fontSynthesis = FontSynthesis.None,
)

val OikoTypography = Typography(
    displayLarge = flexStyle(64, 72, 420, -0.5f),
    displayMedium = flexStyle(56, 64, 420, -0.4f),
    displaySmall = flexStyle(36, 44, 400),
    headlineLarge = flexStyle(32, 40, 400),
    // The expanded title of every MediumFlexibleTopAppBar, which reads this role.
    headlineMedium = flexStyle(32, 40, 600),
    headlineSmall = flexStyle(24, 32, 400),
    titleLarge = flexStyle(22, 28, 450),
    titleMedium = flexStyle(16, 24, 500, 0.1f),
    titleSmall = flexStyle(14, 20, 500, 0.1f),
    bodyLarge = flexStyle(16, 24, 400, 0.1f),
    bodyMedium = flexStyle(14, 20, 400, 0.15f),
    bodySmall = flexStyle(12, 16, 400, 0.3f),
    labelLarge = flexStyle(14, 20, 500, 0.1f),
    labelMedium = flexStyle(12, 16, 500, 0.4f),
    labelSmall = flexStyle(11, 16, 500, 0.4f),
    // Emphasized: the numbers and titles that matter.
    displayLargeEmphasized = flexStyle(64, 72, 560, -0.5f),
    displayMediumEmphasized = flexStyle(56, 64, 500, -0.4f),
    displaySmallEmphasized = flexStyle(36, 44, 500),
    headlineLargeEmphasized = flexStyle(32, 40, 600),
    headlineMediumEmphasized = flexStyle(28, 36, 600),
    headlineSmallEmphasized = flexStyle(24, 32, 600),
    titleLargeEmphasized = flexStyle(22, 28, 600),
    titleMediumEmphasized = flexStyle(18, 24, 560),
    titleSmallEmphasized = flexStyle(14, 20, 600, 0.1f),
    bodyLargeEmphasized = flexStyle(16, 24, 500, 0.1f),
    bodyMediumEmphasized = flexStyle(14, 20, 500, 0.15f),
    bodySmallEmphasized = flexStyle(12, 16, 500, 0.3f),
    labelLargeEmphasized = flexStyle(14, 20, 600, 0.1f),
    labelMediumEmphasized = flexStyle(12, 16, 600, 0.4f),
    labelSmallEmphasized = flexStyle(11, 16, 600, 0.4f),
)

/** The number roles of DESIGN.md, which sit outside the Material type scale. */
object Numbers {
    val hero = flexStyle(64, 72, 560)
    val register = flexStyle(56, 64, 500)
    /** The two numbers of a transfer between currencies, which share the space of one. */
    val pair = flexStyle(40, 48, 500)
    val list = flexStyle(18, 24, 560)
}
