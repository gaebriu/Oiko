package com.gaebriu.oiko.ui.components

import android.icu.text.DateFormat
import android.icu.util.ULocale
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.ui.theme.BalanceShape
import com.gaebriu.oiko.ui.theme.PolygonShape
import com.gaebriu.oiko.ui.theme.SmoothCornerShape
import com.gaebriu.oiko.ui.theme.flexStyle
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/** The app's locale (it can differ from the system's), for ICU. */
@Composable
fun appLocale(): ULocale {
    val configuration = LocalConfiguration.current
    return remember(configuration) { ULocale.forLocale(configuration.locales[0]) }
}

/** "Hoje", "Ontem", "19 dez." and, for other years, "19 dez. 2025". */
@Composable
fun dayLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    val locale = appLocale()
    return when (date) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> remember(date, locale) {
            date.format(if (date.year == today.year) "dMMM" else "dMMMy", locale)
        }
    }
}

/** The header of a day: "Hoje", "Ontem", "Sábado, 19 de dezembro" and, for other years, "19 de dezembro de 2025". */
@Composable
fun dayHeader(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    val locale = appLocale()
    return when (date) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> remember(date, today.year, locale) {
            // ICU writes "sábado" in lower case, which is right in a sentence but not in a header.
            if (date.year == today.year) date.format("EEEEdMMMM", locale).replaceFirstChar { it.titlecase(locale.toLocale()) }
            else longDate(date, locale, today)
        }
    }
}

fun LocalDate.format(skeleton: String, locale: ULocale): String =
    DateFormat.getInstanceForSkeleton(skeleton, locale).format(Date.from(atStartOfDay(ZoneId.systemDefault()).toInstant()))

/** "31 de março", with the year when it is not this one. */
fun longDate(date: LocalDate, locale: ULocale, today: LocalDate = LocalDate.now()): String =
    date.format(if (date.year == today.year) "dMMMM" else "dMMMMy", locale)

/** "março", or "março de 2028" when the month alone could be mistaken for a closer one. */
fun monthLabel(date: LocalDate, locale: ULocale, today: LocalDate = LocalDate.now()): String =
    date.format(if (date < today.plusMonths(11)) "MMMM" else "MMMMy", locale)

/**
 * Whether floating actions should be out of the way: after scrolling down, until scrolling up. At
 * the top they always show, because a list that got short can no longer be scrolled to bring them back.
 */
val LazyListState.actionsHidden: Boolean get() = lastScrolledForward && canScrollBackward

/** Whether a row puts its amount under the name: with a large font there is no room for both side by side. */
@Composable
fun amountBelow(): Boolean = LocalDensity.current.fontScale > 1.3f

/** The longest name of a balance or a goal. */
const val NameLimit = 40

/** A menu row with its icon. */
@Composable
fun MenuItem(@StringRes label: Int, @DrawableRes icon: Int, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
        onClick = onClick,
    )
}

/** The first letter of a name, kept whole when it is an emoji or another surrogate pair. */
fun initialOf(name: String): String = name.trim().let { if (it.isEmpty()) "" else String(Character.toChars(it.codePointAt(0))).uppercase() }

/** A balance's shape in secondaryContainer with the initial of its name. Decorative for TalkBack. */
@Composable
fun BalanceAvatar(shape: BalanceShape, name: String, size: Dp, modifier: Modifier = Modifier) {
    val fontScale = LocalDensity.current.fontScale
    Box(
        modifier.size(size).clearAndSetSemantics {}.background(MaterialTheme.colorScheme.secondaryContainer, PolygonShape(shape.polygon)),
        contentAlignment = Alignment.Center,
    ) {
        // Sized from the shape, not from the font scale: the letter must stay inside it.
        val letter = (size.value * 0.42f / fontScale)
        Text(
            initialOf(name),
            style = flexStyle(letter.toInt().coerceAtLeast(6), (letter * 1.2f).toInt().coerceAtLeast(8), 600).copy(fontSize = letter.sp),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.scaledFrom(size),
        )
    }
}

/** Grows and shrinks what is inside a box made for [size] while the box flies between two screens. */
fun Modifier.scaledFrom(size: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    layout(placeable.width, placeable.height) {
        placeable.placeWithLayer(0, 0) {
            scaleX = constraints.maxWidth.toFloat() / size.roundToPx()
            scaleY = scaleX
        }
    }
}

/** Grouped list rows: 28 dp at the group's outer corners, 6 dp between rows. */
fun groupShape(index: Int, count: Int): SmoothCornerShape {
    val top = if (index == 0) 28.dp else 6.dp
    val bottom = if (index == count - 1) 28.dp else 6.dp
    return SmoothCornerShape(top, bottom)
}
