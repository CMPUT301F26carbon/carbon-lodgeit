/**
 * UpdateNotice.kt (Rayner)
 *
 * Purpose: The "Update available" message when a newer LodgeIt has been published. Update opens the
 * download in the browser; Later hides that version until the app is opened again.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri

/**
 * Checks once each time the app opens and shows the message if there is an update.
 *
 * @param find looks for an update.
 *
 * @author Rayner Dcunha
 */
@Composable
fun UpdateNotice(find: suspend () -> AppUpdate? = { UpdateCheck.find(BuildConfig.VERSION_CODE) }) {
    val context = LocalContext.current
    var checked by rememberSaveable { mutableStateOf(false) }
    var url by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (!checked) {
            url = find()?.url
            checked = true
        }
    }
    val download = url ?: return
    ConfirmDialog(
        R.drawable.ic_download, "Update available",
        "A newer LodgeIt is ready. Download it, open the file, and Android installs it over this one. You stay signed in.",
        "Update",
        onConfirm = {
            url = null
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, download.toUri())) }
        },
        onDismiss = { url = null }, dismissText = "Later",
    )
}
