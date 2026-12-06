package moe.kirakira.ui.components.selection

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.requestFocus
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import moe.kirakira.ui.components.motion.detentPosition
import moe.kirakira.ui.components.motion.detentSpring
import moe.kirakira.ui.components.motion.rememberDetentFeedback
import moe.kirakira.ui.components.motion.rememberValueChangeAnimationSpec

/** Animates track presses without interpolating input values or delaying completion callbacks. */
@Composable
internal fun SmoothSlider(
    state: SliderState,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    thumb: @Composable (SliderState) -> Unit = {
        SliderDefaults.Thumb(interactionSource = interactionSource, colors = colors, enabled = enabled)
    },
    track: @Composable (SliderState) -> Unit = {
        SliderDefaults.Track(sliderState = it, colors = colors, enabled = enabled)
    },
) {
    val scope = rememberCoroutineScope()
    val motion = remember(state, scope) { SliderClickMotion(state, scope) }
    val inputSource = remember(interactionSource, motion) {
        SliderInputInteractionSource(interactionSource, motion)
    }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val focusRequester = remember { FocusRequester() }
    val hasFocus by interactionSource.collectIsFocusedAsState()
    val dragging = state.isDragging
    val inputChange = motion.inputChange
    val animationSpec = rememberValueChangeAnimationSpec()
    // The standard scheme settles about as fast as the tap tween without the expressive overshoot.
    val stepSpec = remember { MotionScheme.standard().fastSpatialSpec<Float>() }
    val detentFeedback = rememberDetentFeedback()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val thumbTrackGap = with(density) { ThumbTrackGap.toPx() }
    val trackInsideCorner = with(density) { TrackInsideCorner.toPx() }
    val trackHeight = with(density) { TrackHeight.roundToPx() }
    val edgeThumb = rememberGraphicsLayer()

    SideEffect {
        motion.rtl = rtl
        motion.onDetent = detentFeedback
        motion.thumbTrackGap = thumbTrackGap
        motion.trackInsideCorner = trackInsideCorner
        motion.trackHeight = trackHeight
        // Read after the caller's SideEffect has applied any step or domain normalization.
        motion.synchronize(state.value, dragging, enabled, inputChange, animationSpec, stepSpec)
    }
    DisposableEffect(motion) {
        onDispose { motion.cancel() }
    }

    Box(
        modifier = modifier
            .semantics {
                if (!enabled) disabled()
                stateDescription = "${(state.value * 100).roundToInt() / 100f}"
                if (enabled) {
                    focused = hasFocus
                    requestFocus { focusRequester.requestFocus() }
                }
                setProgress { target ->
                    val next = state.accessibleValue(target)
                    if (!enabled || next == state.value) {
                        false
                    } else {
                        motion.recordInput(animate = false)
                        onValueChange(next)
                        onValueChangeFinished?.invoke()
                        true
                    }
                }
            }
            .progressSemantics(state.value, state.trackRange, state.steps),
        propagateMinConstraints = true,
    ) {
        // A separate official Slider preserves thumb, tick and gap geometry during interpolation.
        // Its slots retain normal colors and interactions, while the host has no input or semantics.
        Slider(
            state = motion.displayState,
            onValueChange = {},
            // No slot wrapper around the track: the thumb's inner-step inset comes from the track's
            // corner alignment line, which an extra layout can leave unresolved for a frame.
            modifier = Modifier
                .clearAndSetSemantics { }
                .onSizeChanged { size -> motion.resizeSlider(size.width) }
                .drawWithContent {
                    val hidden = motion.edgeTrackMask(size, layoutDirection)
                    if (hidden == null) {
                        drawContent()
                    } else {
                        // The thumb records itself while the content is drawn, then goes on top of
                        // the mask, so no track shows through beside a narrowed thumb.
                        clipPath(hidden, ClipOp.Difference) { this@drawWithContent.drawContent() }
                        val topLeft = motion.edgeThumbTopLeft(size, layoutDirection)
                        translate(topLeft.x, topLeft.y) { drawLayer(edgeThumb) }
                    }
                },
            enabled = false,
            interactionSource = interactionSource,
            thumb = {
                Box(
                    Modifier
                        .onSizeChanged { size -> motion.resizeThumb(size) }
                        .drawWithContent {
                            // Shifted in drawing: a placement-only offset is not always redrawn.
                            if (motion.edge == null) {
                                drawContent()
                            } else {
                                edgeThumb.record { this@drawWithContent.drawContent() }
                            }
                        },
                ) { thumb(it) }
            },
            track = track,
        )
        // This is the only input/focus target. Hiding drawing keeps native hit testing and keys
        // tied to the real value; the root exposes the same value to accessibility services.
        Slider(
            state = state,
            onValueChange = { value ->
                // A handled press already delivered its target; native onTap must not replay it.
                if (!inputSource.pressApplied || state.isDragging) {
                    motion.recordInput(animate = inputSource.consumeTap() && !state.isDragging)
                    onValueChange(value)
                }
            },
            onValueChangeFinished = {
                inputSource.clearTap()
                onValueChangeFinished?.invoke()
            },
            modifier = Modifier
                .matchParentSize()
                .focusRequester(focusRequester)
                .onPreviewKeyEvent {
                    inputSource.clearTap()
                    false
                }
                .pointerInput(state, inputSource, enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        // Native Slider records the press offset in Main. Final consumes that
                        // offset in the same down event, preserving its RTL and step geometry.
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                        inputSource.applyPress(state) { currentOnValueChange(it) }
                        val slop = if (down.type == PointerType.Mouse) {
                            viewConfiguration.touchSlop * MouseToTouchSlopRatio
                        } else {
                            viewConfiguration.touchSlop
                        }
                        val finger = SliderFinger(down.position.x, slop)
                        motion.moveFinger(finger.rawOffset(down.position.x), size.width)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            motion.moveFinger(finger.rawOffset(change.position.x), size.width)
                        } while (change.pressed)
                    }
                }
                .clearAndSetSemantics { }
                .drawWithContent { },
            enabled = enabled,
            interactionSource = inputSource,
            thumb = {
                Box(Modifier.onSizeChanged { size -> motion.thumbWidth = size.width }) { thumb(it) }
            },
            track = track,
        )
    }
}

