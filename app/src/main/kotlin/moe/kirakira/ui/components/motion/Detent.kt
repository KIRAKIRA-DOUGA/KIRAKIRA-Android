package moe.kirakira.ui.components.motion

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.abs

/** The thumb or indicator stretches at most this share of half a slot out of its slot. */
private const val DetentStretch = 0.4f

/** How closely a drag follows the pointer as it leaves the slot centre, as a share of the stretch. */
private const val DetentHold = 0.5f

/**
 * Where a detent holding [slot] draws a drag at [position], both in slot units with slots at whole
 * numbers. The drag follows at a reduced rate near the slot centre and speeds up towards the
 * midpoint, so crossing finishes the remaining distance as a short glide into the next slot.
 */
internal fun detentPosition(position: Float, slot: Int): Float {
    val reach = ((position - slot) * 2f).coerceIn(-1f, 1f)
    return slot + 0.5f * DetentStretch * reach * (DetentHold + (1f - DetentHold) * abs(reach))
}

/** Critically damped: the glide into a slot lands in about 150ms without bouncing or snapping. */
internal fun <T> detentSpring(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1600f, visibilityThreshold = visibilityThreshold)

/** The haptic tick for a drag clicking into a new slot. */
@Composable
internal fun rememberDetentFeedback(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return remember(haptics) { { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) } }
}
