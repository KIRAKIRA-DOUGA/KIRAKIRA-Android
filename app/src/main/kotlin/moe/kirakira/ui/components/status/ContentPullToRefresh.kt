package moe.kirakira.ui.components.status

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import moe.kirakira.ui.theme.elevationShadow

/** Pixels [ContentPullToRefresh] currently shifts its content down; 0 at rest. */
internal val LocalPullRefreshContentOffset = staticCompositionLocalOf<() -> Float> { { 0f } }

@Composable
internal fun ContentPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    indicatorTopPadding: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    val thresholdPx = with(LocalDensity.current) { PullToRefreshDefaults.PositionalThreshold.toPx() }
    // Only a pull owns the indicator: first loads and background reloads stay with each page's own
    // loading state, so the official state never leaves 0 and the content never moves for them.
    var pullRefresh by remember { mutableStateOf(false) }
    val showRefreshing = isRefreshing && pullRefresh
    var retainRefreshingIndicator by remember { mutableStateOf(false) }
    LaunchedEffect(showRefreshing, state) {
        if (showRefreshing) {
            retainRefreshingIndicator = true
        } else {
            snapshotFlow { state.distanceFraction == 0f && !state.isAnimating }.collect { settled ->
                if (settled) {
                    retainRefreshingIndicator = false
                    // Also covers a pull whose onRefresh never turned into a real refresh.
                    pullRefresh = false
                }
            }
        }
    }
    val contentOffset = remember(state, thresholdPx) { { pullContentFraction(state.distanceFraction) * thresholdPx } }
    PullToRefreshBox(
        isRefreshing = showRefreshing,
        onRefresh = {
            pullRefresh = true
            onRefresh()
        },
        state = state,
        enabled = enabled,
        modifier = modifier,
        indicator = {
            RefreshIndicatorBox(
                state = state,
                isRefreshing = showRefreshing,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = indicatorTopPadding).graphicsLayer {
                    val completing = retainRefreshingIndicator && !showRefreshing
                    val exitProgress = if (completing) state.distanceFraction.coerceIn(0f, 1f) else 1f
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    scaleX = exitProgress
                    scaleY = exitProgress
                    alpha = exitProgress
                },
                containerColor = Color.White,
                elevation = PullToRefreshDefaults.Elevation,
            ) {
                Crossfade(
                    targetState = showRefreshing || retainRefreshingIndicator,
                    animationSpec = tween(durationMillis = REFRESH_CROSSFADE_DURATION_MILLIS),
                    label = "RefreshIndicator",
                ) { refreshing ->
                    if (refreshing) {
                        KiraCircularProgressIndicator(
                            modifier = Modifier.size(RefreshSpinnerSize),
                            strokeWidth = RefreshStrokeWidth,
                        )
                    } else {
                        PullRefreshArrowIndicator(
                            progress = { state.distanceFraction },
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(RefreshSpinnerSize),
                        )
                    }
                }
            }
        },
        content = {
            // matchParentSize keeps direct children with Modifier.align laying out as before.
            Box(Modifier.matchParentSize().pullContentOffset(contentOffset)) {
                // A lambda local so per-frame reads stay in draw/layer blocks instead of recomposing.
                CompositionLocalProvider(LocalPullRefreshContentOffset provides contentOffset) {
                    content()
                }
            }
        },
    )
}


@Composable
private fun RefreshIndicatorBox(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
    maxDistance: Dp = PullToRefreshDefaults.IndicatorMaxDistance,
    shape: Shape = PullToRefreshDefaults.indicatorShape,
    containerColor: Color = Color.Unspecified,
    elevation: Dp = PullToRefreshDefaults.Elevation,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .size(RefreshIndicatorContainerSize)
            .drawWithContent {
                clipRect(
                    top = 0f,
                    left = -Float.MAX_VALUE,
                    right = Float.MAX_VALUE,
                    bottom = Float.MAX_VALUE,
                ) {
                    this@drawWithContent.drawContent()
                }
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    placeable.placeWithLayer(0, 0) {
                        translationY = state.distanceFraction * maxDistance.roundToPx() - size.height
                    }
                }
            }
            .elevationShadow(
                shape,
                opacity = { if (state.distanceFraction > 0f || isRefreshing) 1f else 0f },
                elevation = { elevation.value },
            )
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

private val RefreshIndicatorContainerSize = 40.dp

/** Slides content down with a pull-to-refresh drag without re-laying out per frame. */
private fun Modifier.pullContentOffset(offset: () -> Float): Modifier = this
    .drawWithContent {
        if (offset() > 0f) {
            // Clip vertically only so the shifted content doesn't draw over what is below.
            clipRect(
                left = -PullContentClipExtent,
                top = -PullContentClipExtent,
                right = size.width + PullContentClipExtent,
                bottom = size.height,
            ) {
                this@drawWithContent.drawContent()
            }
        } else {
            drawContent()
        }
    }
    .then(PullContentOffsetElement(offset))

