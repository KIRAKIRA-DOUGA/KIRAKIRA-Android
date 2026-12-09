package moe.kirakira.ui.components.selection

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.launch

/**
 * Two-state checkbox drawn in the Material Components (MD2) style: the box fills inwards, then a
 * rounded checkmark is written from its left end. Motion follows `MaterialTheme.motionScheme`.
 * The official `Checkbox` underneath stays transparent and keeps layout, touch target, ripple,
 * focus ring and semantics; the selected box casts the same shadow as `ShadowRadioButton`.
 */
@Composable
internal fun ClassicCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: CheckboxColors = CheckboxDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    // 0 is the open outline, 1 the filled box.
    val fill = remember { Animatable(if (checked) 1f else 0f) }
    // How much of the checkmark is written, and how far it has shrunk into the box center.
    val write = remember { Animatable(if (checked) 1f else 0f) }
    val collapse = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val motion = MaterialTheme.motionScheme
    val fillSpec = motion.defaultEffectsSpec<Float>()
    val collapseSpec = motion.fastEffectsSpec<Float>()
    // Small components take the fast spatial spring.
    val writeSpec = motion.fastSpatialSpec<Float>()
    LaunchedEffect(checked) {
        val atRest = if (checked) fill.value == 1f && write.value == 1f && collapse.value == 0f else fill.value == 0f && write.value == 0f
        if (!atRest) {
            launch { scale.animatePop(writeSpec) }
        }
        if (checked) {
            // An interrupted uncheck grows the remaining mark back instead of rewriting it.
            launch { collapse.animateTo(0f, fillSpec) }
            launch { fill.animateTo(1f, fillSpec) }
            // The mark starts at the left edge, clear of the hole still closing in the center.
            fill.awaitNear(1f, WriteLead)
            write.animateTo(1f, writeSpec)
        } else {
            if (write.value > 0f) {
                launch { collapse.animateTo(1f, collapseSpec) }
                collapse.awaitNear(1f, HollowLead)
            }
            fill.animateTo(0f, fillSpec)
            write.snapTo(0f)
            collapse.snapTo(0f)
        }
    }
    // MDC tints the drawable through a state list, so the color switches at once.
    val color = when {
        enabled && checked -> colors.checkedBoxColor
        enabled -> colors.uncheckedBorderColor
        checked -> colors.disabledCheckedBoxColor
        else -> colors.disabledUncheckedBorderColor
    }
    // The shadow fades with the fill, including while an uncheck is still collapsing the mark.
    val filled by remember { derivedStateOf { fill.value > 0f } }
    val box = remember { Path() }
    val check = remember { Path() }
    Box(modifier, propagateMinConstraints = true) {
        if (enabled && filled) {
            // The checkmark is cut out of the box, so the shadow stays outside it.
            SelectionShadow(
                size = BoxSize,
                shape = BoxShape,
                color = color,
                enabled = enabled,
                interactionSource = source,
                scale = { scale.value },
                opacity = { fill.value.coerceIn(0f, 1f) },
            )
        }
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = Color.Transparent,
                uncheckedColor = Color.Transparent,
                checkmarkColor = Color.Transparent,
                disabledCheckedColor = Color.Transparent,
                disabledUncheckedColor = Color.Transparent,
                disabledIndeterminateColor = Color.Transparent,
            ),
            interactionSource = source,
        )
        // The checkmark is cleared out of the box, so it needs its own layer.
        Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            box.rewind()
            box.fillType = PathFillType.EvenOdd
            box.addRoundRect(OuterBox)
            val progress = fill.value.coerceIn(0f, 1f)
            if (progress < 1f) box.addMorph(HoleSquare, HolePoint, progress)
            check.rewind()
            check.addCheckStroke(write.value, collapse.value.coerceIn(0f, 1f))
            val factor = scale.value * density
            withTransform({
                translate(center.x, center.y)
                scale(factor, factor, Offset.Zero)
            }) {
                drawPath(box, color)
                if (!check.isEmpty) drawPath(check, Color.Black, style = CheckStroke, blendMode = BlendMode.Clear)
            }
        }
    }
}

