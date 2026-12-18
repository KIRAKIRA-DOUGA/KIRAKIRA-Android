package moe.kirakira.ui.theme

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.isUnspecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.shadow.DropShadowPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.materialkolor.hct.Hct
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Immutable
internal data class ShadowTint(val color: Color, val keyAlpha: Float, val haloAlpha: Float)

internal fun lerp(start: ShadowTint, stop: ShadowTint, fraction: Float): ShadowTint = ShadowTint(
    color = lerp(start.color, stop.color, fraction),
    keyAlpha = androidx.compose.ui.util.lerp(start.keyAlpha, stop.keyAlpha, fraction),
    haloAlpha = androidx.compose.ui.util.lerp(start.haloAlpha, stop.haloAlpha, fraction),
)

@Immutable
internal class ElevationShadowTheme(
    val style: ElevationShadowStyle,
    private val darkTheme: Boolean,
    private val accent: Color,
) {
    val neutral: ShadowTint = ShadowTint(
        // A shadow must only darken what it falls on: a deep tone of the accent's own hue, never a light grey.
        color = shadowTone(accent, if (darkTheme) DARK_NEUTRAL_SHADOW_TONE else LIGHT_NEUTRAL_SHADOW_TONE),
        keyAlpha = (if (darkTheme) 0.40f else 0.12f) * style.intensity,
        haloAlpha = (if (darkTheme) 0.20f else 0.05f) * style.intensity,
    )

    fun tint(containerColor: Color): ShadowTint {
        val maximum = maxOf(containerColor.red, containerColor.green, containerColor.blue)
        val minimum = minOf(containerColor.red, containerColor.green, containerColor.blue)
        if (maximum - minimum <= 0.02f) {
            val tint = neutral
            return tint.copy(
                keyAlpha = tint.keyAlpha * containerColor.alpha,
                haloAlpha = tint.haloAlpha * containerColor.alpha,
            )
        }
        return ShadowTint(
            color = containerColor.copy(alpha = 1f),
            keyAlpha = 0.50f * style.intensity * containerColor.alpha,
            haloAlpha = 0.25f * style.intensity * containerColor.alpha,
        )
    }

    /** Single-layer inset tint; [ShadowTint.haloAlpha] is unused because inset shadows have no halo. */
    fun insetTint(containerColor: Color): ShadowTint {
        val neutralContainer = containerColor.isUnspecified ||
            maxOf(containerColor.red, containerColor.green, containerColor.blue) -
            minOf(containerColor.red, containerColor.green, containerColor.blue) <= 0.02f
        return if (neutralContainer) {
            ShadowTint(neutral.color, (if (darkTheme) 0.12f else 0.06f) * style.intensity, 0f)
        } else {
            ShadowTint(containerColor.shadowShade(0.5f).copy(alpha = 1f), 0.16f * style.intensity, 0f)
        }
    }

    /** Tint of a shadow that lands on [surfaceColor]: coloured surfaces are darkened in their own hue. */
    fun castTint(surfaceColor: Color): ShadowTint {
        val maximum = maxOf(surfaceColor.red, surfaceColor.green, surfaceColor.blue)
        val minimum = minOf(surfaceColor.red, surfaceColor.green, surfaceColor.blue)
        return if (maximum - minimum <= 0.02f) neutral else customTint(surfaceColor.shadowShade(0.5f).copy(alpha = 1f))
    }

    fun customTint(color: Color): ShadowTint = ShadowTint(
        color = color.copy(alpha = 1f),
        keyAlpha = 0.50f * style.intensity * color.alpha,
        haloAlpha = 0.25f * style.intensity * color.alpha,
    )

    val range: Float get() = style.range
    val offset: Float get() = style.offset

    /** Same theme colours with different knobs, for previews that tune the shadow locally. */
    fun withStyle(style: ElevationShadowStyle): ElevationShadowTheme = ElevationShadowTheme(style, darkTheme, accent)
}

private const val LIGHT_NEUTRAL_SHADOW_TONE = 12.0
private const val DARK_NEUTRAL_SHADOW_TONE = 2.0
private const val NEUTRAL_SHADOW_MAX_CHROMA = 12.0

