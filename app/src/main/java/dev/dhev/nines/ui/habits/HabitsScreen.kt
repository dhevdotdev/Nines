package dev.dhev.nines.ui.habits

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.data.local.entity.TargetKind
import dev.dhev.nines.ui.theme.HabitColors
import dev.dhev.nines.ui.theme.HabitPalette
import dev.dhev.nines.ui.theme.Spacing
import dev.dhev.nines.ui.theme.contrastingIconColor
import dev.dhev.nines.ui.theme.rememberHabitColors
import dev.dhev.nines.ui.theme.rememberHabitColorsForPalette
import dev.dhev.nines.ui.theme.tabular
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

private const val LEADING_ITEMS = 2

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HabitsScreen(
    uiState: HabitsUiState,
    onAction: (HabitsAction) -> Unit,
    onHabitClick: (Long) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showAddSheet by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitListItem?>(null) }
    // Computed here (persists across sheet open/close), not inside AddHabitSheet (torn down and
    // rebuilt every time the sheet opens): the real HCT/CAM16 math for ~20 swatches should run
    // once per theme change, not once per sheet open.
    val paletteColors = rememberHabitColorsForPalette(HabitPalette.seeds)
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val today = uiState.today
    // Toggled from the top bar rather than a permanent per-row handle, and mutually exclusive
    // with the swipe gestures below - stacking a long-press-drag detector directly on the same
    // element as swipe-to-dismiss is exactly the kind of fragile gesture overlap that broke this
    // the first two times it was attempted. As separate modes, they're never both listening on
    // the same touch at once.
    var reorderMode by remember { mutableStateOf(false) }
    val effectiveReorderMode = isReorderModeActive(reorderMode, uiState.selectedDate, today)
    LaunchedEffect(uiState.selectedDate) {
        if (uiState.selectedDate != today) {
            reorderMode = false
        }
    }

    // Order lives here, not directly on uiState.habits, so a drag can reorder immediately without
    // waiting on a DB write + Flow round-trip, while every other field (score, completed)
    // still comes live from uiState. Re-synced only when the *set* of ids changes (a habit was
    // added or deleted) so it never fights an in-progress drag or a real reorder that just landed.
    var orderIds by remember { mutableStateOf(uiState.habits.map { it.id }) }
    LaunchedEffect(uiState.habits.map { it.id }.toSet()) {
        val newIds = uiState.habits.map { it.id }
        if (orderIds.toSet() != newIds.toSet()) {
            orderIds = orderIds.filter { it in newIds.toSet() } + newIds.filter { it !in orderIds.toSet() }
        }
    }
    val displayedHabits = remember(orderIds, uiState.habits) {
        orderIds.mapNotNull { id -> uiState.habits.find { it.id == id } }
    }

    // Archiving (never a real delete — see HabitRepository.archiveHabit) is safe to commit
    // immediately with no undo prompt: it's already recoverable, just not from this screen.
    // Tracked locally only so the row disappears the instant you swipe, rather than waiting on
    // the DB write + Flow round-trip.
    var archivedLocally by remember { mutableStateOf(setOf<Long>()) }

    fun archiveImmediately(item: HabitListItem) {
        archivedLocally = archivedLocally + item.id
        haptics.performHapticFeedback(HapticFeedbackType.Reject)
        onAction(HabitsAction.DeleteHabit(item.id))
    }

    fun clearNumericEntry(item: HabitListItem, value: Double) {
        val date = uiState.selectedDate
        onAction(HabitsAction.ClearNumericEntry(item.id, date, value))
        snackbarScope.launch {
            if (snackbarHostState.showSnackbar(
                    message = "Entry cleared",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Long,
                ) == SnackbarResult.ActionPerformed
            ) {
                onAction(HabitsAction.UndoClearNumericEntry(item.id, date, value))
            }
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // Plain, fixed-height, no scrollBehavior attached — fully sticky/pinned rather than the
        // collapsing-on-scroll LargeTopAppBar, which reserved a lot of empty vertical space at
        // rest and only gave it back once you scrolled. Consistent space from the start instead.
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Nines",
                        style = MaterialTheme.typography.displaySmall,
                        // Long-press inserts demo habits and history. Only debug builds provide a
                        // DemoData source, so this gesture does not exist in release builds.
                        modifier = if (uiState.demoDataAvailable) {
                            Modifier.combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                                onLongClick = { onAction(HabitsAction.SeedDemoData) },
                            )
                        } else {
                            Modifier
                        },
                    )
                },
                actions = {
                    // A real mode switch, not just a per-row handle — swipe-to-archive/edit is
                    // disabled while this is on (see the items loop below), so the two gesture
                    // systems are never live on the same touch at once.
                    IconButton(
                        enabled = canEnterReorderMode(uiState.selectedDate, today),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                            reorderMode = !reorderMode
                        },
                    ) {
                        Icon(
                            imageVector = if (effectiveReorderMode) Icons.Filled.Check else Icons.Rounded.DragHandle,
                            contentDescription = when {
                                effectiveReorderMode -> "Done reordering"
                                uiState.selectedDate != today -> "Reorder habits unavailable for past dates"
                                else -> "Reorder habits"
                            },
                        )
                    }
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                            onSettingsClick()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            // Medium is M3 Expressive's recommended default size, not the plain (small-tier) FAB.
            MediumFloatingActionButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                    showAddSheet = true
                },
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "Add habit",
                    modifier = Modifier.size(FloatingActionButtonDefaults.MediumIconSize),
                )
            }
        },
    ) { innerPadding ->
        val visibleHabits = remember(displayedHabits, archivedLocally) {
            displayedHabits.filter { it.id !in archivedLocally }
        }
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            DayRail(
                today = today,
                selectedDate = uiState.selectedDate,
                onSelectDate = { date -> onAction(HabitsAction.SelectDate(date)) },
            )
            // Unobtrusive by design: only ever visible while browsing a date other than today,
            // so a retroactive correction can never get silently mistaken for logging today.
            AnimatedVisibility(
                visible = uiState.selectedDate != today,
                enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    expandVertically(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    shrinkVertically(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
            ) {
                NonTodayIndicator(
                    selectedDate = uiState.selectedDate,
                    onJumpToToday = { onAction(HabitsAction.SelectDate(today)) },
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                if (uiState.isLoading) {
                    FullScreenLoadingIndicator(modifier = Modifier.fillMaxSize())
                } else if (visibleHabits.isEmpty()) {
                    EmptyHabitsState(
                        modifier = Modifier.fillMaxSize(),
                        onAddHabit = { showAddSheet = true },
                    )
                } else {
                    val lazyListState = rememberLazyListState()
                    // The day summary and the week glance each hold an always-present item {} slot (indexes 0 and 1)
                    // ahead of the reorderable habit items - the library's from/to indices are positions
                    // within the whole LazyColumn, not just the reorderable subset.
                    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
                        orderIds = orderIds.toMutableList().apply {
                            add(to.index - LEADING_ITEMS, removeAt(from.index - LEADING_ITEMS))
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    }
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = Spacing.default,
                            end = Spacing.default,
                            top = Spacing.default,
                            // No Scaffold innerPadding to account for here (already consumed by the outer
                            // Column) — but the FAB still isn't part of that padding, so its clearance is
                            // still needed or it'll sit on top of (and eat touches meant for) the last
                            // row's own trailing button.
                            bottom = Spacing.default + 96.dp,
                        ),
                    ) {
                        item {
                            // The day at a glance: how much is done, which becomes the all-done
                            // banner once everything is. The banner only appears for today;
                            // congratulating a past-day correction session would mean nothing.
                            val doneCount = visibleHabits.count { it.completed }
                            val allDoneToday = uiState.selectedDate == today &&
                                visibleHabits.isNotEmpty() && doneCount == visibleHabits.size
                            val motion = MaterialTheme.motionScheme
                            AnimatedContent(
                                targetState = allDoneToday,
                                transitionSpec = {
                                    fadeIn(motion.defaultEffectsSpec())
                                        .togetherWith(fadeOut(motion.fastEffectsSpec()))
                                        .using(SizeTransform(sizeAnimationSpec = { _, _ -> motion.defaultSpatialSpec() }))
                                },
                                label = "daySummary",
                            ) { allDone ->
                                if (allDone) {
                                    AllDoneBanner(modifier = Modifier.padding(bottom = Spacing.medium))
                                } else {
                                    DaySummary(
                                        done = doneCount,
                                        total = visibleHabits.size,
                                        modifier = Modifier.padding(bottom = Spacing.medium),
                                    )
                                }
                            }
                        }
                        item {
                            WeekGlance(
                                habits = visibleHabits,
                                today = today,
                                selectedDate = uiState.selectedDate,
                                onSelectDate = { date -> onAction(HabitsAction.SelectDate(date)) },
                                modifier = Modifier.padding(bottom = Spacing.medium),
                            )
                        }
                        items(visibleHabits, key = { it.id }) { item ->
                            ReorderableItem(reorderableState, key = item.id) { isDragging ->
                                val elevation by animateDpAsState(
                                    targetValue = if (isDragging) 6.dp else 0.dp,
                                    label = "reorderElevation",
                                )
                                if (effectiveReorderMode) {
                                    // Swipe is off entirely in this mode - the handle is the only active
                                    // gesture, so there's nothing for a long-press-drag to conflict with.
                                    Box(
                                        modifier = Modifier
                                            .shadow(elevation, MaterialTheme.shapes.largeIncreased)
                                            .padding(bottom = Spacing.medium),
                                    ) {
                                        HabitRow(
                                            item = item,
                                            onToggle = {},
                                            onSetValue = {},
                                            selectedDate = uiState.selectedDate,
                                            onClick = {},
                                            actionsEnabled = false,
                                            dragHandle = {
                                                Icon(
                                                    imageVector = Icons.Rounded.DragHandle,
                                                    contentDescription = "Reorder ${item.name}",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .draggableHandle(
                                                            onDragStarted = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                                            },
                                                            onDragStopped = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                                                onAction(HabitsAction.ReorderHabits(orderIds))
                                                            },
                                                        )
                                                        .size(24.dp),
                                                )
                                            },
                                        )
                                    }
                                } else {
                                    SwipeableHabitRow(
                                        item = item,
                                        selectedDate = uiState.selectedDate,
                                        today = today,
                                        reorderMode = effectiveReorderMode,
                                        elevation = elevation,
                                        onEdit = { editingHabit = item },
                                        onArchive = { archiveImmediately(item) },
                                        onToggle = { onAction(HabitsAction.ToggleHabit(item.id)) },
                                        onSetValue = { value -> onAction(HabitsAction.SetNumericValue(item.id, value)) },
                                        onClearValue = { value -> clearNumericEntry(item, value) },
                                        onClick = { onHabitClick(item.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet || editingHabit != null) {
        AddHabitSheet(
            paletteColors = paletteColors,
            editing = editingHabit,
            onConfirm = { action ->
                onAction(action)
                val reminderTime = when (action) {
                    is HabitsAction.CreateHabit -> action.reminderTime
                    is HabitsAction.UpdateHabit -> action.reminderTime
                    else -> null
                }
                if (
                    reminderTime != null &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                showAddSheet = false
                editingHabit = null
            },
            onDelete = editingHabit?.let { target ->
                {
                    onAction(HabitsAction.DeleteHabit(target.id))
                    editingHabit = null
                }
            },
            onDismiss = {
                showAddSheet = false
                editingHabit = null
            },
        )
    }
}
