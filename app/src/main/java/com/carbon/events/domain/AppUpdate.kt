/**
 * AppUpdate.kt (Rayner)
 *
 * Purpose: Finds out whether a newer LodgeIt has been published on GitHub, since the app isn't on
 * an app store that would update it.
 *
 * Outstanding issues: it looks only when the app opens or someone asks, not while it is closed.
 */
package com.carbon.events

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A published version newer than this one.
 *
 * @property build its build number.
 * @property url where its APK is.
 *
 * @author Rayner Dcunha
 */
data class AppUpdate(val build: Int, val url: String)

/**
 * What looking for an update found.
 *
 * @author Rayner Dcunha
 */
sealed interface UpdateResult {
    /** There is a newer version. */
    data class Available(val update: AppUpdate) : UpdateResult

    /** This is the newest version. */
    data object UpToDate : UpdateResult

    /** GitHub couldn't be reached. */
    data object Unreachable : UpdateResult

    /** This copy came from Android Studio, so its key differs and a published version can't replace it. */
    data object OtherKey : UpdateResult
}

/**
 * Looks for updates among the project's GitHub releases ("build-1042"), made by the Build APK workflow.
 *
 * @author Rayner Dcunha
 */
object UpdateCheck {
    private const val REPO = "CMPUT301F26carbon/carbon-lodgeit"
    private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    private const val DOWNLOADS = "https://github.com/$REPO/releases/download/"

    /** The first build number of the workflow; Android Studio's are lower. */
    const val FIRST_BUILD = 1000

    private const val TIMEOUT_MS = 8_000
    private val tag = Regex("\"tag_name\"\\s*:\\s*\"build-(\\d{1,9})\"")
    private val apk = Regex("\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.apk)\"")

    /** The update in GitHub's [answer] about the latest release, or null unless it is newer than [installed] and comes from this project. */
    fun newer(answer: String, installed: Int): AppUpdate? {
        if (installed < FIRST_BUILD) return null
        val build = tag.find(answer)?.groupValues?.get(1)?.toInt() ?: return null
        val url = apk.find(answer)?.groupValues?.get(1)?.takeIf { it.startsWith(DOWNLOADS) } ?: return null
        return if (build > installed) AppUpdate(build, url) else null
    }

    /** Asks GitHub for an update to build [installed]. */
    suspend fun find(installed: Int): UpdateResult {
        if (installed < FIRST_BUILD) return UpdateResult.OtherKey
        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL(LATEST).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = TIMEOUT_MS
                    connection.readTimeout = TIMEOUT_MS
                    connection.setRequestProperty("Accept", "application/vnd.github+json")
                    when (connection.responseCode) {
                        HttpURLConnection.HTTP_OK -> newer(connection.inputStream.bufferedReader().use { it.readText() }, installed)
                            ?.let { UpdateResult.Available(it) } ?: UpdateResult.UpToDate
                        HttpURLConnection.HTTP_NOT_FOUND -> UpdateResult.UpToDate
                        else -> UpdateResult.Unreachable
                    }
                } finally {
                    connection.disconnect()
                }
            }.getOrDefault(UpdateResult.Unreachable)
        }
    }
}
