package moe.kirakira.ui.components.motion

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** The short emphasized move a value control makes to its new value, shared by sliders and progress. */
@Composable
internal fun rememberValueChangeAnimationSpec(): FiniteAnimationSpec<Float> {
    val easing = rememberEmphasizedEasing()
    return remember(easing) { tween(durationMillis = 180, easing = easing) }
}
