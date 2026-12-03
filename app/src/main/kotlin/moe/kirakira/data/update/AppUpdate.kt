package moe.kirakira.data.update

import moe.kirakira.BuildConfig

/** GitHub release channels. Both share one versionCode sequence, so codes compare across channels. */
internal enum class UpdateChannel(val key: String) {
    STABLE("stable"),
    CI("ci"),
    ;

    companion object {
        fun fromKey(key: String?): UpdateChannel? = entries.firstOrNull { it.key == key }
    }
}

/** Channel this APK was published to; null for local, debug and store builds that cannot update in place. */
internal val installedUpdateChannel: UpdateChannel? = UpdateChannel.fromKey(BuildConfig.UPDATE_CHANNEL)

internal data class AppUpdate(
    val channel: UpdateChannel,
    val versionCode: Long,
    val versionName: String,
    val commit: String,
    /** Release notes of stable releases; CI releases only carry generated download links. */
    val notes: String?,
    internal val apkUrl: String,
    internal val sha256: String,
    internal val size: Long,
)

internal enum class UpdateFailure { NETWORK, RATE_LIMITED, INVALID_RELEASE, STORAGE, INSTALL }

/** Sanitized failure: never carries URLs or response bodies. */
internal class UpdateException(val failure: UpdateFailure) : Exception(failure.name)
