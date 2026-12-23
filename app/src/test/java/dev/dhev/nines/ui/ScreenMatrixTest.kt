package dev.dhev.nines.ui

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.dhev.nines.appearance.AppColorSource
import dev.dhev.nines.data.local.entity.TargetKind
import dev.dhev.nines.data.sync.ChangesFileProblem
import dev.dhev.nines.data.sync.HabitsFileProblem
import dev.dhev.nines.ui.habits.AddHabitSheet
import dev.dhev.nines.ui.habits.HabitDetailScreen
import dev.dhev.nines.ui.habits.HabitsScreen
import dev.dhev.nines.ui.habits.NumericEntryEditor
import dev.dhev.nines.ui.onboarding.OnboardingScreen
import dev.dhev.nines.ui.settings.AppearanceScreen
import dev.dhev.nines.ui.settings.ArchivedHabitsScreen
import dev.dhev.nines.ui.settings.ChangesScreen
import dev.dhev.nines.ui.settings.ChangesUiState
import dev.dhev.nines.ui.settings.ClearDaysDialog
import dev.dhev.nines.ui.settings.DeleteHabitDialog
import dev.dhev.nines.ui.settings.RestoreQuestion
import dev.dhev.nines.ui.settings.SettingsScreen
import dev.dhev.nines.ui.settings.SyncScreen
import dev.dhev.nines.ui.settings.SyncUiState
import dev.dhev.nines.ui.theme.HabitPalette
import dev.dhev.nines.ui.theme.NinesTheme
import dev.dhev.nines.ui.theme.rememberHabitColors
import dev.dhev.nines.ui.theme.rememberHabitColorsForPalette
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every screen and state on the JVM so the design can be judged without a device.
 * Run `./gradlew :app:recordRoborazziDebug -Proborazzi.test.record=true --tests '*ScreenMatrixTest*'`
 * and read `app/build/screenshots/<variant>/<screen>.png`. Without the record flag the screens
 * still compose, which keeps every screen and state free of render-time crashes.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi", application = Application::class)
class ScreenMatrixTest {
    @get:Rule val compose = createComposeRule()

