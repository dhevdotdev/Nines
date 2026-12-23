package dev.dhev.nines.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.dhev.nines.data.local.entity.ChangeEntity
import dev.dhev.nines.data.sync.ChangeReports
import dev.dhev.nines.data.sync.ChangesFileLink
import dev.dhev.nines.data.sync.ChangesFileStore
import dev.dhev.nines.data.sync.ChangesFileSync
import dev.dhev.nines.data.sync.HabitsFileStore
import dev.dhev.nines.data.sync.StartReading
import dev.dhev.nines.data.sync.pausesChanges
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

class ChangesViewModel(
    private val sync: ChangesFileSync,
    store: ChangesFileStore,
    habitsFile: HabitsFileStore,
    reports: ChangeReports,
    private val clock: Clock,
) : ViewModel() {
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ChangesUiState> = combine(
        habitsFile.link,
        store.link,
        reports.observeHandled(),
        message,
        clock.everyMinute(),
    ) { habits, link, handled, message, now ->
        ChangesUiState(
            hasHabitsFile = habits != null,
            isPaused = habits?.problem.pausesChanges,
            file = link?.toItem(handled),
            changes = handled.map { it.toItem(now, LocalDate.now(clock)) },
            message = message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ChangesUiState(isLoading = true))

    fun onAction(action: ChangesAction) {
        when (action) {
            is ChangesAction.FilePicked -> viewModelScope.launch { message.value = startMessage(sync.start(action.document)) }
            ChangesAction.StopReading -> viewModelScope.launch { sync.stop() }
            ChangesAction.ClearDays -> viewModelScope.launch { sync.answer(clear = true) }
            ChangesAction.KeepDays -> viewModelScope.launch { sync.answer(clear = false) }
            ChangesAction.MessageShown -> message.value = null
        }
    }

    private fun startMessage(result: StartReading): String = when (result) {
        StartReading.STARTED -> "Reading changes from that file"
        StartReading.NOT_CHANGES -> "That isn't a Nines changes file"
        StartReading.NEWER_VERSION -> "That file needs a newer version of Nines"
        StartReading.CANNOT_OPEN -> "Nines couldn't open that file"
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

private fun ChangesFileLink.toItem(handled: List<ChangeEntity>): ChangesFileItem {
    val (applied, skipped) = handled.partition { it.skipReason == null }
    return ChangesFileItem(
        name = name ?: "Changes file",
        storageApp = storageApp,
        applied = applied.size,
        skipped = skipped.size,
        problem = problem,
        clearsWaiting = clearsWaiting,
        changesWaiting = waiting.size,
    )
}
