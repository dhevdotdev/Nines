package dev.dhev.nines.ui.habits

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.dhev.nines.ui.RenderData
import dev.dhev.nines.ui.theme.NinesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi", application = Application::class)
class HabitDetailEditTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `the edit sheet shows the habit's reminder and saves it`() {
        var saved: HabitDetailAction? = null
        compose.setContent {
            NinesTheme {
                HabitDetailScreen(
                    uiState = RenderData.detailBoolean().copy(reminderTime = LocalTime.of(19, 0)),
                    onBack = {},
                    onAction = { saved = it },
                )
            }
        }

        compose.onNodeWithContentDescription("Edit habit").performClick()
        compose.onNodeWithText("7:00 PM").assertExists()
        compose.onNodeWithText("Save changes").performScrollTo().performClick()

        assertEquals(LocalTime.of(19, 0), (saved as HabitDetailAction.Update).reminderTime)
    }
}
