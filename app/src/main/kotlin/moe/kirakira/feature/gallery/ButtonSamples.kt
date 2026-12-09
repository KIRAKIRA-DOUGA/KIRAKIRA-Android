package moe.kirakira.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.kirakira.R
import moe.kirakira.ui.components.button.DestructiveTextButton
import moe.kirakira.ui.components.button.KiraTextButton
import moe.kirakira.ui.components.button.FollowButton
import moe.kirakira.ui.components.button.KiraButton
import moe.kirakira.ui.components.button.KiraFilledIconButton
import moe.kirakira.ui.components.button.KiraFilledTonalButton
import moe.kirakira.ui.components.button.KiraFilledTonalIconButton
import moe.kirakira.ui.components.button.KiraFloatingActionButton
import moe.kirakira.ui.components.button.KiraToggleButton
import moe.kirakira.ui.components.button.pressToRoundButtonShapes
import moe.kirakira.ui.components.selection.KiraSwitch
import moe.kirakira.ui.components.selection.KiraSegmentedControl

@Composable
internal fun TextButtonSamples(onFeedback: (String) -> Unit) {
    val clickedMessage = stringResource(R.string.component_gallery_button_clicked)
    val click = { onFeedback(clickedMessage) }
    SampleSection(R.string.component_gallery_variant_styles) {
        SampleRow {
            KiraButton(onClick = click) { Text(stringResource(R.string.component_gallery_button_filled)) }
            KiraFilledTonalButton(onClick = click) { Text(stringResource(R.string.component_gallery_button_tonal)) }
            OutlinedButton(onClick = click, shapes = pressToRoundButtonShapes()) {
                Text(stringResource(R.string.component_gallery_button_outlined))
            }
            KiraButton(onClick = click, destructive = true) {
                Text(stringResource(R.string.component_gallery_button_destructive))
            }
            KiraTextButton(onClick = click) { Text(stringResource(R.string.component_gallery_button_text)) }
            DestructiveTextButton(onClick = click) {
                Text(stringResource(R.string.component_gallery_button_destructive_text))
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_disabled) {
        SampleRow {
            KiraButton(onClick = {}, enabled = false) {
                Text(stringResource(R.string.component_gallery_button_disabled_filled))
            }
            KiraFilledTonalButton(onClick = {}, enabled = false) {
                Text(stringResource(R.string.component_gallery_button_disabled_tonal))
            }
            OutlinedButton(onClick = {}, enabled = false, shapes = pressToRoundButtonShapes()) {
                Text(stringResource(R.string.component_gallery_button_disabled_outlined))
            }
            KiraButton(onClick = {}, enabled = false, destructive = true) {
                Text(stringResource(R.string.component_gallery_button_disabled_destructive))
            }
            KiraTextButton(onClick = {}, enabled = false) {
                Text(stringResource(R.string.component_gallery_button_disabled_text))
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_loading) {
        SampleRow {
            KiraButton(onClick = click, enabled = false, loading = true) {
                Text(stringResource(R.string.component_gallery_button_submit))
            }
            KiraFilledTonalButton(onClick = click, loading = true) {
                Text(stringResource(R.string.component_gallery_button_confirm))
            }
            KiraTextButton(onClick = click, loading = true) {
                Text(stringResource(R.string.component_gallery_button_save))
            }
            KiraButton(onClick = click, destructive = true, loading = true) {
                Text(stringResource(R.string.component_gallery_button_destructive))
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_sizes) {
        val sizes = listOf(
            ButtonDefaults.MinHeight to R.string.component_gallery_size_small,
            ButtonDefaults.MediumContainerHeight to R.string.component_gallery_size_medium,
            ButtonDefaults.LargeContainerHeight to R.string.component_gallery_size_large,
        )
        sizes.forEach { (height, labelRes) ->
            val label = stringResource(labelRes)
            SampleRow {
                KiraButton(
                    onClick = click,
                    modifier = Modifier.heightIn(min = height),
                    shapes = pressToRoundButtonShapes(height),
                    contentPadding = ButtonDefaults.contentPaddingFor(height),
                ) {
                    Text(label, style = ButtonDefaults.textStyleFor(height))
                }
                KiraTextButton(
                    onClick = click,
                    modifier = Modifier.heightIn(min = height),
                    shapes = pressToRoundButtonShapes(height),
                    contentPadding = ButtonDefaults.contentPaddingFor(height),
                ) {
                    Text(label, style = ButtonDefaults.textStyleFor(height))
                }
            }
        }
    }
}

@Composable
internal fun IconButtonSamples(onFeedback: (String) -> Unit) {
    val clickedMessage = stringResource(R.string.component_gallery_button_clicked)
    val click = { onFeedback(clickedMessage) }
    SampleSection(R.string.component_gallery_variant_styles) {
        SampleRow {
            KiraFilledIconButton(onClick = click) {
                SampleIcon(description = stringResource(R.string.component_gallery_icon_button_filled))
            }
            KiraFilledTonalIconButton(onClick = click) {
                SampleIcon(description = stringResource(R.string.component_gallery_icon_button_tonal))
            }
            OutlinedIconButton(onClick = click, shape = CircleShape) {
                SampleIcon(description = stringResource(R.string.component_gallery_icon_button_outlined))
            }
            IconButton(onClick = click) {
                SampleIcon(description = stringResource(R.string.component_gallery_icon_button_standard))
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_disabled) {
        SampleRow {
            KiraFilledIconButton(onClick = {}, enabled = false) {
                SampleIcon(description = stringResource(R.string.component_gallery_icon_button_disabled_filled))
            }
            KiraFilledTonalIconButton(onClick = {}, enabled = false) {
                SampleIcon(description = stringResource(R.string.component_gallery_icon_button_disabled_tonal))
            }
            IconButton(onClick = {}, enabled = false) {
                SampleIcon(description = stringResource(R.string.component_gallery_icon_button_disabled_standard))
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_loading) {
        KiraFilledIconButton(onClick = click, loading = true) {
            Icon(painterResource(R.drawable.ic_icon_send), stringResource(R.string.component_gallery_sending))
        }
    }
    SampleSection(R.string.component_gallery_variant_toolbar) {
        KiraFilledTonalIconButton(
            onClick = click,
            modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()),
            shapes = IconButtonShapes(IconButtonDefaults.filledShape, IconButtonDefaults.filledShape),
        ) {
            Icon(painterResource(R.drawable.ic_custom_rotate_right), stringResource(R.string.profile_rotate))
        }
    }
}

@Composable
internal fun FabSample(onFeedback: (String) -> Unit) {
    val clickedMessage = stringResource(R.string.component_gallery_fab_clicked)
    KiraFloatingActionButton(onClick = { onFeedback(clickedMessage) }) {
        SampleIcon(description = stringResource(R.string.component_gallery_fab_add))
    }
}

@Composable
internal fun ToggleButtonSamples() {
    var toggled by rememberSaveable { mutableStateOf(false) }
    var toggledWithIcon by rememberSaveable { mutableStateOf(false) }
    var iconToggled by rememberSaveable { mutableStateOf(false) }
    val toggleOff = stringResource(R.string.component_gallery_toggle_off)
    val toggleOn = stringResource(R.string.component_gallery_toggle_on)
    val disabledUnchecked = stringResource(R.string.component_gallery_toggle_disabled_unchecked)
    val disabledChecked = stringResource(R.string.component_gallery_toggle_disabled_checked)
    SampleSection(R.string.component_gallery_variant_text_only) {
        SampleRow {
            KiraToggleButton(checked = toggled, onCheckedChange = { toggled = it }) { checked ->
                Text(if (checked) toggleOn else toggleOff)
            }
            KiraToggleButton(checked = false, onCheckedChange = {}, enabled = false) { Text(disabledUnchecked) }
            KiraToggleButton(checked = true, onCheckedChange = {}, enabled = false) { Text(disabledChecked) }
        }
    }
    SampleSection(R.string.component_gallery_variant_icon_and_text) {
        val label = stringResource(R.string.video_save)
        SampleRow {
            KiraToggleButton(
                checked = toggledWithIcon,
                onCheckedChange = { toggledWithIcon = it },
                icon = { ToggleSampleIcon() },
            ) { Text(label) }
            KiraToggleButton(
                checked = false,
                onCheckedChange = {},
                enabled = false,
                icon = { ToggleSampleIcon() },
            ) { Text(disabledUnchecked) }
            KiraToggleButton(
                checked = true,
                onCheckedChange = {},
                enabled = false,
                icon = { ToggleSampleIcon() },
            ) { Text(disabledChecked) }
        }
    }
    SampleSection(R.string.component_gallery_variant_icon_only) {
        val label = stringResource(R.string.video_save)
        SampleRow {
            FilledIconToggleButton(checked = iconToggled, onCheckedChange = { iconToggled = it }) {
                ToggleSampleIcon(label)
            }
            FilledIconToggleButton(checked = false, onCheckedChange = {}, enabled = false) {
                ToggleSampleIcon(label)
            }
            FilledIconToggleButton(checked = true, onCheckedChange = {}, enabled = false) {
                ToggleSampleIcon(label)
            }
        }
    }
    LoadingButtonSamples { checked, loading, onChange ->
        KiraToggleButton(checked = checked, loading = loading, onCheckedChange = onChange) {
            Text(if (it) toggleOn else toggleOff)
        }
    }
}

@Composable
private fun ToggleSampleIcon(contentDescription: String? = null) {
    Icon(painterResource(R.drawable.ic_icon_star), contentDescription = contentDescription)
}

@Composable
internal fun FollowButtonSamples() {
    var following by rememberSaveable { mutableStateOf(false) }
    SampleSection(R.string.component_gallery_variant_availability) {
        SampleRow {
            FollowButton(following = following, onFollowingChange = { following = it })
            FollowButton(following = true, onFollowingChange = {}, enabled = false)
            FollowButton(following = false, onFollowingChange = {}, enabled = false)
        }
    }
    LoadingButtonSamples { checked, loading, onChange ->
        FollowButton(following = checked, loading = loading, onFollowingChange = onChange)
    }
}

@Composable
private fun LoadingButtonSamples(content: @Composable (Boolean, Boolean, (Boolean) -> Unit) -> Unit) {
    SampleSection(R.string.component_gallery_variant_after_loading) {
        SimulatedLoadingButton(updateDuringLoading = false, content = content)
    }
    SampleSection(R.string.component_gallery_variant_during_loading) {
        SimulatedLoadingButton(updateDuringLoading = true, content = content)
    }
}

@Composable
private fun SimulatedLoadingButton(
    updateDuringLoading: Boolean,
    content: @Composable (Boolean, Boolean, (Boolean) -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var checked by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    SampleRow {
        content(checked, loading) { target ->
            if (!loading) {
                loading = true
                scope.launch {
                    try {
                        delay(600)
                        if (updateDuringLoading) checked = target
                        delay(600)
                        if (!updateDuringLoading) checked = target
                    } finally {
                        loading = false
                    }
                }
            }
        }
    }
}

@Composable
internal fun SegmentedSample(parentContainerColor: Color, modifier: Modifier = Modifier) {
    var enabled by rememberSaveable { mutableStateOf(true) }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SampleRow {
            Row(
                modifier = Modifier.align(Alignment.CenterVertically),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.component_gallery_segmented_enable))
                KiraSwitch(checked = enabled, onCheckedChange = { enabled = it })
            }
            KiraTextButton(onClick = { selected = null }, enabled = selected != null) {
                Text(stringResource(R.string.component_gallery_segmented_clear))
            }
        }
        KiraSegmentedControl(
            parentContainerColor = parentContainerColor,
            items = listOf(
                R.string.component_gallery_segmented_list,
                R.string.component_gallery_segmented_grid,
                R.string.component_gallery_segmented_tiles,
            ),
            selected = selected,
            onSelectedChange = { selected = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        ) { labelRes ->
            Text(stringResource(labelRes))
        }
    }
}