/** Mirrors the native drag offset, which stays at the press until the touch slop is crossed. */
private class SliderFinger(private val pressX: Float, private val slop: Float) {
    private var slopShift: Float? = null

    fun rawOffset(x: Float): Float {
        val moved = x - pressX
        if (slopShift == null && abs(moved) > slop) slopShift = moved.sign * slop
        return slopShift?.let { x - it } ?: pressX
    }
}

private class SliderInputChange(val animate: Boolean)

/** The thumb's offset from the end step it is drawn at, in track pixels towards the inside. */
private class SliderEdge(val start: Boolean, val thumbShift: Float)

private class SliderClickMotion(
    private val state: SliderState,
    private val scope: CoroutineScope,
) {
    val displayState = SliderState(
        value = state.value.coerceIn(state.trackRange),
        steps = state.steps,
        trackRange = state.trackRange,
    ).apply { shouldAutoSnap = false }

    var inputChange: SliderInputChange? by mutableStateOf(null)
        private set

    var rtl = false
    var thumbWidth = 0
    var thumbTrackGap = 0f
    var trackInsideCorner = 0f
    var trackHeight = 0

    /** Read only in layout and drawing, so the edge stretch never recomposes. */
    var edge: SliderEdge? by mutableStateOf(null)
        private set

    private var sliderWidth = 0
    private var displayThumbWidth = 0
    private var displayThumbHeight = 0
    private var shown = displayState.value

    private val position = Animatable(displayState.value)
    private val settleOffset = Animatable(0f)
    private var targetValue = displayState.value
    private var handledChange: SliderInputChange? = null
    private var animation: Job? = null
    private var fingerValue: Float? = null
    private var stepDrag = false
    private var dragTick = displayState.value
    var onDetent: () -> Unit = {}

    fun recordInput(animate: Boolean) {
        inputChange = SliderInputChange(animate)
    }

    fun beginDrag() {
        // A stepped drag settles from the running motion instead of jumping to the pressed value.
        if (state.steps > 0) return
        cancel()
        show(state.value.coerceIn(state.trackRange))
    }

    /** Tracks the finger in track geometry, so a stepped drag can lean towards it between ticks. */
    fun moveFinger(rawOffset: Float, width: Int) {
        val track = (width - thumbWidth).toFloat()
        if (track <= 0f) return
        val offset = if (rtl) width - rawOffset else rawOffset
        val fraction = ((offset - thumbWidth / 2f) / track).coerceIn(0f, 1f)
        val range = state.trackRange
        val finger = range.start + (range.endInclusive - range.start) * fraction
        fingerValue = finger
        if (!stepDrag) return
        // The tick follows the finger in the same event, with the native snapping geometry, so the
        // click lands under the finger instead of after the caller's state round trip.
        val tick = nearestTick(finger)
        if (tick == dragTick) {
            render()
        } else {
            dragTick = tick
            settle(DetentSpring)
            onDetent()
        }
    }

    fun synchronize(
        value: Float,
        dragging: Boolean,
        enabled: Boolean,
        change: SliderInputChange?,
        animationSpec: FiniteAnimationSpec<Float>,
        stepSpec: FiniteAnimationSpec<Float>,
    ) {
        val target = value.coerceIn(state.trackRange)
        val animate = change !== handledChange && change?.animate == true
        handledChange = change
        if (!enabled || (dragging && state.steps == 0)) {
            cancel()
            stepDrag = false
            targetValue = target
            show(target)
            return
        }
        if (dragging) {
            // Entering a stepped drag, or releasing it, springs from wherever the thumb is drawn
            // and keeps its velocity. Ticks during the drag come from the finger.
            targetValue = target
            if (!stepDrag) {
                stepDrag = true
                dragTick = target
                settle(stepSpec)
            }
            return
        }
        if (stepDrag) {
            stepDrag = false
            targetValue = target
            settle(stepSpec)
            return
        }
        if (target == targetValue) return
        targetValue = target
        cancel()
        if (animate) {
            animation = scope.launch {
                position.snapTo(shown)
                position.animateTo(target, animationSpec) {
                    show(this.value)
                }
            }
        } else {
            show(target)
        }
    }

    fun cancel() {
        animation?.cancel()
        animation = null
    }

    private fun settle(spec: FiniteAnimationSpec<Float>) {
        val velocity = when {
            settleOffset.isRunning -> settleOffset.velocity
            position.isRunning -> position.velocity
            else -> 0f
        }
        val from = shown - restValue()
        cancel()
        animation = scope.launch {
            settleOffset.snapTo(from)
            settleOffset.animateTo(0f, spec, velocity) { render() }
        }
    }

    private fun render() {
        show((restValue() + settleOffset.value).coerceIn(state.trackRange))
    }

    fun resizeSlider(width: Int) {
        sliderWidth = width
        show(shown)
    }

    fun resizeThumb(size: IntSize) {
        displayThumbWidth = size.width
        displayThumbHeight = size.height
        show(shown)
    }

    /** The shifted thumb's centre from the start of the slider, before mirroring. */
    private fun edgeThumbCenter(edge: SliderEdge): Float {
        val trackWidth = sliderWidth - displayThumbWidth
        val pixel = if (edge.start) edge.thumbShift else trackWidth + edge.thumbShift
        return displayThumbWidth / 2f + pixel
    }

    fun edgeThumbTopLeft(size: Size, layoutDirection: LayoutDirection): Offset {
        val center = edge?.let(::edgeThumbCenter) ?: return Offset.Zero
        val x = if (layoutDirection == LayoutDirection.Rtl) size.width - center else center
        return Offset(
            (x - displayThumbWidth / 2f).roundToInt().toFloat(),
            ((size.height - displayThumbHeight) / 2f).roundToInt().toFloat(),
        )
    }

    /**
     * The part of the end-step track that the stepped track would leave empty beside the shifted
     * thumb: up to the far side of the thumb gap, ending in the official inside corner. The thumb
     * is not drawn in the content and goes on top of the mask separately.
     */
    fun edgeTrackMask(size: Size, layoutDirection: LayoutDirection): Path? {
        val edge = edge ?: return null
        val center = edgeThumbCenter(edge)
        val gap = displayThumbWidth / 2f + thumbTrackGap
        val corner = trackInsideCorner
        val top = (size.height - trackHeight) / 2f
        val bottom = top + trackHeight
        val rtl = layoutDirection == LayoutDirection.Rtl
        fun rect(left: Float, right: Float) =
            if (rtl) Rect(size.width - right, top, size.width - left, bottom) else Rect(left, top, right, bottom)
        val (band, kept) = if (edge.start) {
            val from = center + gap
            rect(-1f, from + corner) to rect(from, from + corner * 4f)
        } else {
            val to = center - gap
            rect(to - corner, size.width + 1f) to rect(to - corner * 4f, to)
        }
        val mask = Path().apply { addRect(band) }
        mask.op(mask, Path().apply { addRoundRect(RoundRect(kept, CornerRadius(corner))) }, PathOperation.Difference)
        return mask
    }

    /**
     * Places [value] on a continuous path. Official stepped geometry insets inner values by the
     * track corner but puts the end steps at the track ends, so the last corner-sized stretch is
     * drawn at the end step with a shifted thumb and a clipped track instead of jumping.
     */
    private fun show(value: Float) {
        shown = value
        val range = state.trackRange
        val span = range.endInclusive - range.start
        val trackWidth = sliderWidth - displayThumbWidth
        val corner = (trackHeight / 2).toFloat()
        val inner = trackWidth - corner * 2f
        if (state.steps == 0 || span <= 0f || inner <= 0f) {
            edge = null
            displayState.value = value
            return
        }
        val fraction = ((value - range.start) / span).coerceIn(0f, 1f)
        val firstStep = 1f / (state.steps + 1)
        val lastStep = 1f - firstStep
        val pixel = when {
            fraction < firstStep -> lerp(0f, corner + inner * firstStep, fraction / firstStep)
            fraction > lastStep -> lerp(corner + inner * lastStep, trackWidth.toFloat(), (fraction - lastStep) / firstStep)
            else -> corner + inner * fraction
        }
        when {
            pixel <= 0f || pixel >= trackWidth -> {
                edge = null
                displayState.value = if (pixel <= 0f) range.start else range.endInclusive
            }
            pixel <= corner -> {
                edge = SliderEdge(start = true, thumbShift = pixel)
                displayState.value = range.start
            }
            pixel >= trackWidth - corner -> {
                edge = SliderEdge(start = false, thumbShift = pixel - trackWidth)
                displayState.value = range.endInclusive
            }
            else -> {
                edge = null
                displayState.value = range.start + span * (pixel - corner) / inner
            }
        }
    }

    private fun restValue(): Float {
        val finger = fingerValue
        if (!stepDrag || finger == null) return targetValue
        val range = state.trackRange
        val span = range.endInclusive - range.start
        if (span <= 0f) return dragTick
        // Detents work in slot units, where each tick is a whole number.
        val intervals = state.steps + 1
        fun slotOf(value: Float) = (value - range.start) / span * intervals
        val drawn = detentPosition(slotOf(finger), slotOf(dragTick).roundToInt())
        return range.start + span * drawn / intervals
    }

    private fun nearestTick(value: Float): Float {
        val range = state.trackRange
        val span = range.endInclusive - range.start
        if (span <= 0f) return range.start
        val intervals = state.steps + 1
        val index = ((value - range.start) / span * intervals).roundToInt()
        return range.start + span * index / intervals
    }
}

