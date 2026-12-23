package dev.dhev.nines.ui.habits

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import dev.dhev.nines.appearance.AppColorSource
import dev.dhev.nines.ui.theme.NinesTheme
import org.junit.Assert.assertArrayEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi", application = Application::class)
class DayRailEntranceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun railPixels(): IntArray = compose.onRoot().captureToImage().toPixelMap().buffer

    @Test
    fun `coming back to the screen shows the week at full size at once`() {
        val today = LocalDate.of(2026, 12, 23)
        var onScreen by mutableStateOf(true)
        compose.setContent {
            NinesTheme(colorSource = AppColorSource.NINES, dynamicColor = false) {
                // How navigation keeps a screen's state while another one covers it.
                val screens = rememberSaveableStateHolder()
                Box(Modifier.fillMaxSize()) {
                    if (onScreen) {
                        screens.SaveableStateProvider("habits") {
                            DayRail(today, today, onSelectDate = {}, dayProgress = mapOf(today to 0.5f))
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        val resting = railPixels()

        compose.runOnUiThread { onScreen = false }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { onScreen = true }
        var firstDrawn = railPixels()
        var frames = 0
        while (firstDrawn.toSet().size == 1 && frames++ < MAX_FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            firstDrawn = railPixels()
        }

        assertArrayEquals(resting, firstDrawn)
    }

    private companion object {
        const val MAX_FRAMES = 30
    }
}
