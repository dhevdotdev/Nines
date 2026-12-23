package dev.dhev.nines.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.dhev.nines.data.sync.ChangesFileChecks
import dev.dhev.nines.data.sync.ChangesFileSync
import dev.dhev.nines.data.sync.ChangesReport
import dev.dhev.nines.data.sync.HabitsFile
import dev.dhev.nines.data.sync.HabitsFileLink
import dev.dhev.nines.data.sync.HabitsFileStore
import dev.dhev.nines.data.sync.HabitsFileSync
import dev.dhev.nines.data.sync.PickedFile
import dev.dhev.nines.data.sync.SaveResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant

class SyncViewModel(
    private val sync: HabitsFileSync,
    store: HabitsFileStore,
    private val changes: ChangesFileSync,
    private val checks: ChangesFileChecks,
    clock: Clock,
) : ViewModel() {
    private data class Pending(val document: String, val picked: PickedFile.HasHabits)

    private val pending = MutableStateFlow<Pending?>(null)
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SyncUiState> = combine(store.link, pending, message, clock.everyMinute()) { link, pending, message, now ->
        SyncUiState(
            habitsFile = link?.toItem(now),
            question = pending?.picked?.let { RestoreQuestion(it.file.habits.size, it.phoneHasHabits, savedAgo(it.file.savedAt, now)) },
            message = message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SyncUiState(isLoading = true))

    fun onAction(action: SyncAction) {
        when (action) {
            is SyncAction.FileCreated -> viewModelScope.launch { start(action.document) }
            is SyncAction.FilePicked -> viewModelScope.launch { inspect(action.document) }
            SyncAction.SaveNow -> viewModelScope.launch { message.value = saveMessage(checks.check()) }
            SyncAction.StopSaving -> viewModelScope.launch { stop() }
            SyncAction.RestoreFromFile -> answer { document, file -> message.value = startMessage(sync.restoreAndStart(document, file)) }
            SyncAction.ReplaceFile -> answer { document, _ -> start(document) }
            SyncAction.DismissQuestion -> pending.value = null
            SyncAction.DismissReplacedEdit -> viewModelScope.launch { sync.dismissReplacedEdit() }
            SyncAction.MessageShown -> message.value = null
        }
    }

    private fun answer(act: suspend (String, HabitsFile) -> Unit) {
        val asked = pending.value ?: return
        pending.value = null
        viewModelScope.launch { act(asked.document, asked.picked.file) }
    }

    private suspend fun inspect(document: String) {
        when (val picked = sync.inspect(document)) {
            is PickedFile.Ready -> start(document, picked.changes)
            is PickedFile.HasHabits -> pending.value = Pending(document, picked)
            is PickedFile.Refused -> message.value = refusal(picked.reason)
        }
    }

    private suspend fun start(document: String, handled: ChangesReport? = null) {
        message.value = startMessage(sync.start(document, handled))
    }

    /** Changes need the habits file to report to, so they stop with it. */
    private suspend fun stop() {
        changes.stop()
        sync.stop()
    }

    private fun startMessage(result: SaveResult): String = when (result) {
        SaveResult.SAVED, SaveResult.UNCHANGED -> "Saved your habits"
        SaveResult.NOT_SAVED -> "Nines couldn't save to that file"
    }

    private fun saveMessage(result: SaveResult): String = when (result) {
        SaveResult.SAVED -> "Saved your habits"
        SaveResult.UNCHANGED -> "Already up to date"
        SaveResult.NOT_SAVED -> "Couldn't save just now"
    }

    private fun refusal(reason: PickedFile.Reason): String = when (reason) {
        PickedFile.Reason.EXPORT -> "That's an export. Bring it in with Import habits, then choose a new file here"
        PickedFile.Reason.NOT_NINES -> "That isn't a Nines habits file, so Nines left it alone"
        PickedFile.Reason.NEWER_VERSION -> "A newer version of Nines saved that file. Update Nines to use it"
        PickedFile.Reason.CANNOT_OPEN -> "Nines couldn't open that file"
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

private fun HabitsFileLink.toItem(now: Instant) = HabitsFileItem(
    name = name ?: "Habits file",
    storageApp = storageApp,
    saved = lastSave?.let { savedAgo(it.at, now) },
    problem = problem,
    replacedAnEdit = replacedAnEdit,
)

internal fun savedAgo(at: Instant, now: Instant): String = "Saved ${timeAgo(at, now)}"
