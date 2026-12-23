package dev.dhev.nines.ui.nav

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.IntOffset
import androidx.navigationevent.NavigationEvent
import dev.dhev.nines.ui.theme.isReduced

/** How far the screen underneath travels, as a fraction of its width, while the top one crosses it all. */
private const val PARALLAX = 4
private const val GESTURE_MILLIS = 300

/**
 * Screens move as opaque layers: the new one slides over the old, and Back slides it off again.
 * Navigation 3's default cross-fades two whole screens, which shows both at once.
 *
 * The slides use a spring that cannot overshoot, since overshooting a full-width slide would open
 * a gap at the screen's edge. With animations off in system settings, screens fade briefly instead.
 */
internal class ScreenTransitions(
    private val slide: FiniteAnimationSpec<IntOffset>,
    private val fade: FiniteAnimationSpec<Float>,
    private val reduced: Boolean,
) {
    fun forward(): ContentTransform = if (reduced) {
        crossFade()
    } else {
        ContentTransform(slideInHorizontally(slide) { it }, slideOutHorizontally(slide) { -it / PARALLAX })
    }

    fun back(): ContentTransform = if (reduced) crossFade() else uncover(slide, towardsEnd = true)

    /** Scrubbed by the back gesture, so it runs linearly to stay under the finger and leaves with it. */
    fun gestureBack(swipeEdge: Int): ContentTransform = if (reduced) {
        crossFade()
    } else {
        uncover(tween(GESTURE_MILLIS, easing = LinearEasing), towardsEnd = swipeEdge != NavigationEvent.EDGE_RIGHT)
    }

    private fun uncover(spec: FiniteAnimationSpec<IntOffset>, towardsEnd: Boolean): ContentTransform {
        val direction = if (towardsEnd) 1 else -1
        return ContentTransform(
            slideInHorizontally(spec) { -direction * it / PARALLAX },
            slideOutHorizontally(spec) { direction * it },
        )
    }

    private fun crossFade() = ContentTransform(fadeIn(fade), fadeOut(fade))
}

@Composable
internal fun rememberScreenTransitions(): ScreenTransitions {
    val motion = MaterialTheme.motionScheme
    return remember(motion) { ScreenTransitions(motion.slowEffectsSpec(), motion.fastEffectsSpec(), motion.isReduced) }
}
