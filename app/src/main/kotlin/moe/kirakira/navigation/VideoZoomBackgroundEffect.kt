package moe.kirakira.navigation

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import moe.kirakira.ui.navigation.PlaybackViewportState
import kotlin.math.ceil
import kotlin.math.roundToInt
import android.graphics.RenderEffect as AndroidRenderEffect

private const val BLUR_STEPS_PER_PX = 2
private const val MAX_SCRIM_STEP = (0.25f * 255).toInt()
private const val MAX_BACKGROUND_SHRINK = 0.1f
private const val SCALE_STEPS = 4096

@Composable
internal fun rememberVideoZoomBackground(
    viewport: PlaybackViewportState,
    depthEnabled: Boolean,
    excludingVideoId: Int? = null,
): VideoZoomBackground? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val density = LocalDensity.current
    return remember(viewport, depthEnabled, excludingVideoId, density) {
        val maxBlur = if (depthEnabled) ceil(with(density) { 24.dp.toPx() } * BLUR_STEPS_PER_PX).toInt() else 0
        VideoZoomBackground(viewport, excludingVideoId, maxBlur)
    }
}

/** A detached return takes the other videos' push, never its own. Its transparent edges stay clear. */
internal class VideoZoomBackground(
    viewport: PlaybackViewportState,
    excludingVideoId: Int?,
    val maxBlur: Int,
) {
    private val strength by derivedStateOf { viewport.backgroundStrength(excludingVideoId).coerceAtMost(1f) }
    val blur by derivedStateOf(structuralEqualityPolicy()) { (maxBlur * strength).roundToInt() }
    val scrim by derivedStateOf(structuralEqualityPolicy()) { (MAX_SCRIM_STEP * strength).roundToInt() }
    private val filters = arrayOfNulls<ColorFilter>(MAX_SCRIM_STEP + 1)

    private val shrink = maxBlur > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val mirrorEdges = shrink && excludingVideoId == null

    // Hit testing, the mirrored margin and the detached flight's inverse must all agree.
    private val backgroundScale by derivedStateOf(structuralEqualityPolicy()) {
        if (!shrink || strength == 0f) 1f else {
            val scale = 1f - MAX_BACKGROUND_SHRINK * viewport.backgroundDepth(excludingVideoId)
            (scale * SCALE_STEPS).roundToInt() / SCALE_STEPS.toFloat()
        }
    }
    val scale = { backgroundScale }

    fun tint(step: Int): ColorFilter? = if (step == 0) null else filters[step] ?: ColorFilter.tint(
        color = Color.Black.copy(alpha = step / 255f),
        blendMode = BlendMode.SrcAtop,
    ).also { filters[step] = it }
}

@Composable
internal fun Modifier.videoZoomBackgroundEffect(background: VideoZoomBackground?): Modifier {
    if (background == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    if (background.maxBlur == 0) return graphicsLayer { colorFilter = background.tint(background.scrim) }

    // Navigation recomposes as a return is handed off. Keep the draw cache (including its sampling
    // threshold history) alive even when the modifiers outside it change.
    return then(remember(background) { Modifier.drawZoomBackground(background) })
}

@RequiresApi(Build.VERSION_CODES.S)
private fun Modifier.drawZoomBackground(background: VideoZoomBackground): Modifier {
    // Isolate draw invalidations from the host. The inner layer keeps the live page at its layout
    // size, so recording a reduced display list only draws a reference to that layer.
    return graphicsLayer()
        .drawWithCache {
            val full = IntSize(size.width.roundToInt(), size.height.roundToInt())
            if (full.width <= 0 || full.height <= 0) return@drawWithCache onDrawWithContent { drawContent() }
            val half = IntSize((full.width + 1) / 2, (full.height + 1) / 2)
            val enter = 8.dp.toPx() * BLUR_STEPS_PER_PX
            val leave = 6.dp.toPx() * BLUR_STEPS_PER_PX
            val layer = obtainGraphicsLayer()
            layer.pivotOffset = Offset.Zero
            val mirror = if (background.mirrorEdges && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                VideoZoomEdgeMirror()
            } else null
            val fullBlurs = arrayOfNulls<BlurEffect>(background.maxBlur + 1)
            val halfBlurs = arrayOfNulls<BlurEffect>(background.maxBlur + 1)
            var reduced = false
            onDrawWithContent {
                val blur = background.blur
                val scrim = background.scrim
                val scale = if (mirror != null) background.scale() else 1f
                // Hysteresis prevents repeated reallocations while a back gesture hovers near a threshold.
                reduced = blur >= (if (reduced) leave else enter)
                if (blur == 0 && scrim == 0 && scale == 1f) {
                    layer.renderEffect = null
                    layer.colorFilter = null
                    drawContent()
                    return@onDrawWithContent
                }

                val sample = if (reduced) half else full
                val sx = sample.width.toFloat() / full.width
                val sy = sample.height.toFloat() / full.height
                val radius = blur.toFloat() / BLUR_STEPS_PER_PX
                layer.record(size = sample) {
                    scale(sx, sy, pivot = Offset.Zero) { this@onDrawWithContent.drawContent() }
                }
                layer.scaleX = 1f / sx
                layer.scaleY = 1f / sy
                layer.renderEffect = when {
                    mirror != null && scale < 1f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                        mirror.effect(sample, scale, radius * sx, radius * sy)

                    blur == 0 -> null
                    else -> {
                        val blurs = if (reduced) halfBlurs else fullBlurs
                        blurs[blur] ?: BlurEffect(radius * sx, radius * sy).also { blurs[blur] = it }
                    }
                }
                layer.colorFilter = background.tint(scrim)
                drawLayer(layer)
            }
        }
        .graphicsLayer {
            val scale = background.scale()
            scaleX = scale
            scaleY = scale
        }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class VideoZoomEdgeMirror {
    private val shader = RuntimeShader(
        """
        uniform shader content;
        uniform float2 size;
        uniform float scale;

        half4 main(float2 position) {
            float2 page = size * scale;
            float2 origin = (size - page) * 0.5;
            // Reflect once across each edge of the scaled page; the margin never exceeds the page.
            float2 local = abs(position - origin);
            local = page - abs(page - local);
            return content.eval(clamp(origin + local, origin + 0.5, origin + page - 0.5));
        }
        """.trimIndent(),
    )

    private var lastSize = IntSize.Zero
    private var lastScale = 1f
    private var lastRadiusX = 0f
    private var lastRadiusY = 0f
    private var mirror: AndroidRenderEffect? = null
    private var last: RenderEffect? = null

    fun effect(size: IntSize, scale: Float, radiusX: Float, radiusY: Float): RenderEffect {
        val current = mirror
        val input = if (current != null && lastSize == size && lastScale == scale) {
            last?.let { if (radiusX == lastRadiusX && radiusY == lastRadiusY) return it }
            current
        } else {
            shader.setFloatUniform("size", size.width.toFloat(), size.height.toFloat())
            shader.setFloatUniform("scale", scale)
            lastSize = size
            lastScale = scale
            AndroidRenderEffect.createRuntimeShaderEffect(shader, "content").also { mirror = it }
        }
        lastRadiusX = radiusX
        lastRadiusY = radiusY
        val result = if (radiusX == 0f) input else {
            AndroidRenderEffect.createBlurEffect(radiusX, radiusY, input, Shader.TileMode.CLAMP)
        }
        return result.asComposeRenderEffect().also { last = it }
    }
}
