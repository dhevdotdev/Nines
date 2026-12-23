package dev.dhev.nines.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import dev.dhev.nines.data.sync.HabitsFileProblem
import dev.dhev.nines.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncScreen(
    uiState: SyncUiState,
    changes: ChangesUiState,
    onAction: (SyncAction) -> Unit,
    onChangesAction: (ChangesAction) -> Unit,
    onCreateFile: () -> Unit,
    onPickFile: () -> Unit,
    onPickChangesFile: () -> Unit,
    onShowChanges: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val page = MaterialTheme.colorScheme.surfaceContainer
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.message) {
        if (uiState.message != null) {
            snackbarHostState.showSnackbar(uiState.message)
            onAction(SyncAction.MessageShown)
        }
    }
    LaunchedEffect(changes.message) {
        if (changes.message != null) {
            snackbarHostState.showSnackbar(changes.message)
            onChangesAction(ChangesAction.MessageShown)
        }
    }
    Scaffold(
        modifier = modifier,
        containerColor = page,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Sync") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = page, scrolledContainerColor = page),
            )
        },
    ) { innerPadding ->
        if (!uiState.isLoading && !changes.isLoading) {
            Column(
                modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.default)
                    .padding(bottom = Spacing.large),
            ) {
                SettingsGroup(title = "Keep a copy") {
                    if (uiState.habitsFile == null) {
                        ChooseHabitsFileRows(onCreateFile, onPickFile)
                    } else {
                        HabitsFileRows(uiState.habitsFile, readsChanges = changes.file != null, onAction, onPickFile)
                    }
                }
                if (changes.hasHabitsFile) {
                    AcceptChangesGroup(changes, onChangesAction, onPickChangesFile, onShowChanges)
                }
                Text(
                    text = "Nines has no server. The app that stores your file uploads it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.default).padding(top = Spacing.default),
                )
            }
        }
    }

    uiState.question?.let { RestoreDialog(it, onAction) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChooseHabitsFileRows(
    onCreateFile: () -> Unit,
    onPickFile: () -> Unit,
) {
    SettingsMenuRow(
        icon = Icons.Filled.UploadFile,
        label = "Create a habits file",
        supportingText = "Nines keeps it up to date as you log",
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
        onClick = onCreateFile,
    )
    SettingsMenuRow(
        icon = Icons.Filled.FileOpen,
        label = "Use a habits file you have",
        supportingText = "Bring back the habits saved in it",
        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
        onClick = onPickFile,
    )
}

@Composable
private fun HabitsFileRows(
    file: HabitsFileItem,
    readsChanges: Boolean,
    onAction: (SyncAction) -> Unit,
    onPickFile: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val rows = buildList<@Composable (ListItemShapes) -> Unit> {
        add { shapes -> HabitsFileStatusRow(file, shapes, onPickFile) }
        if (file.replacedAnEdit) {
            add { shapes ->
                SettingsMenuRow(
                    icon = Icons.Filled.PriorityHigh,
                    label = "The file had changed",
                    supportingText = "Nines saved over it, because it doesn't read edits made there. Tap to dismiss",
                    shapes = shapes,
                    onClick = { onAction(SyncAction.DismissReplacedEdit) },
                )
            }
        }
        if (file.problem == null || file.problem == HabitsFileProblem.CANNOT_SAVE) {
            add { shapes ->
                SettingsMenuRow(
                    icon = Icons.Filled.Sync,
                    label = if (readsChanges) "Sync now" else "Save now",
                    supportingText = if (readsChanges) "Reads new changes, then saves" else "Nines also saves after each change",
                    shapes = shapes,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onAction(SyncAction.SaveNow)
                    },
                )
            }
        }
        add { shapes ->
            SettingsMenuRow(
                icon = Icons.Filled.LinkOff,
                label = "Stop saving",
                supportingText = if (readsChanges) "Also stops reading changes" else "Keeps the file and your habits",
                shapes = shapes,
                onClick = { onAction(SyncAction.StopSaving) },
            )
        }
    }
    SegmentedRows(rows)
}

@Composable
private fun HabitsFileStatusRow(
    file: HabitsFileItem,
    shapes: ListItemShapes,
    onPickFile: () -> Unit,
) {
    val problem = file.problem?.let { problemText(it, file.name) }
    if (problem == null) {
        SettingsInfoRow(
            icon = Icons.Filled.UploadFile,
            label = file.name,
            supportingText = listOfNotNull(file.storageApp?.let { "In $it" }, file.saved ?: "Not saved yet").joinToString(". "),
            shapes = shapes,
        )
    } else {
        SettingsMenuRow(
            icon = Icons.Filled.PriorityHigh,
            label = problem.first,
            supportingText = problem.second,
            shapes = shapes,
            isProblem = true,
            onClick = onPickFile,
        )
    }
}

private fun problemText(problem: HabitsFileProblem, name: String): Pair<String, String> = when (problem) {
    HabitsFileProblem.CANNOT_OPEN -> "Can't find $name" to "Your habits are safe. Pick the file again"
    HabitsFileProblem.CANNOT_SAVE -> "Can't save to $name" to "Your habits are safe. Nines will try again, or pick another file"
    HabitsFileProblem.OTHER_PHONE -> "Another phone saves here now" to "This one stopped. Pick the file again to save from here"
    HabitsFileProblem.NEWER_VERSION -> "Update Nines to keep saving" to "A newer version of Nines saved $name"
    HabitsFileProblem.HABITS_GONE -> "Your saved habits aren't on this phone" to "$name still has them. Pick it to bring them back"
}

@Composable
internal fun RestoreDialog(
    question: RestoreQuestion,
    onAction: (SyncAction) -> Unit,
) {
    val habits = if (question.habitCount == 1) "1 habit" else "${question.habitCount} habits"
    AlertDialog(
        onDismissRequest = { onAction(SyncAction.DismissQuestion) },
        title = { Text(if (question.phoneHasHabits) "This file doesn't match your phone" else "Restore $habits?") },
        text = {
            Text(
                if (question.phoneHasHabits) {
                    "${question.saved}, with $habits.\n\n" +
                        "Adding it brings in what this phone lacks. If both have a habit, the file's details and the later entries win.\n\n" +
                        "Replacing it keeps only what's on this phone."
                } else {
                    "${question.saved}. Nines adds them to this phone, then keeps the file up to date."
                },
            )
        },
        confirmButton = {
            TextButton(onClick = { onAction(SyncAction.RestoreFromFile) }) {
                Text(if (question.phoneHasHabits) "Add to this phone" else "Restore")
            }
        },
        dismissButton = {
            if (question.phoneHasHabits) {
                TextButton(onClick = { onAction(SyncAction.ReplaceFile) }) { Text("Replace the file") }
            }
            TextButton(onClick = { onAction(SyncAction.DismissQuestion) }) { Text("Cancel") }
        },
    )
}