private fun shadowTone(accent: Color, tone: Double): Color {
    val hct = Hct.fromInt(accent.toArgb())
    return Color(Hct.from(hct.hue, minOf(hct.chroma, NEUTRAL_SHADOW_MAX_CHROMA), tone).toInt())
}

/**
 * Deepens a colour for a shadow cast onto it by lowering its HCT tone by [depth], keeping its hue and chroma.
 * Mixing in black would also drain the chroma and turn coloured paper muddy.
 */
internal fun Color.shadowShade(depth: Float): Color {
    val hct = Hct.fromInt(toArgb())
    return Color(Hct.from(hct.hue, hct.chroma, hct.tone * (1.0 - depth)).toInt()).copy(alpha = alpha)
}

internal val LocalElevationShadow = staticCompositionLocalOf {
    ElevationShadowTheme(ElevationShadowStyle(), darkTheme = false, accent = KIRAKIRAPink)
}

/** Painters and native drawing objects shared by every layer of one shadow modifier. */
internal class ElevationShadowCache {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    val nativePath = android.graphics.Path()
    val knockoutLayerPaint = Paint()
    val rect = android.graphics.RectF()
    val radii = FloatArray(8)
    private val haloPainter = CachedDropShadowPainter()
    private val keyPainter = CachedDropShadowPainter()
    private var tintFilterColor = Color.Unspecified
    private var tintFilter: ColorFilter? = null

    fun colorFilter(color: Color): ColorFilter {
        val filter = tintFilter
        if (filter == null || tintFilterColor != color) {
            val created = ColorFilter.tint(color)
            tintFilterColor = color
            tintFilter = created
            return created
        }
        return filter
    }

    fun dropShadowPainter(
        outline: Outline,
        radiusPx: Float,
        offsetX: Float,
        offsetY: Float,
        density: Density,
        keyLayer: Boolean,
    ): DropShadowPainter {
        // Generic outlines have no structural equality; their identity is therefore the cache key.
        val key = ShadowPainterKey(outline, radiusPx, offsetX, offsetY, density.density)
        val slot = if (keyLayer) keyPainter else haloPainter
        return slot.get(key) {
            val fixedOutline = when (outline) {
                is Outline.Generic -> Outline.Generic(Path().apply { addPath(outline.path) })
                else -> outline
            }
            DropShadowPainter(
                FixedOutlineShape(fixedOutline),
                Shadow(
                    radius = with(density) { radiusPx.toDp() },
                    color = Color.White,
                    offset = DpOffset(with(density) { offsetX.toDp() }, with(density) { offsetY.toDp() }),
                ),
            )
        }
    }
}

private class CachedDropShadowPainter {
    private var key: ShadowPainterKey? = null
    private var painter: DropShadowPainter? = null

    fun get(key: ShadowPainterKey, create: () -> DropShadowPainter): DropShadowPainter {
        val cached = painter
        if (cached != null && this.key == key) return cached
        val created = create()
        this.key = key
        painter = created
        return created
    }
}

private data class ShadowPainterKey(
    val outline: Outline,
    val radiusPx: Float,
    val offsetX: Float,
    val offsetY: Float,
    val density: Float,
)

/** A fixed outline is safe to use as a shadow renderer cache key. */
private data class FixedOutlineShape(val outline: Outline) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = outline
}

private fun cssShadowRadius(blurPx: Float): Float {
    val sigma = blurPx / 2f
    return (sigma - 0.5f) / 0.57735f
}

