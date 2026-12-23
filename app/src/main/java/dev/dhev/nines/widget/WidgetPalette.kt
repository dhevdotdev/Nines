package dev.dhev.nines.widget

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.glance.color.ColorProvider
import androidx.glance.color.ColorProviders
import androidx.glance.material3.ColorProviders
import dev.dhev.nines.data.AppearancePreferences
import dev.dhev.nines.ui.theme.HabitColors
import dev.dhev.nines.ui.theme.contrastingIconColor
import dev.dhev.nines.ui.theme.deriveHabitColors
import dev.dhev.nines.ui.theme.ninesColorScheme
import androidx.glance.unit.ColorProvider as GlanceColor

/** The app's palette in both themes, so the launcher can switch between them without a redraw. */
internal class WidgetPalette(private val light: ColorScheme, private val dark: ColorScheme) {
    val scheme: ColorProviders = ColorProviders(light = light, dark = dark)
    val page: GlanceColor = ColorProvider(day = light.surface, night = dark.surface)

    fun habit(seed: Color): HabitWidgetColors {
        val day = deriveHabitColors(seed, light, isDark = false)
        val night = deriveHabitColors(seed, dark, isDark = true)
        return HabitWidgetColors(
            card = ColorProvider(day = card(light, day), night = card(dark, night)),
            accent = ColorProvider(day = day.accent, night = night.accent),
            track = ColorProvider(day = day.container, night = night.container),
            onAccent = ColorProvider(day = contrastingIconColor(day.accent), night = contrastingIconColor(night.accent)),
        )
    }

    private fun card(scheme: ColorScheme, colors: HabitColors) = lerp(scheme.surfaceContainer, colors.accent, CARD_TINT)

    companion object {
        private const val CARD_TINT = 0.10f

        fun from(context: Context, appearance: AppearancePreferences) = WidgetPalette(
            light = ninesColorScheme(context, appearance.colorSource, appearance.customSeedArgb, darkTheme = false),
            dark = ninesColorScheme(context, appearance.colorSource, appearance.customSeedArgb, darkTheme = true),
        )
    }
}

internal class HabitWidgetColors(
    val card: GlanceColor,
    val accent: GlanceColor,
    val track: GlanceColor,
    val onAccent: GlanceColor,
)
