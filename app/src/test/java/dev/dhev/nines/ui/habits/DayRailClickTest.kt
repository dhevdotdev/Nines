package dev.dhev.nines.ui.habits

import android.app.Application
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.dhev.nines.ui.theme.NinesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class DayRailClickTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun tapYesterday(animatorScale: Float): LocalDate? {
        val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, animatorScale)
        val today = LocalDate.of(2026, 8, 19)
        var selected: LocalDate? = null
        composeRule.setContent {
            NinesTheme(dynamicColor = false) {
                DayRail(today = today, selectedDate = today, onSelectDate = { selected = it })
            }
        }
        composeRule.onNodeWithContentDescription("Tuesday, August 18").performClick()
        return selected
    }

    @Test
    fun tappingAPastDaySelectsIt() {
        assertEquals(LocalDate.of(2026, 8, 18), tapYesterday(animatorScale = 1f))
    }

    @Test
    fun tappingAPastDaySelectsItWithAnimationsOff() {
        assertEquals(LocalDate.of(2026, 8, 18), tapYesterday(animatorScale = 0f))
    }
}
