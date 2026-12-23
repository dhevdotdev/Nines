package dev.dhev.nines.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.dhev.nines.MainActivity
import dev.dhev.nines.R
import dev.dhev.nines.data.AppearancePreferences
import dev.dhev.nines.data.AppearancePreferencesStore
import dev.dhev.nines.data.HabitRepository
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.TargetKind
import dev.dhev.nines.ui.habits.HabitListItem
import dev.dhev.nines.ui.habits.formatValue
import dev.dhev.nines.ui.habits.observeTodayHabitItems
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import java.time.Clock
import java.time.LocalDate

/** Today's active Habits: the check completes a yes/no Habit, the pencil or row logs a measurable one. */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val koin = GlobalContext.get()
        val itemsFlow = koin.get<HabitRepository>().observeTodayHabitItems(koin.get<Clock>())
        val appearanceFlow = koin.get<AppearancePreferencesStore>().appearance
        val firstItems = itemsFlow.first()
        val firstAppearance = appearanceFlow.first()
        // Glance keeps this composition alive for a while and only recomposes it on update, so the
        // content has to observe its data instead of capturing one read.
        provideContent {
            val items by itemsFlow.collectAsState(firstItems)
            val appearance by appearanceFlow.collectAsState(firstAppearance)
            TodayContent(items, appearance)
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { TodayContent(previewItems, AppearancePreferences()) }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (!canDrawDirectly) {
            super.onUpdate(context, appWidgetManager, appWidgetIds)
            return
        }
        val broadcast = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                drawTodayWidgets(context)
            } finally {
                broadcast.finish()
            }
        }
    }
}

/** Glance creates this by reflection, and its own shrinker rule keeps the class but not the constructor. */
@Keep
class ToggleHabitCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habitId = parameters[HabitIdKey] ?: return
        val koin = GlobalContext.get()
        koin.get<HabitRepository>().toggleCompletion(habitId, LocalDate.now(koin.get<Clock>()))
        drawTodayWidgets(context)
    }

    companion object {
        val HabitIdKey = ActionParameters.Key<Long>("habitId")
    }
}

@Composable
private fun TodayContent(items: List<HabitListItem>, appearance: AppearancePreferences) {
    val context = LocalContext.current
    val palette = remember(appearance, context) { WidgetPalette.from(context, appearance) }
    GlanceTheme(colors = palette.scheme) {
        val openApp = actionStartActivity(context.openAppIntent())
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(palette.page)
                .cornerRadius(24.dp)
                .padding(start = 10.dp, end = 10.dp, top = 8.dp),
        ) {
            if (items.isEmpty()) {
                EmptyMessage(openApp)
            } else {
                DayHeader(done = items.count { it.completed }, total = items.size, onClick = openApp)
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(items, itemId = { it.id }) { item -> HabitWidgetRow(item, palette.habit(Color(item.color))) }
                }
            }
        }
    }
}

@Composable
private fun DayHeader(done: Int, total: Int, onClick: Action) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 4.dp).clickable(onClick),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (done == total) {
            Text(
                text = "All done for today",
                style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            )
        } else {
            Text(
                text = "$done",
                style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 18.sp, fontWeight = FontWeight.Medium),
            )
            Text(
                text = " of $total done",
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                modifier = GlanceModifier.padding(bottom = 2.dp),
            )
        }
    }
}

@Composable
private fun EmptyMessage(onClick: Action) {
    Box(modifier = GlanceModifier.fillMaxSize().clickable(onClick), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Nothing tracked yet",
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            )
            Text(
                text = "Tap to add your first habit",
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
            )
        }
    }
}

