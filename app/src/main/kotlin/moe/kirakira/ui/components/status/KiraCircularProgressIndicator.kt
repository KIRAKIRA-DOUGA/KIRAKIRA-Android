// Material 2 supplies the indeterminate progress animation; determinate progress and theme colors come from Material 3.
@file:Suppress("UsingMaterialAndMaterial3Libraries")

package moe.kirakira.ui.components.status

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.CircularProgressIndicator as M2CircularProgressIndicator
import androidx.compose.material.ProgressIndicatorDefaults as M2ProgressIndicatorDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import moe.kirakira.ui.components.motion.rememberValueChangeAnimationSpec

@Composable
internal fun KiraCircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = M2ProgressIndicatorDefaults.StrokeWidth,
) {
    M2CircularProgressIndicator(
        modifier = modifier,
        color = color,
        strokeWidth = strokeWidth,
        backgroundColor = Color.Transparent,
        strokeCap = StrokeCap.Round,
    )
}

/** A determinate circular indicator that slides to a new [progress] like `KiraSlider`. */
@Composable
internal fun KiraCircularProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = ProgressIndicatorDefaults.circularColor,
    strokeWidth: Dp = ProgressIndicatorDefaults.CircularStrokeWidth,
    trackColor: Color = ProgressIndicatorDefaults.circularDeterminateTrackColor,
    strokeCap: StrokeCap = ProgressIndicatorDefaults.CircularDeterminateStrokeCap,
    gapSize: Dp = ProgressIndicatorDefaults.CircularIndicatorTrackGapSize,
) {
    val displayed = animateProgress(progress)
    CircularProgressIndicator(
        progress = displayed,
        modifier = modifier,
        color = color,
        strokeWidth = strokeWidth,
        trackColor = trackColor,
        strokeCap = strokeCap,
        gapSize = gapSize,
    )
}

/** The first value shows directly; later values animate and are read only by the indicator's draw. */
@Composable
private fun animateProgress(progress: Float): () -> Float {
    val state = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = rememberValueChangeAnimationSpec(),
        label = "Circular progress",
    )
    return remember(state) { { state.value } }
}
