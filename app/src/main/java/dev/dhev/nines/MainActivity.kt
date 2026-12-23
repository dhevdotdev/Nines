package dev.dhev.nines

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.dhev.nines.data.AppearancePreferences
import dev.dhev.nines.data.AppearancePreferencesStore
import dev.dhev.nines.data.OnboardingCompletionStore
import dev.dhev.nines.data.ReminderPreferencesStore
import dev.dhev.nines.ui.habits.FullScreenLoadingIndicator
import dev.dhev.nines.ui.habits.HabitDetailScreen
import dev.dhev.nines.ui.habits.HabitDetailViewModel
import dev.dhev.nines.ui.habits.HabitsScreen
import dev.dhev.nines.ui.habits.HabitsViewModel
import dev.dhev.nines.ui.nav.AppearanceRoute
import dev.dhev.nines.ui.nav.ArchivedHabitsRoute
import dev.dhev.nines.ui.nav.HabitDetailRoute
import dev.dhev.nines.ui.nav.HabitsRoute
import dev.dhev.nines.ui.nav.OnboardingRoute
import dev.dhev.nines.ui.nav.SettingsRoute
import dev.dhev.nines.ui.onboarding.OnboardingScreen
import dev.dhev.nines.ui.settings.AppearanceScreen
import dev.dhev.nines.ui.settings.AppearanceViewModel
import dev.dhev.nines.ui.settings.ArchivedHabitsScreen
import dev.dhev.nines.ui.settings.ArchivedHabitsViewModel
import dev.dhev.nines.ui.settings.DataBackupViewModel
import dev.dhev.nines.ui.settings.SettingsScreen
import dev.dhev.nines.ui.theme.NinesTheme
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    companion object {
        const val OPEN_HABIT_ID = "dev.dhev.nines.OPEN_HABIT_ID"
        const val OPEN_VALUE_EDITOR = "dev.dhev.nines.OPEN_VALUE_EDITOR"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openHabitId = intent.getLongExtra(OPEN_HABIT_ID, -1L).takeIf { it >= 0L }
        val openValueEditor = intent.getBooleanExtra(OPEN_VALUE_EDITOR, false)
        setContent {
            val appearanceStore = koinInject<AppearancePreferencesStore>()
            val appearance by appearanceStore.appearance.collectAsStateWithLifecycle(
                initialValue = AppearancePreferences(),
            )
            val reminderPreferencesStore = koinInject<ReminderPreferencesStore>()
            val reminderPreferences by reminderPreferencesStore.preferencesFlow.collectAsStateWithLifecycle(
                initialValue =
                dev.dhev.nines.data
                    .ReminderPreferences(),
            )
            NinesTheme(colorSource = appearance.colorSource, customSeedArgb = appearance.customSeedArgb) {
                val onboardingStore = koinInject<OnboardingCompletionStore>()
                val onboardingCompleted by onboardingStore.completed.collectAsStateWithLifecycle(initialValue = null)
                if (onboardingCompleted == null) {
                    FullScreenLoadingIndicator()
                } else {
                    NinesNavRoot(
                        onboardingStore,
                        onboardingCompleted == true,
                        reminderPreferences.combineSimultaneous,
                        reminderPreferencesStore,
                        openHabitId,
                        openValueEditor,
                    )
                }
            }
        }
    }
}

/**
 * Screen-to-screen motion is intentionally left as Nav3's own built-in default transition here
 * (no custom transitionSpec) rather than a hand-rolled one — two different custom attempts (a
 * cross-screen SharedTransitionLayout container transform, then a self-contained expanding-card
 * overlay) both introduced more jank/flakiness than they were worth. Custom navigation motion is
 * deferred until later; the library's own default is the simplest thing that reliably works.
 */
@Composable
private fun NinesNavRoot(
    onboardingStore: OnboardingCompletionStore,
    onboardingCompleted: Boolean,
    combineSimultaneous: Boolean,
    reminderPreferencesStore: ReminderPreferencesStore,
    openHabitId: Long? = null,
    openValueEditor: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val backStack =
        remember {
            when {
                !onboardingCompleted -> mutableStateListOf<Any>(OnboardingRoute(replay = false))
                openHabitId != null -> mutableStateListOf<Any>(HabitsRoute, HabitDetailRoute(openHabitId, openValueEditor))
                else -> mutableStateListOf<Any>(HabitsRoute)
            }
        }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators =
        listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider =
        entryProvider {
            entry<HabitsRoute> {
                val viewModel = koinViewModel<HabitsViewModel>()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                HabitsScreen(
                    uiState = uiState,
                    onAction = viewModel::onAction,
                    onHabitClick = { habitId ->
                        backStack.add(HabitDetailRoute(habitId))
                    },
                    onSettingsClick = { backStack.add(SettingsRoute) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<SettingsRoute> {
                val backupViewModel = koinViewModel<DataBackupViewModel>()
                val backupMessage by backupViewModel.message.collectAsStateWithLifecycle()
                val exportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json"),
                ) { uri -> uri?.let(backupViewModel::exportTo) }
                val importLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri -> uri?.let(backupViewModel::importFrom) }
                SettingsScreen(
                    onExportClick = { exportLauncher.launch("nines-${LocalDate.now()}.json") },
                    onImportClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    message = backupMessage,
                    onMessageShown = backupViewModel::messageShown,
                    onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                    onArchivedHabitsClick = { backStack.add(ArchivedHabitsRoute) },
                    onAppearanceClick = { backStack.add(AppearanceRoute) },
                    onHowNinesWorksClick = { backStack.add(OnboardingRoute(replay = true)) },
                    combineSimultaneous = combineSimultaneous,
                    onCombineSimultaneousChange = { enabled ->
                        scope.launch { reminderPreferencesStore.setCombineSimultaneous(enabled) }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<AppearanceRoute> {
                val viewModel = koinViewModel<AppearanceViewModel>()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                AppearanceScreen(
                    uiState = uiState,
                    onAction = viewModel::onAction,
                    onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<OnboardingRoute> { route ->
                OnboardingScreen(
                    onComplete = {
                        if (route.replay) {
                            backStack.removeLastOrNull()
                        } else {
                            scope.launch { onboardingStore.markCompleted() }
                            backStack.clear()
                            backStack.add(HabitsRoute)
                        }
                    },
                    onExit = {
                        if (route.replay) {
                            backStack.removeLastOrNull()
                        } else {
                            scope.launch { onboardingStore.markCompleted() }
                            backStack.clear()
                            backStack.add(HabitsRoute)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<ArchivedHabitsRoute> {
                val viewModel = koinViewModel<ArchivedHabitsViewModel>()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                ArchivedHabitsScreen(
                    uiState = uiState,
                    onAction = viewModel::onAction,
                    onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<HabitDetailRoute> { route ->
                val viewModel =
                    koinViewModel<HabitDetailViewModel> {
                        parametersOf(route.habitId)
                    }
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                HabitDetailScreen(
                    uiState = uiState,
                    onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                    onAction = viewModel::onAction,
                    openValueEditor = route.openValueEditor,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
    )
}
