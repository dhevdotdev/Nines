package dev.dhev.nines.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import dev.dhev.nines.data.AppearancePreferencesStore
import dev.dhev.nines.data.local.NinesDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/** Redraws the home-screen widget whenever habits, entries or the app's palette change, wherever the change came from. */
@OptIn(FlowPreview::class)
fun startWidgetRefresh(context: Context, database: NinesDatabase, appearance: AppearancePreferencesStore, scope: CoroutineScope) {
    scope.launch {
        merge(
            database.invalidationTracker.createFlow("habits", "entries", "schedule_versions", emitInitialState = false),
            appearance.appearance.distinctUntilChanged().drop(1),
        ).debounce(DEBOUNCE_MS).collect { drawTodayWidgets(context) }
    }
    scope.launch { publishPickerPreview(context) }
}

/** Android 15 and later show a rendered preview in the widget picker. The system rate-limits it, so publish once. */
private suspend fun publishPickerPreview(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    val receiver = ComponentName(context, TodayWidgetReceiver::class.java)
    val info = AppWidgetManager.getInstance(context)?.installedProviders?.firstOrNull { it.provider == receiver }
    val missing = info != null && info.generatedPreviewCategories and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN == 0
    if (missing) GlanceAppWidgetManager(context).setWidgetPreviews(TodayWidgetReceiver::class)
}

private const val DEBOUNCE_MS = 300L
