/**
 * UpdateNotice.kt (Rayner)
 *
 * Purpose: The "Update available" message when the app opens, and Profile's "Update app". Both
 * download the new version and let Android install it over this one. Later puts a version's message
 * away for good on this phone; Profile still offers it.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Remembers on this phone which update the person said Later to.
 *
 * @author Rayner Dcunha
 */
object SkippedUpdate {
    private const val PREFS = "app_update"
    private const val KEY = "skipped_build"

    /** Whether the person already said Later to [update]. */
    fun has(context: Context, update: AppUpdate): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, 0) >= update.build

    /** Keeps [update]'s message away from now on. A newer version gets its own. */
    fun remember(context: Context, update: AppUpdate) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(KEY, update.build) }
}

/**
 * Looks for an update as the app opens and offers it, unless the person already said Later to it.
 *
 * @param find looks for an update.
 *
 * @author Rayner Dcunha
 */
@Composable
fun UpdateNotice(find: suspend () -> UpdateResult = { UpdateCheck.find(BuildConfig.VERSION_CODE) }) {
    val context = LocalContext.current
    var offer by remember { mutableStateOf<UpdateResult.Available?>(null) }
    LaunchedEffect(Unit) { offer = (find() as? UpdateResult.Available)?.takeIf { !SkippedUpdate.has(context, it.update) } }
    offer?.let { found ->
        UpdateDialog(found, onLater = { SkippedUpdate.remember(context, found.update); offer = null }, onClose = { offer = null })
    }
}

/**
 * Profile's "Update app": looks for an update now and offers it, or says why there is none.
 *
 * @param onClose closes the dialog.
 * @param find looks for an update.
 *
 * @author Rayner Dcunha
 */
@Composable
fun UpdateAppDialog(onClose: () -> Unit, find: suspend () -> UpdateResult = { UpdateCheck.find(BuildConfig.VERSION_CODE) }) {
    var result by remember { mutableStateOf<UpdateResult?>(null) }
    LaunchedEffect(Unit) { result = find() }
    UpdateDialog(result, onLater = onClose, onClose = onClose)
}

/** The message for [result] (null while looking), then the download's progress. */
@Composable
private fun UpdateDialog(result: UpdateResult?, onLater: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val state by UpdateInstaller.state.collectAsStateWithLifecycle()
    val started = result is UpdateResult.Available && state != InstallState.Idle
    Dialog(onDismissRequest = if (started) onClose else onLater) {
        DuskCard(Modifier.fillMaxWidth().testTag("update_dialog"), padding = PaddingValues(20.dp), spacing = 12.dp) {
            IconTile(R.drawable.ic_download, modifier = Modifier.align(Alignment.CenterHorizontally))
            Text(if (result is UpdateResult.Available) "Update available" else "Update app", style = LodgeItType.Title, color = LodgeItColors.Text, modifier = Modifier.align(Alignment.CenterHorizontally))
            Text(updateText(result, state), style = LodgeItType.BodySmall, color = LodgeItColors.TextSecondary, modifier = Modifier.testTag("update_text"))
            (state as? InstallState.Downloading)?.takeIf { started }?.let { now ->
                LinearProgressIndicator({ now.percent / 100f }, Modifier.fillMaxWidth(), color = LodgeItColors.Coral, trackColor = LodgeItColors.SurfaceSoft)
            }
            if (result is UpdateResult.Available && state !is InstallState.Downloading) PrimaryButton(
                if (started) "Try again" else "Update now", { UpdateInstaller.start(context, result.update) }, Modifier.fillMaxWidth().testTag("update_now"),
            )
            TextLinkButton(
                if (result is UpdateResult.Available && !started) "Later" else "Close", if (started) onClose else onLater,
                Modifier.align(Alignment.CenterHorizontally).testTag("update_later"),
            )
        }
    }
}

/** What the update dialog says for [result] and how far the install [state] has got. */
internal fun updateText(result: UpdateResult?, state: InstallState): String = when (result) {
    null -> "Looking for a newer version…"
    UpdateResult.UpToDate -> "You have the newest version."
    UpdateResult.Unreachable -> "Couldn't check for a newer version. Check your connection and try again."
    UpdateResult.OtherKey -> "This copy was installed from Android Studio, so it can't update itself. Install a published version once, and later updates work from here."
    is UpdateResult.Available -> when (state) {
        InstallState.Idle -> "A newer LodgeIt is ready. It installs over this one, and you stay signed in."
        is InstallState.Downloading -> "Downloading… ${state.percent}%"
        InstallState.Confirming -> "Downloaded. Tap Update when Android asks. The first time, Android may ask you to allow installs from LodgeIt."
        is InstallState.Failed -> state.message
    }
}
