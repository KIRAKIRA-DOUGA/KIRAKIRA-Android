package moe.kirakira.ui.components.motion

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.util.fastRoundToInt
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Gives every scroll container in [content] an iOS-style rubber band instead of the platform stretch/glow. */
@Composable
internal fun ProvideBounceOverscroll(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalOverscrollFactory provides BounceOverscrollFactory, content = content)
}

private data object BounceOverscrollFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = BounceOverscrollEffect()
}

private const val RubberBand = 0.55f

private val BounceSpring =
    spring<Offset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessLow,
        visibilityThreshold = Offset(0.5f, 0.5f),
    )

private class BounceOverscrollEffect : OverscrollEffect {
    /** Overscroll accumulated in scroll pixels, before the rubber-band curve saturates it. */
    private var raw by mutableStateOf(Offset.Zero)

    /** Written during measure; deliberately not snapshot state to avoid measure-time writes. */
    private var viewport = IntSize.Zero

    private var springJob: Job? = null
    private val springRunning = mutableStateOf(false)
    override val isInProgress: Boolean get() = springRunning.value

    private val displaced by derivedStateOf { raw != Offset.Zero }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        val userInput = source == NestedScrollSource.UserInput
        if (userInput) {
            springJob?.cancel()
            springJob = null
        }
        var left = delta
        if (raw != Offset.Zero) {
            left -= releaseOverscroll(left, visibleSpace = userInput)
        }
        left -= performScroll(left)
        if (userInput) {
            raw += left
            return delta
        }
        return delta - left
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        var remaining = velocity
        if (raw != Offset.Zero) {
            // A drag cancelled the spring: it already owns the displacement now.
            remaining = springToZero(Offset(velocity.x, velocity.y)) ?: return
        }
        val left = remaining - performFling(remaining)
        if (left != Velocity.Zero) {
            // The fling hit an edge: let the rubber band carry the leftover velocity out and back.
            springToZero(Offset(left.x, left.y))
        }
    }

    /**
     * Springs [raw] back to zero. Returns the velocity an axis had when it crossed zero so the
     * fling can continue with it, [Velocity.Zero] when the spring settled, or `null` when a drag
     * cancelled the spring.
     */
    private suspend fun springToZero(initialVelocity: Offset): Velocity? = coroutineScope {
        val start = raw
        var handedOff = Velocity.Zero
        var crossedX = false
        var crossedY = false
        val job = launch {
            springRunning.value = true
            try {
                AnimationState(Offset.VectorConverter, start, initialVelocity)
                    .animateTo(Offset.Zero, BounceSpring) {
                        if (
                            !crossedX && start.x != 0f &&
                            value.x != 0f && value.x.sign != start.x.sign
                        ) {
                            crossedX = true
                            handedOff += Velocity(velocity.x, 0f)
                        }
                        if (
                            !crossedY && start.y != 0f &&
                            value.y != 0f && value.y.sign != start.y.sign
                        ) {
                            crossedY = true
                            handedOff += Velocity(0f, velocity.y)
                        }
                        raw = Offset(
                            x = if (crossedX) 0f else value.x,
                            y = if (crossedY) 0f else value.y,
                        )
                        // An axis that starts at the edge springs out and back, so it runs to the end.
                        val doneX = if (start.x == 0f) initialVelocity.x == 0f else crossedX
                        val doneY = if (start.y == 0f) initialVelocity.y == 0f else crossedY
                        if (doneX && doneY) cancelAnimation()
                    }
                // A finished spring leaves at most a sub-pixel residual; snap it to exact zero.
                raw = Offset.Zero
            } finally {
                springRunning.value = false
            }
        }
        springJob = job
        job.join()
        springJob = null
        if (job.isCancelled) null else handedOff
    }

    /**
     * Pulls existing overscroll back toward zero with the part of [delta] pointing back toward
     * content. Finger input releases 1:1 in visible space so dragging back has no dead travel;
     * other sources consume in raw space. Returns the consumed part of [delta].
     */
    private fun releaseOverscroll(delta: Offset, visibleSpace: Boolean): Offset {
        val x = releaseAxis(raw.x, delta.x, viewport.width.toFloat(), visibleSpace)
        val y = releaseAxis(raw.y, delta.y, viewport.height.toFloat(), visibleSpace)
        raw = Offset(x.first, y.first)
        return Offset(x.second, y.second)
    }

    /** Returns `newRaw to consumed` for one axis. */
    private fun releaseAxis(
        rawValue: Float,
        delta: Float,
        extent: Float,
        visibleSpace: Boolean,
    ): Pair<Float, Float> {
        if (rawValue == 0f || delta == 0f || delta.sign == rawValue.sign || extent <= 0f) {
            return rawValue to 0f
        }
        if (!visibleSpace) {
            val applied = if (abs(delta) >= abs(rawValue)) -rawValue else delta
            return (rawValue + applied) to applied
        }
        val shown = rubberBand(rawValue, extent)
        val next = shown + delta
        return if (next == 0f || next.sign != shown.sign) {
            0f to -shown
        } else {
            rubberBandInverse(next, extent) to delta
        }
    }

    /** iOS UIScrollView rubber band: displacement saturates at the viewport size on that axis. */
    private fun rubberBand(raw: Float, extent: Float): Float {
        if (extent <= 0f || raw == 0f) return 0f
        return extent * (1f - 1f / (abs(raw) * RubberBand / extent + 1f)) * raw.sign
    }

    private fun rubberBandInverse(visible: Float, extent: Float): Float {
        if (extent <= 0f || visible == 0f) return 0f
        val ratio = (abs(visible) / extent).coerceAtMost(0.999f)
        return extent / RubberBand * (1f / (1f - ratio) - 1f) * visible.sign
    }

    private val visibleOffset: Offset
        get() = Offset(
            rubberBand(raw.x, viewport.width.toFloat()).fastRoundToInt().toFloat(),
            rubberBand(raw.y, viewport.height.toFloat()).fastRoundToInt().toFloat(),
        )

    override val node: Modifier.Node = object : Modifier.Node(), LayoutModifierNode {
        override val shouldAutoInvalidate: Boolean = false

        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val placeable = measurable.measure(constraints)
            viewport = IntSize(placeable.width, placeable.height)
            return layout(placeable.width, placeable.height) {
                // Only toggling displaced re-places; per-frame updates just move the layer.
                if (!displaced) {
                    placeable.place(0, 0)
                } else {
                    placeable.placeWithLayer(0, 0) {
                        val shown = visibleOffset
                        translationX = shown.x
                        translationY = shown.y
                    }
                }
            }
        }
    }
}
