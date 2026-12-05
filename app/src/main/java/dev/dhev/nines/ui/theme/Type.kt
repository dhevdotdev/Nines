package dev.dhev.nines.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.dhev.nines.R

/**
 * One deliberate setting of the bundled Google Sans Flex axes; each style keeps its own weight
 * and optical size. The bundled file carries wdth 100..112, wght 300..900, opsz 10..72 and ROND 0..100.
 */
private data class Voice(
    val width: Float = 100f,
    val roundness: Float = 0f,
    val weightBoost: Int = 0,
)

/** Display and headline: wide, fully rounded and one step heavier, so numbers and titles feel soft and sure. */
private val DisplayVoice = Voice(width = 112f, roundness = 100f, weightBoost = 100)

/** Titles (habit names, sheet titles): half-rounded, bridging the display voice and body text. */
private val TitleVoice = Voice(roundness = 50f)

/** Body and labels: the default axes, for reading. */
private val TextVoice = Voice()

private const val MIN_WEIGHT = 300
private const val MAX_WEIGHT = 900

private fun TextStyle.voiced(voice: Voice): TextStyle {
    val weight = ((fontWeight ?: FontWeight.Normal).weight + voice.weightBoost).coerceIn(MIN_WEIGHT, MAX_WEIGHT)
    val font =
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight(weight),
            variationSettings =
            FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.width(voice.width),
                FontVariation.opticalSizing(fontSize),
                FontVariation.Setting("ROND", voice.roundness),
            ),
        )
    return copy(fontFamily = FontFamily(font), fontWeight = FontWeight(weight))
}

private val Base = Typography()

val NinesTypography =
    Typography(
        displayLarge = Base.displayLarge.voiced(DisplayVoice),
        displayMedium = Base.displayMedium.voiced(DisplayVoice),
        displaySmall = Base.displaySmall.voiced(DisplayVoice),
        headlineLarge = Base.headlineLarge.voiced(DisplayVoice),
        headlineMedium = Base.headlineMedium.voiced(DisplayVoice),
        headlineSmall = Base.headlineSmall.voiced(DisplayVoice),
        titleLarge = Base.titleLarge.voiced(TitleVoice),
        titleMedium = Base.titleMedium.voiced(TitleVoice),
        titleSmall = Base.titleSmall.voiced(TitleVoice),
        bodyLarge = Base.bodyLarge.voiced(TextVoice),
        bodyMedium = Base.bodyMedium.voiced(TextVoice),
        bodySmall = Base.bodySmall.voiced(TextVoice),
        labelLarge = Base.labelLarge.voiced(TextVoice),
        labelMedium = Base.labelMedium.voiced(TextVoice),
        labelSmall = Base.labelSmall.voiced(TextVoice),
        displayLargeEmphasized = Base.displayLargeEmphasized.voiced(DisplayVoice),
        displayMediumEmphasized = Base.displayMediumEmphasized.voiced(DisplayVoice),
        displaySmallEmphasized = Base.displaySmallEmphasized.voiced(DisplayVoice),
        headlineLargeEmphasized = Base.headlineLargeEmphasized.voiced(DisplayVoice),
        headlineMediumEmphasized = Base.headlineMediumEmphasized.voiced(DisplayVoice),
        headlineSmallEmphasized = Base.headlineSmallEmphasized.voiced(DisplayVoice),
        titleLargeEmphasized = Base.titleLargeEmphasized.voiced(TitleVoice),
        titleMediumEmphasized = Base.titleMediumEmphasized.voiced(TitleVoice),
        titleSmallEmphasized = Base.titleSmallEmphasized.voiced(TitleVoice),
        bodyLargeEmphasized = Base.bodyLargeEmphasized.voiced(TextVoice),
        bodyMediumEmphasized = Base.bodyMediumEmphasized.voiced(TextVoice),
        bodySmallEmphasized = Base.bodySmallEmphasized.voiced(TextVoice),
        labelLargeEmphasized = Base.labelLargeEmphasized.voiced(TextVoice),
        labelMediumEmphasized = Base.labelMediumEmphasized.voiced(TextVoice),
        labelSmallEmphasized = Base.labelSmallEmphasized.voiced(TextVoice),
    )

/** Numbers that change (scores, counts, values): tabular figures so digits don't jitter. */
val TextStyle.tabular: TextStyle get() = copy(fontFeatureSettings = "tnum")
