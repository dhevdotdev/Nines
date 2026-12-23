package dev.dhev.nines.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import dev.dhev.nines.data.local.NinesDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/** Redraws the home-screen widget whenever habits or entries change, wherever the change came from. */
@OptIn(FlowPreview::class)
fun startWidgetRefresh(context: Context, database: NinesDatabase, scope: CoroutineScope) {
    scope.launch {
        database.invalidationTracker
            .createFlow("habits", "entries", emitInitialState = false)
            .debounce(DEBOUNCE_MS)
            .collect { TodayWidget().updateAll(context) }
    }
}

private const val DEBOUNCE_MS = 300L
