package com.gaebriu.oiko.widget

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Paint
import android.graphics.Typeface
import android.icu.util.ULocale
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.gaebriu.oiko.MainActivity
import com.gaebriu.oiko.R

/** Shows the current data in every widget on the home screen. Does nothing when there are none. */
suspend fun refreshWidgets(context: Context) {
    BalancesWidget().updateAll(context)
    GoalWidget().updateAll(context)
}

// Compose state and not a flow: a widget preview waits for every collector to end, so it would never be ready.
private var redraws by mutableIntStateOf(0)

/** The language or the font size changed. The widgets Glance still holds open only notice through [redraws]. */
suspend fun redrawWidgets(context: Context) {
    redraws++
    refreshWidgets(context)
}

/**
 * Gives the system's widget list a picture with sample data, on Android 15 or later.
 * shortcut: published only once, so it keeps its language; publish again if the app ever has its own language setting.
 */
suspend fun publishWidgetPreviews(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    val system = context.getSystemService(android.appwidget.AppWidgetManager::class.java)
    val missing = system.getInstalledProvidersForPackage(context.packageName, null).filter { it.generatedPreviewCategories == 0 }
    val manager = GlanceAppWidgetManager(context)
    for (receiver in listOf(BalancesWidgetReceiver::class, GoalWidgetReceiver::class)) {
        if (missing.none { it.provider.className == receiver.java.name }) continue
        // Android takes only a few an hour. What it refuses is tried again the next time the app opens.
        if (manager.setWidgetPreviews(receiver) == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_RATE_LIMITED) return
    }
}

/**
 * This context in the language chosen for the app. When Android starts the app only for a widget, with no screen,
 * it gives it the phone's language instead.
 */
fun Context.inAppLanguage(): Context {
    val chosen = getSystemService(LocaleManager::class.java).applicationLocales
    if (chosen.isEmpty) return this
    return createConfigurationContext(Configuration(resources.configuration).apply { setLocales(chosen) })
}

/** What a widget needs to know about the phone to write and size its texts. */
data class WidgetEnv(val locale: ULocale, val fontScale: Float, private val density: Float) {
    /** Width of [text] in dp, with some room for system fonts wider than the default. */
    fun width(text: String, size: Int): Float {
        val paint = Paint().apply { textSize = size * fontScale * density; typeface = Typeface.DEFAULT_BOLD }
        return paint.measureText(text) / density * 1.08f
    }

    /** The largest of [sizes] that shows [text] whole: an amount is never cut. */
    fun fit(text: String, width: Float, vararg sizes: Int): Int = WidgetMath.fit(width, sizes.asList()) { width(text, it) }
}

@Composable
fun widgetEnv(): WidgetEnv {
    redraws
    val resources = LocalContext.current.inAppLanguage().resources
    val configuration = resources.configuration
    return WidgetEnv(ULocale.forLocale(configuration.locales[0]), configuration.fontScale, resources.displayMetrics.density)
}

@Composable
fun string(@StringRes id: Int, vararg args: Any): String = LocalContext.current.inAppLanguage().getString(id, *args)

/** The squircle in the widget's background color. [onClick] is what a tap anywhere but the + does. A new [env] starts over. */
@Composable
fun WidgetSurface(env: WidgetEnv, onClick: Action = actionStartActivity<MainActivity>(), content: @Composable () -> Unit) {
    GlanceTheme {
        Box(
            GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .cornerRadius(24.dp) // clips the touch ripple, and keeps the launcher from cutting its own corners
                .background(ImageProvider(R.drawable.widget_background), colorFilter = ColorFilter.tint(GlanceTheme.colors.widgetBackground))
                .clickable(onClick)
                .padding(WidgetMath.PADDING.dp),
            contentAlignment = Alignment.Center,
        ) { key(env) { content() } }
    }
}

/** The + that opens the register sheet over the home screen, on [balanceId] if there is one. */
@Composable
fun RegisterButton(balanceId: Long? = null) {
    val parameters = if (balanceId == null) actionParametersOf() else actionParametersOf(RegisterActivity.balanceKey to balanceId)
    Box(
        GlanceModifier
            .size(WidgetMath.BUTTON.dp)
            .cornerRadius(16.dp)
            .background(ImageProvider(R.drawable.widget_button), colorFilter = ColorFilter.tint(GlanceTheme.colors.primaryContainer))
            .clickable(actionStartActivity<RegisterActivity>(parameters)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(R.drawable.ic_add),
            contentDescription = string(R.string.fab_open),
            modifier = GlanceModifier.size(24.dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer),
        )
    }
}

/** One line of text, or [maxLines]. [spoken] is for TalkBack when the text alone reads badly. */
@Composable
fun WidgetText(
    text: String,
    size: Int,
    modifier: GlanceModifier = GlanceModifier,
    color: ColorProvider = GlanceTheme.colors.onSurface,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    spoken: String? = null,
) {
    Text(
        text,
        modifier = if (spoken == null) modifier else modifier.semantics { contentDescription = spoken },
        style = TextStyle(color = color, fontSize = size.sp, fontWeight = weight),
        maxLines = maxLines,
    )
}

/** The breakpoint in use, in dp. */
@Composable
fun widgetWidth(): Float = LocalSize.current.width.value

@Composable
fun widgetHeight(): Float = LocalSize.current.height.value
