package moe.kirakira.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import moe.kirakira.R
import moe.kirakira.ui.components.button.DestructiveActionIcon
import moe.kirakira.ui.components.button.KiraTextButton
import moe.kirakira.ui.components.button.KiraButton
import moe.kirakira.ui.components.list.ConnectedListGroup
import moe.kirakira.ui.components.list.connectedListItemShapes
import moe.kirakira.ui.components.overlay.KiraAlertDialog
import moe.kirakira.ui.components.overlay.KiraMenuDivider
import moe.kirakira.ui.components.overlay.KiraDropdownMenu
import moe.kirakira.ui.components.overlay.KiraMenuDefaults
import moe.kirakira.ui.components.selection.KiraRadioButton

internal enum class ComponentOverlay { PLAIN, ICON, DANGER, CHOICE, LONG_BUTTONS, THREE_ACTIONS, MENU, SHEET }

@Composable
internal fun DialogSamples(option: Int, onOpen: (ComponentOverlay) -> Unit) {
    SampleSection(R.string.component_gallery_variant_standard_dialogs) {
        SampleRow {
            KiraTextButton(onClick = { onOpen(ComponentOverlay.PLAIN) }) {
                Text(stringResource(R.string.component_gallery_dialog_plain))
            }
            KiraTextButton(onClick = { onOpen(ComponentOverlay.ICON) }) {
                Text(stringResource(R.string.component_gallery_dialog_icon))
            }
            KiraTextButton(onClick = { onOpen(ComponentOverlay.DANGER) }) {
                Text(stringResource(R.string.component_gallery_dialog_danger))
            }
            KiraTextButton(onClick = { onOpen(ComponentOverlay.CHOICE) }) {
                Text(stringResource(R.string.component_gallery_dialog_choice))
            }
        }
        Text(stringResource(R.string.component_gallery_current_option, option + 1))
    }
    SampleSection(R.string.component_gallery_variant_dialog_actions) {
        SampleRow {
            KiraTextButton(onClick = { onOpen(ComponentOverlay.LONG_BUTTONS) }) {
                Text(stringResource(R.string.component_gallery_dialog_long_buttons))
            }
            KiraTextButton(onClick = { onOpen(ComponentOverlay.THREE_ACTIONS) }) {
                Text(stringResource(R.string.component_gallery_dialog_three_actions))
            }
        }
    }
}

@Composable
internal fun MenuSample(
    expanded: Boolean,
    option: Int,
    onExpandedChange: (Boolean) -> Unit,
    onChoose: (Int) -> Unit,
    onFeedback: (String) -> Unit,
) {
    val closedMessage = stringResource(R.string.component_gallery_menu_closed)
    Box {
        KiraTextButton(onClick = { onExpandedChange(true) }) {
            Text(stringResource(R.string.component_gallery_menu_open))
        }
        KiraDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                onExpandedChange(false)
                onFeedback(closedMessage)
            },
        ) {
            val colors = KiraMenuDefaults.itemColors()
            val shapes = KiraMenuDefaults.itemShapes()
            repeat(4) { index ->
                if (index == 2) KiraMenuDivider()
                SelectableDropdownMenuItem(
                    selected = option == index,
                    enabled = index != 3,
                    text = {
                        Text(
                            if (index == 3) stringResource(R.string.component_gallery_menu_disabled_option)
                            else stringResource(R.string.component_gallery_menu_option, index + 1),
                        )
                    },
                    onClick = { onChoose(index) },
                    shapes = shapes,
                    colors = colors,
                )
            }
        }
    }
    Text(stringResource(R.string.component_gallery_current_option, option + 1))
}

@Composable
internal fun SheetSample(onOpen: () -> Unit) {
    KiraTextButton(onClick = onOpen) { Text(stringResource(R.string.component_gallery_sheet_open)) }
}

