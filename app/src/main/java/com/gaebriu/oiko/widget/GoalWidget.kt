package com.gaebriu.oiko.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalGlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.unit.ColorProvider
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.Balance
import com.gaebriu.oiko.data.BalanceWithValue
import com.gaebriu.oiko.data.Goal
import com.gaebriu.oiko.data.GoalWithValue
import com.gaebriu.oiko.money.GoalMath
import com.gaebriu.oiko.money.MoneyFormat
import com.gaebriu.oiko.ui.theme.BalanceShape
import com.gaebriu.oiko.ui.theme.toPath
import kotlinx.coroutines.flow.first

/** "Objetivo" (2×2): the progress of the goal chosen when the widget was added. */
class GoalWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(110.dp, 110.dp), DpSize(140.dp, 140.dp), DpSize(150.dp, 180.dp), DpSize(170.dp, 220.dp)),
    )
    override val previewSizeMode: PreviewSizeMode = SizeMode.Responsive(setOf(DpSize(150.dp, 180.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val overview = context.container.repository.overview
        val first = overview.first()
        provideContent {
            val current by overview.collectAsState(first)
            val chosen = currentState<Preferences>()[goalKey]
            GoalContent(current.goals.firstOrNull { it.goal.id == chosen })
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val balance = Balance(1, context.inAppLanguage().getString(R.string.preview_balance_savings), "EUR", "circle", 0, createdAt = 0)
        val goal = Goal(1, context.inAppLanguage().getString(R.string.preview_goal), target = 120000, balanceId = 1, position = 0, createdAt = 0)
        provideContent { GoalContent(GoalWithValue(goal, BalanceWithValue(balance, 86000))) }
    }

    companion object {
        /** The goal's id, in the state Glance keeps for each widget. */
        val goalKey = longPreferencesKey("goal")
    }
}

class GoalWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = GoalWidget()
}

@Composable
private fun GoalContent(item: GoalWithValue?) {
    val env = widgetEnv()
    if (item == null) {
        // Not chosen yet, or deleted: a tap asks again. An undone delete brings the goal back by itself.
        val id = GlanceAppWidgetManager(LocalContext.current).getAppWidgetId(LocalGlanceId.current)
        WidgetSurface(env, onClick = actionStartActivity(GoalWidgetActivity.intent(LocalContext.current, id))) {
            WidgetText(string(R.string.widget_choose_goal), 14, maxLines = 3)
        }
        return
    }
    val (goal, balance) = item
    val currency = balance.balance.currency
    val reached = goal.reachedAt != null
    fun money(minor: Long) = MoneyFormat.format(minor, currency, env.locale, short = true)
    val amount = if (reached) goal.target else (goal.target - balance.value).coerceAtLeast(0)
    val line = if (reached) R.string.goal_reached else R.string.goal_missing
    val status = string(line, money(amount))
    val spoken = string(line, MoneyFormat.spoken(amount, currency, env.locale, short = true))
    // Like the goal's screen: a reached goal, or one on an archived balance, takes no more money.
    val canRegister = !reached && !balance.balance.archived
    val width = widgetWidth() - 2 * WidgetMath.PADDING - 4

    val percent = MoneyFormat.percent(GoalMath.percent(balance.value, goal.target), env.locale)
    WidgetSurface(env) {
        if (env.fontScale > 1.3f) {
            // No room for the text next to the +: it goes on top, in the full width, and the ring gets small.
            Column(GlanceModifier.fillMaxSize()) {
                Column(GlanceModifier.fillMaxWidth().defaultWeight().padding(horizontal = 4.dp)) {
                    GoalText(goal.name, status, if (reached) spoken else "$percent, $spoken", env.fit(money(amount), width, 14, 12, 10, 8))
                }
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    GoalImage(item, WidgetMath.BUTTON, GlanceModifier.size(WidgetMath.BUTTON.dp))
                    Spacer(GlanceModifier.defaultWeight())
                    if (canRegister) RegisterButton(goal.balanceId)
                }
            }
        } else {
            val text = if (canRegister) width - WidgetMath.BUTTON - 4 else width
            Column(GlanceModifier.fillMaxSize()) {
                Box(GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
                    val ring = (widgetHeight() - 2 * WidgetMath.PADDING - 60).coerceIn(48f, 96f)
                    GoalImage(item, ring, GlanceModifier.fillMaxSize())
                    if (!reached) {
                        // Sized from the ring, not from the font scale: it must stay inside.
                        WidgetText(percent, (ring * 0.21f / env.fontScale).toInt(), weight = FontWeight.Bold)
                    }
                }
                Spacer(GlanceModifier.height(8.dp))
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(GlanceModifier.defaultWeight().padding(start = 4.dp, end = 4.dp)) {
                        GoalText(goal.name, status, spoken, env.fit(money(amount), text, 12, 11, 10, 9, 8), nameLines = if (widgetHeight() >= 180) 2 else 1)
                    }
                    if (canRegister) RegisterButton(goal.balanceId)
                }
            }
        }
    }
}