/** Apply the native press offset on down and retain it until tap completion to prevent replay. */
private class SliderInputInteractionSource(
    private val source: MutableInteractionSource,
    private val motion: SliderClickMotion,
) : MutableInteractionSource by source {
    private var pendingPress: PressInteraction.Press? = null
    var pressApplied: Boolean = false
        private set

    override suspend fun emit(interaction: Interaction) {
        observe(interaction)
        source.emit(interaction)
    }

    override fun tryEmit(interaction: Interaction): Boolean {
        observe(interaction)
        return source.tryEmit(interaction)
    }

    fun consumeTap(): Boolean = (pendingPress != null).also { clearTap() }

    fun applyPress(state: SliderState, onValueChange: (Float) -> Unit) {
        if (pendingPress == null || pressApplied) return
        pressApplied = true
        val previous = state.value
        state.dispatchRawDelta(0f)
        val target = state.value
        // Only the caller may accept or normalize the proposed value, as with native input.
        state.value = previous
        if (target != previous) {
            motion.recordInput(animate = true)
            onValueChange(target)
        }
    }

    fun clearTap() {
        pendingPress = null
        pressApplied = false
    }

    private fun observe(interaction: Interaction) {
        when (interaction) {
            is PressInteraction.Press -> {
                pendingPress = interaction
                pressApplied = false
            }
            is PressInteraction.Cancel -> if (interaction.press === pendingPress) clearTap()
            is DragInteraction.Start -> {
                clearTap()
                motion.beginDrag()
            }
        }
    }
}

private fun SliderState.accessibleValue(target: Float): Float {
    val bounded = target.coerceIn(trackRange)
    if (steps == 0 || trackRange.start == trackRange.endInclusive) return bounded
    val fraction = (bounded - trackRange.start) / (trackRange.endInclusive - trackRange.start)
    val step = (fraction * (steps + 1)).roundToInt()
    return (trackRange.start + (trackRange.endInclusive - trackRange.start) * step / (steps + 1))
        .coerceIn(trackRange)
}

private val DetentSpring = detentSpring<Float>()

// Compose's mouse slop is 0.125dp against an 18dp touch slop.
private const val MouseToTouchSlopRatio = 0.125f / 18f

// Official SliderDefaults.Track geometry, which is not public.
private val ThumbTrackGap = 6.dp
private val TrackInsideCorner = 2.dp
private val TrackHeight = 16.dp
