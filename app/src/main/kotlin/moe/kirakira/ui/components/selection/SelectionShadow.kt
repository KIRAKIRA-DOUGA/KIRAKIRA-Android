package moe.kirakira.ui.components.selection

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import moe.kirakira.ui.theme.materialColorShadow

/** Radio buttons and checkboxes cast half the button shadow strength. */
internal const val SelectionShadowOpacityScale = 0.5f

/** Interaction height shared by the selected state of radio buttons and checkboxes. */
@Composable
internal fun rememberSelectionShadowElevation(enabled: Boolean, interactionSource: InteractionSource): State<Float> {
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    return animateFloatAsState(
        targetValue = when {
            !enabled -> 0f
            pressed -> 4f
            hovered || focused -> 2f
            else -> 1f
        },
        animationSpec = tween(durationMillis = if (enabled && pressed) 120 else 180),
        label = "selectionShadowElevation",
    )
}

/**
 * Shadow layer beneath a selection control's drawn mark: centered at [size], scaled with the mark,
 * kept outside [shape] and faded by [opacity]. Callers place it first in the control's [Box].
 */
@Composable
internal fun BoxScope.SelectionShadow(
    size: Dp,
    shape: Shape,
    color: Color,
    enabled: Boolean,
    interactionSource: InteractionSource,
    scale: () -> Float,
    opacity: () -> Float,
) {
    val elevation by rememberSelectionShadowElevation(enabled, interactionSource)
    Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
        Spacer(
            Modifier.size(size)
                .graphicsLayer {
                    scaleX = scale()
                    scaleY = scale()
                }
                .materialColorShadow(
                    shape,
                    color,
                    opacityScale = SelectionShadowOpacityScale,
                    opacity = opacity,
                    // Hollow rings and the checkbox cut-out must not show the shadow beneath them.
                    knockout = true,
                ) {
                    elevation
                },
        )
    }
}
