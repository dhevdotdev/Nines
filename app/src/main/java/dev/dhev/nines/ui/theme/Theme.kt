package dev.dhev.nines.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import dev.dhev.nines.appearance.AppColorSource

@Composable
fun NinesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorSource: AppColorSource = AppColorSource.WALLPAPER,
    customSeedArgb: Long = 0xFFCBA6F7L,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        rememberNinesColorScheme(
            colorSource = colorSource,
            customSeedArgb = customSeedArgb,
            darkTheme = darkTheme,
            dynamicColor = dynamicColor,
        )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = rememberNinesMotionScheme(),
        typography = NinesTypography,
        content = content,
    )
}

@Composable
fun rememberNinesColorScheme(
    colorSource: AppColorSource,
    customSeedArgb: Long = 0xFFCBA6F7L,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
): ColorScheme {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration, colorSource, customSeedArgb, darkTheme, dynamicColor) {
        ninesColorScheme(context, colorSource, customSeedArgb, darkTheme, dynamicColor)
    }
}

/** The app's color scheme outside a Compose UI tree, for surfaces such as the home-screen widget. */
fun ninesColorScheme(
    context: Context,
    colorSource: AppColorSource,
    customSeedArgb: Long,
    darkTheme: Boolean,
    dynamicColor: Boolean = true,
): ColorScheme {
    val dynamicColorAvailable = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val effectiveSource = colorSource.effectiveSource(dynamicColorAvailable)
    if (effectiveSource == AppColorSource.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    return dynamicColorScheme(
        seedColor = Color((effectiveSource.seedArgb ?: customSeedArgb).toInt()),
        isDark = darkTheme,
        style = PaletteStyle.Expressive,
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
    )
}