private data class PullContentOffsetElement(val offset: () -> Float) : ModifierNodeElement<PullContentOffsetNode>() {
    override fun create() = PullContentOffsetNode(offset)

    override fun update(node: PullContentOffsetNode) {
        node.offset = offset
    }
}

private class PullContentOffsetNode(var offset: () -> Float) : Modifier.Node(), LayoutModifierNode {
    override val shouldAutoInvalidate: Boolean = false

    private val displaced by derivedStateOf { offset() > 0f }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            // Only toggling displaced re-places; per-frame updates just move the layer.
            if (!displaced) {
                placeable.place(0, 0)
            } else {
                placeable.placeWithLayer(0, 0) {
                    translationY = offset()
                }
            }
        }
    }
}

private const val PullContentClipExtent = 1_000_000f

/**
 * Maps the indicator's pull fraction to the content's, both in thresholds. A rational rubber band
 * starts at [PullContentSlope] of the indicator and saturates toward [PullContentLimit], so the
 * content always trails the indicator and the gap widens the further it is pulled.
 */
private fun pullContentFraction(indicator: Float): Float =
    PullContentLimit * (1f - 1f / (1f + indicator * PullContentSlope / PullContentLimit))

private const val PullContentSlope = 0.8f
private const val PullContentLimit = 1.5f

@Composable
private fun PullRefreshArrowIndicator(
    progress: () -> Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(
        targetValue = if (progress() >= 1f) 1f else REFRESH_MIN_ALPHA,
        animationSpec = tween(durationMillis = REFRESH_ALPHA_DURATION_MILLIS, easing = LinearEasing),
        label = "RefreshArrowAlpha",
    )
    val arrow = remember { Path() }
    val opacityPaint = remember { Paint() }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(modifier.progressSemantics(progress().coerceIn(0f, 1f))) {
            val pullProgress = progress().coerceAtLeast(0f)
            val adjustedProgress = ((pullProgress.coerceAtMost(1f) - 0.4f).coerceAtLeast(0f) * 5f / 3f)
            if (adjustedProgress == 0f) return@Canvas
            val linearTension = (pullProgress - 1f).coerceIn(0f, 2f)
            val tension = linearTension - linearTension * linearTension / 4f
            val rotation = (-0.25f + 0.4f * adjustedProgress + tension) * 0.5f
            val startAngle = rotation * 360f
            val sweepAngle = adjustedProgress * REFRESH_MAX_PROGRESS_ARC * 360f
            val strokeWidth = RefreshStrokeWidth.toPx()
            val radius = (size.minDimension - strokeWidth) / 2f
            val halfArrowWidth = RefreshArrowWidth.toPx() * adjustedProgress / 2f
            val arrowHeight = RefreshArrowHeight.toPx() * adjustedProgress
            val corner = arrowHeight * 0.2f
            val diagonalCorner = corner * 0.7071068f
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            arrow.rewind()
            arrow.moveTo(-halfArrowWidth + corner, 0f)
            arrow.lineTo(halfArrowWidth - corner, 0f)
            arrow.quadraticTo(halfArrowWidth, 0f, halfArrowWidth - diagonalCorner, diagonalCorner)
            arrow.lineTo(diagonalCorner, arrowHeight - diagonalCorner)
            arrow.quadraticTo(0f, arrowHeight, -diagonalCorner, arrowHeight - diagonalCorner)
            arrow.lineTo(-halfArrowWidth + diagonalCorner, diagonalCorner)
            arrow.quadraticTo(-halfArrowWidth, 0f, -halfArrowWidth + corner, 0f)
            arrow.close()
            opacityPaint.alpha = alpha * color.alpha
            val opaqueColor = color.copy(alpha = 1f)
            drawIntoCanvas { canvas ->
                // Composite the arc and arrowhead before fading their overlap.
                val outset = halfArrowWidth + strokeWidth
                canvas.saveLayer(
                    bounds = Rect(-outset, -outset, size.width + outset, size.height + outset),
                    paint = opacityPaint,
                )
                try {
                    rotate(degrees = rotation) {
                        drawArc(
                            color = opaqueColor,
                            startAngle = startAngle,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(radius * 2f, radius * 2f),
                            style = stroke,
                        )
                        withTransform({
                            rotate(degrees = startAngle + sweepAngle)
                            translate(left = center.x + radius, top = center.y + strokeWidth / 4f)
                        }) {
                            drawPath(path = arrow, color = opaqueColor)
                        }
                    }
                } finally {
                    canvas.restore()
                }
            }
        }
    }
}

private const val REFRESH_CROSSFADE_DURATION_MILLIS = 100
private const val REFRESH_ALPHA_DURATION_MILLIS = 300
private const val REFRESH_MIN_ALPHA = 0.3f
private const val REFRESH_MAX_PROGRESS_ARC = 0.8f
private val RefreshSpinnerSize = 20.dp
private val RefreshStrokeWidth = 2.5.dp
private val RefreshArrowWidth = 10.dp
private val RefreshArrowHeight = 5.dp
