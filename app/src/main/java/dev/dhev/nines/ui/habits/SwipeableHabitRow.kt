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
import androidx.compose.ui.unit.Dp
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

@Composable
internal fun SwipeableHabitRow(
    item: HabitListItem,
    selectedDate: LocalDate,
    today: LocalDate,
    reorderMode: Boolean,
    elevation: Dp,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onToggle: () -> Unit,
    onSetValue: (Double) -> Unit,
    onClearValue: (Double) -> Unit,
    onClick: () -> Unit,
) {
    // The two swipe directions mean genuinely different things: edit
    // (right) never actually commits - it opens the sheet as a side
    // effect and springs back to Settled, since the row itself hasn't
    // gone anywhere. Archive (left) commits for real and is immediate -
    // no undo prompt, since archiving was never a real delete to begin
    // with (see HabitRepository.archiveHabit / the Settings screen).
    //
    // Hand-rolled on top of AnchoredDraggableState directly, rather than
    // M3's SwipeToDismissBox: that composable always anchors a dismissal at
    // +/- the row's full width (hundreds of dp), so even after visually
    // capping the render, the actual settle animation still had to travel
    // that whole real distance before settledValue updated - which read as
    // a very real, very noticeable delay between release and the action
    // firing. Anchoring at the reveal distance we actually want (revealPx)
    // means the settle has almost nothing left to travel, so it resolves
    // essentially the instant you let go.
    val density = LocalDensity.current
    val revealPx = remember(density) { with(density) { 120.dp.toPx() } }
    val dismissState = remember {
        AnchoredDraggableState(initialValue = SwipeToDismissBoxValue.Settled)
    }
    LaunchedEffect(dismissState, revealPx) {
        dismissState.updateAnchors(
            DraggableAnchors {
                SwipeToDismissBoxValue.Settled at 0f
                SwipeToDismissBoxValue.StartToEnd at revealPx
                SwipeToDismissBoxValue.EndToStart at -revealPx
            },
        )
    }
    val flingBehavior = AnchoredDraggableDefaults.flingBehavior(
        state = dismissState,
        positionalThreshold = { totalDistance -> totalDistance * 0.6f },
        animationSpec = tween(150),
    )
    // Mirrors M3's own settledValue-gated LaunchedEffect(state.settledValue)
    // pattern (see SwipeToDismissBox source) - settledValue only updates once
    // release-triggered settling has actually finished, so this still can't
    // fire mid-drag.
    LaunchedEffect(dismissState.settledValue) {
        val direction = when (dismissState.settledValue) {
            SwipeToDismissBoxValue.StartToEnd -> HabitSwipeDirection.START_TO_END
            SwipeToDismissBoxValue.EndToStart -> HabitSwipeDirection.END_TO_START
            SwipeToDismissBoxValue.Settled -> null
        }
        when (
            habitSwipeAction(
                HabitGesturePolicyInput(
                    selectedDate = selectedDate,
                    today = today,
                    reorderMode = reorderMode,
                    swipeDirection = direction,
                ),
            )
        ) {
            HabitSwipeAction.EDIT -> {
                onEdit()
                dismissState.animateTo(SwipeToDismissBoxValue.Settled)
            }

            HabitSwipeAction.ARCHIVE -> onArchive()

            HabitSwipeAction.NONE -> Unit
        }
    }
    Box(
        modifier = Modifier
            .shadow(elevation, MaterialTheme.shapes.largeIncreased)
            .padding(bottom = Spacing.medium)
            .anchoredDraggable(
                state = dismissState,
                orientation = Orientation.Horizontal,
                flingBehavior = flingBehavior,
            ),
    ) {
        val offsetPx = runCatching { dismissState.requireOffset() }.getOrDefault(0f)
        SwipeBackground(
            offsetPx = offsetPx,
            revealPx = revealPx,
            modifier = Modifier.matchParentSize(),
        )
        HabitRow(
            item = item,
            onToggle = onToggle,
            onSetValue = onSetValue,
            onClearValue = onClearValue,
            selectedDate = selectedDate,
            onClick = onClick,
            modifier = Modifier.offset { IntOffset(offsetPx.roundToInt(), 0) },
        )
    }
}