@Composable
private fun GoalText(name: String, status: String, spoken: String, size: Int, nameLines: Int = 1) {
    WidgetText(name, 14, weight = FontWeight.Medium, maxLines = nameLines)
    WidgetText(status, size, color = GlanceTheme.colors.onSurfaceVariant, maxLines = 2, spoken = spoken)
}

/** The wavy ring, or the seal once the goal is reached, about [size] dp wide. White masks that Glance tints, so they follow the theme by themselves. */
@Composable
private fun GoalImage(item: GoalWithValue, size: Float, modifier: GlanceModifier) {
    val colors = GlanceTheme.colors
    val pixels = (RingSize * LocalContext.current.resources.displayMetrics.density).toInt()
    Box(modifier, contentAlignment = Alignment.Center) {
        if (item.goal.reachedAt != null) {
            Mask(remember(pixels) { sealMask(pixels) }, colors.tertiary)
            Image(ImageProvider(R.drawable.ic_check), null, GlanceModifier.size((size * 0.45f).dp), colorFilter = ColorFilter.tint(colors.onTertiary))
        } else {
            val fraction = GoalMath.fraction(item.item.value, item.goal.target)
            val near = GoalMath.isNear(item.item.value, item.goal.target)
            val (track, wave) = remember(fraction, near, pixels) { ringMasks(fraction, near, pixels) }
            Mask(track, colors.secondaryContainer)
            Mask(wave, if (near) colors.tertiary else colors.primary)
        }
    }
}

@Composable
private fun Mask(bitmap: Bitmap, color: ColorProvider) =
    Image(ImageProvider(bitmap), contentDescription = null, modifier = GlanceModifier.fillMaxSize(), colorFilter = ColorFilter.tint(color))

/** Side of the ring's image, in dp. */
private const val RingSize = 96f

/** What is missing and what is done. Same rule as in the app: from 90% the wave gets taller and tighter. */
private fun ringMasks(fraction: Float, near: Boolean, pixels: Int): Pair<Bitmap, Bitmap> {
    val ring = RingMath(RingSize, stroke = 7f, gap = 5f, amplitude = if (near) 3f else 1.8f, wavelength = if (near) 22f else 30f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.WHITE
    }
    fun draw(sweep: Sweep?, radius: (Float) -> Float) = mask(pixels, RingSize) { canvas ->
        if (sweep == null) return@mask
        val path = Path()
        val steps = (sweep.end - sweep.start).toInt().coerceAtLeast(1)
        for (step in 0..steps) {
            val degrees = sweep.start + (sweep.end - sweep.start) * step / steps
            val angle = Math.toRadians(degrees - 90.0)
            val x = RingSize / 2 + radius(degrees) * Math.cos(angle).toFloat()
            val y = RingSize / 2 + radius(degrees) * Math.sin(angle).toFloat()
            if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
    }
    return draw(ring.track(fraction)) { ring.trackRadius } to draw(ring.wave(fraction), ring::radius)
}

private fun sealMask(pixels: Int): Bitmap = mask(pixels, 1f) { canvas ->
    canvas.drawPath(BalanceShape.SoftBurst.polygon.cubics.toPath().asAndroidPath(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
}

/**
 * A square white image, where [side] is its width in the units [draw] uses. In full color, not ALPHA_8:
 * Android saves the widget list's previews as PNG, and those cannot be.
 */
private fun mask(pixels: Int, side: Float, draw: (Canvas) -> Unit): Bitmap =
    createBitmap(pixels, pixels).also { bitmap ->
        draw(Canvas(bitmap).apply { scale(pixels / side, pixels / side) })
    }
