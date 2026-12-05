package dev.dhev.nines.ui.settings

import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.dhev.nines.appearance.AppColorSource
import dev.dhev.nines.appearance.toSeedArgb
import dev.dhev.nines.ui.habits.ScoreBloom
import dev.dhev.nines.ui.habits.ScoreBloomStyle
import dev.dhev.nines.ui.theme.Spacing
import dev.dhev.nines.ui.theme.rememberNinesColorScheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppearanceScreen(
    uiState: AppearanceUiState,
    onAction: (AppearanceAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val wallpaperAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val page = MaterialTheme.colorScheme.surfaceContainer
    Scaffold(
        modifier = modifier,
        containerColor = page,
        topBar = {
            TopAppBar(
                title = { Text("Appearance") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = page, scrolledContainerColor = page),
            )
        },
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(
                start = Spacing.default,
                end = Spacing.default,
                top = Spacing.small,
                bottom = Spacing.extraLarge,
            ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            fullWidth {
                Text(
                    "Every screen and every habit color is derived from one source. Pick yours.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.small),
                )
            }
            fullWidth { AppearanceGroupHeader("System") }
            item(key = AppColorSource.WALLPAPER.storageValue, span = { GridItemSpan(maxLineSpan) }) {
                ColorSourceOption(
                    source = AppColorSource.WALLPAPER,
                    selected = uiState.colorSource == AppColorSource.WALLPAPER,
                    enabled = wallpaperAvailable,
                    wide = true,
                    onSelect = { onAction(AppearanceAction.SelectColorSource(AppColorSource.WALLPAPER)) },
                )
            }
            fullWidth { AppearanceGroupHeader("Nines palettes") }
            items(AppColorSource.ninesPalettes, key = { it.storageValue }) { source ->
                ColorSourceOption(
                    source = source,
                    selected = uiState.colorSource == source,
                    enabled = true,
                    onSelect = { onAction(AppearanceAction.SelectColorSource(source)) },
                )
            }
            fullWidth { AppearanceGroupHeader("Theme collection") }
            items(AppColorSource.themeCollection, key = { it.storageValue }) { source ->
                ColorSourceOption(
                    source = source,
                    selected = uiState.colorSource == source,
                    enabled = true,
                    onSelect = { onAction(AppearanceAction.SelectColorSource(source)) },
                )
            }
            fullWidth { AppearanceGroupHeader("Make it yours") }
            item(key = AppColorSource.CUSTOM.storageValue, span = { GridItemSpan(maxLineSpan) }) {
                CustomColorOption(
                    seedArgb = uiState.customSeedArgb,
                    selected = uiState.colorSource == AppColorSource.CUSTOM,
                    onSelect = { onAction(AppearanceAction.SelectCustomColor(it)) },
                )
            }
        }
    }
}

private fun LazyGridScope.fullWidth(content: @Composable () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
private fun CustomColorOption(seedArgb: Long, selected: Boolean, onSelect: (Long) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ColorSourceOption(AppColorSource.CUSTOM, selected, true, seedArgb, wide = true) { editing = true }
    if (editing) {
        val initialHsv = remember(seedArgb) {
            FloatArray(3).also { android.graphics.Color.colorToHSV(seedArgb.toInt(), it) }
        }
        var hue by remember(seedArgb) { mutableFloatStateOf(initialHsv[0]) }
        val color = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 80f, 82f)))
        val previewScheme = rememberNinesColorScheme(
            colorSource = AppColorSource.CUSTOM,
            customSeedArgb = color.toSeedArgb(),
        )
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Create your palette") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().background(previewScheme.primaryContainer, MaterialTheme.shapes.largeIncreased).padding(Spacing.default),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.default),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PalettePreview(scheme = previewScheme)
                        Text("Your Material palette", color = previewScheme.onPrimaryContainer)
                    }
                    Text("Color")
                    Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                    Text("Nines will derive every accessible Material color role from this one color.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSelect(color.toSeedArgb())
                    editing = false
                }) { Text("Use palette") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AppearanceGroupHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = Spacing.small, top = Spacing.large, bottom = Spacing.extraSmall),
    )
}

