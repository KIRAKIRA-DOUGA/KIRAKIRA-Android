package moe.kirakira.feature.update

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import moe.kirakira.data.update.AppUpdate
import moe.kirakira.data.update.UpdateChannel
import moe.kirakira.data.update.UpdateFailure

// Synthetic releases for previews only; the URL is never requested.
internal val previewStableUpdate = AppUpdate(
    channel = UpdateChannel.STABLE,
    versionCode = 42,
    versionName = "0.5",
    commit = "a659b8b0c1d2e3f4a5b6c7d8e9f0a1b2c3d4e5f6",
    notes = "- Video pages open faster\n- Danmaku keeps its position after rotation\n- Fixed crashes on Android 8.1",
    apkUrl = "https://github.com/KIRAKIRA-DOUGA/KIRAKIRA-Android/releases/download/0.5/KIRAKIRA-0.5-release.apk",
    sha256 = "0".repeat(64),
    size = 24_000_000,
)

internal val previewCiUpdate = previewStableUpdate.copy(
    channel = UpdateChannel.CI,
    versionCode = 45,
    versionName = "0.6-ci.42",
    notes = null,
)

internal class UpdateStatusPreviewProvider : PreviewParameterProvider<UpdateStatus> {
    override val values = sequenceOf(
        UpdateStatus.Idle,
        UpdateStatus.Checking,
        UpdateStatus.UpToDate,
        UpdateStatus.Available(previewStableUpdate),
        UpdateStatus.Available(previewCiUpdate),
        UpdateStatus.Downloading(previewStableUpdate, 0.42f),
        UpdateStatus.NeedsPermission(previewStableUpdate),
        UpdateStatus.Installing(previewStableUpdate),
        UpdateStatus.Failed(UpdateFailure.NETWORK, null),
        UpdateStatus.Failed(UpdateFailure.INVALID_RELEASE, previewStableUpdate),
    )

    override fun getDisplayName(index: Int): String = values.elementAt(index).previewName
}

/** Dialog states only: the prompt never shows without a release. */
internal class UpdateDialogPreviewProvider : PreviewParameterProvider<UpdateStatus> {
    override val values = UpdateStatusPreviewProvider().values.filter { it.update != null }

    override fun getDisplayName(index: Int): String = values.elementAt(index).previewName
}

private val UpdateStatus.previewName: String
    get() = when (this) {
        is UpdateStatus.Available -> "Available · ${update.channel.key}"
        is UpdateStatus.Failed -> "Failed · ${failure.name}"
        else -> this::class.simpleName.orEmpty()
    }
