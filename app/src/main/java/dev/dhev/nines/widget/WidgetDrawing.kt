package dev.dhev.nines.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val drawing = Mutex()

/**
 * Below Android 12 a widget's list rows are served by a live Glance session, so only Glance can
 * draw them. From 12 on the rows travel inside the RemoteViews and [drawTodayWidgets] can.
 */
internal val canDrawDirectly: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Renders every placed widget and hands it to the launcher before returning. Glance's own update
 * goes through a WorkManager job, which some phones hold back for many seconds once the app is in
 * the background, so a tap would look ignored.
 */
internal suspend fun drawTodayWidgets(context: Context) {
    val widget = TodayWidget()
    if (!canDrawDirectly) {
        widget.updateAll(context)
        return
    }
    drawing.withLock {
        val glance = GlanceAppWidgetManager(context)
        val launcher = AppWidgetManager.getInstance(context)
        launcher.getAppWidgetIds(ComponentName(context, TodayWidgetReceiver::class.java)).forEach { id ->
            launcher.updateAppWidget(id, widget.compose(context, glance.getGlanceIdBy(id)))
        }
    }
}
