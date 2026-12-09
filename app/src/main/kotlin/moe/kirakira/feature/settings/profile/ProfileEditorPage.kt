package moe.kirakira.feature.settings.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.kirakira.R
import moe.kirakira.ui.components.button.DestructiveActionIcon
import moe.kirakira.ui.components.button.KiraTextButton
import moe.kirakira.ui.components.button.KiraButton
import moe.kirakira.ui.components.form.TextFieldEdits
import moe.kirakira.ui.components.overlay.KiraAlertDialog

@Composable
internal fun ProfileEditorPage(
    model: ProfileEditorViewModel,
    edits: TextFieldEdits,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onDiscardConfirmed: () -> Unit = onBack,
    onDiscardCancelled: () -> Unit = {},
) {
    val state by model.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources by rememberUpdatedState(LocalResources.current)
    var pickerRevision by rememberSaveable { mutableStateOf<Long?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        model.prepareAvatar(uri, pickerRevision)
        pickerRevision = null
    }
    LaunchedEffect(model) { model.clearStaleImageCache() }
    LaunchedEffect(state.confirmDiscard) {
        if (!state.confirmDiscard) onDiscardCancelled()
    }
    LaunchedEffect(state.message) {
        state.message?.let { message ->
            model.dismissMessage()
            snackbar.showSnackbar(resources.getString(message))
        }
    }
    fun cancelDiscard() {
        model.dismissDiscard()
        onDiscardCancelled()
    }
    if (state.confirmDiscard) KiraAlertDialog(
        onDismissRequest = ::cancelDiscard,
        icon = { DestructiveActionIcon(R.drawable.ic_icon_edit) },
        title = { Text(stringResource(R.string.profile_discard_title)) },
        text = { Text(stringResource(when {
            state.saveUnconfirmed -> R.string.write_leave_confirmation_message
            state.completionOnly -> R.string.profile_saved_pending
            else -> R.string.profile_discard_message
        })) },
        actions = {
            KiraButton(
                onClick = {
                    model.dismissDiscard()
                    onDiscardConfirmed()
                },
                destructive = true,
            ) { Text(stringResource(R.string.profile_discard)) }
            KiraTextButton(
                contentPadding = ButtonDefaults.ContentPadding,
                onClick = ::cancelDiscard,
            ) {
                Text(stringResource(R.string.profile_keep_editing))
            }
        },
    )
    val source = state.cropSource
    val editorState = rememberSaveableStateHolder()
    if (source != null) {
        AvatarCropScreen(state, model::cancelCrop, model::beginCrop, model::cropLoaded, model::finishCrop,
            model::rememberCropViewport, model::claimCrop,
            snackbar = snackbar)
    } else editorState.SaveableStateProvider("editor") {
        ProfileEditorScreen(
            state = state,
            edits = edits,
            onBack = { if (model.requestBack()) onBack() },
            onLogin = onLogin, onRetry = model::load, onSave = model::save, onEdit = model::edit,
            onPickAvatar = {
                pickerRevision = model.accountRevision
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onAddLabel = model::addLabel, onRemoveLabel = model::removeLabel, snackbar = snackbar,
        )
    }
}
