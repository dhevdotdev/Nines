package dev.dhev.nines.ui.nav

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import dev.dhev.nines.appearance.AppColorSource
import dev.dhev.nines.ui.onboarding.OnboardingScreen
import dev.dhev.nines.ui.settings.SettingsScreen
import dev.dhev.nines.ui.theme.NinesTheme
import org.junit.Assert.assertArrayEquals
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
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberPlainBackDecorator({ backStack.size > 1 }, { backStack.removeLastOrNull() })),
                transitionSpec = { ScreenTransitions.forward() },
                popTransitionSpec = { ScreenTransitions.back() },
                predictivePopTransitionSpec = { ScreenTransitions.back() },
                entryProvider = entryProvider {
                    entry<SettingsRoute> { SettingsScreen({}, {}, {}, {}, modifier = Modifier.fillMaxSize()) }
                    entry<OnboardingRoute> {
                        OnboardingScreen({}, { backStack.removeLastOrNull() }, replay = it.replay, modifier = Modifier.fillMaxSize())
                    }
                },
            )
        }
    }

    private fun pixels(): IntArray = compose.onRoot().captureToImage().toPixelMap().buffer

    private fun left(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().left

    @Test
    fun `leaving the tour fades it quickly without moving anything`() {
        show()
        compose.waitForIdle()
        val resting = left("Skip")
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { backStack.removeLastOrNull() }

        var frames = 0
        while (compose.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty() && frames < 60) {
            assertEquals(resting, left("Skip"))
            compose.waitForIdle()
            compose.mainClock.advanceTimeByFrame()
            frames++
        }

        assertTrue("took $frames frames", frames < 20)
        compose.onNodeWithText("Appearance").assertExists()
    }

    @Test
    fun `a back gesture changes nothing until it is released`() {
        show()
        compose.waitForIdle()
        val resting = pixels()
        val input = DirectNavigationEventInput()
        compose.runOnUiThread {
            compose.activity.navigationEventDispatcher.addInput(input)
            input.backStarted(NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT, progress = 0f))
            input.backProgressed(NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT, progress = 0.7f))
        }
        compose.waitForIdle()
        assertArrayEquals(resting, pixels())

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
