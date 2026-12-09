@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package moe.kirakira.feature.history

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import moe.kirakira.R
import moe.kirakira.data.auth.isReadyForContent
import moe.kirakira.data.history.HistoryEntry
import moe.kirakira.ui.adaptive.browsePageMaxWidth
import moe.kirakira.ui.components.icon.ShadingIcon
import moe.kirakira.ui.components.illustration.HistorySearchIllustration
import moe.kirakira.ui.components.scaffold.KiraScaffold
import moe.kirakira.ui.components.scaffold.KiraTopAppBar
import moe.kirakira.ui.components.scaffold.StatusBarScrollToTopEffect
import moe.kirakira.ui.components.scaffold.topAppBarContentWidth
import moe.kirakira.ui.components.search.PageSearchBarAnchor
import moe.kirakira.ui.components.search.PageSearchOverlay
import moe.kirakira.ui.components.search.isOpen
import moe.kirakira.ui.components.status.ContentPullToRefresh
import moe.kirakira.ui.components.status.ContentStatus
import moe.kirakira.ui.components.status.ContentStatusViewport
import moe.kirakira.ui.components.status.ContentUnavailableAction
import moe.kirakira.ui.components.status.ContentUnavailablePresentation
import moe.kirakira.ui.components.status.ContentUnavailableState
import moe.kirakira.ui.components.status.ContentUnavailable
import moe.kirakira.ui.components.status.KiraLinearProgressIndicator
import moe.kirakira.ui.components.status.messageRes
import moe.kirakira.ui.components.text.UsernameText
import moe.kirakira.ui.components.text.dateOnlyText
import moe.kirakira.ui.components.video.VideoArtwork
import moe.kirakira.ui.components.video.VideoCardLayout
import moe.kirakira.ui.components.video.VideoFeedGrid
import moe.kirakira.ui.components.video.dateText
import moe.kirakira.ui.components.video.durationText
import moe.kirakira.ui.components.video.rememberVideoZoomSource
import moe.kirakira.ui.components.video.videoZoomCard
import moe.kirakira.ui.components.video.videoZoomSource
import moe.kirakira.ui.components.video.videoZoomSourceGroup
import moe.kirakira.ui.content.ContentState
import moe.kirakira.ui.navigation.blockNavigationInput
import moe.kirakira.ui.theme.KIRAKIRATheme

@Composable
internal fun HistoryPage(
    model: HistoryViewModel,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onOpenVideo: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
) {
    val snapshot by model.history.collectAsStateWithLifecycle()
    val session by model.session.collectAsStateWithLifecycle()
    val query by model.query.collectAsStateWithLifecycle()
    LaunchedEffect(isActive, session.revision, session.isReadyForContent) {
        if (isActive && session.isReadyForContent) model.refresh()
    }
    key(session.revision) {
        HistoryScreen(
            state = if (snapshot.revision == session.revision) {
                ContentState(snapshot.entries, snapshot.loading, snapshot.error)
            } else ContentState(loading = true),
            signedIn = session.activeUuid != null,
            ready = session.isReadyForContent,
            query = query.text.takeIf { query.revision == session.revision }.orEmpty(),
            onQueryChange = model::updateQuery,
            onRefresh = model::refresh,
            onBack = onBack,
            onLogin = onLogin,
            onOpenVideo = onOpenVideo,
            modifier = modifier,
            isActive = isActive,
        )
    }
}

