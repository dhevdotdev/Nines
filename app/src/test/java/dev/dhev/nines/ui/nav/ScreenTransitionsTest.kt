package dev.dhev.nines.ui.nav

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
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
    fun `leaving the tour slides it off and uncovers settings`() {
        show()
        compose.waitForIdle()
        val restingSkip = left("Skip")
        compose.mainClock.autoAdvance = false

        compose.runOnUiThread { backStack.removeLastOrNull() }
        var frames = 0
        while (left("Skip") <= restingSkip + 60.dp && frames++ < 60) {
            compose.waitForIdle()
            compose.mainClock.advanceTimeByFrame()
        }
        captureScreenRoboImage("build/screenshots/motion/tour_back_mid.png")

        assertTrue("the tour moves right", left("Skip") > restingSkip + 60.dp)
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("Skip").assertDoesNotExist()
        compose.onNodeWithText("Appearance").assertExists()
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
