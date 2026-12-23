package dev.dhev.nines.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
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
                    icon = Icons.Filled.FileUpload,
                    label = "Export habits",
                    supportingText = "Save every habit and its history to a JSON file",
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                    onClick = onExportClick,
                )
                SettingsMenuRow(
                    icon = Icons.Filled.FileDownload,
                    label = "Import habits",
                    supportingText = "Add habits and history from a Nines export",
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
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

/** A titled group of rows, 2dp apart, with the gap between groups several times larger. */
@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = Spacing.default, top = Spacing.large, bottom = Spacing.small),
    )
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        content()
    }
}

@Composable
private fun SettingsBadge(icon: ImageVector) {
    Box(
        modifier =
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    label: String,
    supportingText: String,
    checked: Boolean,
    shapes: ListItemShapes,
    onCheckedChange: (Boolean) -> Unit,
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        shapes = shapes,
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        leadingContent = { SettingsBadge(icon) },
        supportingContent = { Text(supportingText) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    ) {
        Text(label)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    label: String,
    supportingText: String,
    shapes: ListItemShapes,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        leadingContent = { SettingsBadge(icon) },
        supportingContent = { Text(supportingText) },
    ) {
        Text(label)
    }
}
