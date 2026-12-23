package dev.dhev.nines.ui.nav

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.dhev.nines.appearance.AppColorSource
import dev.dhev.nines.ui.onboarding.OnboardingScreen
import dev.dhev.nines.ui.settings.SettingsScreen
import dev.dhev.nines.ui.theme.NinesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Freezes the clock partway through a screen change, where a settled screenshot cannot look. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi", application = Application::class)
class ScreenTransitionsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val backStack = mutableStateListOf<Any>(SettingsRoute, OnboardingRoute(replay = true))

    private fun show() = compose.setContent {
        NinesTheme(colorSource = AppColorSource.NINES, dynamicColor = false) {
            val transitions = rememberScreenTransitions()
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberLeavingCornersDecorator()),
                transitionSpec = { transitions.forward() },
                popTransitionSpec = { transitions.back() },
                predictivePopTransitionSpec = { edge -> transitions.gestureBack(edge) },
                entryProvider = entryProvider {
                    entry<SettingsRoute> { SettingsScreen({}, {}, {}, {}, modifier = Modifier.fillMaxSize()) }
                    entry<OnboardingRoute> {
                        OnboardingScreen({}, { backStack.removeLastOrNull() }, replay = it.replay, modifier = Modifier.fillMaxSize())
                    }
                },
            )
        }
    }

    private fun left(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().left

    @Test
    fun `leaving the tour moves it a short way and is over quickly`() {
        show()
        compose.waitForIdle()
        val resting = left("Skip")
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { backStack.removeLastOrNull() }

        var furthest = resting
        var frames = 0
        while (compose.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty() && frames < 120) {
            furthest = maxOf(furthest, left("Skip"))
            compose.waitForIdle()
            compose.mainClock.advanceTimeByFrame()
            frames++
        }

        assertTrue("moved ${furthest - resting}", furthest - resting in 10.dp..80.dp)
        assertTrue("took $frames frames", frames < 40)
        compose.onNodeWithText("Appearance").assertExists()
    }

    @Test
    fun `the back gesture lifts the screen off the one below`() {
        show()
        compose.waitForIdle()
        val input = DirectNavigationEventInput()
        compose.runOnUiThread {
            compose.activity.navigationEventDispatcher.addInput(input)
            input.backStarted(NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT, progress = 0f))
            input.backProgressed(NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT, progress = 0.5f))
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/screenshots/motion/back_gesture_half.png")
        compose.onNodeWithText("Skip").assertExists()
        compose.onNodeWithText("Appearance").assertExists()

        compose.runOnUiThread { input.backCompleted() }
        compose.waitForIdle()
        compose.onNodeWithText("Skip").assertDoesNotExist()
        assertEquals(listOf<Any>(SettingsRoute), backStack.toList())
    }

    @Test
    fun `back inside the tour steps a page, then hands over to navigation`() {
        show()
        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Log entries against targets").assertExists()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText("Build a reliable routine").assertExists()
        assertEquals(2, backStack.size)

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(listOf<Any>(SettingsRoute), backStack.toList())
    }
}
