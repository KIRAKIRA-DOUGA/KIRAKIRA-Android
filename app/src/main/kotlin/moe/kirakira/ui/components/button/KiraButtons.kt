package moe.kirakira.ui.components.button

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MinimumInteractiveLeftAlignmentLine
import androidx.compose.material3.MinimumInteractiveTopAlignmentLine
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import moe.kirakira.ui.theme.ElevationShadowTheme
import moe.kirakira.ui.theme.ShadowTint
import moe.kirakira.ui.theme.materialColorShadow

// At 8dp the key layer extends about 14dp (converted blur radius) + 6dp (offset) below the button.
internal val ButtonShadowBottomPadding = 20.dp

/**
 * Destructive actions use the theme's error colors. [colors] applies to ordinary buttons.
 * [previewEnabledAppearance] keeps the enabled styling on a visible preview of the action.
 */
@Composable
internal fun KiraButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    shapes: ButtonShapes = pressToRoundButtonShapes(),
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    previewEnabledAppearance: Boolean = false,
    loading: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val interactive = enabled && !loading
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val outline = rememberButtonShadowShape(shapes.shape, shapes.pressedShape, interactive, source)
    val resolvedColors = if (destructive) DestructiveActionDefaults.buttonColors() else colors
    val showEnabledAppearance = enabled || loading || previewEnabledAppearance
    var visualSize by remember { mutableStateOf(Size.Zero) }
    ButtonLoadingIndicator(loading, outline, resolvedColors.contentColor, modifier) { buttonModifier ->
        Button(
            onClick = { if (interactive) onClick() },
            modifier = buttonModifier
                .then(
                    if (destructive) Modifier.observeButtonMeasurement { placeable ->
                        val horizontalInset = placeable[MinimumInteractiveLeftAlignmentLine].coerceAtLeast(0)
                        val verticalInset = placeable[MinimumInteractiveTopAlignmentLine].coerceAtLeast(0)
                        visualSize = Size(
                            (placeable.width - 2 * horizontalInset).toFloat(),
                            (placeable.height - 2 * verticalInset).toFloat(),
                        )
                    } else Modifier,
                )
                .buttonShadow(
                    outline, resolvedColors.containerColor, interactive, source,
                    showShadow = showEnabledAppearance,
                ),
            enabled = interactive,
            shape = outline,
            colors = resolvedColors.withEnabledAppearance(!interactive && showEnabledAppearance),
            elevation = null,
            border = border,
            contentPadding = contentPadding,
            interactionSource = source,
        ) {
            if (destructive && showEnabledAppearance) {
                DestructiveButtonContent(
                    visualSize = { visualSize },
                    contentPadding = contentPadding,
                    interactionSource = source,
                    color = resolvedColors.contentColor,
                    showDecoration = !loading,
                    content = content,
                )
            } else {
                content()
            }
        }
    }
}

@Composable
internal fun KiraFilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shapes: ButtonShapes = pressToRoundButtonShapes(),
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    loading: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val interactive = enabled && !loading
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val outline = rememberButtonShadowShape(shapes.shape, shapes.pressedShape, interactive, source)
    ButtonLoadingIndicator(loading, outline, colors.contentColor, modifier) { buttonModifier ->
        FilledTonalButton(
            onClick = { if (interactive) onClick() },
            modifier = buttonModifier.buttonShadow(
                outline, colors.containerColor, interactive, source,
                showShadow = enabled || loading,
            ),
            enabled = interactive,
            shape = outline,
            colors = colors.withEnabledAppearance(loading),
            elevation = null,
            border = border,
            contentPadding = contentPadding,
            interactionSource = source,
            content = content,
        )
    }
}

@Composable
internal fun KiraFilledIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shapes: IconButtonShapes = IconButtonShapes(CircleShape),
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(),
    interactionSource: MutableInteractionSource? = null,
    loading: Boolean = false,
    content: @Composable () -> Unit,
) {
    val interactive = enabled && !loading
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val outline = rememberButtonShadowShape(shapes.shape, shapes.pressedShape, interactive, source)
    FilledIconButton(
        onClick = { if (interactive) onClick() },
        modifier = modifier
            .buttonLoadingSemantics(loading)
            .buttonShadow(
                outline, colors.containerColor, interactive, source,
                showShadow = enabled || loading,
            ),
        enabled = interactive,
        shape = outline,
        colors = colors.withEnabledAppearance(loading),
        interactionSource = source,
    ) {
        CircularButtonContent(loading, content = content)
    }
}

@Composable
internal fun KiraFilledTonalIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shapes: IconButtonShapes = IconButtonShapes(CircleShape),
    colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val outline = rememberButtonShadowShape(shapes.shape, shapes.pressedShape, enabled, source)
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier.buttonShadow(outline, colors.containerColor, enabled, source),
        enabled = enabled,
        shape = outline,
        colors = colors,
        interactionSource = source,
        content = content,
    )
}