@Composable
internal fun SnackbarSamples(onFeedback: (String) -> Unit, onSnackbarAction: () -> Unit) {
    val sampleMessage = stringResource(R.string.component_gallery_snackbar_sample_message)
    SampleRow {
        KiraTextButton(onClick = { onFeedback(sampleMessage) }) {
            Text(stringResource(R.string.component_gallery_snackbar_standard))
        }
        KiraTextButton(onClick = onSnackbarAction) {
            Text(stringResource(R.string.component_gallery_snackbar_with_action))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ComponentOverlayHost(
    overlay: ComponentOverlay?,
    option: Int,
    onOptionChange: (Int) -> Unit,
    onClose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draftOption by remember(overlay) { mutableIntStateOf(option) }
    val resources = LocalResources.current
    when (overlay) {
        ComponentOverlay.SHEET -> ModalBottomSheet(
            onDismissRequest = { onClose(resources.getString(R.string.component_gallery_sheet_closed)) },
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.component_gallery_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                ConnectedListGroup {
                    repeat(3) { index ->
                        SegmentedListItem(
                            shapes = connectedListItemShapes(index, 3),
                            leadingContent = { SampleIcon() },
                            content = { Text(stringResource(R.string.component_gallery_sheet_item, index + 1)) },
                        )
                    }
                }
                KiraButton(
                    onClick = { onClose(resources.getString(R.string.component_gallery_sheet_completed)) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.component_gallery_sheet_done))
                }
            }
        }
        ComponentOverlay.PLAIN, ComponentOverlay.ICON, ComponentOverlay.DANGER, ComponentOverlay.CHOICE,
        ComponentOverlay.LONG_BUTTONS, ComponentOverlay.THREE_ACTIONS -> {
            val danger = overlay == ComponentOverlay.DANGER
            val choice = overlay == ComponentOverlay.CHOICE
            val longButtons = overlay == ComponentOverlay.LONG_BUTTONS
            KiraAlertDialog(
                onDismissRequest = { onClose(resources.getString(R.string.component_gallery_dialog_cancelled)) },
                modifier = modifier,
                title = {
                    Text(
                        stringResource(
                            when (overlay) {
                                ComponentOverlay.ICON -> R.string.component_gallery_dialog_icon_title
                                ComponentOverlay.DANGER -> R.string.component_gallery_dialog_danger_title
                                ComponentOverlay.CHOICE -> R.string.component_gallery_dialog_choice_title
                                ComponentOverlay.LONG_BUTTONS -> R.string.component_gallery_dialog_long_buttons
                                ComponentOverlay.THREE_ACTIONS -> R.string.component_gallery_dialog_three_actions
                                else -> R.string.component_gallery_dialog_plain_title
                            },
                        ),
                    )
                },
                icon = when (overlay) {
                    ComponentOverlay.DANGER -> ({ DestructiveActionIcon(R.drawable.ic_icon_delete) })
                    ComponentOverlay.ICON -> ({
                        Icon(
                            painter = painterResource(R.drawable.ic_icon_info),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    })
                    else -> null
                },
                text = {
                    Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                        if (choice) {
                            Column(Modifier.selectableGroup()) {
                                repeat(3) { index ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().selectable(
                                            selected = draftOption == index,
                                            role = Role.RadioButton,
                                            onClick = { draftOption = index },
                                        ),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        KiraRadioButton(draftOption == index, onClick = null)
                                        Text(stringResource(R.string.component_gallery_menu_option, index + 1))
                                    }
                                }
                            }
                        } else {
                            Text(
                                stringResource(
                                    if (danger) R.string.component_gallery_dialog_body_danger
                                    else R.string.component_gallery_dialog_body_sample,
                                ),
                            )
                        }
                    }
                },
                actions = {
                    KiraButton(
                        onClick = {
                            if (choice) {
                                onOptionChange(draftOption)
                                onClose(
                                    resources.getString(
                                        R.string.component_gallery_option_selected_feedback,
                                        draftOption + 1,
                                    ),
                                )
                            } else {
                                onClose(resources.getString(R.string.component_gallery_dialog_confirmed))
                            }
                        },
                        destructive = danger,
                    ) {
                        Text(
                            stringResource(
                                if (longButtons) R.string.component_gallery_dialog_confirm_long
                                else R.string.component_gallery_dialog_confirm,
                            ),
                        )
                    }
                    if (overlay == ComponentOverlay.THREE_ACTIONS) {
                        KiraTextButton(
                            onClick = { onClose(resources.getString(R.string.component_gallery_dialog_later_feedback)) },
                            contentPadding = ButtonDefaults.ContentPadding,
                        ) { Text(stringResource(R.string.component_gallery_dialog_later)) }
                    }
                    KiraTextButton(
                        onClick = { onClose(resources.getString(R.string.component_gallery_dialog_cancelled)) },
                        contentPadding = ButtonDefaults.ContentPadding,
                    ) {
                        Text(
                            stringResource(
                                if (longButtons) R.string.component_gallery_dialog_cancel_long
                                else R.string.component_gallery_dialog_cancel,
                            ),
                        )
                    }
                },
            )
        }
        ComponentOverlay.MENU, null -> Unit
    }
}
