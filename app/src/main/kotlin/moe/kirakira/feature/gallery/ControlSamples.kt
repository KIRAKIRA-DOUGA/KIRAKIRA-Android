package moe.kirakira.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.byValue
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.roundToInt
import moe.kirakira.R
import moe.kirakira.ui.components.form.CharacterCount
import moe.kirakira.ui.components.form.KiraTextField
import moe.kirakira.ui.components.form.KiraTextFieldDefaults
import moe.kirakira.ui.components.form.KiraOtpInputField
import moe.kirakira.ui.components.form.KiraPasswordTextField
import moe.kirakira.ui.components.list.ConnectedListGroup
import moe.kirakira.ui.components.list.connectedListItemShapes
import moe.kirakira.ui.components.selection.KiraChipDefaults
import moe.kirakira.ui.components.selection.KiraCheckbox
import moe.kirakira.ui.components.selection.KiraSwitch
import moe.kirakira.ui.components.selection.KiraRadioButton
import moe.kirakira.ui.components.selection.KiraSlider
import moe.kirakira.ui.components.status.KiraCircularProgressIndicator
import moe.kirakira.ui.components.status.KiraLinearProgressIndicator
import moe.kirakira.ui.theme.ThemeColorDefaults

@Composable
internal fun SwitchSamples() {
    var checked by rememberSaveable { mutableStateOf(false) }
    val switchDesc = stringResource(R.string.component_gallery_switch_desc)
    val disabledDesc = stringResource(R.string.component_gallery_switch_disabled_desc)
    SampleRow {
        KiraSwitch(
            checked = checked,
            onCheckedChange = { checked = it },
            modifier = Modifier.semantics { contentDescription = switchDesc },
        )
        KiraSwitch(
            checked = true,
            onCheckedChange = {},
            enabled = false,
            modifier = Modifier.semantics { contentDescription = disabledDesc },
        )
    }
}

@Composable
internal fun CheckboxSamples() {
    var checked by rememberSaveable { mutableStateOf(false) }
    val checkboxDesc = stringResource(R.string.component_gallery_checkbox_desc)
    val disabledDesc = stringResource(R.string.component_gallery_checkbox_disabled_desc)
    SampleRow {
        KiraCheckbox(
            checked = checked,
            onCheckedChange = { checked = it },
            modifier = Modifier.semantics { contentDescription = checkboxDesc },
        )
        KiraCheckbox(
            checked = true,
            onCheckedChange = {},
            enabled = false,
            modifier = Modifier.semantics { contentDescription = disabledDesc },
        )
    }
}

@Composable
internal fun RadioSamples() {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.selectableGroup()) {
        repeat(2) { index ->
            Row(
                modifier = Modifier.fillMaxWidth().selectable(
                    selected = selected == index,
                    onClick = { selected = index },
                    role = Role.RadioButton,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KiraRadioButton(selected = selected == index, onClick = null)
                Text(stringResource(R.string.component_gallery_radio_option, index + 1))
            }
        }
    }
}

@Composable
internal fun SliderSamples() {
    var continuous by rememberSaveable { mutableFloatStateOf(0.4f) }
    var stepped by rememberSaveable { mutableFloatStateOf(0.5f) }
    val continuousDesc = stringResource(R.string.component_gallery_slider_continuous_desc)
    val discreteDesc = stringResource(R.string.component_gallery_slider_discrete_desc)
    SampleSection(R.string.component_gallery_variant_continuous) {
        SamplePercent(continuous)
        SampleSlider(
            value = continuous,
            onValueChange = { continuous = it },
            modifier = Modifier.semantics { contentDescription = continuousDesc },
        )
    }
    SampleSection(R.string.component_gallery_variant_discrete) {
        SamplePercent(stepped)
        SampleSlider(
            value = stepped,
            onValueChange = { stepped = it },
            steps = 3,
            modifier = Modifier.semantics { contentDescription = discreteDesc },
        )
    }
}