@Composable
private fun HabitWidgetRow(item: HabitListItem, colors: HabitWidgetColors) {
    val context = LocalContext.current
    val measurable = item.type == HabitType.NUMERICAL
    val quickLog = actionStartActivity(
        Intent(context, QuickLogActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            .putExtra(QuickLogActivity.EXTRA_HABIT_ID, item.id),
    )
    val rowAction = if (measurable) quickLog else actionStartActivity(context.openAppIntent(item.id))
    val buttonAction = if (measurable) {
        quickLog
    } else {
        actionRunCallback<ToggleHabitCallback>(actionParametersOf(ToggleHabitCallback.HabitIdKey to item.id))
    }
    Box(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(colors.card)
                .cornerRadius(17.dp)
                .clickable(rowAction)
                .padding(start = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WidgetBloom(item, colors)
            Text(
                text = item.name,
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                modifier = GlanceModifier.defaultWeight().padding(start = 8.dp),
            )
            if (measurable) {
                Text(
                    text = statusLine(item),
                    maxLines = 1,
                    style = TextStyle(
                        color = if (item.isLogged) colors.accent else GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    ),
                    modifier = GlanceModifier.padding(start = 8.dp),
                )
            }
            ActionBloom(item, colors, buttonAction)
        }
    }
}

@Composable
private fun WidgetBloom(item: HabitListItem, colors: HabitWidgetColors) {
    val context = LocalContext.current
    val masks = remember(item.currentScore, item.iconKey) { BloomMasks.draw(context, item.currentScore.toFloat(), item.iconKey) }
    Box(modifier = GlanceModifier.size(BLOOM_SIZE), contentAlignment = Alignment.Center) {
        TintedImage(ImageProvider(masks.track), colors.track, GlanceModifier.size(BLOOM_SIZE))
        TintedImage(ImageProvider(masks.active), colors.accent, GlanceModifier.size(BLOOM_SIZE))
        TintedImage(ImageProvider(masks.icon), colors.onAccent, GlanceModifier.size(BLOOM_ICON_SIZE))
    }
}

/** The app's check-off control at rest: an open ring until something is logged, then a filled bloom. */
@Composable
private fun ActionBloom(item: HabitListItem, colors: HabitWidgetColors, action: Action) {
    val measurable = item.type == HabitType.NUMERICAL
    val label = when {
        measurable -> "Edit ${item.name} value"
        item.completed -> "Mark ${item.name} incomplete"
        else -> "Mark ${item.name} complete"
    }
    Box(modifier = GlanceModifier.size(width = 42.dp, height = 34.dp).cornerRadius(17.dp).clickable(action), contentAlignment = Alignment.Center) {
        TintedImage(
            provider = ImageProvider(if (item.isLogged) R.drawable.ic_widget_bloom else R.drawable.ic_widget_ring),
            tint = if (item.isLogged) colors.accent else GlanceTheme.colors.outline,
            modifier = GlanceModifier.size(24.dp),
            description = label,
        )
        TintedImage(
            provider = ImageProvider(if (measurable) R.drawable.ic_widget_edit else R.drawable.ic_widget_check),
            tint = if (item.isLogged) colors.onAccent else colors.accent,
            modifier = GlanceModifier.size(13.dp),
        )
    }
}

@Composable
private fun TintedImage(provider: ImageProvider, tint: ColorProvider, modifier: GlanceModifier, description: String? = null) {
    Image(provider = provider, contentDescription = description, colorFilter = ColorFilter.tint(tint), modifier = modifier)
}

private val HabitListItem.isLogged: Boolean
    get() = if (type == HabitType.NUMERICAL) currentValue != null else completed

/** NEW_TASK | CLEAR_TOP: replace whatever Nines was showing, never stack a second copy of the app. */
internal fun Context.openAppIntent(habitId: Long? = null): Intent = Intent(this, MainActivity::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    .apply { habitId?.let { putExtra(MainActivity.OPEN_HABIT_ID, it) } }

internal fun statusLine(item: HabitListItem): String {
    val unit = item.unit?.let { " $it" }.orEmpty()
    return when {
        item.type == HabitType.BOOLEAN -> if (item.completed) "Done" else "Not logged"
        item.currentValue == null -> "Not logged"
        item.targetValue != null -> "${formatValue(item.currentValue)}/${formatValue(item.targetValue)}$unit"
        else -> "${formatValue(item.currentValue)}$unit"
    }
}

private val previewItems = listOf(
    HabitListItem(
        id = 1,
        name = "Meditate",
        color = 0xFF00897B.toInt(),
        iconKey = "meditate",
        type = HabitType.BOOLEAN,
        completed = true,
        currentScore = 0.93,
    ),
    HabitListItem(
        id = 2, name = "Read", color = 0xFFFB8C00.toInt(), iconKey = "book", type = HabitType.NUMERICAL, completed = false,
        currentScore = 0.78, currentValue = 12.0, targetValue = 20.0, targetKind = TargetKind.AT_LEAST, unit = "pages",
    ),
    HabitListItem(
        id = 3,
        name = "Run",
        color = 0xFFE53935.toInt(),
        iconKey = "run",
        type = HabitType.BOOLEAN,
        completed = false,
        currentScore = 0.42,
    ),
)
