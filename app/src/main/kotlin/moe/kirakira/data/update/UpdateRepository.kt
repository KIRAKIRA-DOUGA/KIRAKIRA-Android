package moe.kirakira.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import moe.kirakira.data.settings.settingsPreferences

internal data class UpdateSettings(
    val channel: UpdateChannel,
    val autoCheck: Boolean = true,
    /** Release the user chose to skip; a newer release prompts again. */
    val ignoredVersionCode: Long = 0,
)

internal class UpdateRepository(
    context: Context,
    private val source: GitHubReleaseSource = GitHubReleaseSource(),
) {
    private val context = context.applicationContext
    private val preferences by lazy { settingsPreferences(this.context) }
    private val downloads get() = File(context.cacheDir, "updates")

    val installedVersionCode: Long by lazy {
        PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))
    }

    fun readSettings(defaultChannel: UpdateChannel) = UpdateSettings(
        channel = UpdateChannel.fromKey(preferences.getString(KEY_CHANNEL, null)) ?: defaultChannel,
        autoCheck = preferences.getBoolean(KEY_AUTO_CHECK, true),
        ignoredVersionCode = preferences.getLong(KEY_IGNORED_VERSION, 0),
    )

    fun setChannel(channel: UpdateChannel) = preferences.edit {
        putString(KEY_CHANNEL, channel.key)
        remove(KEY_LAST_CHECK_AT)
    }

    fun setAutoCheck(enabled: Boolean) = preferences.edit { putBoolean(KEY_AUTO_CHECK, enabled) }

    fun shouldAutoCheck(now: Long = System.currentTimeMillis()): Boolean {
        val last = preferences.getLong(KEY_LAST_CHECK_AT, 0L)
        return last <= 0L || now < last || now - last >= AUTO_CHECK_INTERVAL_MS
    }

    fun recordCheck(now: Long = System.currentTimeMillis()) = preferences.edit { putLong(KEY_LAST_CHECK_AT, now) }

    fun ignore(versionCode: Long) = preferences.edit { putLong(KEY_IGNORED_VERSION, versionCode) }

    /**
     * Newest release that can replace this install. The CI channel also follows stable releases, which are
     * built later in the same run sequence and therefore carry higher versionCodes than earlier CI builds.
     */
    suspend fun check(channel: UpdateChannel): AppUpdate? {
        val candidates = when (channel) {
            UpdateChannel.STABLE -> listOfNotNull(source.latest(UpdateChannel.STABLE))
            UpdateChannel.CI -> coroutineScope {
                UpdateChannel.entries.map { async { source.latest(it) } }.awaitAll().filterNotNull()
            }
        }
        val winner = candidates.maxByOrNull { it.update.versionCode }
            ?.takeIf { it.update.versionCode > installedVersionCode }
            ?: return null
        val notes = if (winner.update.channel == UpdateChannel.STABLE) source.releaseNotes(winner.tag) else null
        return winner.update.copy(notes = notes)
    }

    /** Downloads into the cache and returns the APK only after its digest, package, version and signer match. */
    suspend fun download(update: AppUpdate, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        clearDownloads()
        val file = File(downloads.apply { mkdirs() }, "${update.versionCode}.apk")
        try {
            source.download(update.apkUrl) { response ->
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                response.body.byteStream().use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > update.size) throw UpdateException(UpdateFailure.INVALID_RELEASE)
                            digest.update(buffer, 0, read)
                            try {
                                output.write(buffer, 0, read)
                            } catch (_: IOException) {
                                throw UpdateException(UpdateFailure.STORAGE)
                            }
                            onProgress(total.toFloat() / update.size)
                        }
                    }
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                if (total != update.size || hash != update.sha256) throw UpdateException(UpdateFailure.INVALID_RELEASE)
            }
            verifyArchive(file, update)
            file
        } catch (error: Throwable) {
            file.delete()
            throw error
        }
    }

    /** Removes leftovers, including the APK of an update that has since been installed. */
    suspend fun clearDownloads() {
        withContext(Dispatchers.IO) { downloads.deleteRecursively() }
    }

    private fun verifyArchive(file: File, update: AppUpdate) {
        val packageManager = context.packageManager
        val archive = packageManager.getPackageArchiveInfo(file.path, SIGNATURE_FLAGS)
        val installedSigners = packageManager.getPackageInfo(context.packageName, SIGNATURE_FLAGS).signers(current = true)
        // A rotated key keeps the installed signer in the new APK's lineage, which Android also accepts.
        if (archive == null || archive.packageName != context.packageName ||
            PackageInfoCompat.getLongVersionCode(archive) != update.versionCode ||
            installedSigners.isEmpty() || !archive.signers(current = false).containsAll(installedSigners)
        ) {
            throw UpdateException(UpdateFailure.INVALID_RELEASE)
        }
    }

    private companion object {
        const val KEY_CHANNEL = "update_channel"
        const val KEY_AUTO_CHECK = "update_auto_check"
        const val KEY_IGNORED_VERSION = "update_ignored_version_code"
        const val KEY_LAST_CHECK_AT = "update_last_check_at"
        val AUTO_CHECK_INTERVAL_MS = 24.hours.inWholeMilliseconds

        @Suppress("DEPRECATION")
        val SIGNATURE_FLAGS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
    }
}

/** SHA-256 digests of the current signers, or of the whole rotation lineage when [current] is false. */
@Suppress("DEPRECATION")
private fun PackageInfo.signers(current: Boolean): Set<String> {
    val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = signingInfo ?: return emptySet()
        when {
            info.hasMultipleSigners() -> info.apkContentsSigners.toList()
            current -> info.signingCertificateHistory.takeLast(1)
            else -> info.signingCertificateHistory.toList()
        }
    } else {
        signatures?.toList().orEmpty()
    }
    return signatures.mapTo(mutableSetOf()) { signature ->
        MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