@Composable
internal fun KiraFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = contentColorFor(containerColor),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    FloatingActionButton(
        onClick = { if (enabled) onClick() },
        modifier = modifier
            .semantics { if (!enabled) disabled() }
            .buttonShadow(shape, containerColor, enabled, source, floating = true),
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
        interactionSource = source,
        content = content,
    )
}

@Composable
internal fun KiraTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shapes: ButtonShapes = pressToRoundButtonShapes(),
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    loading: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val interactive = enabled && !loading
    ButtonLoadingIndicator(
        loading = loading,
        shape = shapes.shape,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    ) { buttonModifier ->
        TextButton(
            onClick = { if (interactive) onClick() },
            shapes = shapes,
            modifier = buttonModifier,
            enabled = interactive,
            colors = colors.withEnabledAppearance(loading),
            contentPadding = contentPadding,
            content = content,
        )
    }
}

@Composable
internal fun KiraIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    indicatorColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    content: @Composable () -> Unit,
) {
    val interactive = enabled && !loading
    IconButton(
        onClick = { if (interactive) onClick() },
        modifier = modifier.buttonLoadingSemantics(loading),
        enabled = interactive,
        colors = IconButtonDefaults.iconButtonColors().withEnabledAppearance(loading),
    ) {
        CircularButtonContent(loading, indicatorColor, content)
    }
}

@Composable
private fun rememberButtonShadowShape(
    defaultShape: Shape,
    pressedShape: Shape,
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
): Shape {
    if (defaultShape == pressedShape) return defaultShape
    val pressed by interactionSource.collectIsPressedAsState()
    return rememberMorphingButtonShape(
        targetShape = if (enabled && pressed) pressedShape else defaultShape,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
}

@Composable
internal fun Modifier.buttonShadow(
    shape: Shape,
    containerColor: Color,
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    floating: Boolean = false,
    opacity: () -> Float = { 1f },
    tint: (ElevationShadowTheme) -> ShadowTint = { it.tint(containerColor) },
    showShadow: Boolean = enabled,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    var visualInset by remember { mutableStateOf(IntOffset.Zero) }
    val shadowShape = remember(shape, visualInset) { ButtonShadowOutline(shape, visualInset) }
    val elevation by rememberButtonShadowElevation(enabled, pressed, hovered || focused, floating)
    if (!showShadow) return this
    return observeButtonMeasurement { placeable ->
        visualInset = IntOffset(
            placeable[MinimumInteractiveLeftAlignmentLine].coerceAtLeast(0),
            placeable[MinimumInteractiveTopAlignmentLine].coerceAtLeast(0),
        )
    }.materialColorShadow(shadowShape, containerColor, opacity = opacity, tint = tint) { elevation }
}

@Composable
internal fun rememberButtonShadowElevation(
    enabled: Boolean,
    pressed: Boolean,
    hoveredOrFocused: Boolean,
    floating: Boolean = false,
): State<Float> = animateFloatAsState(
    targetValue = when {
        // Disabled buttons retain resting geometry for immediate restoration.
        !enabled -> if (floating) 6f else 2f
        pressed -> if (floating) 12f else 8f
        hoveredOrFocused -> if (floating) 8f else 4f
        else -> if (floating) 6f else 2f
    },
    animationSpec = tween(durationMillis = if (enabled && pressed) 120 else 180),
    label = "buttonShadowElevation",
)

private class ButtonShadowOutline(
    private val shape: Shape,
    private val inset: IntOffset,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (inset == IntOffset.Zero) return shape.createOutline(size, layoutDirection, density)
        val visualSize = Size(
            (size.width - inset.x * 2f).coerceAtLeast(0f),
            (size.height - inset.y * 2f).coerceAtLeast(0f),
        )
        val path = Path().apply {
            addOutline(shape.createOutline(visualSize, layoutDirection, density))
            translate(Offset(inset.x.toFloat(), inset.y.toFloat()))
        }
        return Outline.Generic(path)
    }
}

/** Intrinsic queries delegate without publishing synthetic measurements to the decoration. */
internal fun Modifier.observeButtonMeasurement(onMeasured: (Placeable) -> Unit): Modifier = then(
    object : LayoutModifier {
        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val placeable = measurable.measure(constraints)
            onMeasured(placeable)
            return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }

        override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
            measurable.minIntrinsicWidth(height)

        override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
            measurable.maxIntrinsicWidth(height)

        override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
            measurable.minIntrinsicHeight(width)

        override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
            measurable.maxIntrinsicHeight(width)
    },
)
