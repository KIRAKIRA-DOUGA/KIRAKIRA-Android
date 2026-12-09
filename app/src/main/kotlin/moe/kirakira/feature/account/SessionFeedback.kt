package moe.kirakira.feature.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.kirakira.R
import moe.kirakira.core.network.ApiFailure
import moe.kirakira.data.auth.SessionState
import moe.kirakira.ui.components.button.DestructiveActionIcon
import moe.kirakira.ui.components.button.DestructiveTextButton
import moe.kirakira.ui.components.button.KiraTextButton
import moe.kirakira.ui.components.button.KiraButton
import moe.kirakira.ui.components.icon.ErrorIcon
import moe.kirakira.ui.components.overlay.KiraAlertDialog
import moe.kirakira.ui.components.status.messageRes

@Composable
internal fun SessionFeedback(
    state: SessionState,
    onDismissError: () -> Unit,
    onRetry: () -> Unit,
    onResetLocalAccounts: () -> Unit,
    onLogin: (String) -> Unit,
) {
    val error = state.error ?: return
    val isConnectionFailure = error == ApiFailure.NETWORK || error == ApiFailure.TIMEOUT
    var confirmingReset by remember(error) { mutableStateOf(false) }
    if (confirmingReset) {
        KiraAlertDialog(
            onDismissRequest = { confirmingReset = false },
            icon = { DestructiveActionIcon(R.drawable.ic_icon_delete) },
            title = { Text(stringResource(R.string.account_reset_local)) },
            text = { Text(stringResource(R.string.account_reset_local_message)) },
            actions = {
                KiraButton(
                    onClick = {
                        confirmingReset = false
                        onDismissError()
                        onResetLocalAccounts()
                    },
                    destructive = true,
                ) {
                    Text(stringResource(R.string.account_remove))
                }
                KiraTextButton(
                    contentPadding = ButtonDefaults.ContentPadding,
                    onClick = { confirmingReset = false },
                ) { Text(stringResource(R.string.account_cancel)) }
            },
        )
        return
    }
    KiraAlertDialog(
        onDismissRequest = onDismissError,
        icon = { ErrorIcon() },
        title = {
            val title = when (error) {
                ApiFailure.NETWORK -> R.string.account_connection_error_title
                ApiFailure.TIMEOUT -> R.string.account_connection_timeout_title
                ApiFailure.SERVER, ApiFailure.INVALID_RESPONSE, ApiFailure.REJECTED,
                ApiFailure.CONTENT_UNAVAILABLE, ApiFailure.SESSION_EXPIRED, ApiFailure.RATE_LIMITED, ApiFailure.DAILY_LIMIT,
                ApiFailure.STORAGE, ApiFailure.STORAGE_FULL,
                ApiFailure.STORAGE_DATA -> R.string.account_session_problem
            }
            Text(stringResource(title))
        },
        text = {
            val message = if (isConnectionFailure) {
                R.string.account_connection_error_message
            } else if (error == ApiFailure.REJECTED) {
                R.string.account_session_unverified
            } else {
                error.messageRes()
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.accounts.find { it.profile.uuid == state.failedAccountUuid }?.let {
                    Text(it.profile.displayName)
                }
                Text(stringResource(message))
            }
        },
        actions = {
            val needsLogin = error == ApiFailure.SESSION_EXPIRED || error == ApiFailure.REJECTED
            val retry = {
                onDismissError()
                onRetry()
            }
            if (needsLogin) {
                KiraButton(
                    onClick = {
                        val email = state.accounts.find { it.profile.uuid == state.failedAccountUuid }
                            ?.profile?.email.orEmpty()
                        onDismissError()
                        onLogin(email)
                    },
                ) { Text(stringResource(R.string.auth_sign_in)) }
                KiraTextButton(
                    onClick = retry,
                    contentPadding = ButtonDefaults.ContentPadding,
                ) {
                    Text(stringResource(R.string.auth_retry))
                }
            } else {
                KiraButton(onClick = retry) {
                    Text(stringResource(R.string.auth_retry))
                }
            }
            if (error.isStorageFailure) {
                DestructiveTextButton(
                    contentPadding = ButtonDefaults.ContentPadding,
                    onClick = { confirmingReset = true },
                ) { Text(stringResource(R.string.account_reset_local)) }
            }
            KiraTextButton(
                onClick = onDismissError,
                contentPadding = ButtonDefaults.ContentPadding,
            ) {
                val label = if (isConnectionFailure) R.string.account_continue else R.string.account_cancel
                Text(stringResource(label))
            }
        },
    )
}
