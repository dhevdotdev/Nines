package dev.dhev.nines.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** The spring behind the habit check-off bounce: a larger, rarer change, so overshoot is wanted. */
@Composable
fun <T> MotionScheme.habitCompleteSpatialSpec(): FiniteAnimationSpec<T> = fastSpatialSpec()

/**
 * Expressive springs, unless the user turned animations off in system settings: then spatial
 * motion snaps and color and alpha changes keep their short, non-overshooting fades.
 */
@Composable
fun rememberNinesMotionScheme(): MotionScheme {
    val resolver = LocalContext.current.contentResolver
    val animationsOff =
        remember(resolver) {
            Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }
    return remember(animationsOff) { if (animationsOff) ReducedMotionScheme else MotionScheme.expressive() }
}

/** True when the system has animations off and this scheme snaps; staggers and entrances should skip their waits. */
val MotionScheme.isReduced: Boolean get() = this === ReducedMotionScheme

private object ReducedMotionScheme : MotionScheme {
    private val base = MotionScheme.standard()

    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = base.defaultEffectsSpec()

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = base.fastEffectsSpec()

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = base.slowEffectsSpec()
}
