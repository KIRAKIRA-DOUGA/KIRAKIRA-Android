package moe.kirakira.ui.components.selection

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import moe.kirakira.ui.theme.LocalElevationShadow
import moe.kirakira.ui.theme.insetShadow
import moe.kirakira.ui.theme.lerp
import moe.kirakira.ui.theme.materialColorShadow
import kotlin.math.roundToInt

/**
 * Material 3 switch whose thumb also follows the finger. It keeps the official track, thumb sizes,
 * colors, ripple and semantics; a horizontal drag moves the thumb and, on release, settles on the
 * nearer side or the fling direction.
 *
 * Inside a row that toggles as a whole, pass `onCheckedChange = null` so the row keeps the click and
 * semantics, and pass the same callback as [onDragCheckedChange] so the thumb can still be dragged.
 *
 * @param onCheckedChange called when the switch itself is clicked; `null` leaves click and semantics
 *   to an enclosing toggleable row.
 * @param onDragCheckedChange called when a drag ends on the other side; `null` disables dragging.
 */
@Composable
internal fun DraggableSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    onDragCheckedChange: ((Boolean) -> Unit)? = onCheckedChange,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val density = LocalDensity.current
    val travel = with(density) { ThumbTravel.toPx() }
    val velocityThreshold = with(density) { FlingVelocity.toPx() }
    val motion = MaterialTheme.motionScheme
    val spatialSpec = motion.fastSpatialSpec<Float>()
    // 0 is unchecked, 1 checked; follows the finger while dragging.
    val position = remember { Animatable(if (checked) 1f else 0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    val latestChecked by rememberUpdatedState(checked)
    val latestDragChange by rememberUpdatedState(onDragCheckedChange)
    LaunchedEffect(checked) {
        if (!dragging) position.animateTo(if (checked) 1f else 0f, spatialSpec)
    }
    // Travel and size are spatial and follow the spring past either end; colours and shadows are
    // bounded effects and stop at the ends.
    val travelProgress = { if (dragging) dragPosition else position.value.coerceIn(-MaxOvershoot, 1f + MaxOvershoot) }
    val progress = { travelProgress().coerceIn(0f, 1f) }

    val pressed by source.collectIsPressedAsState()
    val dragged by source.collectIsDraggedAsState()
    val grow by animateFloatAsState(if (pressed || dragged) 1f else 0f, spatialSpec, label = "switchThumbGrow")
    val hasContent = thumbContent != null
    val diameter = {
        with(density) {
            val resting = if (hasContent) CheckedThumb.toPx() else lerp(UncheckedThumb.toPx(), CheckedThumb.toPx(), travelProgress())
            lerp(resting, PressedThumb.toPx(), grow)
        }
    }

    val trackOff = if (enabled) colors.uncheckedTrackColor else colors.disabledUncheckedTrackColor
    val trackOn = if (enabled) colors.checkedTrackColor else colors.disabledCheckedTrackColor
    val borderOff = if (enabled) colors.uncheckedBorderColor else colors.disabledUncheckedBorderColor
    val borderOn = if (enabled) colors.checkedBorderColor else colors.disabledCheckedBorderColor
    val thumbOff = if (enabled) colors.uncheckedThumbColor else colors.disabledUncheckedThumbColor
    val thumbOn = if (enabled) colors.checkedThumbColor else colors.disabledCheckedThumbColor
    val iconOff = if (enabled) colors.uncheckedIconColor else colors.disabledUncheckedIconColor
    val iconOn = if (enabled) colors.checkedIconColor else colors.disabledCheckedIconColor
    val iconChecked by remember { derivedStateOf { progress() >= 0.5f } }

    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val lifted = pressed || dragged
    val elevation by animateFloatAsState(
        targetValue = when {
            !enabled -> 0f
            lifted -> 4f
            hovered || focused -> 2f
            else -> 1f
        },
        animationSpec = tween(durationMillis = if (enabled && lifted) 120 else 180),
        label = "switchShadowElevation",
    )
    // The thumb's shadow lands on the track, so it deepens whichever track colour lies beneath it.
    val shadowTheme = LocalElevationShadow.current
    val thumbTintOff = remember(shadowTheme, trackOff) { shadowTheme.castTint(trackOff) }
    val thumbTintOn = remember(shadowTheme, trackOn) { shadowTheme.castTint(trackOn) }

    val toggleModifier = if (onCheckedChange != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = source,
                indication = null,
            )
    } else {
        Modifier
    }
    val dragState = rememberDraggableState { delta ->
        dragPosition = (dragPosition + delta / travel).coerceIn(0f, 1f)
    }
    val dragModifier = Modifier.draggable(
        state = dragState,
        orientation = Orientation.Horizontal,
        enabled = enabled && onDragCheckedChange != null,
        interactionSource = source,
        reverseDirection = LocalLayoutDirection.current == LayoutDirection.Rtl,
        onDragStarted = {
            position.stop()
            dragPosition = position.value.coerceIn(0f, 1f)
            dragging = true
        },
        onDragStopped = { velocity ->
            position.snapTo(dragPosition)
            dragging = false
            val target = when {
                abs(velocity) >= velocityThreshold -> velocity > 0f
                else -> dragPosition >= 0.5f
            }
            if (target != latestChecked) latestDragChange?.invoke(target)
            // The spring continues from the finger's speed instead of restarting from rest.
            val release = (velocity / travel).coerceIn(-MaxReleaseVelocity, MaxReleaseVelocity)
            position.animateTo(if (target) 1f else 0f, spatialSpec, initialVelocity = release)
            // The owner may refuse the change; return to the state it actually holds.
            if (latestChecked != target) position.animateTo(if (latestChecked) 1f else 0f, spatialSpec)
        },
    )

    Box(
        modifier
            .then(toggleModifier)
            .then(dragModifier)
            .wrapContentSize(Alignment.Center)
            .requiredSize(TrackWidth, TrackHeight)
            .materialColorShadow(
                shape = CircleShape,
                containerColor = trackOn,
                opacityScale = SelectionShadowOpacityScale,
                opacity = progress,
            ) { elevation }
            .drawBehind {
                drawRoundRect(lerp(trackOff, trackOn, progress()), cornerRadius = CornerRadius(size.height / 2))
            }
            // The unchecked track is a recessed groove; it fills level as the switch turns on.
            .insetShadow(CircleShape, opacity = { if (enabled) 1f - progress() else 0f })
            .drawBehind {
                val fraction = progress()
                val radius = CornerRadius(size.height / 2)
                val border = lerp(borderOff, borderOn, fraction)
                if (border.alpha > 0f) {
                    val width = TrackOutlineWidth.toPx()
                    drawRoundRect(
                        color = border,
                        topLeft = Offset(width / 2, width / 2),
                        size = Size(size.width - width, size.height - width),
                        cornerRadius = CornerRadius(radius.x - width / 2),
                        style = Stroke(width),
                    )
                }
            },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .layout { measurable, _ ->
                    val size = diameter().roundToInt()
                    val placeable = measurable.measure(Constraints.fixed(size, size))
                    layout(size, size) { placeable.placeRelative(0, 0) }
                }
                .offset {
                    val center = ThumbStartCenter.toPx() + travel * travelProgress()
                    IntOffset((center - diameter() / 2).roundToInt(), 0)
                }
                .materialColorShadow(
                    shape = CircleShape,
                    containerColor = thumbOn,
                    tint = { lerp(thumbTintOff, thumbTintOn, progress()) },
                ) { elevation }
                .indication(source, ripple(bounded = false, radius = StateLayerSize / 2))
                .drawBehind { drawCircle(lerp(thumbOff, thumbOn, progress())) },
            contentAlignment = Alignment.Center,
        ) {
            if (thumbContent != null) {
                CompositionLocalProvider(LocalContentColor provides if (iconChecked) iconOn else iconOff, content = thumbContent)
            }
        }
    }
}

private val TrackWidth = 52.dp
private val TrackHeight = 32.dp
private val TrackOutlineWidth = 2.dp
private val UncheckedThumb = 16.dp
private val CheckedThumb = 24.dp
private val PressedThumb = 28.dp
private val StateLayerSize = 40.dp

// The thumb center sits 16dp from either track end whatever its size, so it travels 20dp.
private val ThumbStartCenter = TrackHeight / 2
private val ThumbTravel = TrackWidth - TrackHeight

// Flings faster than this settle in their direction even before the middle.
private val FlingVelocity = 400.dp

// Keeps a flung thumb inside the track: at most 3dp past its resting place, with the hand-off speed
// capped at 20 travels per second so the limit is rarely reached.
private const val MaxOvershoot = 0.15f
private const val MaxReleaseVelocity = 20f
