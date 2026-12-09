package moe.kirakira.ui.components.selection

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Radio button drawn in the Material Components (MD2) style of AppCompat's
 * `abc_btn_radio_material_anim`: selecting fills the ring into a disc and lets the dot settle out
 * of it; deselecting swells the dot into the ring and hollows the disc from its center. Motion
 * follows `MaterialTheme.motionScheme`. The official `RadioButton` underneath stays transparent
 * and keeps layout, touch target, ripple, focus ring and semantics.
 */
@Composable
internal fun ShadowRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: RadioButtonColors = RadioButtonDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    // 0 is the 2dp ring, 1 the ring filled into a disc.
    val fill = remember { Animatable(0f) }
    // Dot radius relative to its 5dp resting radius.
    val dot = remember { Animatable(if (selected) 1f else 0f) }
    val scale = remember { Animatable(1f) }
    val motion = MaterialTheme.motionScheme
    val fastEffects = motion.fastEffectsSpec<Float>()
    val defaultEffects = motion.defaultEffectsSpec<Float>()
    // Small components take the fast spatial spring.
    val spatial = motion.fastSpatialSpec<Float>()
    LaunchedEffect(selected) {
        if (fill.value == 0f && scale.value == 1f && dot.value == if (selected) 1f else 0f) return@LaunchedEffect
        launch { scale.animatePop(spatial) }
        // The swap under the solid disc is invisible.
        if (selected) {
            launch { fill.animateTo(1f, fastEffects) }
            fill.awaitNear(1f, SwapTolerance)
        } else if (dot.value > 0f) {
            launch { dot.animateTo(DotSwell, fastEffects) }
            dot.awaitNear(DotSwell, SwapTolerance)
        }
        if (selected) {
            dot.snapTo(DotOvershoot)
            launch { dot.animateTo(1f, spatial) }
        } else if (dot.value > 0f) {
            fill.snapTo(1f)
            dot.snapTo(0f)
        }
        fill.animateTo(0f, defaultEffects)
    }
    // MDC tints the drawable through a state list, so the color switches at once.
    val color = when {
        enabled && selected -> colors.selectedColor
        enabled -> colors.unselectedColor
        selected -> colors.disabledSelectedColor
        else -> colors.disabledUnselectedColor
    }
    val shadowOpacity = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = defaultEffects,
        label = "radioButtonShadowOpacity",
    )
    val shadowVisible by remember { derivedStateOf { shadowOpacity.value > 0f } }
    Box(modifier = modifier, propagateMinConstraints = true) {
        if (enabled && shadowVisible) {
            // The ring is hollow, so the shadow stays outside it.
            SelectionShadow(
                size = RingSize,
                shape = CircleShape,
                color = color,
                enabled = enabled,
                interactionSource = source,
                scale = { scale.value },
                opacity = { shadowOpacity.value },
            )
        }
        RadioButton(
            selected = selected,
            onClick = onClick,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(
                selectedColor = Color.Transparent,
                unselectedColor = Color.Transparent,
                disabledSelectedColor = Color.Transparent,
                disabledUnselectedColor = Color.Transparent,
            ),
            interactionSource = source,
        )
        Canvas(Modifier.matchParentSize()) {
            val outer = RingSize.toPx() / 2 * scale.value
            val inner = (outer - RingStroke.toPx() * scale.value) * (1f - fill.value.coerceIn(0f, 1f))
            drawCircle(color, radius = (outer + inner) / 2, style = Stroke(outer - inner))
            // The dot pops with the ring, so the whole mark moves as one piece.
            val dotRadius = (DotRadius.toPx() * dot.value * scale.value).coerceAtMost(outer)
            if (dotRadius > 0f) drawCircle(color, radius = dotRadius)
        }
    }
}

// AppCompat btn_radio_*_mtrl geometry; the 20dp ring matches Material 3 RadioButtonTokens.IconSize.
private val RingSize = 20.dp
private val RingStroke = 2.dp
private val DotRadius = 5.dp
// The swollen dot reaches the ring's inner edge.
private const val DotSwell = 1.6f
private const val DotOvershoot = 1.5f

// The disc is solid to the eye this close to its target, so the swap need not wait for the spring's tail.
private const val SwapTolerance = 0.03f
