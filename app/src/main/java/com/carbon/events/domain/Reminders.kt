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
     * [LocalNotifier] shows it once. Wins in [lotteries] published together share one reminder,
     * because the winner books only one of them.
     */
    fun due(entries: List<WaitlistEntry>, now: Long, lotteries: List<Lottery> = emptyList()): List<AppNotification> {
        val groupOf = lotteries.associate { it.id to it.groupId }
        val toBook = entries.filter { needsBooking(it) && timeLeft(it, now) in 1..BOOK_HOURS_LEFT * HOUR_MS }
            .groupBy { groupOf[it.lotteryId].orEmpty().ifBlank { it.lotteryId } }.values.map { toBook(it, now) }
        return toBook + entries.mapNotNull { tripTomorrow(it, now) }
    }

    /** Whether [entry] is a win without booked nights. */
    fun needsBooking(entry: WaitlistEntry): Boolean = entry.status == EntryStatus.WON && !entry.isBooked && entry.wonAt != null

    private fun timeLeft(entry: WaitlistEntry, now: Long): Long = (entry.wonAt ?: 0L) + LotteryDrawer.REPLY_HOURS * HOUR_MS - now

    /** One reminder for [wins] of the same lottery, timed by the one that runs out first. */
    private fun toBook(wins: List<WaitlistEntry>, now: Long): AppNotification {
        val first = wins.minWith(compareBy<WaitlistEntry> { it.wonAt }.thenBy { it.lotteryId })
        val hours = (timeLeft(first, now) + HOUR_MS - 1) / HOUR_MS
        return reminder(
            "remind-book-${first.lotteryId}-${first.wonAt}", first, now, "$hours ${if (hours == 1L) "hour" else "hours"} left to book your spot",
            if (wins.size == 1) "Choose your nights at ${first.campsiteName}, or the spot goes to the next person."
            else "You won ${wins.size} campsites. Choose one and book your nights, or the spots go to other people.",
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
