package moe.kirakira.feature.update

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import moe.kirakira.R
import moe.kirakira.data.update.UpdateChannel
import moe.kirakira.data.update.UpdateFailure
import moe.kirakira.ui.components.button.FlatTextButton
import moe.kirakira.ui.components.button.ShadowButton
import moe.kirakira.ui.components.overlay.ActionDialog
import moe.kirakira.ui.components.status.SmoothLinearProgressIndicator
import moe.kirakira.ui.theme.KIRAKIRATheme

/** Release details and the install action; the download keeps running when the dialog is dismissed. */
@Composable
internal fun UpdateDialog(
    status: UpdateStatus,
    onUpdate: () -> Unit,
    onIgnore: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val update = status.update ?: return
    val busy = status is UpdateStatus.Downloading || status is UpdateStatus.Installing
    ActionDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        icon = { Icon(painterResource(R.drawable.ic_icon_download), contentDescription = null, Modifier.size(24.dp)) },
        title = { Text(stringResource(R.string.update_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.about_version, update.versionName, update.versionCode),
                    style = MaterialTheme.typography.titleSmall,
                )
                val body = update.notes
                    ?: if (update.channel == UpdateChannel.CI) {
                        stringResource(R.string.update_ci_build, update.commit.take(7))
                    } else {
                        null
                    }
                if (body != null) {
                    Text(
                        body,
                        modifier = Modifier
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState()),
                    )
                }
                when (status) {
                    is UpdateStatus.Downloading -> SmoothLinearProgressIndicator(
                        progress = status.progress,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    is UpdateStatus.NeedsPermission -> Text(stringResource(R.string.update_needs_permission))
                    is UpdateStatus.Failed -> Text(
                        stringResource(status.failure.messageRes),
                        color = MaterialTheme.colorScheme.error,
                    )

                    else -> Unit
                }
            }
        },
        actions = {
            ShadowButton(onClick = onUpdate, loading = busy) {
                Text(
                    stringResource(
                        when (status) {
                            is UpdateStatus.Failed -> R.string.update_retry
                            is UpdateStatus.NeedsPermission -> R.string.update_allow_install
                            else -> R.string.update_install
                        },
                    ),
                )
            }
            if (!busy) FlatTextButton(onClick = onIgnore) { Text(stringResource(R.string.update_ignore)) }
            FlatTextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) }
        },
    )
}

@Preview(name = "Update dialog", locale = "en")
@Preview(name = "更新弹窗", locale = "zh")
@Preview(name = "Update dialog · Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Update dialog · Large text", fontScale = 2f)
@Composable
private fun UpdateDialogPreview(@PreviewParameter(UpdateDialogPreviewProvider::class) status: UpdateStatus) {
    KIRAKIRATheme(dynamicColor = false) {
        UpdateDialog(status = status, onUpdate = {}, onIgnore = {}, onDismiss = {})
    }
}

internal val UpdateFailure.messageRes: Int
    @StringRes get() = when (this) {
        UpdateFailure.NETWORK -> R.string.update_error_network
        UpdateFailure.RATE_LIMITED -> R.string.update_error_rate_limited
        UpdateFailure.INVALID_RELEASE -> R.string.update_error_invalid
        UpdateFailure.STORAGE -> R.string.update_error_storage
        UpdateFailure.INSTALL -> R.string.update_error_install
    }
