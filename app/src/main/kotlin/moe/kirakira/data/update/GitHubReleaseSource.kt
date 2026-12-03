package moe.kirakira.data.update

import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import moe.kirakira.core.network.sharedOkHttpClient
import moe.kirakira.core.serialization.AppJson
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** Reads the releases published by .github/scripts/publish-android.sh; see docs/release.md, 应用内更新. */
internal class GitHubReleaseSource(private val client: OkHttpClient = defaultUpdateClient()) {
    internal data class Release(val update: AppUpdate, val tag: String)

    /** Reads the channel manifest directly from GitHub Release downloads without consuming REST API quota. */
    suspend fun latest(channel: UpdateChannel): Release? {
        val manifestUrl = when (channel) {
            UpdateChannel.STABLE -> "https://github.com/$REPOSITORY/releases/latest/download/$MANIFEST_NAME"
            UpdateChannel.CI -> "https://github.com/$REPOSITORY/releases/download/ci/$MANIFEST_NAME"
        }
        val fetched = fetchManifest(manifestUrl) ?: return null
        val manifest = decode<UpdateManifestDto>(fetched.body)
        val tag = when (channel) {
            UpdateChannel.STABLE -> fetched.tag ?: manifest.versionName
            UpdateChannel.CI -> "ci"
        }
        if (manifest.schema != 1 || manifest.channel != channel.key || manifest.versionCode <= 0 ||
            !RELEASE_TAG.matches(tag) || !APK_NAME.matches(manifest.apk) ||
            !SHA256.matches(manifest.sha256) || manifest.size !in 1..MAX_APK_BYTES
        ) {
            throw UpdateException(UpdateFailure.INVALID_RELEASE)
        }
        val apkUrl = HttpUrl.Builder()
            .scheme("https")
            .host("github.com")
            .addPathSegments("$REPOSITORY/releases/download")
            .addPathSegment(tag)
            .addPathSegment(manifest.apk)
            .build()
            .toString()
            .trusted()
        return Release(
            update = AppUpdate(
                channel = channel,
                versionCode = manifest.versionCode,
                versionName = manifest.versionName,
                commit = manifest.commit,
                notes = null,
                apkUrl = apkUrl,
                sha256 = manifest.sha256,
                size = manifest.size,
            ),
            tag = tag,
        )
    }

    /** Best-effort lookup of stable release notes; degrades to null when the API is unavailable or rate-limited. */
    suspend fun releaseNotes(tag: String): String? {
        if (!RELEASE_TAG.matches(tag)) return null
        return try {
            val url = API_BASE.newBuilder()
                .addPathSegments("releases/tags")
                .addPathSegment(tag)
                .build()
                .toString()
            val release = fetch(url, MAX_API_BYTES) {
                header("Accept", "application/vnd.github+json")
                header("X-GitHub-Api-Version", "2022-11-28")
            }?.let { decode<ReleaseDto>(it) } ?: return null
            release.body?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: UpdateException) {
            null
        }
    }

    /** Streams a release asset to [consume] on the IO dispatcher; cancellation cancels the HTTP call. */
    suspend fun <T> download(url: String, consume: (Response) -> T): T =
        call(url.trusted(), {}) { response ->
            if (!response.isSuccessful) throw response.failure()
            consume(response)
        }

    private suspend fun fetchManifest(url: String): FetchedManifest? =
        call(url, {}) { response ->
            if (response.code == 404) return@call null
            if (!response.isSuccessful) throw response.failure()
            // When no published stable release exists, /releases/latest/download/... redirects to /releases HTML.
            val finalUrl = response.request.url
            if (finalUrl.host == "github.com" && !finalUrl.encodedPath.endsWith("/$MANIFEST_NAME")) {
                return@call null
            }
            val source = response.body.source()
            if (source.request(MAX_MANIFEST_BYTES + 1)) throw UpdateException(UpdateFailure.INVALID_RELEASE)
            FetchedManifest(body = source.readUtf8(), tag = extractReleaseTag(response))
        }

    private fun extractReleaseTag(response: Response): String? =
        generateSequence(response) { it.priorResponse }
            .map { it.request.url }
            .firstNotNullOfOrNull { url ->
                val segments = url.pathSegments
                if (url.isHttps && url.host == "github.com" && segments.size == 6 &&
                    segments[0] == OWNER && segments[1] == REPO &&
                    segments[2] == "releases" && segments[3] == "download" &&
                    segments[5] == MANIFEST_NAME
                ) {
                    segments[4]
                } else {
                    null
                }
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

    private class FetchedManifest(val body: String, val tag: String?)

    @Serializable
    private class ReleaseDto(val body: String? = null)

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
        val RELEASE_TAG = Regex("[0-9A-Za-z][0-9A-Za-z._-]*")
        val APK_NAME = Regex("""KIRAKIRA-[0-9A-Za-z.-]+\.apk""")
        val SHA256 = Regex("[0-9a-f]{64}")
    }
}

private const val OWNER = "KIRAKIRA-DOUGA"
private const val REPO = "KIRAKIRA-Android"
private const val REPOSITORY = "$OWNER/$REPO"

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
