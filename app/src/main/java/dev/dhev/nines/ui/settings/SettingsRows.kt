package dev.dhev.nines.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.dhev.nines.ui.theme.Spacing

/** A titled group of rows, 2dp apart, with the gap between groups several times larger. */
@Composable
internal fun SettingsGroup(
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
private fun SettingsBadge(icon: ImageVector, isProblem: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (isProblem) colors.errorContainer else colors.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isProblem) colors.onErrorContainer else colors.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsSwitchRow(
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
internal fun SettingsMenuRow(
    icon: ImageVector,
    label: String,
    supportingText: String,
    shapes: ListItemShapes,
    isProblem: Boolean = false,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        leadingContent = { SettingsBadge(icon, isProblem) },
        supportingContent = { Text(supportingText) },
    ) {
        Text(label)
    }
}

/** A row that reports something and does nothing when tapped. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsInfoRow(
    icon: ImageVector,
    label: String,
    supportingText: String,
    shapes: ListItemShapes,
    isProblem: Boolean = false,
) {
    SegmentedListItem(
        shapes = shapes,
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright),
        leadingContent = { SettingsBadge(icon, isProblem) },
        supportingContent = { Text(supportingText) },
    ) {
        Text(label)
    }
}

/** Rows whose corners depend on how many there are. */
@Composable
internal fun SegmentedRows(rows: List<@Composable (ListItemShapes) -> Unit>) = rows.forEachIndexed { index, row -> row(segmentedShapes(index, rows.size)) }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun segmentedShapes(index: Int, count: Int): ListItemShapes = ListItemDefaults.segmentedShapes(index = index, count = count)
