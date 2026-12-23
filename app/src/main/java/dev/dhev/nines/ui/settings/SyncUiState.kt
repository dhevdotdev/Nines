package dev.dhev.nines.ui.settings

import dev.dhev.nines.data.sync.HabitsFileProblem

data class HabitsFileItem(
    val name: String,
    val storageApp: String?,
    val saved: String?,
    val problem: HabitsFileProblem? = null,
    val replacedAnEdit: Boolean = false,
)

/** Asked before saving over a file that differs from this phone. */
data class RestoreQuestion(
    val habitCount: Int,
    val phoneHasHabits: Boolean,
    /** When the file was saved, in words. The storage app may have handed over an older copy. */
    val saved: String,
)

data class SyncUiState(
    val habitsFile: HabitsFileItem? = null,
    val question: RestoreQuestion? = null,
    val message: String? = null,
    val isLoading: Boolean = false,
)

sealed interface SyncAction {
    data class FileCreated(val document: String) : SyncAction

    data class FilePicked(val document: String) : SyncAction

    data object SaveNow : SyncAction

    data object StopSaving : SyncAction

    data object RestoreFromFile : SyncAction

    data object ReplaceFile : SyncAction

    data object DismissQuestion : SyncAction

    data object DismissReplacedEdit : SyncAction

    data object MessageShown : SyncAction
}
