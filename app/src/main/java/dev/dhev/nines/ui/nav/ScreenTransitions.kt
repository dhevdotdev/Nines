package dev.dhev.nines.ui.nav

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.unveilIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigationevent.NavigationEvent
import dev.dhev.nines.ui.theme.isReduced

private const val SLIDE_FRACTION = 0.2f
private const val FADE_MILLIS = 90
private const val FADE_DELAY_MILLIS = 50

private const val GESTURE_MILLIS = 300
private const val GESTURE_SCALE = 0.85f
private const val GESTURE_FADE_START = 0.6f
private const val SCRIM_ALPHA_LIGHT = 0.2f
private const val SCRIM_ALPHA_DARK = 0.8f
private val GESTURE_CORNER = 28.dp

/** The system's predictive back curve: quick to answer the finger, then resisting. */
private val GestureEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

/**
 * Material 3's horizontal shared axis: screens move a fifth of the width with a short fade, and the
 * back gesture shrinks the current screen toward the finger over a dimmed previous one. The numbers
 * follow `HorizontalSharedAxisNavigationTransitions`, which Material 3 only ships from 1.6.0. Unlike
 * it, the previous screen stays still: shifting it leaves a bare strip along the screen's edge.
 *
 * With animations off in system settings, screens fade briefly instead.
 */
@OptIn(ExperimentalAnimationApi::class)
internal class ScreenTransitions(
    private val slide: FiniteAnimationSpec<IntOffset>,
    private val reducedFade: FiniteAnimationSpec<Float>,
    private val scrim: Color,
    private val reduced: Boolean,
) {
    private val fade = tween<Float>(FADE_MILLIS, FADE_DELAY_MILLIS, LinearEasing)

    fun forward(): ContentTransform = if (reduced) crossFade() else sharedAxis(direction = 1)

    fun back(): ContentTransform = if (reduced) crossFade() else sharedAxis(direction = -1)

    fun gestureBack(swipeEdge: Int): ContentTransform {
        if (reduced) return crossFade()
        val origin = TransformOrigin(if (swipeEdge == NavigationEvent.EDGE_RIGHT) 0.5f else 0.9f, 0.5f)
        val fadeStart = (GESTURE_MILLIS * GESTURE_FADE_START).toInt()
        return ContentTransform(
            targetContentEnter = unveilIn(tween(GESTURE_MILLIS, easing = LinearEasing), scrim),
            initialContentExit = scaleOut(tween(GESTURE_MILLIS, easing = GestureEasing), GESTURE_SCALE, origin) +
                fadeOut(tween(GESTURE_MILLIS - fadeStart, fadeStart, LinearEasing)),
        )
    }

    private fun sharedAxis(direction: Int): ContentTransform = ContentTransform(
        targetContentEnter = slideInHorizontally(slide) { (direction * it * SLIDE_FRACTION).toInt() } + fadeIn(fade),
        initialContentExit = slideOutHorizontally(slide) { -(direction * it * SLIDE_FRACTION).toInt() } + fadeOut(fade),
    )

    private fun crossFade() = ContentTransform(fadeIn(reducedFade), fadeOut(reducedFade))
}

@Composable
internal fun rememberScreenTransitions(): ScreenTransitions {
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val scrim = colors.scrim.copy(alpha = if (colors.onSurface.luminance() > 0.5f) SCRIM_ALPHA_DARK else SCRIM_ALPHA_LIGHT)
    return remember(motion, scrim) {
        ScreenTransitions(motion.slowEffectsSpec(), motion.fastEffectsSpec(), scrim, motion.isReduced)
    }
}

/** Rounds a screen's corners as it leaves, so the back gesture lifts it off as a card. */
@Composable
internal fun <T : Any> rememberLeavingCornersDecorator(): NavEntryDecorator<T> = remember {
    NavEntryDecorator { entry ->
        val transition = LocalNavAnimatedContentScope.current.transition
        val corner by transition.animateDp(
            transitionSpec = { tween(GESTURE_MILLIS, easing = GestureEasing) },
            label = "leavingCorner",
        ) { state -> if (state == EnterExitState.PostExit) GESTURE_CORNER else 0.dp }
        Box(
            Modifier.graphicsLayer {
                clip = corner > 0.dp
                shape = RoundedCornerShape(corner)
            },
        ) { entry.Content() }
    }
}