@Composable
internal fun InputSamples(component: GalleryComponent, parentContainerColor: Color) {
    var showError by rememberSaveable { mutableStateOf(false) }
    val editor = remember(component) { TextFieldState() }
    val colors = KiraTextFieldDefaults.colors(parentContainerColor)
    if (component == GalleryComponent.TEXT_FIELD) {
        val textError = stringResource(R.string.component_gallery_text_field_error)
        SampleSection(R.string.component_gallery_variant_editable) {
            InputErrorToggle(showError) { showError = it }
            KiraTextField(
                state = editor,
                inputTransformation = InputTransformation.byValue { _, proposed -> proposed.take(SAMPLE_TEXT_LIMIT) },
                modifier = Modifier.fillMaxWidth(),
                colors = colors,
                label = { Text(stringResource(R.string.component_gallery_text_field_label)) },
                errorMessage = if (showError) textError else null,
                supportingText = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (showError) {
                            Text(textError, Modifier.weight(1f))
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        CharacterCount(count = editor.text.length, limit = SAMPLE_TEXT_LIMIT)
                    }
                },
            )
        }
        SampleSection(R.string.component_gallery_variant_read_only_disabled) {
            val readOnlyText = stringResource(R.string.component_gallery_text_field_read_only_value)
            val disabledText = stringResource(R.string.component_gallery_text_field_disabled_value)
            KiraTextField(
                state = remember(readOnlyText) { TextFieldState(readOnlyText) }, readOnly = true,
                modifier = Modifier.fillMaxWidth(), colors = colors,
                label = { Text(stringResource(R.string.component_gallery_text_field_read_only_label)) },
            )
            KiraTextField(
                state = remember(disabledText) { TextFieldState(disabledText) }, enabled = false,
                modifier = Modifier.fillMaxWidth(), colors = colors,
                label = { Text(stringResource(R.string.component_gallery_text_field_disabled_label)) },
            )
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InputErrorToggle(showError) { showError = it }
            when (component) {
                GalleryComponent.PASSWORD -> {
                    var visible by remember { mutableStateOf(false) }
                    val lifecycle = LocalLifecycleOwner.current.lifecycle
                    DisposableEffect(lifecycle) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_STOP) visible = false
                        }
                        lifecycle.addObserver(observer)
                        onDispose { lifecycle.removeObserver(observer) }
                    }
                    KiraPasswordTextField(
                        state = editor,
                        passwordVisible = visible, onPasswordVisibilityChange = { visible = !visible },
                        modifier = Modifier.fillMaxWidth(), colors = colors,
                        label = { Text(stringResource(R.string.component_gallery_password_label)) },
                        errorMessage = if (showError) stringResource(R.string.component_gallery_password_error) else null,
                    )
                }
                GalleryComponent.OTP -> KiraOtpInputField(
                    state = editor,
                    label = stringResource(R.string.component_gallery_otp_label),
                    enabled = true,
                    modifier = Modifier.fillMaxWidth(),
                    error = if (showError) stringResource(R.string.component_gallery_otp_error) else null,
                    colors = colors,
                )
                else -> error("Not an input sample: $component")
            }
        }
    }
}

private const val SAMPLE_TEXT_LIMIT = 200