@Composable
internal fun HistoryScreen(
    state: ContentState<List<HistoryEntry>>,
    signedIn: Boolean,
    ready: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onOpenVideo: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
) {
    val snackbar = remember { SnackbarHostState() }
    val resources by rememberUpdatedState(LocalResources.current)
    val searchText = remember { TextFieldState(query) }
    val searchState = rememberSearchBarState()
    val searchPlaceholder = stringResource(R.string.history_search)
    var searchAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var pageOrigin by remember { mutableStateOf(Offset.Zero) }
    val pageList = rememberLazyGridState()
    val searchList = rememberLazyGridState()
    val searchOpen = searchState.isOpen
    val historyActive = isActive && !searchOpen
    StatusBarScrollToTopEffect(
        pageList,
        enabled = historyActive,
    )
    val currentQuery by rememberUpdatedState(query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(query) {
        if (searchText.text.toString() != query) searchText.setTextAndPlaceCursorAtEnd(query)
    }
    LaunchedEffect(searchText) {
        snapshotFlow { searchText.text.toString() }.collect { value ->
            if (value != currentQuery) currentOnQueryChange(value)
        }
    }
    val zone = ZoneId.systemDefault()
    val sections = remember(state.data, query, zone) {
        val term = query.trim()
        state.data.orEmpty().filter {
            term.isEmpty() || it.video.title.contains(term, ignoreCase = true) ||
                it.video.author.contains(term, ignoreCase = true)
        }.sortedByDescending { it.updatedAt }.groupBy {
            Instant.ofEpochMilli(it.updatedAt).atZone(zone).toLocalDate()
        }
    }
    LaunchedEffect(state.error, isActive) {
        if (isActive && state.data != null) state.error?.let {
            snackbar.showSnackbar(resources.getString(it.messageRes()))
        }
    }
    Box(modifier.fillMaxSize().onGloballyPositioned { pageOrigin = it.positionOnScreen() }) {
        KiraScaffold(
            modifier = Modifier.fillMaxSize().blockNavigationInput(searchOpen),
            topBar = {
                Column {
                    Box {
                        ShadingIcon(
                            icon = R.drawable.ic_icon_history,
                            modifier = Modifier.matchParentSize(),
                            endPadding = 0.dp,
                            alignment = Alignment.BottomEnd,
                            offset = DpOffset(32.dp, 32.dp),
                        )
                        KiraTopAppBar(
                            title = stringResource(R.string.me_history),
                            onBack = onBack,
                            modifier = Modifier.topAppBarContentWidth(browsePageMaxWidth),
                        )
                    }
                    PageSearchBarAnchor(
                        text = searchText,
                        state = searchState,
                        placeholder = searchPlaceholder,
                        enabled = signedIn && ready,
                        maxContentWidth = browsePageMaxWidth,
                        onBoundsChanged = { searchAnchorBounds = it },
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            CompositionLocalProvider(videoZoomSourceGroup(HistoryList.PAGE, !searchOpen)) {
                HistoryContent(
                    state, signedIn, ready, query, sections, onRefresh, onLogin, onOpenVideo,
                    padding = padding,
                    list = pageList,
                    isActive = historyActive,
                )
            }
        }
        PageSearchOverlay(
            text = searchText,
            state = searchState,
            placeholder = searchPlaceholder,
            isActive = isActive,
            collapsedBoundsProvider = { searchAnchorBounds?.translate(-pageOrigin) },
            enabled = signedIn && ready,
        ) { contentPadding ->
            val focus = LocalFocusManager.current
            val keyboard = LocalSoftwareKeyboardController.current
            Box(Modifier.fillMaxSize()) {
                val searchShown = searchState.targetValue == SearchBarValue.Expanded
                CompositionLocalProvider(videoZoomSourceGroup(HistoryList.SEARCH, searchShown)) {
                    HistoryContent(
                        state, signedIn, ready, query, sections, onRefresh, onLogin,
                        onOpenVideo = { id ->
                            if (isActive && signedIn && ready) {
                                focus.clearFocus()
                                keyboard?.hide()
                                onOpenVideo(id)
                            }
                        },
                        padding = contentPadding,
                        list = searchList,
                        isActive = isActive && searchShown,
                    )
                }
                SnackbarHost(
                    snackbar,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(contentPadding),
                )
            }
        }
    }
}

private enum class HistoryList { PAGE, SEARCH }

@Composable
private fun HistoryContent(
    state: ContentState<List<HistoryEntry>>,
    signedIn: Boolean,
    ready: Boolean,
    query: String,
    sections: Map<LocalDate, List<HistoryEntry>>,
    onRefresh: () -> Unit,
    onLogin: () -> Unit,
    onOpenVideo: (Int) -> Unit,
    list: LazyGridState,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(0.dp),
) {
    val direction = LocalLayoutDirection.current
    val listPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = padding.calculateTopPadding() + 8.dp,
        bottom = padding.calculateBottomPadding() + 24.dp,
    )
    ContentPullToRefresh(
        isRefreshing = state.loading && state.data != null,
        onRefresh = onRefresh,
        enabled = ready && signedIn,
        indicatorTopPadding = padding.calculateTopPadding(),
        modifier = modifier.fillMaxSize()
            .padding(start = padding.calculateStartPadding(direction), end = padding.calculateEndPadding(direction))
            .consumeWindowInsets(padding),
    ) {
        ContentStatusViewport(modifier = Modifier.fillMaxSize(), contentPadding = listPadding) { statusModifier ->
            VideoFeedGrid(layout = VideoCardLayout.LIST, state = list, contentPadding = listPadding) {
                if (!ready || !signedIn || state.data == null || sections.isEmpty()) item(
                    key = "status",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "status",
                ) {
                    if (ready && !signedIn) ContentUnavailable(
                        state = ContentUnavailableState.EMPTY,
                        modifier = statusModifier,
                        title = stringResource(R.string.history_sign_in),
                        description = null,
                        icon = { HistorySearchIllustration(isActive = isActive) },
                        primaryAction = ContentUnavailableAction(stringResource(R.string.auth_sign_in), onLogin),
                        presentation = ContentUnavailablePresentation.INLINE,
                    ) else ContentStatus(
                        state = state.copy(loading = !ready || (state.loading && state.data == null),
                            error = state.error.takeIf { state.data == null }),
                        onRetry = onRefresh,
                        modifier = statusModifier,
                        empty = sections.isEmpty(),
                        emptyTitle = stringResource(if (query.trim().isEmpty()) R.string.history_empty else R.string.history_no_results),
                        emptyDescription = null,
                        emptyIcon = { HistorySearchIllustration(isActive = isActive) },
                    )
                }
                if (ready && signedIn) sections.forEach { (day, entries) ->
                    item(key = "day-$day", span = { GridItemSpan(maxLineSpan) }, contentType = "date") {
                        Text(
                            dateOnlyText(day),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                                .padding(top = 16.dp, bottom = 12.dp)
                                .semantics { heading() },
                        )
                    }
                    items(
                        items = entries,
                        key = { entry -> "video-${entry.video.id}" },
                        contentType = { "history" },
                    ) { entry ->
                        HistoryRow(
                            entry = entry,
                            onClick = { onOpenVideo(entry.video.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val artworkShape = MaterialTheme.shapes.medium
    val zoomSource = rememberVideoZoomSource(entry.video.id, entry.video.image, artworkShape, onClick)
    val time = dateText(entry.updatedAt)
    // Keeping artwork in the content slot lets the text use the full width with large fonts.
    ListItem(
        modifier = modifier.fillMaxWidth()
            .videoZoomCard(zoomSource)
            .clickable(role = Role.Button) {
                if (zoomSource == null) onClick() else zoomSource.open()
            },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        supportingContent = null,
        contentPadding = PaddingValues(
            top = ListItemDefaults.ContentPadding.calculateTopPadding(),
            bottom = ListItemDefaults.ContentPadding.calculateBottomPadding(),
        ),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val artwork: @Composable (Modifier) -> Unit = { artworkModifier ->
                Box(artworkModifier.aspectRatio(16f / 9f).clip(artworkShape)) {
                    VideoArtwork(
                        entry.video.image, Modifier.fillMaxSize().videoZoomSource(zoomSource),
                        onPainterChange = { zoomSource?.painter = it },
                    )
                    entry.progress?.let { progress ->
                        KiraLinearProgressIndicator(
                            progress = progress,
                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
                            drawStopIndicator = {},
                        )
                    }
                }
            }
            val info: @Composable (Modifier) -> Unit = { infoModifier ->
                Column(infoModifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(entry.video.title, style = MaterialTheme.typography.titleMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    UsernameText(
                        username = entry.video.author,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        HistoryMetadata(R.drawable.ic_icon_calendar, time, stringResource(R.string.history_watched_at, time))
                        entry.positionMs?.let { position ->
                            val progress = if (entry.video.durationMs != null) stringResource(
                                R.string.history_position_duration, durationText(position), durationText(entry.video.durationMs),
                            ) else durationText(position)
                            HistoryMetadata(R.drawable.ic_icon_play, progress,
                                stringResource(R.string.history_playback_position, progress))
                        }
                    }
                }
            }
            if (maxWidth / fontScale < 300.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    artwork(Modifier.fillMaxWidth())
                    info(Modifier.fillMaxWidth())
                }
            } else {
                val artworkWidth = minOf((maxWidth - 12.dp) * 0.36f, 176.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    artwork(Modifier.width(artworkWidth))
                    info(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HistoryMetadata(@androidx.annotation.DrawableRes icon: Int, text: String, description: String) {
    Row(modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Preview(name = "History · Guest", showBackground = true)
@Preview(name = "历史记录 · 中文", locale = "zh", showBackground = true)
@Preview(name = "History · Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "History · Large text", fontScale = 1.5f, showBackground = true)
@Composable
private fun HistoryPreview() {
    KIRAKIRATheme(dynamicColor = false) {
        HistoryScreen(
            state = ContentState(),
            signedIn = false,
            ready = true,
            query = "",
            onQueryChange = {},
            onRefresh = {},
            onBack = {},
            onLogin = {},
            onOpenVideo = {},
        )
    }
}
