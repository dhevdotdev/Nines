package dev.dhev.nines.ui.settings

import dev.dhev.nines.data.sync.HabitsFileProblem

data class HabitsFileItem(
    val name: String,
    val storageApp: String?,
    val saved: String?,
    val problem: HabitsFileProblem? = null,
    val replacedAnEdit: Boolean = false,
)

/** Asked before saving over a file that holds something this phone doesn't. */
data class RestoreQuestion(
    val habitCount: Int,
    val phoneHasHabits: Boolean,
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