internal fun DrawScope.drawElevationShadow(
    outline: Outline,
    elevation: Float,
    tint: ShadowTint,
    theme: ElevationShadowTheme,
    opacity: Float = 1f,
    cache: ElevationShadowCache,
    rotationDegrees: Float = 0f,
    layerScale: Float = 1f,
    outlineSize: Size = size,
    knockout: Boolean = false,
) {
    if (elevation <= 0f || opacity <= 0f || outlineSize.isEmpty()) return
    val scale = abs(layerScale).takeIf { it.isFinite() && it > 0.0001f } ?: 1f
    val keyOffsetY = 0.75f * elevation * theme.offset / scale
    val radians = Math.toRadians((-rotationDegrees).toDouble())
    val cosine = cos(radians).toFloat()
    val sine = sin(radians).toFloat()
    val keyOffsetX = -keyOffsetY.dp.toPx() * sine
    val keyOffsetYPx = keyOffsetY.dp.toPx() * cosine
    val keyBlur = (2f * elevation * theme.range / scale).dp.toPx()
    val haloBlur = (1.5f * elevation * theme.range / scale).dp.toPx()
    val keyRadius = cssShadowRadius(keyBlur)
    val haloRadius = cssShadowRadius(haloBlur)
    fun drawLayer(radius: Float, offsetX: Float, offsetY: Float, alpha: Float, keyLayer: Boolean) {
        if (radius <= 0.01f || alpha <= 0f) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            drawIntoCanvas { canvas ->
                val nativeCanvas = canvas.nativeCanvas
                // The looper replaces the colour for the shadow pass; a transparent source pass leaves no
                // filled shape behind, so the surface's own antialiased edge sits directly on the shadow.
                cache.paint.color = android.graphics.Color.TRANSPARENT
                cache.paint.setShadowLayer(
                    radius,
                    offsetX,
                    offsetY,
                    tint.color.copy(alpha = alpha.coerceIn(0f, 1f)).toArgb(),
                )
                when (outline) {
                    is Outline.Rectangle -> {
                        val rect = outline.rect
                        nativeCanvas.drawRect(rect.left, rect.top, rect.right, rect.bottom, cache.paint)
                    }

                    is Outline.Rounded -> {
                        val roundRect = outline.roundRect
                        cache.rect.set(roundRect.left, roundRect.top, roundRect.right, roundRect.bottom)
                        val topLeft = roundRect.topLeftCornerRadius
                        val topRight = roundRect.topRightCornerRadius
                        val bottomRight = roundRect.bottomRightCornerRadius
                        val bottomLeft = roundRect.bottomLeftCornerRadius
                        val simple = topLeft.x == topLeft.y &&
                            topLeft.x == topRight.x && topRight.x == topRight.y &&
                            topLeft.x == bottomRight.x && bottomRight.x == bottomRight.y &&
                            topLeft.x == bottomLeft.x && bottomLeft.x == bottomLeft.y
                        if (simple) {
                            nativeCanvas.drawRoundRect(cache.rect, topLeft.x, topLeft.y, cache.paint)
                        } else {
                            val radii = cache.radii
                            radii[0] = topLeft.x
                            radii[1] = topLeft.y
                            radii[2] = topRight.x
                            radii[3] = topRight.y
                            radii[4] = bottomRight.x
                            radii[5] = bottomRight.y
                            radii[6] = bottomLeft.x
                            radii[7] = bottomLeft.y
                            cache.nativePath.rewind()
                            cache.nativePath.addRoundRect(cache.rect, radii, android.graphics.Path.Direction.CW)
                            nativeCanvas.drawPath(cache.nativePath, cache.paint)
                        }
                    }

                    is Outline.Generic -> nativeCanvas.drawPath(outline.path.asAndroidPath(), cache.paint)
                }
            }
        } else {
            val colorFilter = cache.colorFilter(tint.color.copy(alpha = 1f))
            val painter = cache.dropShadowPainter(outline, radius, offsetX, offsetY, this, keyLayer)
            with(painter) { draw(outlineSize, alpha = alpha.coerceIn(0f, 1f), colorFilter = colorFilter) }
        }
    }

    if (!knockout) {
        drawLayer(haloRadius, 0f, 0f, tint.haloAlpha * opacity, keyLayer = false)
        drawLayer(keyRadius, keyOffsetX, keyOffsetYPx, tint.keyAlpha * opacity, keyLayer = true)
        return
    }
    // Translucent surfaces erase their interior from an isolated layer with an antialiased DstOut
    // fill. A clip path would be aliased and leave a jagged seam along curved edges.
    val extent = 1.5f * max(keyBlur, haloBlur) + abs(keyOffsetX) + abs(keyOffsetYPx) + 1f
    val bounds = outline.bounds.inflate(extent)
    drawIntoCanvas { canvas -> canvas.saveLayer(bounds, cache.knockoutLayerPaint) }
    drawLayer(haloRadius, 0f, 0f, tint.haloAlpha * opacity, keyLayer = false)
    drawLayer(keyRadius, keyOffsetX, keyOffsetYPx, tint.keyAlpha * opacity, keyLayer = true)
    drawOutline(outline, Color.Black, blendMode = BlendMode.DstOut)
    drawIntoCanvas { canvas -> canvas.restore() }
}

