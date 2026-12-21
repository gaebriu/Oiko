package com.gaebriu.oiko.ui.components

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import com.gaebriu.oiko.ui.theme.flexFamily
import kotlin.math.roundToInt

/** How far a text had to give way to fit: Google Sans Flex's width axis, then the size. */
data class Fit(val width: Int = 100, val scale: Float = 1f)

/** [this] style at [weight], narrowed and shrunk by [fit]. */
fun TextStyle.flex(weight: Int, fit: Fit = Fit()): TextStyle {
    val size = fontSize * fit.scale
    return copy(
        fontFamily = flexFamily(weight, fit.width, size.value.roundToInt().coerceIn(6, 144)),
        fontWeight = FontWeight(weight),
        fontSize = size,
    )
}

/** First narrows the width axis from 100 to 75, then shrinks the size, down to 50% (a 200% font in a narrow slot). */
fun fitFor(text: String, style: TextStyle, maxWidth: Int, measurer: TextMeasurer): Fit {
    if (maxWidth == Constraints.Infinity || !style.fontSize.isSp) return Fit()
    val weight = style.fontWeight?.weight ?: 400
    fun fits(fit: Fit) = measurer.measure(text, style.flex(weight, fit), softWrap = false, maxLines = 1).size.width <= maxWidth
    for (width in 100 downTo 75 step 5) Fit(width).let { if (fits(it)) return it }
    for (percent in 95 downTo 50 step 5) Fit(75, percent / 100f).let { if (fits(it)) return it }
    return Fit(75, 0.5f)
}

/**
 * One line that always fits, by [fitFor]. Never wraps, never ellipsizes. A plain Layout (not
 * BoxWithConstraints) so parents that ask for intrinsic sizes, like the navigation bar, work.
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
) {
    val measurer = rememberTextMeasurer()
    val drawColor = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Layout(
        modifier = modifier
            .semantics { this.text = AnnotatedString(text) }
            .drawBehind { layout?.let { drawText(it, drawColor) } },
    ) { _, constraints ->
        val fit = fitFor(text, style, constraints.maxWidth, measurer)
        val fitted = if (fit == Fit()) style else style.flex(style.fontWeight?.weight ?: 400, fit)
        val result = measurer.measure(text, fitted, softWrap = false, maxLines = 1)
        layout = result
        layout(
            result.size.width.coerceIn(constraints.minWidth, constraints.maxWidth),
            result.size.height.coerceIn(constraints.minHeight, constraints.maxHeight),
        ) {}
    }
}
