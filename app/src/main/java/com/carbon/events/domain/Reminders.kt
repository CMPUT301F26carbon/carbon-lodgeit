/**
 * Reminders.kt (Rayner)
 *
 * Purpose: Which reminders a person is due: book before the spot goes to someone else, and a trip
 * that starts tomorrow. Worked out on their own phone, so nothing is stored or sent.
 *
 * Outstanding issues: they pop up with the background pass, about every 15 minutes, so one can
 * come a little late.
 */
package com.carbon.events

import java.time.Instant
import java.time.ZoneId

/**
 * Reminders worked out from someone's own waiting-list entries.
 *
 * @author Rayner Dcunha
 */
object Reminders {
    /** How long before the booking deadline a winner is reminded. */
    const val BOOK_HOURS_LEFT = 12

    /** The hour of the day, on this phone's clock, from which trip reminders pop up. */
    const val TRIP_FROM_HOUR = 9

    private const val HOUR_MS = 3_600_000L

    /**
     * The reminders due at [now] for someone's [entries]. Each keeps the same ID while it is due, so
     * [LocalNotifier] shows it once.
     */
    fun due(entries: List<WaitlistEntry>, now: Long): List<AppNotification> = entries.mapNotNull { toBook(it, now) ?: tripTomorrow(it, now) }

    private fun toBook(entry: WaitlistEntry, now: Long): AppNotification? {
        if (entry.status != EntryStatus.WON || entry.isBooked) return null
        val wonAt = entry.wonAt ?: return null
        val left = wonAt + LotteryDrawer.REPLY_HOURS * HOUR_MS - now
        if (left <= 0 || left > BOOK_HOURS_LEFT * HOUR_MS) return null
        val hours = (left + HOUR_MS - 1) / HOUR_MS
        return reminder(
            "remind-book-${entry.lotteryId}-$wonAt", entry, now, "$hours ${if (hours == 1L) "hour" else "hours"} left to book your spot",
            "Choose your nights at ${entry.campsiteName}, or the spot goes to the next person.",
        )
    }

    private fun tripTomorrow(entry: WaitlistEntry, now: Long): AppNotification? {
        val stay = entry.toReservation() ?: return null
        val hour = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour
        if (stay.checkInDay != dayOf(now) + 1 || hour < TRIP_FROM_HOUR) return null
        return reminder("remind-trip-${entry.lotteryId}-${stay.checkInDay}", entry, now, "Your trip is tomorrow", "You're staying at ${entry.campsiteName}. Tap to see your booking.")
    }

    private fun reminder(id: String, entry: WaitlistEntry, now: Long, title: String, body: String) =
        AppNotification(id, entry.entrantId, NotificationType.REMINDER, title, body, entry.lotteryId, entry.campsiteId, now)
}
