/**
 * BackgroundFailures.kt (Rayner)
 *
 * Purpose: What happens when a draw, notice or refill fails while nobody is looking: it is written
 * to the phone's log, the rest of the work carries on, and an owner whose draw is stuck is told.
 *
 * Outstanding issues: the log stays on the phone, so a failure on someone else's phone is only seen
 * if they send it.
 */
package com.carbon.events

import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs [block], or logs why [what] failed and returns [otherwise]. Stopped work stays stopped.
 *
 * @author Rayner Dcunha
 */
internal inline fun <T> orLog(what: String, otherwise: T, block: () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    runCatching { android.util.Log.e("LodgeIt", "$what failed", e) }
    otherwise
}

/**
 * Telling owners about draws that keep failing.
 *
 * @author Rayner Dcunha
 */
object StuckDraws {
    /** How long after closing a draw counts as stuck, so one lost connection doesn't alarm anyone. */
    const val AFTER_MS = 30 * 60_000L

    /** Phone notifications for [ownerId] about the [failed] draws that are stuck at [now]. Each has a fixed ID, so it shows once. */
    fun notices(failed: List<Lottery>, ownerId: String, now: Long): List<AppNotification> =
        failed.filter { now - it.registrationEnd >= AFTER_MS }.map {
            AppNotification(
                "draw-stuck-${it.id}", ownerId, NotificationType.REMINDER, "Your draw didn't finish",
                "The results of ${it.title} haven't gone out. Open LodgeIt to try again.", "", "", now,
            )
        }
}
