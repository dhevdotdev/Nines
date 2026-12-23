package dev.dhev.nines.ui.settings

import dev.dhev.nines.data.sync.ChangesFileProblem

data class ChangesFileItem(
    val name: String,
    val storageApp: String?,
    val applied: Int = 0,
    val skipped: Int = 0,
    val problem: ChangesFileProblem? = null,
    val clearsWaiting: Int = 0,
    val changesWaiting: Int = 0,
)

/** What happened to one change, in words. */
data class ChangeItem(
    val id: String,
    val title: String,
    val result: String,
    val isSkipped: Boolean,
)

data class ChangesUiState(
    val hasHabitsFile: Boolean = false,
    /** The habits file has a problem that stops Nines from reading changes too. */
    val isPaused: Boolean = false,
    val file: ChangesFileItem? = null,
    val changes: List<ChangeItem> = emptyList(),
    val message: String? = null,
    val isLoading: Boolean = false,
) {
    val needsAnswer: Boolean get() = file != null && file.clearsWaiting > 0
}

sealed interface ChangesAction {
    data class FilePicked(val document: String) : ChangesAction

    data object StopReading : ChangesAction

    data object ClearDays : ChangesAction

    data object KeepDays : ChangesAction

    data object MessageShown : ChangesAction
}
