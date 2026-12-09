package moe.kirakira.feature.auth

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import moe.kirakira.R
import moe.kirakira.data.auth.VerificationCodeFormat
import moe.kirakira.ui.components.form.AccountFlowDefaults
import moe.kirakira.ui.components.form.AccountFlowSection
import moe.kirakira.ui.components.form.KiraTextField
import moe.kirakira.ui.components.form.FormButtonEdge
import moe.kirakira.ui.components.form.FormTextButton
import moe.kirakira.ui.components.form.LocalTextFieldEdits
import moe.kirakira.ui.components.form.ObserveTextFieldBinding
import moe.kirakira.ui.components.form.KiraOtpInputField
import moe.kirakira.ui.components.form.KiraOtpInputType
import moe.kirakira.ui.components.form.KiraPasswordTextField
import moe.kirakira.ui.components.form.TextFieldBinding
import moe.kirakira.ui.components.form.accountFlowCodeTextStyle
import moe.kirakira.ui.components.form.rememberBoundTextField

@Composable
internal fun AuthForm(
    state: AuthUiState,
    passwordVisible: Boolean,
    emailFocusRequester: FocusRequester,
    focusRequesters: Map<AuthField, FocusRequester>,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onPasswordVisibilityChange: () -> Unit,
    onFieldChange: (AuthField, String) -> Unit,
    onSubmit: () -> Unit,
    onResend: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AccountFlowDefaults.FieldSpacing)) {
        when (state.step) {
            AuthStep.LOGIN, AuthStep.REGISTER_CREDENTIALS -> {
                LoginForm(
                    state = state,
                    passwordVisible = passwordVisible,
                    emailFocusRequester = emailFocusRequester,
                    passwordFocusRequester = focusRequesters.getValue(AuthField.PASSWORD),
                    onEmailChange = onEmailChange,
                    onPasswordChange = onPasswordChange,
                    onPasswordVisibilityChange = onPasswordVisibilityChange,
                    onSubmit = onSubmit,
                    isActive = isActive,
                )
                if (state.step == AuthStep.REGISTER_CREDENTIALS) {
                    AuthTextField(
                        editor = rememberBoundTextField(state.confirmPassword, { onFieldChange(AuthField.CONFIRM_PASSWORD, it) }, state.canEdit && isActive),
                        label = R.string.auth_confirm_password,
                        enabled = state.canEdit && isActive,
                        modifier = Modifier.focusRequester(focusRequesters.getValue(AuthField.CONFIRM_PASSWORD)),
                        errorRes = state.fieldErrors[AuthField.CONFIRM_PASSWORD],
                        keyboardType = KeyboardType.Password,
                        secret = true,
                    )
                    AuthTextField(
                        editor = rememberBoundTextField(state.passwordHint, { onFieldChange(AuthField.PASSWORD_HINT, it) }, state.canEdit && isActive),
                        label = R.string.auth_password_hint,
                        enabled = state.canEdit && isActive,
                        modifier = Modifier.focusRequester(focusRequesters.getValue(AuthField.PASSWORD_HINT)),
                        errorRes = state.fieldErrors[AuthField.PASSWORD_HINT],
                        onSubmit = onSubmit,
                    )
                }
            }
            AuthStep.REGISTER_INVITATION -> {
                AuthTextField(
                    editor = rememberBoundTextField(state.invitation, { onFieldChange(AuthField.INVITATION, it) }, state.canEdit && isActive),
                    label = R.string.auth_invitation,
                    enabled = state.canEdit && isActive,
                    modifier = Modifier.focusRequester(focusRequesters.getValue(AuthField.INVITATION)),
                    errorRes = state.fieldErrors[AuthField.INVITATION],
                    onSubmit = onSubmit,
                )
            }
            AuthStep.REGISTER_PROFILE -> {
                AuthTextField(
                    editor = rememberBoundTextField(state.username, { onFieldChange(AuthField.USERNAME, it) }, state.canEdit && isActive),
                    label = R.string.auth_username,
                    enabled = state.canEdit && isActive,
                    modifier = Modifier.focusRequester(focusRequesters.getValue(AuthField.USERNAME))
                        .semantics { contentType = ContentType.NewUsername },
                    errorRes = state.fieldErrors[AuthField.USERNAME],
                )
                AuthTextField(
                    editor = rememberBoundTextField(state.nickname, { onFieldChange(AuthField.NICKNAME, it) }, state.canEdit && isActive),
                    label = R.string.auth_nickname,
                    enabled = state.canEdit && isActive,
                    modifier = Modifier.focusRequester(focusRequesters.getValue(AuthField.NICKNAME)),
                    errorRes = state.fieldErrors[AuthField.NICKNAME],
                    onSubmit = onSubmit,
                )
            }
            AuthStep.FORGOT_EMAIL -> {
                AuthTextField(
                    editor = rememberBoundTextField(state.email, onEmailChange, state.canEdit && isActive),
                    label = R.string.auth_email,
                    enabled = state.canEdit && isActive,
                    modifier = Modifier.focusRequester(emailFocusRequester).semantics {
                        contentType = ContentType.EmailAddress
                    },
                    keyboardType = KeyboardType.Email,
                    errorRes = state.fieldErrors[AuthField.EMAIL],
                    onSubmit = onSubmit,
                )
            }
            AuthStep.LOGIN_EMAIL, AuthStep.LOGIN_TOTP, AuthStep.REGISTER_VERIFY, AuthStep.RESET_PASSWORD -> {
                var recoveryInput by remember { mutableStateOf(false) }
                val useRecoveryInput = state.step == AuthStep.LOGIN_TOTP && (recoveryInput || state.code.length > VerificationCodeFormat.BACKUP.length)
                val focusManager = LocalFocusManager.current
                Column(verticalArrangement = Arrangement.spacedBy(AccountFlowDefaults.SectionSpacing)) {
                    if (state.step == AuthStep.RESET_PASSWORD) {
                        Column(verticalArrangement = Arrangement.spacedBy(AccountFlowDefaults.FieldSpacing)) {
                            AuthTextField(
                                editor = rememberBoundTextField(state.password, onPasswordChange, state.canEdit && isActive),
                                label = R.string.auth_new_password,
                                enabled = state.canEdit && isActive,
                                modifier = Modifier.focusRequester(focusRequesters.getValue(AuthField.PASSWORD)),
                                errorRes = state.fieldErrors[AuthField.PASSWORD],
                                keyboardType = KeyboardType.Password,
                                secret = true,
                            )
                            AuthTextField(
                                editor = rememberBoundTextField(state.confirmPassword, { onFieldChange(AuthField.CONFIRM_PASSWORD, it) }, state.canEdit && isActive),
                                label = R.string.auth_confirm_password,
                                enabled = state.canEdit && isActive,
                                modifier = Modifier.focusRequester(focusRequesters.getValue(AuthField.CONFIRM_PASSWORD)),
                                errorRes = state.fieldErrors[AuthField.CONFIRM_PASSWORD],
                                keyboardType = KeyboardType.Password,
                                secret = true,
                                onNext = { focusRequesters.getValue(AuthField.CODE).requestFocus() },
                            )
                        }
                    }
                    AccountFlowSection(
                        title = null,
                        supportingContent = state.email.takeIf { it.isNotBlank() }?.let { email ->
                            {
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        actionContent = if (state.step != AuthStep.LOGIN_TOTP) {
                            {
                                FormTextButton(
                                    onClick = onResend,
                                    loading = state.resending,
                                    enabled = state.canEdit && isActive && state.resendSeconds == 0,
                                    edge = FormButtonEdge.END,
                                ) {
                                    Text(
                                        if (state.resendSeconds > 0) {
                                            stringResource(R.string.auth_resend_countdown, state.resendSeconds)
                                        } else {
                                            stringResource(R.string.auth_resend)
                                        },
                                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                    ) {
                        val allowRecoveryCode = state.step == AuthStep.LOGIN_TOTP
                        val edits = LocalTextFieldEdits.current
                        val codeBinding = remember(edits) { TextFieldBinding(state.code) }
                        ObserveTextFieldBinding(
                            binding = codeBinding,
                            text = state.code,
                            onEdit = { code ->
                                if (allowRecoveryCode && VerificationCodeFormat.RECOVERY.isValid(code)) {
                                    recoveryInput = true
                                }
                                onFieldChange(AuthField.CODE, code)
                            },
                            enabled = state.canEdit && isActive,
                            normalize = String::trim,
                        )
                        if (useRecoveryInput) {
                            AuthTextField(
                                editor = codeBinding.editor,
                                label = R.string.security_recovery_code,
                                enabled = state.canEdit && isActive,
                                modifier = Modifier.focusRequester(focusRequesters.getValue(AuthField.CODE)),
                                textStyle = accountFlowCodeTextStyle(),
                                keyboardType = KeyboardType.Ascii,
                                errorRes = state.fieldErrors[AuthField.CODE],
                                onSubmit = onSubmit,
                            )
                        } else {
                            val codeLabel = if (state.step == AuthStep.LOGIN_TOTP) {
                                R.string.auth_totp_code
                            } else {
                                R.string.auth_verification_code
                            }
                            KiraOtpInputField(
                                state = codeBinding.editor,
                                label = stringResource(codeLabel),
                                enabled = state.canEdit && isActive,
                                modifier = Modifier
                                    .focusRequester(focusRequesters.getValue(AuthField.CODE))
                                    .testTag("auth_field_$codeLabel"),
                                error = state.fieldErrors[AuthField.CODE]?.let { stringResource(it) },
                                inputType = if (state.step == AuthStep.LOGIN_TOTP) {
                                    KiraOtpInputType.ALPHANUMERIC
                                } else {
                                    KiraOtpInputType.NUMERIC
                                },
                                allowRecoveryCode = allowRecoveryCode,
                                onDone = onSubmit,
                            )
                        }
                        if (state.step == AuthStep.LOGIN_TOTP) {
                            FormTextButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    recoveryInput = !useRecoveryInput
                                    codeBinding.replace("")
                                    onFieldChange(AuthField.CODE, "")
                                },
                                enabled = state.canEdit && isActive,
                                edge = FormButtonEdge.START,
                            ) {
                                Text(
                                    stringResource(
                                        if (useRecoveryInput) R.string.auth_use_verification_code
                                        else R.string.auth_use_recovery_code,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
            AuthStep.TOTP_HELP, AuthStep.SAVE_SESSION, AuthStep.SAVE_PASSWORD_RESET -> Unit
        }
    }
}

@Composable
private fun AuthTextField(
    editor: TextFieldState,
    @StringRes label: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    keyboardType: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
    @StringRes errorRes: Int? = null,
    onSubmit: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
) {
    val focus = LocalFocusManager.current
    val fieldModifier = modifier
        .fillMaxWidth()
        .testTag("auth_field_$label")
    val error = errorRes?.let { stringResource(it) }
    val options = KeyboardOptions(
        autoCorrectEnabled = false,
        keyboardType = keyboardType,
        imeAction = if (onSubmit != null) ImeAction.Done else ImeAction.Next,
    )
    val actions = KeyboardActionHandler {
        if (enabled) {
            if (onSubmit != null) onSubmit() else if (onNext != null) onNext() else focus.moveFocus(FocusDirection.Next)
        }
    }
    if (secret) {
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(enabled) { visible = false }
        KiraPasswordTextField(
            state = editor,
            passwordVisible = visible,
            onPasswordVisibilityChange = { visible = !visible },
            modifier = fieldModifier.semantics { contentType = ContentType.NewPassword },
            enabled = enabled,
            errorMessage = error,
            keyboardOptions = options,
            onKeyboardAction = actions,
            label = { Text(stringResource(label)) },
        )
    } else {
        KiraTextField(
            state = editor,
            modifier = fieldModifier,
            label = { Text(stringResource(label)) },
            textStyle = textStyle,
            enabled = enabled,
            lineLimits = TextFieldLineLimits.SingleLine,
            errorMessage = error,
            keyboardOptions = options,
            onKeyboardAction = actions,
        )
    }
}
