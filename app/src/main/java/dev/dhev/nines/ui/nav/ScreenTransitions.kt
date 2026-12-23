package dev.dhev.nines.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation3.runtime.NavEntryDecorator

private const val FADE_MILLIS = 120

/**
 * One quick fade and no movement. Only the upper screen fades: a new one appears over the old, and
 * Back lets it go again. The screen underneath stays solid, so the two never blend into a ghost.
 */
internal object ScreenTransitions {
    private val fade = tween<Float>(FADE_MILLIS, easing = LinearEasing)

    fun forward() = ContentTransform(fadeIn(fade), fadeOut(fade, targetAlpha = 1f))

    fun back() = ContentTransform(EnterTransition.None, fadeOut(fade))
}

/**
 * Handles Back as a single event, so nothing follows the finger and the fade plays on release.
 * Navigation 3 would otherwise scrub the transition with the gesture. Registered ahead of the
 * screen's content, whose own back handlers therefore still come first.
 */
@Composable
internal fun <T : Any> rememberPlainBackDecorator(canGoBack: () -> Boolean, onBack: () -> Unit): NavEntryDecorator<T> {
    val currentCanGoBack by rememberUpdatedState(canGoBack)
    val currentOnBack by rememberUpdatedState(onBack)
    return remember {
        NavEntryDecorator { entry ->
            BackHandler(enabled = currentCanGoBack()) { currentOnBack() }
            entry.Content()
        }
    }
}
