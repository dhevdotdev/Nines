package dev.dhev.nines.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.dhev.nines.ui.habits.HabitIcons
import dev.dhev.nines.ui.theme.Spacing
import dev.dhev.nines.ui.theme.rememberHabitColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ArchivedHabitsScreen(
    uiState: ArchivedHabitsUiState,
    onAction: (ArchivedHabitsAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val page = MaterialTheme.colorScheme.surfaceContainer
    var deleting by remember { mutableStateOf<ArchivedHabitItem?>(null) }
    Scaffold(
        modifier = modifier,
        containerColor = page,
        topBar = {
            TopAppBar(
                title = { Text("Archived habits") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = page, scrolledContainerColor = page),
            )
        },
    ) { innerPadding ->
        if (uiState.archivedHabits.isEmpty()) {
            ArchivedEmptyState(modifier = Modifier.fillMaxSize().padding(innerPadding))
        } else {
            val motion = MaterialTheme.motionScheme
            val count = uiState.archivedHabits.size
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding =
                PaddingValues(
                    start = Spacing.default,
                    end = Spacing.default,
                    top = Spacing.small,
                    bottom = Spacing.large,
                ),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                item(key = "supporting") {
                    Text(
                        text = "Archived habits keep their full history. Restore one to put it back on your list, or delete it for good.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Spacing.default, end = Spacing.default, bottom = Spacing.default),
                    )
                }
                itemsIndexed(uiState.archivedHabits, key = { _, habit -> habit.id }) { index, habit ->
                    ArchivedHabitRow(
                        habit = habit,
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
                        onRestore = { onAction(ArchivedHabitsAction.RestoreHabit(habit.id)) },
                        onDelete = { deleting = habit },
                        modifier =
                        Modifier.animateItem(
                            fadeInSpec = motion.defaultEffectsSpec(),
                            placementSpec = motion.defaultSpatialSpec(),
                            fadeOutSpec = motion.fastEffectsSpec(),
                        ),
                    )
                }
            }
        }
    }

    deleting?.let { habit ->
        DeleteHabitDialog(
            name = habit.name,
            onConfirm = {
                onAction(ArchivedHabitsAction.DeleteHabit(habit.id))
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
internal fun DeleteHabitDialog(
    name: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
        title = { Text("Delete $name?", textAlign = TextAlign.Center) },
        text = { Text("This removes the habit and its whole history. You can't undo it.") },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onConfirm()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Delete habit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep it") } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArchivedHabitRow(
    habit: ArchivedHabitItem,
    shapes: ListItemShapes,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = rememberHabitColors(Color(habit.color))
    val haptics = LocalHapticFeedback.current
    var restored by remember { mutableStateOf(false) }

    SegmentedListItem(
        shapes = shapes,
        modifier = modifier,
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        leadingContent = {
            Box(
                modifier =
                Modifier
                    .size(40.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(colors.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = HabitIcons.iconFor(habit.iconKey),
                    contentDescription = null,
                    tint = colors.onContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Disabled the instant it's tapped rather than waiting on the restore to land: the
                // row is about to leave this list anyway, so a double tap could only restore twice.
                FilledTonalButton(
                    onClick = {
                        if (!restored) {
                            restored = true
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            onRestore()
                        }
                    },
                    enabled = !restored,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.semantics { contentDescription = "Restore ${habit.name}" },
                ) {
                    Text("Restore")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete ${habit.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    ) {
        Text(text = habit.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A shape cluster (one large cookie carrying the icon, a small accent shape and a dot), a headline and one sentence. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArchivedEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = Spacing.extraLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.size(width = 168.dp, height = 144.dp)) {
            Box(
                modifier =
                Modifier
                    .size(120.dp)
                    .align(Alignment.Center)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Inventory2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(48.dp),
                )
            }
            Box(
                modifier =
                Modifier
                    .size(36.dp)
                    .align(Alignment.TopEnd)
                    .clip(MaterialShapes.Sunny.toShape())
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
            )
            Box(
                modifier =
                Modifier
                    .size(14.dp)
                    .align(Alignment.BottomStart)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Spacer(Modifier.height(Spacing.large))
        Text(
            text = "Nothing archived",
            style = MaterialTheme.typography.headlineMediumEmphasized,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.small))
        Text(
            text = "Swipe a habit left on your list to archive it. It keeps its history and can come back any time.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
