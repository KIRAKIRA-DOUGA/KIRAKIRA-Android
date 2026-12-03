package moe.kirakira.feature.settings.about

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import moe.kirakira.R
import moe.kirakira.data.update.UpdateChannel
import moe.kirakira.data.update.UpdateSettings
import moe.kirakira.feature.settings.SettingsDefaults
import moe.kirakira.feature.settings.SettingsItem
import moe.kirakira.feature.settings.SettingsRadioItem
import moe.kirakira.feature.settings.SettingsSection
import moe.kirakira.feature.settings.SettingsSwitchItem
import moe.kirakira.feature.update.UpdateStatus
import moe.kirakira.feature.update.UpdateStatusPreviewProvider
import moe.kirakira.feature.update.UpdateUiState
import moe.kirakira.feature.update.messageRes
import moe.kirakira.ui.components.status.IndeterminateCircularProgressIndicator
import moe.kirakira.ui.theme.KIRAKIRATheme
import moe.kirakira.ui.theme.ThemeColorDefaults

/** Update check, automatic check and channel rows; absent in builds that cannot update in place. */
@Composable
internal fun AboutUpdateSection(
    state: UpdateUiState,
    onCheck: () -> Unit,
    onOpenUpdate: () -> Unit,
    onAutoCheckChange: (Boolean) -> Unit,
    onChannelChange: (UpdateChannel) -> Unit,
) {
    val status = state.status
    SettingsSection(title = stringResource(R.string.update_section)) {
        SettingsItem(
            title = stringResource(R.string.update_check),
            icon = R.drawable.ic_icon_download,
            index = 0,
            count = 2,
            supporting = when (status) {
                UpdateStatus.Idle -> null
                UpdateStatus.Checking -> stringResource(R.string.update_checking)
                UpdateStatus.UpToDate -> stringResource(R.string.update_up_to_date)
                is UpdateStatus.Available -> stringResource(R.string.update_available, status.update.versionName)
                is UpdateStatus.NeedsPermission -> stringResource(R.string.update_needs_permission)
                is UpdateStatus.Downloading -> stringResource(R.string.update_downloading, (status.progress * 100).toInt())
                is UpdateStatus.Installing -> stringResource(R.string.update_installing)
                is UpdateStatus.Failed -> stringResource(status.failure.messageRes)
            },
            onClick = if (status.update != null) onOpenUpdate else onCheck,
            enabled = status != UpdateStatus.Checking,
            trailing = if (status == UpdateStatus.Checking) {
                { IndeterminateCircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) }
            } else null,
        )
        SettingsSwitchItem(
            title = stringResource(R.string.update_auto_check),
            icon = R.drawable.ic_icon_history,
            supporting = stringResource(R.string.update_auto_check_summary),
            checked = state.settings.autoCheck,
            onCheckedChange = onAutoCheckChange,
            index = 1,
            count = 2,
        )
    }
    SettingsSection(title = stringResource(R.string.update_channel), contentModifier = Modifier.selectableGroup()) {
        UpdateChannel.entries.forEachIndexed { index, channel ->
            SettingsRadioItem(
                title = stringResource(
                    when (channel) {
                        UpdateChannel.STABLE -> R.string.update_channel_stable
                        UpdateChannel.CI -> R.string.update_channel_ci
                    },
                ),
                supporting = stringResource(
                    when (channel) {
                        UpdateChannel.STABLE -> R.string.update_channel_stable_summary
                        UpdateChannel.CI -> R.string.update_channel_ci_summary
                    },
                ),
                selected = state.settings.channel == channel,
                onClick = { onChannelChange(channel) },
                index = index,
                count = UpdateChannel.entries.size,
            )
        }
    }
}

@Preview(name = "About updates", locale = "en", showBackground = true)
@Preview(name = "关于 · 更新", locale = "zh", showBackground = true)
@Preview(name = "About updates · Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun AboutUpdateSectionPreview(@PreviewParameter(UpdateStatusPreviewProvider::class) status: UpdateStatus) {
    KIRAKIRATheme(dynamicColor = false) {
        Column(
            modifier = Modifier
                .background(ThemeColorDefaults.settingsBackgroundColor())
                .padding(SettingsDefaults.HorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsDefaults.SectionSpacing),
        ) {
            AboutUpdateSection(
                state = UpdateUiState(UpdateSettings(channel = UpdateChannel.CI), status),
                onCheck = {},
                onOpenUpdate = {},
                onAutoCheckChange = {},
                onChannelChange = {},
            )
        }
    }
}
