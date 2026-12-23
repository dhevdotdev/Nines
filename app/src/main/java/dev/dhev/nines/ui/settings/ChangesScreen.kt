package dev.dhev.nines.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.dhev.nines.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangesScreen(
    uiState: ChangesUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val page = MaterialTheme.colorScheme.surfaceContainer
    Scaffold(
        modifier = modifier,
        containerColor = page,
        topBar = {
            TopAppBar(
                title = { Text("Changes") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = page, scrolledContainerColor = page),
            )
        },
    ) { innerPadding ->
        if (!uiState.isLoading) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(start = Spacing.default, end = Spacing.default, top = Spacing.small, bottom = Spacing.large),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                item(key = "supporting") {
                    Text(
                        text = if (uiState.changes.isEmpty()) {
                            "No changes yet. Nines looks for new ones when you open it and about once an hour."
                        } else {
                            "What Nines did with the changes from your file in the last 30 days."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Spacing.default, end = Spacing.default, bottom = Spacing.default),
                    )
                }
                itemsIndexed(uiState.changes, key = { _, change -> "change ${change.id}" }) { index, change ->
                    SettingsInfoRow(
                        icon = if (change.isSkipped) Icons.Filled.PriorityHigh else Icons.Filled.Check,
                        label = change.title,
                        supportingText = change.result,
                        shapes = segmentedShapes(index, uiState.changes.size),
                        isProblem = change.isSkipped,
                    )
                }
            }
        }
    }
}
