package dev.dhev.nines.ui.habits

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * A Habit's Score as a nine-lobed flower: a filled badge and, around it, a progress ring drawn
 * on the same lobed curve pushed outward by a fixed gap. Because both share one lobe count,
 * phase and amplitude, the space between them stays even all the way round, unlike a wavy ring
 * around a circle, whose crests and troughs open and close gaps against the badge.
 *
 * Progress starts at the top lobe and runs clockwise. The unfilled part draws in [trackColor],
 * separated from the active arc by a gap at each end. [progress] changes animate on the
 * theme's spatial spring; [animateEntrance] sweeps up from zero on first composition.
 */
@Composable
fun ScoreBloom(
    progress: Float,
    color: Color,
    trackColor: Color,
    badgeColor: Color,
    style: ScoreBloomStyle,
    modifier: Modifier = Modifier,
    animateEntrance: Boolean = false,
    content: @Composable () -> Unit = {},
) {
    val target = progress.coerceIn(0f, 1f)
    val animated = remember { Animatable(if (animateEntrance) 0f else target) }
    val spec =
        if (animateEntrance) {
            MaterialTheme.motionScheme.slowSpatialSpec<Float>()
        } else {
            MaterialTheme.motionScheme.defaultSpatialSpec()
        }
    LaunchedEffect(target) { animated.animateTo(target, spec) }

    Box(
        modifier =
        modifier
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) }
            .drawBehind {
                drawBloom(
                    progress = animated.value.coerceIn(0f, 1f),
                    color = color,
                    trackColor = trackColor,
                    badgeColor = badgeColor,
                    style = style,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private const val FULL_TURN = 2 * PI
private const val TOP = -PI / 2
private const val SAMPLES_PER_TURN = 360
private const val MIN_SAMPLES = 8
private const val COMPLETE = 0.999f

internal fun DrawScope.drawBloom(
    progress: Float,
    color: Color,
    trackColor: Color,
    badgeColor: Color,
    style: ScoreBloomStyle,
) {
    val stroke = style.stroke.toPx()
    val amplitude = style.amplitude.toPx()
    val ringRadius = size.minDimension / 2 - stroke / 2 - amplitude
    val badgeRadius = ringRadius - stroke / 2 - style.gap.toPx()
    fun lobed(
        radius: Float,
        start: Double,
        sweep: Double,
        closed: Boolean = false,
    ) = lobedPath(center, amplitude, style.lobes, radius, start, sweep, closed)

    drawPath(lobed(badgeRadius, TOP, FULL_TURN, closed = true), badgeColor)

    val ringStroke = Stroke(width = stroke, cap = StrokeCap.Round)
    when {
        progress >= COMPLETE -> {
            drawPath(lobed(ringRadius, TOP, FULL_TURN, closed = true), color, style = ringStroke)
        }

        progress <= 0f -> {
            drawPath(lobed(ringRadius, TOP, FULL_TURN, closed = true), trackColor, style = ringStroke)
        }

        else -> {
            val sweep = progress * FULL_TURN
            // The caps reach stroke/2 past each end, so a gap of one stroke plus the badge gap
            // leaves the same visible space between active and track as between ring and badge.
            val endGap = (stroke + style.gap.toPx()) / ringRadius
            val trackSweep = FULL_TURN - sweep - 2 * endGap
            if (trackSweep > 0) {
                drawPath(lobed(ringRadius, TOP + sweep + endGap, trackSweep), trackColor, style = ringStroke)
            }
            drawPath(lobed(ringRadius, TOP, sweep), color, style = ringStroke)
        }
    }
}

/** r(θ) = radius + amplitude · cos(lobes · (θ − top)): a lobe always crowns the top. */
private fun lobedPath(
    center: Offset,
    amplitude: Float,
    lobes: Int,
    radius: Float,
    start: Double,
    sweep: Double,
    closed: Boolean = false,
): Path {
    val samples = max(MIN_SAMPLES, (sweep / FULL_TURN * SAMPLES_PER_TURN).toInt())
    val path = Path()
    for (i in 0..samples) {
        val theta = start + sweep * i / samples
        val r = radius + amplitude * cos(lobes * (theta - TOP))
        val x = center.x + (r * cos(theta)).toFloat()
        val y = center.y + (r * sin(theta)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (closed) path.close()
    return path
}
