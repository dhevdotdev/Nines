package dev.dhev.nines.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import dev.dhev.nines.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onArchivedHabitsClick: () -> Unit,
    onAppearanceClick: () -> Unit,
    onHowNinesWorksClick: () -> Unit,
    onExportClick: () -> Unit = {},
    onImportClick: () -> Unit = {},
    onSyncClick: () -> Unit = {},
    syncNeedsAnswer: Boolean = false,
    message: String? = null,
    onMessageShown: () -> Unit = {},
    combineSimultaneous: Boolean = false,
    onCombineSimultaneousChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val page = MaterialTheme.colorScheme.surfaceContainer
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onMessageShown()
        }
    }
    Scaffold(
        modifier = modifier,
        containerColor = page,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = page, scrolledContainerColor = page),
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.default)
                .padding(bottom = Spacing.large),
        ) {
            SettingsGroup(title = "Look and feel") {
                SettingsMenuRow(
                    icon = Icons.Filled.Palette,
                    label = "Appearance",
                    supportingText = "Wallpaper colors or a Nines palette",
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    onClick = onAppearanceClick,
                )
            }
            SettingsGroup(title = "Reminders") {
                SettingsSwitchRow(
                    icon = Icons.Filled.NotificationsActive,
                    label = "Combine simultaneous reminders",
                    supportingText = "One notification when several are due together",
                    checked = combineSimultaneous,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    onCheckedChange = onCombineSimultaneousChange,
                )
            }
            SettingsGroup(title = "Your data") {
                SettingsMenuRow(
                    icon = Icons.Filled.Sync,
                    label = "Sync",
                    supportingText = if (syncNeedsAnswer) "Changes are waiting for your answer" else "Keep a copy in a file you choose",
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                    isProblem = syncNeedsAnswer,
                    onClick = onSyncClick,
                )
                SettingsMenuRow(
                    icon = Icons.Filled.FileUpload,
                    label = "Export habits",
                    supportingText = "Save every habit and its history to a JSON file",
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                    onClick = onExportClick,
                )
                SettingsMenuRow(
                    icon = Icons.Filled.FileDownload,
                    label = "Import habits",
                    supportingText = "Add habits and history from a Nines export",
                    shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                    onClick = onImportClick,
                )
            }
            SettingsGroup(title = "Habits") {
                SettingsMenuRow(
                    icon = Icons.Filled.Inventory2,
                    label = "Archived habits",
                    supportingText = "Bring back habits you removed, history intact",
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                    onClick = onArchivedHabitsClick,
                )
                SettingsMenuRow(
                    icon = Icons.Filled.School,
                    label = "How Nines works",
                    supportingText = "The score, streaks and misses, in four steps",
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                    onClick = onHowNinesWorksClick,
                )
            }
        }
    }
}
