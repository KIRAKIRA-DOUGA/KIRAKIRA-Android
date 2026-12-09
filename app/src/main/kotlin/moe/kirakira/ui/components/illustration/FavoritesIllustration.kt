package moe.kirakira.ui.components.illustration

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import moe.kirakira.ui.theme.elevationShadow

/** Cerasus star cut from themed paper, with a folded face and the shared elevation shadow. */
@Composable
internal fun FavoritesIllustration(modifier: Modifier = Modifier, isActive: Boolean = true) {
    val paperColor = MaterialTheme.colorScheme.primary
    val foldColor = lerp(paperColor, Color.Black, 0.11f).copy(alpha = 0.22f)
    val paperBrush = remember(paperColor) {
        Brush.linearGradient(
            colors = listOf(lerp(paperColor, Color.White, 0.2f), paperColor),
            start = Offset(2f, 2f),
            end = Offset(22f, 22f),
        )
    }
    val progress = rememberIllustrationEntranceProgress(isActive)
    val star = remember { favoritesStarPath() }
    val paperShape = remember(star) {
        GenericShape { size, _ ->
            addPath(star)
            transform(Matrix().apply { scale(size.width / 24f, size.height / 24f) })
        }
    }
    val fold = remember {
        Path().apply {
            moveTo(12f, 2f)
            lineTo(24f, 2f)
            lineTo(24f, 24f)
            lineTo(12f, 24f)
            lineTo(12f, 12f)
            close()
        }
    }
    Canvas(
        modifier
            .size(128.dp)
            .graphicsLayer {
                val fraction = progress.value
                rotationZ = -72f * (1f - fraction)
                scaleX = 0.72f + 0.28f * fraction
                scaleY = scaleX
            }
            .elevationShadow(
                paperShape,
                color = paperColor,
                rotation = { -72f * (1f - progress.value) },
                layerScale = { 0.72f + 0.28f * progress.value },
                elevation = { 4f },
            ),
    ) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            drawPath(star, paperBrush)
            clipPath(star) { drawPath(fold, foldColor) }
        }
    }
}

// The Cerasus star (ic_icon_star) is a regular star on a 24-unit grid; its tips round off 2.51 units
// before each point. The logo keeps that geometry with tighter tips and the same sharp inner corners.
private val favoritesStarCenter = Offset(12f, 12.514f)
private const val FAVORITES_STAR_OUTER_RADIUS = 11.1445f
private const val FAVORITES_STAR_INNER_RADIUS = 5.5726f
private const val FAVORITES_STAR_TIP_ROUNDING = 1.1f

// Same control-point ratio as the icon's tip curves.
private const val FAVORITES_STAR_TIP_HANDLE = 0.41f

private fun favoritesStarPath(): Path {
    val vertices = List(10) { index ->
        val radius = if (index % 2 == 0) FAVORITES_STAR_OUTER_RADIUS else FAVORITES_STAR_INNER_RADIUS
        val angle = (-90f + index * 36f) * PI.toFloat() / 180f
        favoritesStarCenter + Offset(cos(angle), sin(angle)) * radius
    }
    fun toward(from: Offset, to: Offset, distance: Float): Offset {
        val delta = to - from
        return from + delta * (distance / hypot(delta.x, delta.y))
    }
    return Path().apply {
        vertices.forEachIndexed { index, vertex ->
            if (index % 2 == 1) {
                lineTo(vertex.x, vertex.y)
                return@forEachIndexed
            }
            val start = toward(vertex, vertices[(index + 9) % 10], FAVORITES_STAR_TIP_ROUNDING)
            val end = toward(vertex, vertices[index + 1], FAVORITES_STAR_TIP_ROUNDING)
            val startHandle = start + (vertex - start) * FAVORITES_STAR_TIP_HANDLE
            val endHandle = end + (vertex - end) * FAVORITES_STAR_TIP_HANDLE
            if (index == 0) moveTo(start.x, start.y) else lineTo(start.x, start.y)
            cubicTo(startHandle.x, startHandle.y, endHandle.x, endHandle.y, end.x, end.y)
        }
        close()
    }
}
