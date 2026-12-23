package dev.dhev.nines.ui.onboarding

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import dev.dhev.nines.ui.habits.DrawnCheckmark
import dev.dhev.nines.ui.habits.ScoreBloom
import dev.dhev.nines.ui.habits.ScoreBloomStyle
import dev.dhev.nines.ui.theme.Spacing
import dev.dhev.nines.ui.theme.isReduced
import dev.dhev.nines.ui.theme.tabular
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class OnboardingPage(
    val title: String,
    val body: String,
)

private val pages =
    listOf(
        OnboardingPage("Build a reliable routine", "Nines helps you turn small actions into a pattern you can trust."),
        OnboardingPage(
            "Log entries against targets",
            "Mark a habit done or record a value. Nines compares each entry with its target.",
        ),
        OnboardingPage(
            "See the pattern, not just the streak",
            "Score, streaks, and insights show how your routine is holding up over time.",
        ),
        OnboardingPage("Ready when you are", "Create your first habit and start building your own signal."),
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    onExit: () -> Unit,
    /** Reopened from Settings: Back on the first page belongs to navigation, with its own preview. */
    replay: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage

    PageBackHandler(pagerState)
    BackHandler(enabled = currentPage == 0 && !replay, onBack = onExit)

    Scaffold(
        modifier = modifier,
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Spacing.default, vertical = Spacing.medium),
                horizontalArrangement = Arrangement.End,
            ) { TextButton(onClick = onExit) { Text("Skip") } }
        },
        bottomBar = {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(Spacing.large),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PageDots(count = pages.size, current = currentPage)
                Spacer(Modifier.height(Spacing.large))
                val isLast = currentPage == pages.lastIndex
                Button(
                    onClick = {
                        if (isLast) onComplete() else scope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                    contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                ) {
                    if (isLast) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
                        )
                        Spacer(Modifier.width(Spacing.small))
                    }
                    Text(
                        if (isLast) "Get started" else "Next",
                        style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                    )
                }
            }
        },
    ) { padding ->
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize().padding(padding)) { page ->
            val content = pages[page]
            Column(
                Modifier.fillMaxSize().padding(horizontal = Spacing.extraLarge),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                OnboardingIllustration(
                    page = page,
                    isCurrent = pagerState.currentPage == page,
                )
                Spacer(Modifier.height(Spacing.extraLarge))
                Text(content.title, style = MaterialTheme.typography.headlineMediumEmphasized, textAlign = TextAlign.Center)
                Spacer(Modifier.height(Spacing.medium))
                Text(
                    content.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Back steps to the previous page and, as a gesture, drags the pager along with the finger. */
@Composable
private fun PageBackHandler(pagerState: PagerState) {
    val scope = rememberCoroutineScope()
    // The gesture itself moves currentPage, so it must not switch its own handler off midway.
    var dragging by remember { mutableStateOf(false) }
    PredictiveBackHandler(enabled = dragging || pagerState.currentPage > 0) { events ->
        val from = pagerState.currentPage
        var target = from
        dragging = true
        try {
            events.collect { event ->
                val position = from - event.progress
                val page = position.roundToInt()
                pagerState.scrollToPage(page, position - page)
            }
            target = from - 1
        } finally {
            dragging = false
            scope.launch { pagerState.animateScrollToPage(target) }
        }
    }
}

@Composable
private fun OnboardingIllustration(
    page: Int,
    isCurrent: Boolean,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val context = LocalContext.current
    val animationsEnabled =
        remember {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
        }
    val first = remember(page) { Animatable(0f) }
    val second = remember(page) { Animatable(0f) }
    val accent = remember(page) { Animatable(0f) }
    val motionScheme = MaterialTheme.motionScheme
    LaunchedEffect(page, isCurrent, animationsEnabled) {
        if (!animationsEnabled) {
            first.snapTo(1f)
            second.snapTo(1f)
            accent.snapTo(1f)
        } else if (isCurrent) {
            first.snapTo(0f)
            second.snapTo(0f)
            accent.snapTo(0f)
            playSignalMotion(motionScheme, first, second, accent)
        }
    }

    Box(Modifier.size(280.dp)) {
        when (page) {
            0 -> RoutineArt(primary, secondary, tertiary, first.value, second.value, accent.value)
            1 -> TargetArt(primary, secondary, tertiary, first.value, second.value, accent.value)
            2 -> InsightArt(primary, secondary, tertiary, first.value, second.value, accent.value)
            else -> StartArt(primary, secondary, tertiary, first.value, second.value, accent.value)
        }
    }
}

private suspend fun playSignalMotion(
    scheme: MotionScheme,
    first: Animatable<Float, *>,
    second: Animatable<Float, *>,
    accent: Animatable<Float, *>,
) {
    coroutineScope {
        launch { first.animateTo(1f, scheme.fastSpatialSpec()) }
        launch { second.animateTo(1f, scheme.defaultSpatialSpec()) }
        launch {
            if (!scheme.isReduced) delay(190)
            accent.animateTo(1f, scheme.defaultSpatialSpec())
        }
    }
}

/** A habit's bloom filling toward 90%: the app's identity, introduced as the first thing you see. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RoutineArt(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    first: Float,
    second: Float,
    accent: Float,
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        ScoreBloom(
            progress = if (first > 0f) ROUTINE_SCORE else 0f,
            color = primary,
            trackColor = colors.primaryContainer,
            badgeColor = colors.primaryContainer,
            style = ScoreBloomStyle.Hero,
            modifier =
            Modifier
                .size(224.dp)
                .graphicsLayer {
                    val scale = 0.6f + 0.4f * first
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            Icon(
                imageVector = Icons.Filled.SelfImprovement,
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(88.dp),
            )
        }
        ArtAccent(MaterialShapes.Sunny, tertiary, 48.dp, accent, Modifier.align(Alignment.TopEnd).padding(top = Spacing.default, end = Spacing.default))
        ArtAccent(MaterialShapes.Circle, secondary, 18.dp, second, Modifier.align(Alignment.BottomStart).padding(start = Spacing.large, bottom = Spacing.large))
    }
}

/** A yes/no habit checked off beside a measurable one partway to its target. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TargetArt(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    first: Float,
    second: Float,
    accent: Float,
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize()) {
        Box(
            modifier =
            Modifier
                .align(Alignment.TopStart)
                .padding(start = Spacing.default, top = Spacing.large)
                .size(136.dp)
                .graphicsLayer {
                    scaleX = first
                    scaleY = first
                    rotationZ = (1f - first) * -40f
                }.clip(MaterialShapes.Cookie9Sided.toShape())
                .background(primary),
            contentAlignment = Alignment.Center,
        ) {
            DrawnCheckmark(color = colors.onPrimary, progress = second, modifier = Modifier.size(56.dp))
        }
        ScoreBloom(
            progress = if (second > 0f) TARGET_PROGRESS else 0f,
            color = secondary,
            trackColor = colors.secondaryContainer,
            badgeColor = colors.secondaryContainer,
            style = ArtBloomStyle,
            modifier =
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = Spacing.default, bottom = Spacing.large)
                .size(136.dp)
                .graphicsLayer {
                    scaleX = second
                    scaleY = second
                },
        ) {
            Text(
                text = "12/20",
                style = MaterialTheme.typography.titleLargeEmphasized.tabular,
                color = colors.onSecondaryContainer,
            )
        }
        ArtAccent(MaterialShapes.Circle, tertiary, 22.dp, accent, Modifier.align(Alignment.TopEnd).padding(top = 56.dp, end = 40.dp))
    }
}

/** A history grid filling in, the same cells the detail screen's calendar uses. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InsightArt(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    first: Float,
    second: Float,
    accent: Float,
) {
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
            modifier = Modifier.graphicsLayer { rotationZ = (1f - first) * -8f },
        ) {
            repeat(GRID_ROWS) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    repeat(GRID_COLUMNS) { column ->
                        val index = row * GRID_COLUMNS + column
                        val done = index % 5 != 2 && index % 7 != 4
                        val reveal = (second * 1.6f - index.toFloat() / (GRID_ROWS * GRID_COLUMNS) * 0.6f).coerceIn(0f, 1f)
                        val isLast = index == GRID_ROWS * GRID_COLUMNS - 1
                        Box(
                            Modifier
                                .size(28.dp)
                                .graphicsLayer {
                                    scaleX = reveal
                                    scaleY = reveal
                                }.background(
                                    when {
                                        isLast -> tertiary
                                        done -> primary
                                        else -> empty
                                    },
                                    MaterialTheme.shapes.small,
                                ),
                        )
                    }
                }
            }
        }
        ArtAccent(MaterialShapes.Cookie9Sided, secondary, 40.dp, accent, Modifier.align(Alignment.TopEnd).padding(top = Spacing.small, end = Spacing.small))
    }
}

/** A small decorative library shape that scales and spins in with [progress]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArtAccent(
    polygon: RoundedPolygon,
    color: Color,
    size: Dp,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = progress
                scaleY = progress
                rotationZ = (1f - progress) * 90f
            }.clip(polygon.toShape())
            .background(color),
    )
}

private const val ROUTINE_SCORE = 0.9f
private const val TARGET_PROGRESS = 0.6f
private const val GRID_ROWS = 5
private const val GRID_COLUMNS = 7
private val ArtBloomStyle = ScoreBloomStyle(stroke = 8.dp, gap = 5.dp, amplitude = 3.dp)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StartArt(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    first: Float,
    second: Float,
    accent: Float,
) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        repeat(3) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(3) { column ->
                    val isCenter = row == 1 && column == 1
                    val progress =
                        when {
                            isCenter -> accent
                            row == 0 -> first
                            row == 1 -> second
                            else -> accent
                        }
                    val fromCenterX = (1 - column) * (1f - progress) * 82f
                    val fromCenterY = (1 - row) * (1f - progress) * 82f
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .offset(fromCenterX.dp, fromCenterY.dp)
                                .graphicsLayer {
                                    scaleX = progress.coerceAtLeast(.12f)
                                    scaleY =
                                        progress.coerceAtLeast(.12f)
                                    rotationZ =
                                        (1f - progress) * if (isCenter) 35f else -18f
                                }.size(if (isCenter) 48.dp else 32.dp)
                                .clip(if (isCenter) MaterialShapes.Cookie9Sided.toShape() else MaterialTheme.shapes.large)
                                .background(
                                    if (isCenter) {
                                        primary
                                    } else if ((row + column) % 2 == 0) {
                                        secondary
                                    } else {
                                        tertiary
                                    },
                                ),
                        )
                    }
                }
            }
            if (row < 2) Spacer(Modifier.height(14.dp))
        }
    }
}

/** The current page as a wide pill, the others as dots; the pill's width springs between pages. */
@Composable
private fun PageDots(
    count: Int,
    current: Int,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Page ${current + 1} of $count" },
    ) {
        repeat(count) { page ->
            val width by animateDpAsState(
                targetValue = if (page == current) 28.dp else 8.dp,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "pageDotWidth",
            )
            val color by animateColorAsState(
                targetValue = if (page == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "pageDotColor",
            )
            Box(Modifier.size(width = width, height = 8.dp).background(color, CircleShape))
        }
    }
}
