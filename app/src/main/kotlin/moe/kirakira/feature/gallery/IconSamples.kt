package moe.kirakira.feature.gallery

import android.content.ClipData
import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import moe.kirakira.R
import moe.kirakira.feature.settings.SettingsDefaults
import moe.kirakira.ui.components.form.KiraTextField
import moe.kirakira.ui.components.form.KiraTextFieldDefaults
import moe.kirakira.ui.components.scaffold.StatusBarScrollToTopEffect
import moe.kirakira.ui.components.selection.KiraChipDefaults
import moe.kirakira.ui.components.selection.KiraSegmentedControl
import moe.kirakira.ui.components.status.ContentUnavailablePresentation
import moe.kirakira.ui.components.status.ContentUnavailableState
import moe.kirakira.ui.components.status.ContentUnavailable
import moe.kirakira.ui.theme.ThemeColorDefaults
import moe.kirakira.ui.theme.interactiveCardShadow

private enum class GalleryIconGroup(val prefix: String, @param:StringRes val labelRes: Int) {
    CERASUS("ic_icon_", R.string.component_gallery_icon_group_cerasus),
    CUSTOM("ic_custom_", R.string.component_gallery_icon_group_custom),
    SYMBOL("ic_symbol_", R.string.component_gallery_icon_group_symbol),
}

private enum class IconPreviewSize(val dp: Dp, val dpValue: Int) {
    SMALL(18.dp, 18),
    MEDIUM(24.dp, 24),
    LARGE(32.dp, 32),
}

private data class GalleryIconEntry(
    @param:DrawableRes val resId: Int,
    val resourceName: String,
    val shortName: String,
    val group: GalleryIconGroup,
)

private fun loadGalleryIcons(resources: Resources): List<GalleryIconEntry> =
    buildList {
        for (resId in GalleryIconResIds) {
            // getResourceEntryName reads resources.arsc by ID and avoids getIdentifier Safe Mode.
            val name = try {
                resources.getResourceEntryName(resId)
            } catch (_: Resources.NotFoundException) {
                null
            } ?: continue
            val group = GalleryIconGroup.entries.firstOrNull { name.startsWith(it.prefix) } ?: continue
            add(
                GalleryIconEntry(
                    resId = resId,
                    resourceName = name,
                    shortName = name.removePrefix(group.prefix),
                    group = group,
                ),
            )
        }
    }.sortedWith(compareBy({ it.group.ordinal }, { it.shortName }))