    private val screens: Map<String, @Composable () -> Unit> =
        mapOf(
            "home" to { HabitsScreen(uiState = RenderData.home(), onAction = {}) },
            "home_past_day" to { HabitsScreen(uiState = RenderData.home(pastDay = true), onAction = {}) },
            "home_all_done" to { HabitsScreen(uiState = RenderData.homeAllDone(), onAction = {}) },
            "home_empty" to { HabitsScreen(uiState = RenderData.homeEmpty(), onAction = {}) },
            "home_loading" to { HabitsScreen(uiState = RenderData.homeLoading(), onAction = {}) },
            "detail_boolean" to { HabitDetailScreen(uiState = RenderData.detailBoolean(), onBack = {}, onAction = {}) },
            "detail_numeric" to { HabitDetailScreen(uiState = RenderData.detailNumeric(), onBack = {}, onAction = {}) },
            "detail_new" to { HabitDetailScreen(uiState = RenderData.detailNew(), onBack = {}, onAction = {}) },
            "settings" to {
                SettingsScreen(onBack = {}, onArchivedHabitsClick = {}, onAppearanceClick = {}, onHowNinesWorksClick = {})
            },
            "settings_sync_waiting" to {
                SettingsScreen(onBack = {}, onArchivedHabitsClick = {}, onAppearanceClick = {}, onHowNinesWorksClick = {}, syncNeedsAnswer = true)
            },
            "sync_off" to { SyncPreview(RenderData.syncOff()) },
            "sync_on" to { SyncPreview(RenderData.syncOn(), RenderData.changesNone()) },
            "sync_changes" to { SyncPreview(RenderData.syncOn(), RenderData.changesOn()) },
            "sync_changes_waiting" to { SyncPreview(RenderData.syncOn(), RenderData.changesWaiting()) },
            "sync_changes_unreadable" to { SyncPreview(RenderData.syncOn(), RenderData.changesProblem(ChangesFileProblem.NOT_READABLE)) },
            "sync_changes_paused" to { SyncPreview(RenderData.syncProblem(HabitsFileProblem.OTHER_PHONE), RenderData.changesOn().copy(isPaused = true)) },
            "sync_clear_days" to {
                SyncPreview(RenderData.syncOn(), RenderData.changesWaiting())
                ClearDaysDialog(checkNotNull(RenderData.changesWaiting().file), onAction = {}, onClose = {})
            },
            "changes" to { ChangesScreen(uiState = RenderData.changesOn(), onBack = {}) },
            "changes_empty" to { ChangesScreen(uiState = RenderData.changesNone(), onBack = {}) },
            "sync_missing" to { SyncPreview(RenderData.syncProblem(HabitsFileProblem.CANNOT_OPEN)) },
            "sync_cannot_save" to { SyncPreview(RenderData.syncProblem(HabitsFileProblem.CANNOT_SAVE)) },
            "sync_other_phone" to { SyncPreview(RenderData.syncProblem(HabitsFileProblem.OTHER_PHONE)) },
            "sync_newer_version" to { SyncPreview(RenderData.syncProblem(HabitsFileProblem.NEWER_VERSION)) },
            "sync_no_habits" to { SyncPreview(RenderData.syncProblem(HabitsFileProblem.HABITS_GONE)) },
            "sync_replaced_edit" to { SyncPreview(RenderData.syncReplacedEdit()) },
            "sync_restore" to { SyncPreview(RenderData.syncOff().copy(question = RestoreQuestion(6, phoneHasHabits = false, saved = "Saved 3 days ago"))) },
            "sync_conflict" to { SyncPreview(RenderData.syncOff().copy(question = RestoreQuestion(6, phoneHasHabits = true, saved = "Saved 3 days ago"))) },
            "appearance" to { AppearanceScreen(uiState = RenderData.appearance(), onAction = {}, onBack = {}) },
            "archived_delete" to {
                ArchivedHabitsScreen(uiState = RenderData.archived(), onAction = {}, onBack = {})
                DeleteHabitDialog(name = "Journal", onConfirm = {}, onDismiss = {})
            },
            "detail_weekly" to { HabitDetailScreen(uiState = RenderData.detailWeekly(), onBack = {}, onAction = {}) },
            "archived" to { ArchivedHabitsScreen(uiState = RenderData.archived(), onAction = {}, onBack = {}) },
            "archived_empty" to { ArchivedHabitsScreen(uiState = RenderData.archivedEmpty(), onAction = {}, onBack = {}) },
            "onboarding" to { OnboardingScreen(onComplete = {}, onExit = {}) },
            "editor_new" to {
                AddHabitSheet(
                    paletteColors = rememberHabitColorsForPalette(HabitPalette.seeds),
                    editing = null,
                    onConfirm = {},
                    onDelete = null,
                    onDismiss = {},
                )
            },
            "value_editor" to {
                HabitsScreen(uiState = RenderData.home(), onAction = {})
                NumericEntryEditor(
                    habitName = "Read",
                    iconKey = "book",
                    colors = rememberHabitColors(Color(0xFFFB8C00)),
                    initialValue = 12.0,
                    targetValue = 20.0,
                    targetKind = TargetKind.AT_LEAST,
                    unit = "pages",
                    selectedDate = RenderData.today,
                    onConfirm = {},
                    onClear = {},
                    onDismiss = {},
                )
            },
        )

    private fun renderAll(
        variant: String,
        darkTheme: Boolean,
        subset: Set<String>? = null,
    ) {
        val only = System.getProperty("nines.render.only")?.split(',')?.toSet()
        val names = screens.keys.filter { (only == null || it in only) && (subset == null || it in subset) }
        if (names.isEmpty()) return
        var current by mutableStateOf(names.first())
        compose.mainClock.autoAdvance = true
        compose.setContent {
            NinesTheme(darkTheme = darkTheme, colorSource = AppColorSource.NINES, dynamicColor = false) {
                screens.getValue(current)()
            }
        }
        names.forEach { name ->
            current = name
            compose.mainClock.advanceTimeBy(SETTLE_MILLIS)
            compose.waitForIdle()
            captureScreenRoboImage("build/screenshots/$variant/$name.png")
        }
    }

    @Test fun light() = renderAll("light", darkTheme = false)

    @Test
    @Config(qualifiers = "+night")
    fun dark() = renderAll("dark", darkTheme = true)

    @Test
    @Config(fontScale = 2f)
    fun font200() = renderAll("font200", darkTheme = false)

    /** The detail screens scroll; a tall window shows their history, streaks and insights too. */
    @Test
    @Config(qualifiers = "w411dp-h2000dp-xhdpi")
    fun tall() = renderAll("tall", darkTheme = false, subset = setOf("detail_boolean", "detail_numeric", "detail_new"))

    /** 360dp is the narrowest common phone; the day rail divides it into its smallest chips. */
    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun narrow() = renderAll("narrow", darkTheme = false, subset = setOf("home", "home_past"))

    private companion object {
        const val SETTLE_MILLIS = 2_000L
    }
}

@Composable
private fun SyncPreview(uiState: SyncUiState, changes: ChangesUiState = ChangesUiState()) = SyncScreen(
    uiState = uiState,
    changes = changes,
    onAction = {},
    onChangesAction = {},
    onCreateFile = {},
    onPickFile = {},
    onPickChangesFile = {},
    onShowChanges = {},
    onBack = {},
)
