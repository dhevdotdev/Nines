package dev.dhev.nines.widget

import android.content.Context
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
}

private const val DEBOUNCE_MS = 300L
