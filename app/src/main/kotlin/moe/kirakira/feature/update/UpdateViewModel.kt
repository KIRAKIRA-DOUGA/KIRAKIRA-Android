package moe.kirakira.feature.update

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.kirakira.core.system.PackageInstallGateway
import moe.kirakira.core.system.PackageInstallResult
import moe.kirakira.data.update.AppUpdate
import moe.kirakira.data.update.UpdateChannel
import moe.kirakira.data.update.UpdateException
import moe.kirakira.data.update.UpdateFailure
import moe.kirakira.data.update.UpdateRepository
import moe.kirakira.data.update.UpdateSettings
import moe.kirakira.data.update.installedUpdateChannel

internal sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Available(override val update: AppUpdate) : UpdateStatus
    data class Downloading(override val update: AppUpdate, val progress: Float) : UpdateStatus
    data class NeedsPermission(override val update: AppUpdate) : UpdateStatus
    data class Installing(override val update: AppUpdate) : UpdateStatus
    data class Failed(val failure: UpdateFailure, override val update: AppUpdate?) : UpdateStatus

    val update: AppUpdate? get() = null
}

internal data class UpdateUiState(
    val settings: UpdateSettings,
    val status: UpdateStatus = UpdateStatus.Idle,
    val promptVisible: Boolean = false,
)

/** Host-scoped so the launch prompt and the About page share one check and one download. */
internal class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = UpdateRepository(application)
    private val installer = PackageInstallGateway(application)
    private val mutableState = MutableStateFlow<UpdateUiState?>(null)

    /** Null while settings load and in builds that cannot update in place. */
    val state = mutableState.asStateFlow()
    private val settingsIntents = Channel<Intent>(Channel.BUFFERED)

    /** System settings to open so the user can allow this app to install updates. */
    val settingsRequests = settingsIntents.receiveAsFlow()
    private var job: Job? = null
    private var apk: Pair<Long, File>? = null

    init {
        installedUpdateChannel?.let { channel ->
            viewModelScope.launch {
                val (settings, shouldAutoCheck) = withContext(Dispatchers.IO) {
                    repository.readSettings(channel) to repository.shouldAutoCheck()
                }
                mutableState.value = UpdateUiState(settings)
                launch { installer.results.collect(::onInstallResult) }
                repository.clearDownloads()
                if (settings.autoCheck && shouldAutoCheck) check(userInitiated = false)
            }
        }
    }

    fun check() = check(userInitiated = true)

    private fun check(userInitiated: Boolean) {
        val current = mutableState.value ?: return
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            setStatus(UpdateStatus.Checking)
            val status = try {
                repository.check(current.settings.channel)?.let(UpdateStatus::Available) ?: UpdateStatus.UpToDate
            } catch (error: UpdateException) {
                // A failed launch check stays silent; the About page offers a manual retry.
                if (userInitiated) UpdateStatus.Failed(error.failure, null) else UpdateStatus.Idle
            }
            // Failures start the cooldown too, so a rate-limited network is not retried on every launch.
            repository.recordCheck()
            mutableState.update { state ->
                val update = status.update
                state?.copy(
                    status = status,
                    promptVisible = update != null &&
                        (userInitiated || update.versionCode != state.settings.ignoredVersionCode),
                )
            }
        }
    }

    fun install() {
        val status = mutableState.value?.status
        val update = status?.update ?: return
        if (job?.isActive == true || status is UpdateStatus.Installing) return
        job = viewModelScope.launch {
            try {
                val file = apk?.takeIf { it.first == update.versionCode && it.second.exists() }?.second
                    ?: download(update)
                commit(update, file)
            } catch (error: UpdateException) {
                setStatus(UpdateStatus.Failed(error.failure, update))
            }
        }
    }

    private suspend fun download(update: AppUpdate): File {
        setStatus(UpdateStatus.Downloading(update, 0f))
        var percent = 0
        return repository.download(update) { progress ->
            // Publish whole percents only, so a fast download does not recompose per buffer.
            val next = (progress * 100).toInt()
            if (next != percent) {
                percent = next
                setStatus(UpdateStatus.Downloading(update, progress))
            }
        }.also { apk = update.versionCode to it }
    }

    private suspend fun commit(update: AppUpdate, file: File) {
        if (!installer.canRequestInstalls()) {
            setStatus(UpdateStatus.NeedsPermission(update))
            settingsIntents.send(installer.unknownSourcesSettingsIntent())
            return
        }
        setStatus(UpdateStatus.Installing(update))
        try {
            installer.install(file)
        } catch (_: IOException) {
            throw UpdateException(UpdateFailure.INSTALL)
        } catch (_: SecurityException) {
            throw UpdateException(UpdateFailure.INSTALL)
        }
    }

    /** Continues an install that waited for the "install unknown apps" permission. */
    fun onResume() {
        val status = mutableState.value?.status as? UpdateStatus.NeedsPermission ?: return
        if (installer.canRequestInstalls()) install()
        else if (job?.isActive != true) setStatus(UpdateStatus.Available(status.update))
    }

    private fun onInstallResult(result: PackageInstallResult) {
        val update = (mutableState.value?.status as? UpdateStatus.Installing)?.update ?: return
        setStatus(
            when (result) {
                PackageInstallResult.CANCELLED -> UpdateStatus.Available(update)
                PackageInstallResult.FAILED -> UpdateStatus.Failed(UpdateFailure.INSTALL, update)
            },
        )
    }

    fun openPrompt() = mutableState.update { it?.copy(promptVisible = it.status.update != null) }

    fun dismissPrompt() = mutableState.update { it?.copy(promptVisible = false) }

    fun ignore() {
        val update = mutableState.value?.status?.update ?: return
        repository.ignore(update.versionCode)
        mutableState.update {
            it?.copy(settings = it.settings.copy(ignoredVersionCode = update.versionCode), promptVisible = false)
        }
    }

    fun setChannel(channel: UpdateChannel) {
        if (mutableState.value?.settings?.channel == channel) return
        job?.cancel()
        apk = null
        repository.setChannel(channel)
        mutableState.update {
            it?.copy(settings = it.settings.copy(channel = channel), status = UpdateStatus.Idle, promptVisible = false)
        }
    }

    fun setAutoCheck(enabled: Boolean) {
        repository.setAutoCheck(enabled)
        mutableState.update { it?.copy(settings = it.settings.copy(autoCheck = enabled)) }
    }

    private fun setStatus(status: UpdateStatus) = mutableState.update { it?.copy(status = status) }
}
