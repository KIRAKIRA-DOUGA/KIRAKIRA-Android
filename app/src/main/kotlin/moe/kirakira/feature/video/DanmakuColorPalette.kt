@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package moe.kirakira.feature.video

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import moe.kirakira.R
import moe.kirakira.core.color.formatRgbHex

private val danmakuColors =
    listOf(0xFFFFFF, 0xFF3225, 0xF06E8E, 0xFFA800, 0xFBFF34, 0x2CE73F, 0x39C5BB, 0x24C1F2, 0xDC1FED)
private val danmakuColorRows = (danmakuColors + listOf<Int?>(null)).chunked(5)

private val SwatchSize = 36.dp
private val RingGap = 4.dp
private val RingWidth = 2.dp

// A quarter turn while rounding off: the square twists into the circle and lands upright on return.
private const val SelectedRotation = 90f

// The burst is a one-shot ripple on a timeline rather than a spring: it decelerates outward like
// the Material emphasized-decelerate curve while its opacity eases in and out separately.
private const val BurstDurationMillis = 700
private const val BurstSpread = 0.36f
private const val BurstPeakAlpha = 0.55f
private val BurstSpreadEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// Centerline of the Cerasus `check` icon: its filled outline is this polyline stroked 2 units wide
// with round caps, so drawing the stroke progressively reproduces the icon once fully written.
private const val CheckViewport = 24f
private const val CheckStrokeWidth = 2f
private const val CheckWriteDurationMillis = 380
private const val CheckWriteDelayMillis = 60
private val CheckWriteEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
private val checkStroke = Path().apply {
    moveTo(4.83f, 13.41f)
    lineTo(9f, 17.58f)
    lineTo(19.59f, 7f)
}

private val squareToCircle by lazy { Morph(MaterialShapes.Square, MaterialShapes.Circle) }

