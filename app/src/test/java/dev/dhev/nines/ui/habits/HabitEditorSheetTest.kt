package dev.dhev.nines.ui.habits

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.ui.theme.HabitPalette
import dev.dhev.nines.ui.theme.NinesTheme
import dev.dhev.nines.ui.theme.rememberHabitColorsForPalette
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi", application = Application::class)
class HabitEditorSheetTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `renaming a habit changes only its name, even with a color outside the palette`() {
        val habit = HabitListItem(id = 1, name = "Read", color = 0xFF123456.toInt(), iconKey = "book", type = HabitType.BOOLEAN, completed = false, currentScore = 0.0)
        var saved: HabitsAction? = null
        compose.setContent {
            NinesTheme {
                AddHabitSheet(
                    paletteColors = rememberHabitColorsForPalette(HabitPalette.seeds),
                    editing = habit,
                    onConfirm = { saved = it },
                    onDelete = null,
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText("Read").performTextReplacement("Read books")
        compose.onNodeWithText("Save changes").performScrollTo().performClick()

        val edit = (saved as HabitsAction.UpdateHabit).edit
        assertEquals(habit.color, edit.before.color)
        assertEquals(edit.before.copy(name = "Read books"), edit.after)
    }
}
