package dev.dhev.nines.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.dhev.nines.ui.habits.HabitIcons
import dev.dhev.nines.ui.habits.ScoreBloomStyle
import dev.dhev.nines.ui.habits.drawBloom

internal val BLOOM_SIZE = 28.dp
internal val BLOOM_ICON_SIZE = 11.dp

/**
 * A widget cannot run the app's canvas, so the Score bloom reaches it as white masks drawn by the
 * same [drawBloom], one per colour, which the launcher tints for its current theme.
 */
internal class BloomMasks(val active: Bitmap, val track: Bitmap, val icon: Bitmap) {
    companion object {
        fun draw(context: Context, score: Float, iconKey: String): BloomMasks {
            val density = Density(context.resources.displayMetrics.density)
            fun bloom(active: Color, track: Color) = mask(density, BLOOM_SIZE) {
                drawBloom(score.coerceIn(0f, 1f), color = active, trackColor = track, badgeColor = active, style = ScoreBloomStyle.Compact)
            }
            return BloomMasks(
                active = bloom(active = Color.White, track = Color.Transparent),
                track = bloom(active = Color.Transparent, track = Color.White),
                icon = mask(density, BLOOM_ICON_SIZE) { drawVector(HabitIcons.iconFor(iconKey)) },
            )
        }
    }
}

private fun mask(density: Density, side: Dp, draw: DrawScope.() -> Unit): Bitmap {
    val px = with(density) { side.roundToPx() }
    val image = ImageBitmap(px, px)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(px.toFloat(), px.toFloat()), draw)
    return image.asAndroidBitmap()
}

private fun DrawScope.drawVector(icon: ImageVector) {
    scale(size.width / icon.viewportWidth, size.height / icon.viewportHeight, pivot = androidx.compose.ui.geometry.Offset.Zero) {
        drawGroup(icon.root)
    }
}

private fun DrawScope.drawGroup(group: VectorGroup) {
    translate(group.translationX, group.translationY) {
        group.forEach { node ->
            when (node) {
                is VectorPath -> drawPath(node.pathData.toPath().apply { fillType = node.pathFillType }, Color.White)
                is VectorGroup -> drawGroup(node)
            }
        }
    }
}
