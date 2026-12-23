package dev.dhev.nines.ui.habits

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val EXPAND_DISTANCE = 96.dp
private val EXPAND_VELOCITY = 800.dp

/**
 * Lets an upward pull on a sheet's handle stretch the sheet with the finger. Past a distance, or on
 * a flick, it calls [onExpand]; otherwise the stretch springs back. Downward drags are left to the
 * sheet, so swipe-to-dismiss is unchanged. A sheet shorter than half the screen has no partially
 * expanded state in Material, so its own anchors cannot express this.
 */
@Composable
internal fun Modifier.pullUpToExpand(lift: Animatable<Float, AnimationVector1D>, onExpand: () -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val settleSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val currentOnExpand by rememberUpdatedState(onExpand)
    return this
        .pointerInput(lift) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, over -> if (over < 0f) change.consume() }
                    ?: return@awaitEachGesture
                val tracker = VelocityTracker()
                var pulled = lift.value
                var armed = false
                val released = verticalDrag(start.id) { change ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    pulled = (pulled - change.positionChange().y).coerceAtLeast(0f)
                    change.consume()
                    if (!armed && pulled > EXPAND_DISTANCE.toPx()) {
                        armed = true
                        haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                    }
                    scope.launch { lift.snapTo(pulled) }
                }
                val flicked = tracker.calculateVelocity().y < -EXPAND_VELOCITY.toPx()
                if (released && (pulled > EXPAND_DISTANCE.toPx() || flicked)) {
                    currentOnExpand()
                } else {
                    scope.launch { lift.animateTo(0f, settleSpec) }
                }
            }
        }.semantics {
            customActions = listOf(
                CustomAccessibilityAction("Open in Nines") {
                    currentOnExpand()
                    true
                },
            )
        }
}

/** Adds [extra] pixels below the content without recomposing, read at layout time. */
internal fun Modifier.stretchBy(extra: () -> Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height + extra().coerceAtLeast(0f).roundToInt()) { placeable.place(0, 0) }
}
