package moe.kirakira.ui.components.selection

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.runtime.snapshotFlow
import kotlin.math.abs
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Suspends until the value is within [tolerance] of [target], so the next stage of a sequence can
 * start while a spring is still settling instead of waiting out its invisible tail. Run the
 * animation being watched in its own `launch`: starting the next one on the same [Animatable]
 * cancels that job and carries its velocity over.
 */
internal suspend fun Animatable<Float, *>.awaitNear(target: Float, tolerance: Float) {
    snapshotFlow { value }.first { abs(it - target) <= tolerance }
}

/**
 * Springs through [stops] in turn and settles on the last one. Each stop hands over as soon as the
 * value reaches it, with the velocity carried across, so the path is one smooth swing whose
 * extremes are the stops themselves. A spring released from rest only passes its target by a tenth
 * of the distance travelled, which over the small travel of a selection control is under a pixel.
 */
internal suspend fun Animatable<Float, *>.animateThrough(
    vararg stops: Float,
    spec: FiniteAnimationSpec<Float>,
    tolerance: Float = 0.005f,
) = coroutineScope {
    for (index in 0 until stops.lastIndex) {
        launch { animateTo(stops[index], spec) }
        awaitNear(stops[index], tolerance)
    }
    animateTo(stops.last(), spec)
}

/** The pop a selection control makes when toggled: it dips in, swings out past its size and settles. */
internal suspend fun Animatable<Float, *>.animatePop(spec: FiniteAnimationSpec<Float>) =
    animateThrough(PopDip, PopPeak, 1f, spec = spec)

private const val PopDip = 0.92f
private const val PopPeak = 1.06f
