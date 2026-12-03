package moe.kirakira.data.update

import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import moe.kirakira.core.network.sharedOkHttpClient
import moe.kirakira.core.serialization.AppJson
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** Reads the releases published by .github/scripts/publish-android.sh; see docs/release.md, 应用内更新. */
internal class GitHubReleaseSource(private val client: OkHttpClient = defaultUpdateClient()) {
    suspend fun latest(channel: UpdateChannel): AppUpdate? {
        val path = when (channel) {
            UpdateChannel.STABLE -> "releases/latest"
            UpdateChannel.CI -> "releases/tags/ci"
        }
        val release = fetch(API_BASE.newBuilder().addPathSegments(path).build().toString(), MAX_API_BYTES) {
            header("Accept", "application/vnd.github+json")
            header("X-GitHub-Api-Version", "2022-11-28")
        }?.let { decode<ReleaseDto>(it) } ?: return null
        val assets = release.assets.filter { it.state == "uploaded" }
        // A release without the manifest predates the updater or is still being published.
        val manifestAsset = assets.firstOrNull { it.name == MANIFEST_NAME } ?: return null
        val manifest = fetch(manifestAsset.downloadUrl.trusted(), MAX_MANIFEST_BYTES)
            ?.let { decode<UpdateManifestDto>(it) } ?: return null
        val apk = assets.firstOrNull { it.name == manifest.apk }
        if (manifest.schema != 1 || manifest.channel != channel.key || manifest.versionCode <= 0 ||
            !APK_NAME.matches(manifest.apk) || !SHA256.matches(manifest.sha256) || manifest.size !in 1..MAX_APK_BYTES ||
            apk == null || apk.size != manifest.size ||
            (apk.digest != null && apk.digest != "sha256:${manifest.sha256}")
        ) {
            throw UpdateException(UpdateFailure.INVALID_RELEASE)
        }
        return AppUpdate(
            channel = channel,
            versionCode = manifest.versionCode,
            versionName = manifest.versionName,
            commit = manifest.commit,
            notes = release.body?.trim()?.takeIf { channel == UpdateChannel.STABLE && it.isNotEmpty() },
            apkUrl = apk.downloadUrl.trusted(),
            sha256 = manifest.sha256,
            size = manifest.size,
        )
    }

    /** Streams a release asset to [consume] on the IO dispatcher; cancellation cancels the HTTP call. */
    suspend fun <T> download(url: String, consume: (Response) -> T): T =
        call(url.trusted(), {}) { response ->
            if (!response.isSuccessful) throw response.failure()
            consume(response)
        }

    private suspend fun fetch(url: String, limit: Long, headers: Request.Builder.() -> Unit = {}): String? =
        call(url, headers) { response ->
            if (response.code == 404) return@call null
            if (!response.isSuccessful) throw response.failure()
            val source = response.body.source()
            if (source.request(limit + 1)) throw UpdateException(UpdateFailure.INVALID_RELEASE)
            source.readUtf8()
        }

    private suspend fun <T> call(url: String, headers: Request.Builder.() -> Unit, block: (Response) -> T): T =
        withContext(Dispatchers.IO) {
            val call = client.newCall(Request.Builder().url(url).header("User-Agent", USER_AGENT).apply(headers).build())
            val job = currentCoroutineContext().job
            val cancellation = job.invokeOnCompletion { if (job.isCancelled) call.cancel() }
            try {
                call.execute().use(block)
            } catch (error: IOException) {
                ensureActive()
                throw UpdateException(
                    if (error is UntrustedHostException) UpdateFailure.INVALID_RELEASE else UpdateFailure.NETWORK,
                )
            } finally {
                cancellation.dispose()
            }
        }

    private inline fun <reified T> decode(text: String): T = try {
        AppJson.decodeFromString<T>(text)
    } catch (_: SerializationException) {
        throw UpdateException(UpdateFailure.INVALID_RELEASE)
    } catch (_: IllegalArgumentException) {
        throw UpdateException(UpdateFailure.INVALID_RELEASE)
    }

    private fun Response.failure() = UpdateException(
        // GitHub answers unauthenticated rate limiting with 403 or 429.
        if (code == 403 || code == 429) UpdateFailure.RATE_LIMITED
        else if (code >= 500) UpdateFailure.NETWORK
        else UpdateFailure.INVALID_RELEASE,
    )

    @Serializable
    private class ReleaseDto(val body: String? = null, val assets: List<AssetDto> = emptyList())

    @Serializable
    private class AssetDto(
        val name: String,
        val state: String,
        val size: Long,
        @SerialName("browser_download_url") val downloadUrl: String,
        val digest: String? = null,
    )

    @Serializable
    private class UpdateManifestDto(
        val schema: Int,
        val channel: String,
        val versionCode: Long,
        val versionName: String,
        val apk: String,
        val sha256: String,
        val size: Long,
        val commit: String,
    )

    private companion object {
        const val MANIFEST_NAME = "update.json"
        const val USER_AGENT = "KIRAKIRA-Android"
        const val MAX_API_BYTES = 1_048_576L
        const val MAX_MANIFEST_BYTES = 16_384L
        const val MAX_APK_BYTES = 512L * 1024 * 1024
        val API_BASE = "https://api.github.com/repos/$REPOSITORY/".toHttpUrl()
        val APK_NAME = Regex("""KIRAKIRA-[0-9A-Za-z.-]+\.apk""")
        val SHA256 = Regex("[0-9a-f]{64}")
    }
}

private const val REPOSITORY = "KIRAKIRA-DOUGA/KIRAKIRA-Android"

/** Release assets must come from this repository; anything else is treated as a tampered release. */
private fun String.trusted(): String {
    val url = toHttpUrlOrNull()
    if (url == null || !url.isHttps || url.host != "github.com" ||
        !url.encodedPath.startsWith("/$REPOSITORY/releases/download/")
    ) {
        throw UpdateException(UpdateFailure.INVALID_RELEASE)
    }
    return this
}

private class UntrustedHostException : IOException()

/** Asset downloads redirect from github.com to GitHub's storage hosts; every hop must stay on HTTPS GitHub hosts. */
private val trustedHosts = setOf(
    "api.github.com",
    "github.com",
    "objects.githubusercontent.com",
    "release-assets.githubusercontent.com",
)

private fun defaultUpdateClient(): OkHttpClient = sharedOkHttpClient.newBuilder()
    .connectTimeout(15.seconds)
    .readTimeout(30.seconds)
    .followRedirects(true)
    .followSslRedirects(false)
    .addNetworkInterceptor { chain ->
        val url = chain.request().url
        if (!url.isHttps || url.host !in trustedHosts) throw UntrustedHostException()
        chain.proceed(chain.request())
    }
    .build()
