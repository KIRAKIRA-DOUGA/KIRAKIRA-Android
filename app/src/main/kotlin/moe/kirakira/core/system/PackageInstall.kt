package moe.kirakira.core.system

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext

internal enum class PackageInstallResult { CANCELLED, FAILED }

/** Installs updates of this app through a PackageInstaller session; the system asks the user to confirm. */
internal class PackageInstallGateway(context: Context) {
    private val context = context.applicationContext
    private val installer get() = context.packageManager.packageInstaller

    /** Outcomes the app can still observe; success replaces the process instead. */
    val results: SharedFlow<PackageInstallResult> = PackageInstallReceiver.results.asSharedFlow()

    fun canRequestInstalls(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesSettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())

    suspend fun install(apk: File): Unit = withContext(Dispatchers.IO) {
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            // Once this app is the installer of record, Android 12+ can update without another prompt.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        var committed = false
        try {
            installer.openSession(sessionId).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("base.apk", 0, apk.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                // Mutable so the installer can attach the status extras; the explicit target keeps it private.
                val status = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    Intent(context, PackageInstallReceiver::class.java).setPackage(context.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(status.intentSender)
                committed = true
            }
        } finally {
            if (!committed) installer.abandonSession(sessionId)
        }
    }
}

/** Declared only in builds with the updater; see app/src/updater/AndroidManifest.xml. */
internal class PackageInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // The app is in the foreground while it installs, so it may start the system confirmation.
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ?.let(context::startActivity)
                    ?: results.tryEmit(PackageInstallResult.FAILED)
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> results.tryEmit(PackageInstallResult.CANCELLED)
            else -> results.tryEmit(PackageInstallResult.FAILED)
        }
    }

    companion object {
        internal val results = MutableSharedFlow<PackageInstallResult>(extraBufferCapacity = 1)
    }
}