@Composable
internal fun DanmakuColorPalette(
    color: Int,
    onColor: (Int) -> Unit,
    onCustomColor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        danmakuColorRows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { rgb ->
                    if (rgb != null) {
                        DanmakuColorOption(
                            checked = color == rgb,
                            onClick = { onColor(rgb) },
                            description = stringResource(
                                R.string.danmaku_style_color_value,
                                formatRgbHex(rgb),
                            ),
                            color = Color(0xFF000000.toInt() or rgb),
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        val checked = color !in danmakuColors
                        DanmakuColorOption(
                            checked = checked,
                            onClick = onCustomColor,
                            description = stringResource(R.string.danmaku_style_custom),
                            color = if (checked) {
                                Color(0xFF000000.toInt() or color)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.weight(1f),
                            uncheckedContent = {
                                Icon(
                                    painterResource(R.drawable.ic_icon_palette),
                                    contentDescription = null,
                                    modifier = Modifier.size(IconButtonDefaults.extraSmallIconSize),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DanmakuColorOption(
    checked: Boolean,
    onClick: () -> Unit,
    description: String,
    color: Color,
    modifier: Modifier = Modifier,
    uncheckedContent: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val motion = MaterialTheme.motionScheme
    val outline = animateFloatAsState(
        targetValue = if (pressed || checked) 1f else 0f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "swatchOutline",
    )
    val transition = updateTransition(checked, label = "danmakuColorSelection")
    val rotation = transition.animateFloat(
        transitionSpec = { motion.slowSpatialSpec() },
        label = "swatchRotation",
    ) { selected -> if (selected) SelectedRotation else 0f }
    val indicatorAlpha = transition.animateFloat(
        transitionSpec = { motion.fastEffectsSpec() },
        label = "selectionIndicatorAlpha",
    ) { selected -> if (selected) 1f else 0f }
    // Selecting writes the check stroke after the swatch starts rounding; deselecting erases it quickly.
    val checkWrite = transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(CheckWriteDurationMillis, CheckWriteDelayMillis, CheckWriteEasing)
            } else {
                motion.fastEffectsSpec()
            }
        },
        label = "checkWrite",
    ) { selected -> if (selected) 1f else 0f }
    val ringScale = transition.animateFloat(
        transitionSpec = { motion.defaultSpatialSpec() },
        label = "selectionRingScale",
    ) { selected -> if (selected) 1f else 0.82f }
    // A linear timeline the draw phase reshapes; deselection snaps it back without drawing.
    val burst = transition.animateFloat(
        transitionSpec = { if (targetState) tween(BurstDurationMillis, easing = LinearEasing) else snap() },
        label = "selectionBurst",
    ) { selected -> if (selected) 1f else 0f }
    val swatchColor = animateColorAsState(color, motion.defaultEffectsSpec(), label = "swatchColor")
    val accent = MaterialTheme.colorScheme.primary
    val edgeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val checkColor = if (color.luminance() > 0.45f) Color.Black else Color.White
    val paths = remember { SwatchPaths() }

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .selectable(
                selected = checked,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .drawWithContent {
                val swatchPx = SwatchSize.toPx()
                val degrees = rotation.value
                val swatch = paths.outline(outline.value, swatchPx, degrees, center, paths.swatch)

                // Ring and burst wear the swatch's own color; near-white swatches fall back to the accent.
                val ringColor = swatchColor.value.takeIf { it.luminance() < 0.8f } ?: accent
                val ringAlpha = indicatorAlpha.value.coerceIn(0f, 1f)
                val ringPx = swatchPx + (RingGap + RingWidth).toPx() * 2
                if (ringAlpha > 0f) {
                    drawPath(
                        path = paths.outline(outline.value, ringPx * ringScale.value, degrees, center, paths.ring),
                        color = ringColor.copy(alpha = ringAlpha),
                        style = Stroke(width = RingWidth.toPx()),
                    )
                }
                val wave = burst.value
                if (checked && wave > 0f && wave < 1f) {
                    val spread = BurstSpreadEasing.transform(wave)
                    val burstAlpha = BurstPeakAlpha * smoothStep(0f, 0.12f, wave) * (1f - smoothStep(0.2f, 1f, wave))
                    drawPath(
                        path = paths.outline(
                            outline.value,
                            ringPx * ringScale.value * (1f + BurstSpread * spread),
                            degrees,
                            center,
                            paths.ring,
                        ),
                        color = ringColor,
                        alpha = burstAlpha,
                        style = Stroke(width = RingWidth.toPx() * (1f - 0.6f * spread)),
                    )
                }

                drawPath(swatch, swatchColor.value)
                clipPath(swatch) { this@drawWithContent.drawContent() }
                drawPath(swatch, edgeColor, style = Stroke(width = 1.dp.toPx()))
            }
            .indication(interactionSource, ripple(color = checkColor)),
        contentAlignment = Alignment.Center,
    ) {
        if (uncheckedContent != null) {
            Box(
                Modifier.graphicsLayer {
                    alpha = 1f - indicatorAlpha.value.coerceIn(0f, 1f)
                    rotationZ = -rotation.value
                    scaleX = 1f - 0.4f * indicatorAlpha.value.coerceIn(0f, 1f)
                    scaleY = scaleX
                },
            ) {
                uncheckedContent()
            }
        }
        Spacer(
            Modifier
                .size(IconButtonDefaults.extraSmallIconSize)
                .drawBehind {
                    val written = checkWrite.value.coerceIn(0f, 1f)
                    if (written > 0f) {
                        paths.check(written)
                        scale(size.minDimension / CheckViewport, pivot = Offset.Zero) {
                            drawPath(
                                path = paths.checkSegment,
                                color = checkColor,
                                style = Stroke(width = CheckStrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }
                },
        )
    }
}

/** Reused per-swatch buffers so drawing a frame of the morph does not allocate. */
private class SwatchPaths {
    val swatch = Path()
    val ring = Path()
    val checkSegment = Path()
    private val matrix = Matrix()
    private val checkMeasure = PathMeasure().apply { setPath(checkStroke, forceClosed = false) }

    /** Writes the first [fraction] of the check stroke into [checkSegment], in its 24-unit viewport. */
    fun check(fraction: Float) {
        checkSegment.rewind()
        checkMeasure.getSegment(0f, checkMeasure.length * fraction, checkSegment, startWithMoveTo = true)
    }

    /** Writes the square → circle outline at [progress], sized and spun about [center]. */
    fun outline(progress: Float, sizePx: Float, degrees: Float, center: Offset, into: Path): Path {
        squareToCircle.toPath(progress.coerceIn(0f, 1f), into)
        // MaterialShapes are normalized to the unit square; recenter so scale and spin share the origin.
        into.translate(Offset(-0.5f, -0.5f))
        matrix.reset()
        matrix.rotateZ(degrees)
        matrix.scale(sizePx, sizePx)
        into.transform(matrix)
        into.translate(center)
        return into
    }
}