/**
 * Writes the checkmark in stroke order, down the short arm from the left and then up the long arm,
 * after shrinking both arms towards the box center by [collapse]. A [written] overshoot past 1
 * extends the long arm along its direction.
 */
private fun Path.addCheckStroke(written: Float, collapse: Float) {
    if (written <= 0f) return
    val start = lerp(CheckStart, CollapsedStart, collapse)
    val vertex = lerp(CheckVertex, Offset.Zero, collapse)
    val end = lerp(CheckEnd, CollapsedEnd, collapse)
    val shortArm = (vertex - start).getDistance()
    val longArm = (end - vertex).getDistance()
    val drawn = written * (shortArm + longArm)
    moveTo(start.x, start.y)
    if (drawn <= shortArm) {
        lineTo(lerp(start, vertex, drawn / shortArm))
    } else {
        lineTo(vertex)
        lineTo(lerp(vertex, end, (drawn - shortArm) / longArm))
    }
}

private fun Path.lineTo(point: Offset) = lineTo(point.x, point.y)

/** A closed contour of relative cubic segments; straight edges use control points on their ends. */
private class MorphContour(val startX: Float, val startY: Float, val segments: FloatArray)

private fun Path.addMorph(from: MorphContour, to: MorphContour, fraction: Float) {
    moveTo(lerp(from.startX, to.startX, fraction), lerp(from.startY, to.startY, fraction))
    val a = from.segments
    val b = to.segments
    for (i in a.indices step 6) {
        relativeCubicTo(
            lerp(a[i], b[i], fraction),
            lerp(a[i + 1], b[i + 1], fraction),
            lerp(a[i + 2], b[i + 2], fraction),
            lerp(a[i + 3], b[i + 3], fraction),
            lerp(a[i + 4], b[i + 4], fraction),
            lerp(a[i + 5], b[i + 5], fraction),
        )
    }
    close()
}

private fun lines(vararg deltas: Float): FloatArray = FloatArray(deltas.size * 3).also {
    for (i in deltas.indices step 2) {
        val offset = i * 3
        it[offset + 2] = deltas[i]
        it[offset + 3] = deltas[i + 1]
        it[offset + 4] = deltas[i]
        it[offset + 5] = deltas[i + 1]
    }
}

// Path units are dp: the AppCompat vector maps 48 viewport units to 32dp and scales its paths by 1.5.
private val OuterBox = RoundRect(-9f, -9f, 9f, 9f, CornerRadius(2f))

private val HoleSquare = MorphContour(
    -7f, -7f,
    lines(14f, 0f, 0f, 0f, 0f, 14f, 0f, 0f, -14f, 0f, 0f, 0f, 0f, -14f, 0f, 0f),
)

private fun holeDot(radius: Float): MorphContour {
    val k = 0.5522848f * radius
    val j = radius - k
    return MorphContour(
        0f, -radius,
        floatArrayOf(
            0f, 0f, 0f, 0f, 0f, 0f, k, 0f, radius, j, radius, radius,
            0f, 0f, 0f, 0f, 0f, 0f, 0f, k, -j, radius, -radius, radius,
            0f, 0f, 0f, 0f, 0f, 0f, -k, 0f, -radius, -j, -radius, -radius,
            0f, 0f, 0f, 0f, 0f, 0f, 0f, -k, j, -radius, radius, -radius,
        ),
    )
}

private val HolePoint = holeDot(0f)

// Centerline of AppCompat's 2dp-wide checkmark, with each end pulled in by the round cap radius
// so the rounded mark keeps the original extent.
private val CheckStart = Offset(-5.585907f, 0f)
private val CheckVertex = Offset(-2f, 3.585907f)
private val CheckEnd = Offset(5.585907f, -4f)

// Keeps a sliver of each arm so the collapsed stroke still renders its round caps.
private val CollapsedStart = Offset(-0.01f, -0.01f)
private val CollapsedEnd = Offset(0.01f, -0.01f)
private val CheckStroke = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)

private val BoxSize = 18.dp
private val BoxShape = RoundedCornerShape(2.dp)

// How far from done the fill and the collapse may be when the next stage starts over them.
private const val WriteLead = 0.3f
private const val HollowLead = 0.1f
