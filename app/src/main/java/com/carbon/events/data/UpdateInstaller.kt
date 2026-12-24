/**
 * UpdateInstaller.kt (Rayner)
 *
 * Purpose: Downloads a published LodgeIt and hands it to Android, which asks the person to confirm
 * and installs it over this one, keeping their login. Android refuses an APK that wasn't signed
 * with the same key, so nobody else's file can replace the app.
 *
 * Outstanding issues: closing the app stops the download.
 */
package com.carbon.events

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.IntentCompat
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * How far an update has got.
 *
 * @author Rayner Dcunha
 */
sealed interface InstallState {
    /** Nothing started. */
    data object Idle : InstallState

    /** Downloading; [percent] is done. */
    data class Downloading(val percent: Int) : InstallState

    /** Downloaded; Android is asking the person to confirm. */
    data object Confirming : InstallState

    /** It didn't work, and [message] says why. */
    data class Failed(val message: String) : InstallState
}

/**
 * Downloads and installs one update at a time.
 *
 * @author Rayner Dcunha
 */
object UpdateInstaller {
    private const val TIMEOUT_MS = 20_000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val progress = MutableStateFlow<InstallState>(InstallState.Idle)

    /** How far the update has got. */
    val state: StateFlow<InstallState> = progress

    /** Starts downloading [update], unless one is already on its way. */
    fun start(context: Context, update: AppUpdate) {
        val now = progress.value
        if (now is InstallState.Downloading) return
        progress.value = InstallState.Downloading(0)
        val app = context.applicationContext
        scope.launch {
            runCatching { download(app, update) }.onFailure { e ->
                runCatching { android.util.Log.e("LodgeIt", "The update couldn't be downloaded", e) }
                progress.value = InstallState.Failed("The download didn't finish. Check your connection and try again.")
            }
        }
    }

    /** What Android said about the install: [status] is a PackageInstaller status. */
    internal fun finished(status: Int) {
        progress.value = when (status) {
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> InstallState.Idle
            PackageInstaller.STATUS_FAILURE_STORAGE -> InstallState.Failed("There isn't enough free space on this phone.")
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                InstallState.Failed("This version can't be installed over the one on this phone.")
            else -> InstallState.Failed("Android couldn't install the update. Try again.")
        }
    }

    private fun download(app: Context, update: AppUpdate) {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(app.packageName) }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                val connection = URL(update.url).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = TIMEOUT_MS
                    connection.readTimeout = TIMEOUT_MS
                    check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
                    val size = connection.contentLengthLong
                    session.openWrite("lodgeit.apk", 0, size).use { out ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        connection.inputStream.use { input ->
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                out.write(buffer, 0, n)
                                done += n
                                if (size > 0) progress.value = InstallState.Downloading((done * 100 / size).toInt())
                            }
                        }
                        check(size <= 0 || done == size) { "Got $done of $size bytes" }
                        session.fsync(out)
                    }
                } finally {
                    connection.disconnect()
                }
                progress.value = InstallState.Confirming
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                session.commit(PendingIntent.getBroadcast(app, id, Intent(app, UpdateReceiver::class.java), flags).intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}

/**
 * Hears back from Android about an install: opens its "Update this app?" question, or passes on the result.
 *
 * @author Rayner Dcunha
 */
class UpdateReceiver : BroadcastReceiver() {
    /** Handles one message from Android's installer. */
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) return UpdateInstaller.finished(status)
        val question = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
        if (question == null) UpdateInstaller.finished(PackageInstaller.STATUS_FAILURE)
        else runCatching { context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { UpdateInstaller.finished(PackageInstaller.STATUS_FAILURE) }
    }
}
