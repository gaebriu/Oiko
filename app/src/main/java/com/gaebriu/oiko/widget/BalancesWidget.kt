package com.gaebriu.oiko.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.Balance
import com.gaebriu.oiko.data.BalanceWithValue
import com.gaebriu.oiko.data.Overview
import com.gaebriu.oiko.money.CurrencyTotal
import com.gaebriu.oiko.money.MoneyFormat
import kotlinx.coroutines.flow.first

/** "Saldos": the total when it is narrow (2×2), the list of balances when it is wide (4×2). */
class BalancesWidget : GlanceAppWidget() {
    // Android picks the largest one that fits, so each step in height is where one more balance, or a larger font, has room.
    private val sizes = setOf(
        DpSize(110.dp, 110.dp), DpSize(140.dp, 140.dp), DpSize(150.dp, 180.dp), DpSize(170.dp, 220.dp),
        DpSize(Wide.dp, 110.dp), DpSize(Wide.dp, 128.dp), DpSize(Wide.dp, 156.dp), DpSize(Wide.dp, 184.dp), DpSize(Wide.dp, 264.dp),
        DpSize(310.dp, 156.dp), DpSize(310.dp, 184.dp), DpSize(310.dp, 264.dp),
    )
    override val sizeMode = SizeMode.Responsive(sizes)
    override val previewSizeMode: PreviewSizeMode = SizeMode.Responsive(setOf(DpSize(150.dp, 180.dp), DpSize(310.dp, 184.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val overview = context.container.repository.overview
        val first = overview.first()
        // Collected inside: while Glance holds the widget open, an update does not run provideGlance again.
        provideContent {
            val current by overview.collectAsState(first)
            BalancesContent(current)
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val names = listOf(R.string.preview_balance_account to 124050L, R.string.preview_balance_savings to 8620L)
        val items = names.mapIndexed { index, (name, value) ->
            BalanceWithValue(Balance(index + 1L, context.inAppLanguage().getString(name), "EUR", "circle", index, createdAt = 0), value)
        }
        provideContent { BalancesContent(Overview(items, listOf(CurrencyTotal("EUR", items.sumOf { it.value })), emptyList(), emptyList())) }
    }

    companion object {
        /** From three columns on. */
        const val Wide = 250
    }
}

class BalancesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = BalancesWidget()
}

@Composable
private fun BalancesContent(overview: Overview) {
    val env = widgetEnv()
    WidgetSurface(env) {
        if (overview.active.isEmpty()) {
            WidgetText(string(R.string.balances_empty_title), 14, maxLines = 3)
        } else {
            Column(GlanceModifier.fillMaxSize()) {
                Column(GlanceModifier.fillMaxWidth().defaultWeight().padding(horizontal = 4.dp)) {
                    if (widgetWidth() >= BalancesWidget.Wide) BalanceRows(overview, env) else Total(overview, env)
                }
                Row(GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.End) { RegisterButton() }
            }
        }
    }
}

/** The main currency's total, like the title of the balances screen, and the other currencies if they fit. */
@Composable
private fun Total(overview: Overview, env: WidgetEnv) {
    val main = overview.totals.first()
    val label = overview.active.singleOrNull()?.balance?.name ?: string(R.string.total)
    val width = widgetWidth() - 2 * WidgetMath.PADDING - 8
    val text = MoneyFormat.format(main.minor, main.currency, env.locale)
    val size = env.fit(text, width, 32, 28, 24, 22, 20, 18, 16, 14, 12, 10)
    val left = widgetHeight() - 2 * WidgetMath.PADDING - WidgetMath.BUTTON - size * 1.35f * env.fontScale
    val lines = (left / (19 * env.fontScale)).toInt()
    if (lines >= 1) WidgetText(label, 14, color = GlanceTheme.colors.onSurfaceVariant)
    WidgetText(text, size, weight = FontWeight.Bold, spoken = MoneyFormat.spoken(main.minor, main.currency, env.locale))
    for (other in overview.totals.drop(1).take((lines - 1).coerceAtLeast(0))) {
        val otherText = MoneyFormat.format(other.minor, other.currency, env.locale)
        WidgetText(
            otherText, env.fit(otherText, width, 14, 12, 10),
            color = GlanceTheme.colors.onSurfaceVariant, spoken = MoneyFormat.spoken(other.minor, other.currency, env.locale),
        )
    }
}

@Composable
private fun BalanceRows(overview: Overview, env: WidgetEnv) {
    val width = (widgetWidth() - 2 * WidgetMath.PADDING - 8) * 0.65f
    for (item in overview.active.take(WidgetMath.rows(widgetHeight(), env.fontScale))) {
        val text = MoneyFormat.format(item.value, item.balance.currency, env.locale)
        Row(GlanceModifier.fillMaxWidth().height(WidgetMath.rowHeight(env.fontScale).dp), verticalAlignment = Alignment.CenterVertically) {
            WidgetText(item.balance.name, 14, GlanceModifier.defaultWeight().padding(end = 12.dp))
            WidgetText(
                text, env.fit(text, width, 15, 14, 12, 10, 8),
                weight = FontWeight.Medium, spoken = MoneyFormat.spoken(item.value, item.balance.currency, env.locale),
            )
        }
    }
}
