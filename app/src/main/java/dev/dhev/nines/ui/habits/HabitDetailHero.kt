package dev.dhev.nines.ui.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.dhev.nines.data.local.entity.HabitType
import dev.dhev.nines.scoring.StreakUnit
import dev.dhev.nines.ui.theme.HabitColors
import dev.dhev.nines.ui.theme.Spacing
import dev.dhev.nines.ui.theme.contrastingIconColor
import dev.dhev.nines.ui.theme.tabular
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val HeroBloomSize = 248.dp
private val HeroBandHeight = 280.dp
private const val HERO_ART_ALPHA = 0.3f

/**
 * The detail screen's hero: the Score as a large [ScoreBloom] on open surface, the habit's
 * background art behind it, the schedule, and one full-width action for the selected day. The
 * badge is opaque, so the art can never run through the number.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HabitDetailHero(
    uiState: HabitDetailUiState,
    colors: HabitColors,
    onToggle: () -> Unit,
    onEditValue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.fillMaxWidth().height(HeroBandHeight), contentAlignment = Alignment.Center) {
            HabitCardBackground(
                style = CardBackgroundStyle.fromKey(uiState.backgroundStyleKey),
                color = colors.accent,
                alpha = HERO_ART_ALPHA,
                modifier = Modifier.matchParentSize(),
            )
            ScoreBloom(
                progress = uiState.currentScore.toFloat(),
                color = colors.accent,
                trackColor = colors.container,
                badgeColor = colors.container,
                style = ScoreBloomStyle.Hero,
                animateEntrance = true,
                modifier = Modifier.size(HeroBloomSize),
            ) {
                HeroScore(uiState = uiState, colors = colors)
            }
        }
        Spacer(Modifier.height(Spacing.small))
        Text(
            text = scheduleLabel(uiState),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.large))
        DayActionButton(uiState = uiState, colors = colors, onToggle = onToggle, onEditValue = onEditValue)
        Spacer(Modifier.height(Spacing.medium))
        StatTiles(uiState = uiState, colors = colors)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeroScore(
    uiState: HabitDetailUiState,
    colors: HabitColors,
) {
    val isNew = uiState.totalCompletions == 0 && uiState.currentScore == 0.0
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = Spacing.large)) {
        if (isNew) {
            Text(
                text = "Day one",
                style = MaterialTheme.typography.headlineMediumEmphasized,
                color = colors.onContainer,
            )
            Text(
                text = "no score yet",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onContainer,
            )
        } else {
            Text(
                text = scoreLabel(uiState.currentScore),
                style = MaterialTheme.typography.displayLargeEmphasized.tabular,
                color = colors.onContainer,
                maxLines = 1,
                softWrap = false,
                // "99.7%" is wider than the badge at full size, and more so with large system text.
                autoSize = TextAutoSize.StepBased(
                    minFontSize = MaterialTheme.typography.titleLarge.fontSize,
                    maxFontSize = MaterialTheme.typography.displayLargeEmphasized.fontSize,
                ),
                modifier = Modifier.padding(horizontal = Spacing.default),
            )
            Text(
                text = "consistency",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onContainer,
            )
        }
        cycleProgressLabel(uiState)?.let { label ->
            Spacer(Modifier.height(Spacing.extraSmall))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onContainer,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(
                    // Only reached with large system text, which scales it back up.
                    minFontSize = 8.sp,
                    maxFontSize = MaterialTheme.typography.labelMedium.fontSize,
                ),
                modifier = Modifier.padding(horizontal = Spacing.extraLarge),
            )
        }
    }
}

private val ActionHeight = 56.dp

/**
 * The page's one strong fill: mark the selected day done, or log its value. Once done it drops
 * to the habit's container color, so the filled state always means "still to do".
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DayActionButton(
    uiState: HabitDetailUiState,
    colors: HabitColors,
    onToggle: () -> Unit,
    onEditValue: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val isNumeric = uiState.type == HabitType.NUMERICAL
    // A logged value that hasn't met its target still leaves the day to do, so it keeps the fill.
    val done = uiState.completed
    val day = dayPhrase(uiState.selectedDate, uiState.today)
    val label =
        when {
            isNumeric && uiState.currentValue != null -> {
                val target = uiState.targetValue?.let { " of ${formatValue(it)}" } ?: ""
                "${formatValue(uiState.currentValue)}$target${uiState.unit?.let { " $it" } ?: ""} · Edit"
            }

            isNumeric -> "Log $day"

            done -> "Done $day"

            else -> "Mark $day done"
        }
    val icon: ImageVector = if (isNumeric) Icons.Outlined.Edit else Icons.Filled.Check
    Button(
        onClick = {
            if (isNumeric) {
                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                onEditValue()
            } else {
                haptics.performHapticFeedback(if (done) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onToggle()
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = ActionHeight),
        shapes = ButtonDefaults.shapesFor(ActionHeight),
        colors =
        ButtonDefaults.buttonColors(
            containerColor = if (done) colors.container else colors.accent,
            contentColor = if (done) colors.onContainer else contrastingIconColor(colors.accent),
        ),
        contentPadding = ButtonDefaults.contentPaddingFor(ActionHeight),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.iconSizeFor(ActionHeight)))
        Spacer(Modifier.width(Spacing.small))
        Text(text = label, style = ButtonDefaults.textStyleFor(ActionHeight))
    }
}

private val dayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d")

/** "today", "yesterday", or a short date, for the action label. */
internal fun dayPhrase(
    date: LocalDate,
    today: LocalDate,
): String = when (date) {
    today -> "today"
    today.minusDays(1) -> "yesterday"
    else -> dayFormatter.format(date)
}

private val TileOuterCorner = 20.dp
private val TileInnerCorner = 4.dp
private val TileGap = 2.dp

/** Three connected tiles: outer corners round, inner corners tight, 2dp apart, like a segmented group. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatTiles(
    uiState: HabitDetailUiState,
    colors: HabitColors,
) {
    val stats =
        listOf(
            Triple(Icons.Filled.LocalFireDepartment, "${uiState.currentStreak}", if (uiState.streakUnit == StreakUnit.WEEKS) "week streak" else "current streak"),
            Triple(null, "${uiState.bestStreak}", "best streak"),
            Triple(null, "${uiState.totalCompletions}", "times done"),
        )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
        stats.forEachIndexed { index, (icon, value, label) ->
            val shape: Shape =
                when (index) {
                    0 -> RoundedCornerShape(TileOuterCorner, TileInnerCorner, TileInnerCorner, TileOuterCorner)
                    stats.lastIndex -> RoundedCornerShape(TileInnerCorner, TileOuterCorner, TileOuterCorner, TileInnerCorner)
                    else -> RoundedCornerShape(TileInnerCorner)
                }
            Surface(
                modifier = Modifier.weight(1f),
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier.padding(vertical = Spacing.default, horizontal = Spacing.small),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
                    ) {
                        icon?.let {
                            Icon(it, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            text = value,
                            style = MaterialTheme.typography.headlineMediumEmphasized.tabular,
                            color = colors.accent,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
