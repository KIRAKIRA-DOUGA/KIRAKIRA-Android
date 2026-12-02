package moe.kirakira.ui.components.scaffold

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt
import moe.kirakira.ui.theme.BarShadowElevation

internal class CollapsingTabState(initialOffset: Float = 0f) {
    internal val interactionSource = MutableInteractionSource()
    private var savedOffset by mutableFloatStateOf(initialOffset)
    internal var headerHeight by mutableIntStateOf(0)
    val offset: Float get() = savedOffset.coerceIn(0f, headerHeight.toFloat())
    val isCollapsed by derivedStateOf { headerHeight > 0 && offset >= headerHeight }

    internal val scrollableState = ScrollableState { delta ->
        val previous = offset
        savedOffset = (previous + delta).coerceIn(0f, headerHeight.toFloat())
        savedOffset - previous
    }

    internal val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y >= 0f) return Offset.Zero
            return Offset(0f, -scrollableState.dispatchRawDelta(-available.y))
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (available.y <= 0f) return Offset.Zero
            return Offset(0f, -scrollableState.dispatchRawDelta(-available.y))
        }
    }

    companion object {
        val Saver = Saver<CollapsingTabState, Float>(
            save = { it.savedOffset },
            restore = { CollapsingTabState(it) },
        )
    }
}

@Composable
internal fun rememberCollapsingTabState(): CollapsingTabState =
    rememberSaveable(saver = CollapsingTabState.Saver) { CollapsingTabState() }

/** One elevated header surface above the pager; only the header body scrolls out of view. */
@Composable
internal fun CollapsingTabLayout(
    state: CollapsingTabState,
    topPadding: Dp,
    tabHeight: Dp,
    modifier: Modifier = Modifier,
    headerBackground: @Composable BoxScope.() -> Unit,
    header: @Composable () -> Unit,
    tabs: @Composable () -> Unit,
    content: @Composable (topContentPadding: Dp) -> Unit,
) {
    Layout(
        // The displaced pager must not overflow the bottom, but the top stays open so a pulled-down
        // header (pull-to-refresh in bounce mode) can draw its stretched artwork into the gap.
        modifier = modifier
            .drawWithContent {
                clipRect(left = 0f, top = -CollapsingClipExtent, right = size.width, bottom = size.height) {
                    this@drawWithContent.drawContent()
                }
            }
            .nestedScroll(state.nestedScrollConnection),
        content = {
            Box { content(topPadding + tabHeight) }
            Box {
                Box(Modifier.matchParentSize(), content = headerBackground)
                Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(topPadding))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .scrollable(
                                state.scrollableState,
                                Orientation.Vertical,
                                reverseDirection = true,
                                interactionSource = state.interactionSource,
                            )
                            .onSizeChanged { state.headerHeight = it.height }
                            .graphicsLayer { alpha = if (state.isCollapsed) 0f else 1f },
                    ) {
                        header()
                    }
                    Box(
                        Modifier.scrollable(
                            state.scrollableState,
                            Orientation.Vertical,
                            enabled = !state.isCollapsed,
                            reverseDirection = true,
                            interactionSource = state.interactionSource,
                        ),
                    ) {
                        tabs()
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val top = topPadding.roundToPx()
        val tabs = tabHeight.roundToPx()
        val surface = measurables[1].measure(
            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
        )
        val page = measurables[0].measure(
            Constraints.fixed(constraints.maxWidth, constraints.maxHeight),
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            val range = (surface.height - top - tabs).coerceAtLeast(0)
            val offset = state.offset.roundToInt().coerceIn(0, range)
            // Lists reserve toolbar/tab space in content padding, so scrolled rows remain
            // behind the frosted surface instead of ending at its lower edge.
            page.placeRelative(0, range - offset)
            surface.placeRelative(0, -offset)
        }
    }
}

/** Keep the blur and native shadow attached while the opaque expanded artwork scrolls away. */
@Composable
internal fun CollapsingHeaderBackground(
    state: CollapsingTabState,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    expandedContent: @Composable BoxScope.() -> Unit,
) {
    // The artwork is a sibling, not a child of the surface: barSurfaceLayer clips its layer to the
    // header outline, which would cut off artwork that overflows upward during a pull-to-refresh.
    Box(modifier) {
        Box(
            Modifier.matchParentSize().frostedBarBackground(
                hazeState = hazeState,
                shadowElevation = BarShadowElevation,
            ),
        )
        Box(
            Modifier.matchParentSize().drawWithContent {
                if (!state.isCollapsed) drawContent()
            },
            content = expandedContent,
        )
    }
}

private const val CollapsingClipExtent = 1_000_000f
