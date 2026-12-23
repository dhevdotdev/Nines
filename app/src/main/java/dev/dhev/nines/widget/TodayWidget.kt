package dev.dhev.nines.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.dhev.nines.MainActivity
import dev.dhev.nines.R
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.ui.habits.HabitListItem
import dev.dhev.nines.ui.habits.formatValue
import dev.dhev.nines.ui.habits.todayHabitItems
import org.koin.core.context.GlobalContext
import java.time.Clock
import java.time.LocalDate

/** Today's active Habits: tap the check to complete a yes/no Habit, tap a measurable one to log a value. */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val koin = GlobalContext.get()
        val items = koin.get<HabitRepository>().todayHabitItems(koin.get<Clock>())
        provideContent { GlanceTheme { TodayContent(context, items) } }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

class ToggleHabitCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habitId = parameters[HabitIdKey] ?: return
        val koin = GlobalContext.get()
        koin.get<HabitRepository>().toggleCompletion(habitId, LocalDate.now(koin.get<Clock>()))
        TodayWidget().update(context, glanceId)
    }

    companion object {
        val HabitIdKey = ActionParameters.Key<Long>("habitId")
    }
}

@Composable
private fun TodayContent(context: Context, items: List<HabitListItem>) {
    val open = actionStartActivity(Intent(context, MainActivity::class.java))
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(28.dp)
            .padding(12.dp),
    ) {
        val done = items.count { it.completed }
        Text(
            text = if (items.isEmpty()) "Nines" else "$done of ${items.size} done",
            style = TextStyle(color = GlanceTheme.colors.primary, fontWeight = FontWeight.Bold),
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clickable(open),
        )
        when {
            items.isEmpty() -> EmptyMessage("Add a habit to see it here", open)

            done == items.size -> EmptyMessage("All done for today", open)

            else -> LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(items, itemId = { it.id }) { item -> HabitWidgetRow(context, item) }
            }
        }
    }
}

@Composable
private fun EmptyMessage(text: String, open: androidx.glance.action.Action) {
    Box(
        modifier = GlanceModifier.fillMaxSize().clickable(open),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant))
    }
}

@Composable
private fun HabitWidgetRow(context: Context, item: HabitListItem) {
    val accent = Color(item.color)
    val isBoolean = item.type == HabitType.BOOLEAN
    val rowAction = if (isBoolean) {
        actionRunCallback<ToggleHabitCallback>(actionParametersOf(ToggleHabitCallback.HabitIdKey to item.id))
    } else {
        actionStartActivity(
            Intent(context, QuickLogActivity::class.java).putExtra(QuickLogActivity.EXTRA_HABIT_ID, item.id),
        )
    }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(GlanceTheme.colors.surfaceVariant)
            .cornerRadius(20.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clickable(rowAction),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.name,
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Medium),
            )
            Text(
                text = statusLine(item),
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant),
            )
        }
        Spacer(GlanceModifier.width(8.dp))
        Box(
            modifier = GlanceModifier
                .size(36.dp)
                .cornerRadius(18.dp)
                .background(if (item.completed) ColorProvider(accent) else GlanceTheme.colors.outline),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(if (isBoolean) R.drawable.ic_widget_check else R.drawable.ic_widget_edit),
                contentDescription = if (isBoolean) "Mark ${item.name} done" else "Log ${item.name}",
                modifier = GlanceModifier.size(20.dp),
            )
        }
    }
}

internal fun statusLine(item: HabitListItem): String = when {
    item.type == HabitType.BOOLEAN -> if (item.completed) "Done" else "To do"
    item.targetValue != null -> "${formatValue(item.currentValue ?: 0.0)}/${formatValue(item.targetValue)}${item.unit?.let { " $it" } ?: ""}"
    else -> item.currentValue?.let { "${formatValue(it)}${item.unit?.let { u -> " $u" } ?: ""}" } ?: "Not logged"
}
