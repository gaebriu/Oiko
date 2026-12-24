package com.gaebriu.oiko.ui.components

import android.accessibilityservice.AccessibilityServiceInfo
import android.icu.text.DateFormat
import android.icu.util.ULocale
import android.view.accessibility.AccessibilityManager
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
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
 * They also stay with TalkBack or a switch: there, a button that is not on screen cannot be found.
 */
val LazyListState.actionsHidden: Boolean
    @Composable get() = lastScrolledForward && canScrollBackward && !movesByElement()

/** Whether an accessibility service goes through the screen element by element, like TalkBack and Switch Access. */
@Composable
private fun movesByElement(): Boolean {
    val manager = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    fun read() = manager.isTouchExplorationEnabled || manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
        it.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_REQUEST_TOUCH_EXPLORATION != 0 || it.id.contains("switch", ignoreCase = true)
    }
    return produceState(read()) {
        val listener = AccessibilityManager.AccessibilityServicesStateChangeListener { value = read() }
        manager.addAccessibilityServicesStateChangeListener(listener)
        awaitDispose { manager.removeAccessibilityServicesStateChangeListener(listener) }
    }.value
}

/** TalkBack reads [text] instead of what is written, for amounts such as "51,00 US$". */
fun Modifier.readAs(text: String): Modifier = clearAndSetSemantics { contentDescription = text }

/** For a long list: TalkBack goes through the screen's floating buttons first, and does not leave them for after years of transactions. */
fun Modifier.readAfterActions(): Modifier = semantics { isTraversalGroup = true; traversalIndex = 1f }

/** TalkBack reads this as soon as it shows or changes, for errors that appear away from the finger. */
fun Modifier.announced(): Modifier = semantics { liveRegion = LiveRegionMode.Polite }

/** Whether text is too large for the width: past 130% on a 360 dp phone, or less with a larger display size. Rows then put the amount under the name. */
@Composable
fun largeText(): Boolean = LocalDensity.current.fontScale * 360 / LocalWindowInfo.current.containerDpSize.width.value.coerceIn(1f, 360f) > 1.3f

/** Text in [content] grows with the system font up to [max], where more would not fit. */
@Composable
fun CapFont(max: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(max)), content = content)
}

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
