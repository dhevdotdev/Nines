package dev.dhev.nines

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.dhev.nines.data.AppearancePreferences
import dev.dhev.nines.data.AppearancePreferencesStore
import dev.dhev.nines.data.OnboardingCompletionStore
import dev.dhev.nines.data.ReminderPreferencesStore
import dev.dhev.nines.data.sync.ChangesFileChecks
import dev.dhev.nines.ui.habits.FullScreenLoadingIndicator
import dev.dhev.nines.ui.habits.HabitDetailScreen
import dev.dhev.nines.ui.habits.HabitDetailViewModel
import dev.dhev.nines.ui.habits.HabitsScreen
import dev.dhev.nines.ui.habits.HabitsViewModel
import dev.dhev.nines.ui.nav.AppearanceRoute
import dev.dhev.nines.ui.nav.ArchivedHabitsRoute
import dev.dhev.nines.ui.nav.ChangesRoute
import dev.dhev.nines.ui.nav.HabitDetailRoute
import dev.dhev.nines.ui.nav.HabitsRoute
import dev.dhev.nines.ui.nav.OnboardingRoute
import dev.dhev.nines.ui.nav.ScreenTransitions
import dev.dhev.nines.ui.nav.SettingsRoute
import dev.dhev.nines.ui.nav.SyncRoute
import dev.dhev.nines.ui.nav.rememberPlainBackDecorator
import dev.dhev.nines.ui.onboarding.OnboardingScreen
import dev.dhev.nines.ui.settings.AppearanceScreen
import dev.dhev.nines.ui.settings.AppearanceViewModel
import dev.dhev.nines.ui.settings.ArchivedHabitsScreen
import dev.dhev.nines.ui.settings.ArchivedHabitsViewModel
import dev.dhev.nines.ui.settings.ChangesAction
import dev.dhev.nines.ui.settings.ChangesScreen
import dev.dhev.nines.ui.settings.ChangesViewModel
import dev.dhev.nines.ui.settings.DataBackupViewModel
import dev.dhev.nines.ui.settings.SettingsScreen
import dev.dhev.nines.ui.settings.SyncAction
import dev.dhev.nines.ui.settings.SyncScreen
import dev.dhev.nines.ui.settings.SyncViewModel
import dev.dhev.nines.ui.theme.NinesTheme
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    companion object {
        const val OPEN_HABIT_ID = "dev.dhev.nines.OPEN_HABIT_ID"
        const val OPEN_VALUE_EDITOR = "dev.dhev.nines.OPEN_VALUE_EDITOR"
    }

    private val changes: ChangesFileChecks by inject()

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { changes.check() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { changes.lookAgainAfterChecks() }
        }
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
        modifier = Modifier.background(MaterialTheme.colorScheme.surface),
        onBack = { backStack.removeLastOrNull() },
        transitionSpec = { ScreenTransitions.forward() },
        popTransitionSpec = { ScreenTransitions.back() },
        predictivePopTransitionSpec = { ScreenTransitions.back() },
        entryDecorators =
        listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
            rememberPlainBackDecorator(canGoBack = { backStack.size > 1 }, onBack = { backStack.removeLastOrNull() }),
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
                val changesViewModel = koinViewModel<ChangesViewModel>()
                val changesState by changesViewModel.uiState.collectAsStateWithLifecycle()
                val exportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json"),
                ) { uri -> uri?.let(backupViewModel::exportTo) }
                val importLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri -> uri?.let(backupViewModel::importFrom) }
                SettingsScreen(
                    onExportClick = { exportLauncher.launch("nines-${LocalDate.now()}.json") },
                    onImportClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    onSyncClick = { backStack.add(SyncRoute) },
                    syncNeedsAnswer = changesState.needsAnswer,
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
            entry<SyncRoute> {
                val viewModel = koinViewModel<SyncViewModel>()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val changesViewModel = koinViewModel<ChangesViewModel>()
                val changes by changesViewModel.uiState.collectAsStateWithLifecycle()
                val changesLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri -> uri?.let { changesViewModel.onAction(ChangesAction.FilePicked(it.toString())) } }
                val createLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json"),
                ) { uri -> uri?.let { viewModel.onAction(SyncAction.FileCreated(it.toString())) } }
                val openLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri -> uri?.let { viewModel.onAction(SyncAction.FilePicked(it.toString())) } }
                SyncScreen(
                    uiState = uiState,
                    changes = changes,
                    onAction = viewModel::onAction,
                    onChangesAction = changesViewModel::onAction,
                    onPickChangesFile = { changesLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    onShowChanges = { backStack.add(ChangesRoute) },
                    onCreateFile = { createLauncher.launch("nines-habits.json") },
                    onPickFile = { openLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    onBack = dropUnlessResumed { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            entry<ChangesRoute> {
                val viewModel = koinViewModel<ChangesViewModel>()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                ChangesScreen(
                    uiState = uiState,
                    onBack = dropUnlessResumed { backStack.removeLastOrNull() },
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
                // Resumed only: a second tap while this screen is leaving would pop the one below too.
                val leave = dropUnlessResumed {
                    if (route.replay) {
                        backStack.removeLastOrNull()
                    } else {
                        scope.launch { onboardingStore.markCompleted() }
                        backStack.clear()
                        backStack.add(HabitsRoute)
                    }
                }
                OnboardingScreen(onComplete = leave, onExit = leave, replay = route.replay, modifier = Modifier.fillMaxSize())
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
