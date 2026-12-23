package dev.dhev.nines.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import dev.dhev.nines.data.sync.ChangesFileProblem

/** Shown once there is a habits file, because that is where Nines reports what it did. */
@Composable
internal fun AcceptChangesGroup(
    uiState: ChangesUiState,
    onAction: (ChangesAction) -> Unit,
    onPickFile: () -> Unit,
    onShowChanges: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val file = uiState.file
    SettingsGroup(title = "Accept changes") {
        SegmentedRows(
            if (file == null) {
                listOf { shapes -> ChooseChangesFileRow(shapes, onPickFile) }
            } else {
                buildList {
                    add { shapes -> ChangesFileRow(file, uiState.isPaused, shapes, onPickFile, onShowChanges) }
                    if (file.clearsWaiting > 0) add { shapes -> WaitingRow(file, shapes) { asking = true } }
                    add { shapes ->
                        SettingsMenuRow(
                            icon = Icons.Filled.LinkOff,
                            label = "Stop reading",
                            supportingText = "Keeps the changes already applied",
                            shapes = shapes,
                            onClick = { onAction(ChangesAction.StopReading) },
                        )
                    }
                }
            },
        )
    }
    if (asking && file != null && file.clearsWaiting > 0) {
        ClearDaysDialog(file, onAction, onClose = { asking = false })
    }
}

@Composable
private fun ChooseChangesFileRow(shapes: ListItemShapes, onPickFile: () -> Unit) = SettingsMenuRow(
    icon = Icons.Filled.FileOpen,
    label = "Choose a changes file",
    supportingText = "Log habits from a script or another app",
    shapes = shapes,
    onClick = onPickFile,
)

@Composable
private fun ChangesFileRow(
    file: ChangesFileItem,
    isPaused: Boolean,
    shapes: ListItemShapes,
    onPickFile: () -> Unit,
    onShowChanges: () -> Unit,
) {
    val problem = file.problem?.let { problemText(it, file.name) }
    if (problem != null) {
        SettingsMenuRow(
            icon = Icons.Filled.PriorityHigh,
            label = problem.first,
            supportingText = problem.second,
            shapes = shapes,
            isProblem = true,
            onClick = onPickFile,
        )
    } else {
        val status = if (isPaused) "Paused until your habits file works again" else changesText(file)
        SettingsMenuRow(
            icon = Icons.Filled.FileOpen,
            label = file.name,
            supportingText = listOfNotNull(file.storageApp?.let { "In $it" }, status).joinToString(". "),
            shapes = shapes,
            onClick = onShowChanges,
        )
    }
}

@Composable
private fun WaitingRow(file: ChangesFileItem, shapes: ListItemShapes, onClick: () -> Unit) = SettingsMenuRow(
    icon = Icons.Filled.PriorityHigh,
    label = "Clear ${count(file.clearsWaiting.toLong(), "day")}?",
    supportingText = "${count(file.changesWaiting.toLong(), "change")} waiting for your answer",
    shapes = shapes,
    isProblem = true,
    onClick = onClick,
)

private fun changesText(file: ChangesFileItem): String {
    val applied = "${count(file.applied.toLong(), "change")} applied"
    return when {
        file.applied == 0 && file.skipped == 0 -> "No changes yet"
        file.skipped == 0 -> applied
        file.applied == 0 -> "${count(file.skipped.toLong(), "change")} skipped"
        else -> "$applied, ${file.skipped} skipped"
    }
}

private fun problemText(problem: ChangesFileProblem, name: String): Pair<String, String> = when (problem) {
    ChangesFileProblem.CANNOT_OPEN -> "Can't open $name" to "Nines will try again, or pick the file again"
    ChangesFileProblem.NOT_READABLE -> "Can't read $name" to "It has a mistake, so Nines applied nothing from it"
    ChangesFileProblem.NEWER_VERSION -> "Update Nines to read $name" to "It was made for a newer version"
}

@Composable
internal fun ClearDaysDialog(file: ChangesFileItem, onAction: (ChangesAction) -> Unit, onClose: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val days = count(file.clearsWaiting.toLong(), "day")
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Clear $days?") },
        text = { Text("${file.name} asks Nines to remove what you logged on $days. You can't undo it. Its other changes apply either way.") },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onAction(ChangesAction.ClearDays)
                    onClose()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Clear $days") }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onAction(ChangesAction.KeepDays)
                    onClose()
                },
            ) { Text("Keep them") }
        },
    )
}
