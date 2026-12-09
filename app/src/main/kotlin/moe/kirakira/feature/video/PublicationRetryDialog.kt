package moe.kirakira.feature.video

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import moe.kirakira.R
import moe.kirakira.ui.components.button.KiraTextButton
import moe.kirakira.ui.components.button.KiraButton
import moe.kirakira.ui.components.overlay.KiraAlertDialog

@Composable
internal fun PublicationRetryDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCheck: () -> Unit,
    onResend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KiraAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.publication_unconfirmed_title)) },
        text = { Text(stringResource(R.string.publication_unconfirmed_message)) },
        modifier = modifier,
        actions = {
            KiraButton(onClick = onCheck, enabled = !busy) {
                Text(stringResource(R.string.publication_check))
            }
            KiraTextButton(onClick = onResend, enabled = !busy) {
                Text(stringResource(R.string.publication_resend))
            }
        },
    )
}
