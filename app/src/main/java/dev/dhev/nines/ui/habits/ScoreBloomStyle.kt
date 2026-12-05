package dev.dhev.nines.ui.habits

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Sizes for a [ScoreBloom]. Every length is absolute, so the gap stays the same at any size. */
data class ScoreBloomStyle(
    val stroke: Dp,
    val gap: Dp,
    val amplitude: Dp,
    val lobes: Int = NINE_LOBES,
) {
    companion object {
        /** The habit row badge, 48dp. */
        val Badge = ScoreBloomStyle(stroke = 4.dp, gap = 3.dp, amplitude = 1.25.dp)

        /** The detail screen's hero, 200dp and up. */
        val Hero = ScoreBloomStyle(stroke = 14.dp, gap = 8.dp, amplitude = 5.dp)

        private const val NINE_LOBES = 9
    }
}