@Composable
internal fun IconLibraryContent(
    padding: PaddingValues,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val allIcons = remember(resources) { loadGalleryIcons(resources) }
    val countsByGroup = remember(allIcons) { allIcons.groupingBy { it.group }.eachCount() }
    val queryState = rememberTextFieldState()
    var selectedGroup by rememberSaveable { mutableStateOf<GalleryIconGroup?>(null) }
    var previewSize by rememberSaveable { mutableStateOf(IconPreviewSize.MEDIUM) }

    val query = queryState.text.toString().trim().lowercase()
    val filtered = remember(allIcons, selectedGroup, query) {
        allIcons.filter { entry ->
            (selectedGroup == null || entry.group == selectedGroup) &&
                (query.isEmpty() || entry.shortName.lowercase().contains(query) ||
                    entry.resourceName.lowercase().contains(query))
        }
    }
    val grouped = remember(filtered) {
        GalleryIconGroup.entries.mapNotNull { group ->
            val items = filtered.filter { it.group == group }
            if (items.isEmpty()) null else group to items
        }
    }

    val gridState = rememberLazyGridState()
    StatusBarScrollToTopEffect(gridState)
    val direction = LocalLayoutDirection.current
    val minTileWidth = 104.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val pageBackgroundColor = ThemeColorDefaults.settingsBackgroundColor()
    val chipColors = KiraChipDefaults.filterColors(pageBackgroundColor)
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier.fillMaxSize().consumeWindowInsets(padding),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minTileWidth),
            state = gridState,
            modifier = Modifier.widthIn(max = 800.dp).fillMaxSize(),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(direction) + SettingsDefaults.HorizontalPadding,
                end = padding.calculateEndPadding(direction) + SettingsDefaults.HorizontalPadding,
                top = padding.calculateTopPadding() + SettingsDefaults.TopPadding,
                bottom = padding.calculateBottomPadding() + SettingsDefaults.BottomPadding,
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "search", span = { GridItemSpan(maxLineSpan) }, contentType = "search") {
                KiraTextField(
                    state = queryState,
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    colors = KiraTextFieldDefaults.colors(pageBackgroundColor),
                    placeholder = { Text(stringResource(R.string.component_gallery_icon_filter_placeholder)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_icon_search),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = if (queryState.text.isNotEmpty()) {
                        {
                            IconButton(onClick = { queryState.clearText() }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_icon_close),
                                    contentDescription = stringResource(R.string.search_clear),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            }
            item(key = "filters", span = { GridItemSpan(maxLineSpan) }, contentType = "filters") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedGroup == null,
                        onClick = { selectedGroup = null },
                        label = { Text(stringResource(R.string.component_gallery_icon_filter_all, allIcons.size)) },
                        shape = CircleShape,
                        colors = chipColors,
                        border = null,
                    )
                    GalleryIconGroup.entries.forEach { group ->
                        val count = countsByGroup[group] ?: 0
                        if (count > 0) {
                            FilterChip(
                                selected = selectedGroup == group,
                                onClick = { selectedGroup = if (selectedGroup == group) null else group },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.component_gallery_icon_group_count,
                                            stringResource(group.labelRes),
                                            count,
                                        ),
                                    )
                                },
                                shape = CircleShape,
                                colors = chipColors,
                                border = null,
                            )
                        }
                    }
                }
            }
            item(key = "controls", span = { GridItemSpan(maxLineSpan) }, contentType = "controls") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.component_gallery_icon_count,
                            filtered.size,
                            filtered.size,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurfaceVariant,
                    )
                    KiraSegmentedControl(
                        items = IconPreviewSize.entries,
                        selected = previewSize,
                        onSelectedChange = { previewSize = it },
                        parentContainerColor = pageBackgroundColor,
                    ) { size ->
                        Text(stringResource(R.string.component_gallery_size_dp, size.dpValue))
                    }
                }
            }
            if (grouped.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                    ContentUnavailable(
                        state = ContentUnavailableState.EMPTY,
                        title = stringResource(R.string.component_gallery_icon_empty),
                        description = null,
                        iconRes = R.drawable.ic_icon_search,
                        presentation = ContentUnavailablePresentation.INLINE,
                    )
                }
            } else {
                grouped.forEach { (group, groupIcons) ->
                    item(key = "heading_${group.name}", span = { GridItemSpan(maxLineSpan) }, contentType = "heading") {
                        Text(
                            text = stringResource(
                                R.string.component_gallery_icon_group_count,
                                stringResource(group.labelRes),
                                groupIcons.size,
                            ),
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    items(groupIcons, key = { it.resId }, contentType = { "icon" }) { entry ->
                        IconGalleryTile(
                            entry = entry,
                            iconSize = previewSize.dp,
                            onClick = {
                                val reference = "R.drawable.${entry.resourceName}"
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipEntry(ClipData.newPlainText(entry.resourceName, reference)),
                                    )
                                    onFeedback(resources.getString(R.string.component_gallery_icon_copied, reference))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IconGalleryTile(
    entry: GalleryIconEntry,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().interactiveCardShadow(shape, colors.surface, interactionSource),
        shape = shape,
        color = colors.surface,
        shadowElevation = 0.dp,
        interactionSource = interactionSource,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier.height(36.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(entry.resId),
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = colors.onSurface,
                )
            }
            Text(
                text = entry.shortName,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