@Composable
private fun InputErrorToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.component_gallery_show_error), Modifier.weight(1f))
        KiraSwitch(checked, onCheckedChange = null, onDragCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun ProgressSamples() {
    var progress by rememberSaveable { mutableFloatStateOf(0.4f) }
    SampleSection(R.string.component_gallery_variant_indeterminate) {
        SampleRow {
            val sizes = listOf(40 to 4.dp, 24 to 2.dp, 20 to 2.5.dp)
            sizes.forEach { (size, strokeWidth) ->
                SampleLabeledItem(stringResource(R.string.component_gallery_size_dp, size), minPreviewHeight = 40.dp) {
                    KiraCircularProgressIndicator(Modifier.size(size.dp), strokeWidth = strokeWidth)
                }
            }
        }
        KiraLinearProgressIndicator(Modifier.fillMaxWidth())
    }
    SampleSection(R.string.component_gallery_variant_determinate) {
        val determinateDesc = stringResource(R.string.component_gallery_progress_determinate_desc)
        SamplePercent(progress)
        KiraCircularProgressIndicator(progress = progress, modifier = Modifier.size(40.dp))
        KiraLinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
        SampleSlider(
            value = progress,
            onValueChange = { progress = it },
            modifier = Modifier.semantics { contentDescription = determinateDesc },
        )
    }
}

@Composable
internal fun ConnectedListSamples() {
    var switched by rememberSaveable { mutableStateOf(false) }
    var checked by rememberSaveable { mutableStateOf(false) }
    val switchDesc = stringResource(R.string.component_gallery_connected_list_switch_desc)
    val checkboxDesc = stringResource(R.string.component_gallery_connected_list_checkbox_desc)
    SampleSection(R.string.component_gallery_variant_single_item) {
        ConnectedListGroup {
            SegmentedListItem(
                shapes = connectedListItemShapes(0, 1),
                leadingContent = { SampleIcon() },
                supportingContent = { Text(stringResource(R.string.component_gallery_connected_list_single_supporting)) },
                content = { Text(stringResource(R.string.component_gallery_connected_list_single_title)) },
            )
        }
    }
    SampleSection(R.string.component_gallery_variant_grouped_items) {
        ConnectedListGroup {
            repeat(3) { index ->
                SegmentedListItem(
                    shapes = connectedListItemShapes(index, 3),
                    leadingContent = { SampleIcon() },
                    supportingContent = { Text(stringResource(R.string.component_gallery_connected_list_item_supporting)) },
                    trailingContent = {
                        when (index) {
                            0 -> KiraSwitch(
                                switched, { switched = it },
                                modifier = Modifier.semantics { contentDescription = switchDesc },
                            )
                            1 -> KiraCheckbox(
                                checked, { checked = it },
                                modifier = Modifier.semantics { contentDescription = checkboxDesc },
                            )
                            else -> Text(stringResource(R.string.component_gallery_connected_list_trailing))
                        }
                    },
                    content = { Text(stringResource(R.string.component_gallery_connected_list_item_title, index + 1)) },
                )
            }
        }
    }
}

@Composable
internal fun ChipSamples(parentContainerColor: Color, onFeedback: (String) -> Unit) {
    val chipContainerColor = ThemeColorDefaults.controlContainerColor(parentContainerColor)
    var filter by rememberSaveable { mutableStateOf(false) }
    var chip by rememberSaveable { mutableStateOf(true) }
    val assistClicked = stringResource(R.string.component_gallery_chip_assist_clicked)
    val suggestionClicked = stringResource(R.string.component_gallery_chip_suggestion_clicked)
    SampleRow {
        AssistChip(
            onClick = { onFeedback(assistClicked) },
            label = { Text(stringResource(R.string.component_gallery_chip_assist)) },
            shape = CircleShape,
            border = null,
            colors = AssistChipDefaults.assistChipColors(
                containerColor = chipContainerColor,
                labelColor = MaterialTheme.colorScheme.onSurface,
                leadingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                trailingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        SuggestionChip(
            onClick = { onFeedback(suggestionClicked) },
            label = { Text(stringResource(R.string.component_gallery_chip_suggestion)) },
            shape = CircleShape,
            border = null,
            colors = SuggestionChipDefaults.suggestionChipColors(
                containerColor = chipContainerColor,
                labelColor = MaterialTheme.colorScheme.onSurface,
                iconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        FilterChip(selected = filter, onClick = { filter = !filter },
            shape = CircleShape, border = null,
            label = { Text(stringResource(R.string.component_gallery_chip_filter)) },
            colors = KiraChipDefaults.filterColors(parentContainerColor))
        InputChip(selected = chip, onClick = { chip = !chip },
            shape = CircleShape, border = null,
            label = { Text(stringResource(R.string.component_gallery_chip_input)) },
            colors = KiraChipDefaults.inputColors(parentContainerColor))
        FilterChip(selected = true, onClick = {}, enabled = false,
            label = { Text(stringResource(R.string.component_gallery_chip_disabled)) },
            shape = CircleShape, border = null)
    }
}

@Composable
private fun SamplePercent(value: Float) {
    Text(
        text = stringResource(R.string.component_gallery_percent, (value * 100).roundToInt()),
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun SampleSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
) {
    val slider = rememberSliderState(value = value, steps = steps)
    SideEffect { slider.value = value }
    KiraSlider(state = slider, onValueChange = onValueChange, modifier = modifier)
}