private data class ElevationShadowElement(
    val shape: () -> Shape,
    val opacityScale: Float,
    val opacity: () -> Float,
    val tint: (ElevationShadowTheme) -> ShadowTint,
    val bounds: (() -> Rect?)?,
    val rotation: () -> Float,
    val layerScale: () -> Float,
    val knockout: Boolean,
    val elevation: () -> Float,
) : ModifierNodeElement<ElevationShadowNode>() {
    override fun create() = ElevationShadowNode(
        shape,
        opacityScale,
        opacity,
        tint,
        bounds,
        rotation,
        layerScale,
        knockout,
        elevation,
    )

    override fun update(node: ElevationShadowNode) {
        node.shape = shape
        node.opacityScale = opacityScale
        node.opacity = opacity
        node.tint = tint
        node.bounds = bounds
        node.rotation = rotation
        node.layerScale = layerScale
        node.knockout = knockout
        node.elevation = elevation
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "elevationShadow"
    }
}

private class ElevationShadowNode(
    var shape: () -> Shape,
    var opacityScale: Float,
    var opacity: () -> Float,
    var tint: (ElevationShadowTheme) -> ShadowTint,
    var bounds: (() -> Rect?)?,
    var rotation: () -> Float,
    var layerScale: () -> Float,
    var knockout: Boolean,
    var elevation: () -> Float,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode, ObserverModifierNode {
    private val cache = ElevationShadowCache()
    private var tmpBounds: Rect? = null
    private var tmpOutline: Outline? = null
    private var tmpElevation = 0f
    private var tmpTint: ShadowTint? = null
    private var tmpOpacity = 0f
    private var tmpRotation = 0f
    private var tmpLayerScale = 1f

    override fun onObservedReadsChanged() {
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        val shadowTheme = currentValueOf(LocalElevationShadow)
        observeReads {
            val resolvedBounds = bounds?.invoke()
            val resolvedSize = resolvedBounds?.size ?: size
            tmpBounds = resolvedBounds
            if (!resolvedSize.isEmpty()) {
                tmpOutline = shape().createOutline(resolvedSize, layoutDirection, this)
                tmpElevation = elevation()
                tmpTint = tint(shadowTheme)
                tmpOpacity = opacity() * opacityScale
                tmpRotation = rotation()
                tmpLayerScale = layerScale()
            } else {
                tmpOutline = null
            }
        }
        val shadowBounds = tmpBounds
        val outline = tmpOutline
        val shadowTint = tmpTint
        tmpBounds = null
        tmpOutline = null
        tmpTint = null
        if (outline != null && shadowTint != null) {
            val shadowSize = shadowBounds?.size ?: size
            val drawShadow: DrawScope.() -> Unit = {
                drawElevationShadow(
                    outline = outline,
                    elevation = tmpElevation,
                    tint = shadowTint,
                    theme = shadowTheme,
                    opacity = tmpOpacity,
                    cache = cache,
                    rotationDegrees = tmpRotation,
                    layerScale = tmpLayerScale,
                    outlineSize = shadowSize,
                    knockout = knockout,
                )
            }
            val origin = shadowBounds?.topLeft
            if (origin == null) {
                this.drawShadow()
            } else {
                translate(origin.x, origin.y) { this@translate.drawShadow() }
            }
        }
        drawContent()
    }
}

internal fun Modifier.elevationShadow(
    shape: Shape,
    elevation: Dp,
    opacity: Float = 1f,
    knockout: Boolean = false,
): Modifier = elevationShadow(
    shape = shape,
    opacity = { opacity },
    knockout = knockout,
    elevation = { elevation.value },
)

internal fun Modifier.elevationShadow(
    shape: Shape,
    opacity: () -> Float = { 1f },
    color: Color = Color.Unspecified,
    rotation: () -> Float = { 0f },
    layerScale: () -> Float = { 1f },
    knockout: Boolean = false,
    elevation: () -> Float,
): Modifier = elevationShadow(
    shape = { shape },
    opacity = opacity,
    color = color,
    rotation = rotation,
    layerScale = layerScale,
    knockout = knockout,
    elevation = elevation,
)

internal fun Modifier.elevationShadow(
    shape: () -> Shape,
    opacity: () -> Float = { 1f },
    color: Color = Color.Unspecified,
    rotation: () -> Float = { 0f },
    layerScale: () -> Float = { 1f },
    knockout: Boolean = false,
    elevation: () -> Float,
): Modifier = then(
    ElevationShadowElement(
        shape = shape,
        opacityScale = 1f,
        opacity = opacity,
        tint = { theme -> if (color.isSpecified) theme.customTint(color) else theme.neutral },
        bounds = null,
        rotation = rotation,
        layerScale = layerScale,
        knockout = knockout,
        elevation = elevation,
    ),
)

/** Static Material Design 2 height for large colored cards; interactive cards keep their own elevation. */
internal val CardColorShadowElevation = 2.dp

internal fun Modifier.cardColorShadow(
    shape: Shape,
    containerColor: Color,
    elevation: Dp = CardColorShadowElevation,
    opacityScale: Float = 0.5f,
): Modifier = materialColorShadow(shape, containerColor, opacityScale) { elevation.value }

@Composable
internal fun Modifier.interactiveCardShadow(
    shape: Shape,
    containerColor: Color,
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    opacityScale: Float = 1f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val elevation by animateFloatAsState(
        targetValue = when {
            !enabled -> CardColorShadowElevation.value
            pressed -> 8f
            hovered || focused -> 4f
            else -> CardColorShadowElevation.value
        },
        animationSpec = tween(durationMillis = if (enabled && pressed) 120 else 180),
        label = "interactiveCardShadowElevation",
    )
    return materialColorShadow(shape, containerColor, opacityScale) { elevation }
}

internal fun Modifier.materialColorShadow(
    shape: Shape,
    containerColor: Color,
    opacityScale: Float = 1f,
    opacity: () -> Float = { 1f },
    tint: (ElevationShadowTheme) -> ShadowTint = { it.tint(containerColor) },
    bounds: (() -> Rect?)? = null,
    knockout: Boolean = false,
    elevation: () -> Float,
): Modifier = then(
    ElevationShadowElement(
        shape = { shape },
        opacityScale = opacityScale,
        opacity = opacity,
        tint = tint,
        bounds = bounds,
        rotation = { 0f },
        layerScale = { 1f },
        knockout = knockout,
        elevation = elevation,
    ),
)

/** Default depth of inset shadows on input wells, segmented tracks and other recessed containers. */
internal val InsetShadowDepth = 4.dp

/**
 * Inset shadow for recessed surfaces, sharing the drop shadows' colour rules and global knobs.
 *
 * The shadow falls onto the container itself, so it must be darker than that container: neutral
 * containers take the theme's neutral shadow, coloured ones their own colour deepened with
 * [shadowShade]. Depth `d` gives a single layer offset `d·offset` down with a `1.25·d·range` blur,
 * matching the previous 4dp text-field shadow at the defaults.
 */
@Composable
internal fun Modifier.insetShadow(
    shape: Shape,
    containerColor: Color = Color.Unspecified,
    depth: Dp = InsetShadowDepth,
    opacity: () -> Float = { 1f },
): Modifier {
    val theme = LocalElevationShadow.current
    val tint = theme.insetTint(containerColor)
    return innerShadow(shape) {
        val depthPx = depth.toPx()
        radius = cssShadowRadius(INSET_SHADOW_BLUR * depthPx * theme.range).coerceAtLeast(0f)
        offset = Offset(0f, depthPx * theme.offset)
        color = tint.color
        alpha = (tint.keyAlpha * opacity()).coerceIn(0f, 1f)
    }
}

private const val INSET_SHADOW_BLUR = 1.25f

internal val BarShadowElevation = 4.dp

internal fun Modifier.barSurfaceLayer(
    shape: Shape = RectangleShape,
    alpha: Float = 1f,
    shadowElevation: Dp = BarShadowElevation,
): Modifier = elevationShadow(shape, shadowElevation, opacity = alpha, knockout = alpha < 1f).graphicsLayer {
    this.shape = shape
    this.alpha = alpha
    clip = true
}