/**
 * One color source as a tile: a small score bloom painted in that palette (the thing the
 * palette will actually color), its name and a line about it. [wide] lays it out as a row for
 * the full-width Wallpaper and Custom options.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColorSourceOption(
    source: AppColorSource,
    selected: Boolean,
    enabled: Boolean,
    customSeedArgb: Long = 0xFFCBA6F7L,
    wide: Boolean = false,
    onSelect: () -> Unit,
) {
    val scheme = rememberNinesColorScheme(colorSource = source, customSeedArgb = customSeedArgb)
    val motion = MaterialTheme.motionScheme
    val container = if (enabled) MaterialTheme.colorScheme.surfaceBright else MaterialTheme.colorScheme.surfaceContainerLow
    val corner by animateDpAsState(
        targetValue = if (selected) 32.dp else 20.dp,
        animationSpec = motion.fastSpatialSpec(),
        label = "paletteTileCorner",
    )
    val label = source.label()
    val titleColor = MaterialTheme.colorScheme.onSurface
    val descriptionColor = MaterialTheme.colorScheme.onSurfaceVariant
    val description = source.description(wallpaperAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Select $label" }
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onSelect,
            ),
        shape = RoundedCornerShape(corner),
        color = container,
        border = if (selected) BorderStroke(SelectedBorder, MaterialTheme.colorScheme.primary) else null,
    ) {
        val text: @Composable () -> Unit = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (selected) {
                        Spacer(Modifier.width(Spacing.extraSmall))
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(text = description, style = MaterialTheme.typography.bodySmall, color = descriptionColor)
            }
        }
        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(Spacing.default),
                horizontalArrangement = Arrangement.spacedBy(Spacing.default),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PalettePreview(scheme = scheme)
                text()
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().padding(Spacing.default),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium),
            ) {
                PalettePreview(scheme = scheme)
                text()
            }
        }
    }
}

/** The palette's primary as a small score bloom, with its secondary and tertiary as two dots beside it. */
@Composable
private fun PalettePreview(scheme: ColorScheme) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        ScoreBloom(
            progress = PREVIEW_PROGRESS,
            color = scheme.primary,
            trackColor = scheme.primaryContainer,
            badgeColor = scheme.primary,
            style = ScoreBloomStyle.Badge,
            modifier = Modifier.size(48.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
            Box(Modifier.size(16.dp).background(scheme.secondary, CircleShape))
            Box(Modifier.size(16.dp).background(scheme.tertiary, CircleShape))
        }
    }
}

private const val PREVIEW_PROGRESS = 0.7f
private val SelectedBorder = 3.dp

private data class ColorSourceCopy(
    val label: String,
    val description: String,
)

/** The picker's text for every color source. Wallpaper's description depends on the device, see [description]. */
private val colorSourceCopy: Map<AppColorSource, ColorSourceCopy> = mapOf(
    AppColorSource.WALLPAPER to ColorSourceCopy("Wallpaper", "Matches your system wallpaper"),
    AppColorSource.NINES to ColorSourceCopy("Nines", "Nines' expressive violet"),
    AppColorSource.FOREST to ColorSourceCopy("Forest", "Grounded green"),
    AppColorSource.OCEAN to ColorSourceCopy("Ocean", "Clear blue"),
    AppColorSource.SUNSET to ColorSourceCopy("Sunset", "Warm orange"),
    AppColorSource.CATPPUCCIN to ColorSourceCopy("Catppuccin", "Mocha-inspired lavender"),
    AppColorSource.TOKYO_NIGHT to ColorSourceCopy("Tokyo Night", "Night-blue inspired"),
    AppColorSource.DRACULA to ColorSourceCopy("Dracula", "Purple-inspired"),
    AppColorSource.NORD to ColorSourceCopy("Nord", "Arctic blue-inspired"),
    AppColorSource.ONE_DARK to ColorSourceCopy("One Dark", "Atom-inspired blue"),
    AppColorSource.GRUVBOX to ColorSourceCopy("Gruvbox", "Warm retro gold"),
    AppColorSource.SOLARIZED to ColorSourceCopy("Solarized", "Balanced blue"),
    AppColorSource.MONOKAI to ColorSourceCopy("Monokai", "Vivid pink"),
    AppColorSource.KANAGAWA to ColorSourceCopy("Kanagawa", "Indigo-inspired"),
    AppColorSource.ROSE_PINE to ColorSourceCopy("Rosé Pine", "Soft iris-inspired"),
    AppColorSource.EVERFOREST to ColorSourceCopy("Everforest", "Muted green"),
    AppColorSource.NIGHTFOX to ColorSourceCopy("Nightfox", "Deep blue-inspired"),
    AppColorSource.CUSTOM to ColorSourceCopy("Custom", "Create a palette from your own color"),
)

private fun AppColorSource.label(): String = colorSourceCopy.getValue(this).label

private fun AppColorSource.description(wallpaperAvailable: Boolean): String = if (this == AppColorSource.WALLPAPER && !wallpaperAvailable) {
    "Available on Android 12 and newer"
} else {
    colorSourceCopy.getValue(this).description
}
