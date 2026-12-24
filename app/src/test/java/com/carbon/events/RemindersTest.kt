/**
 * RemindersTest.kt (Rayner)
 *
 * Purpose: Unit tests for Reminders.kt: a winner is reminded in the last 12 hours to book, and a
 * guest the day before their trip, each once.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * @author Rayner Dcunha
 */
class RemindersTest {
    private val hour = 3_600_000L
    private val today = LocalDate.of(2026, 12, 5)
    private fun at(h: Int, day: LocalDate = today) = day.atTime(h, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val won = WaitlistEntry("two-jack/dec-2026", "maya", "Maya", 0L, EntryStatus.WON, campsiteId = "two-jack", campsiteName = "Two Jack Lakeside", wonAt = at(10))
    private val stay = won.copy(checkInDay = today.toEpochDay() + 1, checkOutDay = today.toEpochDay() + 3, bookedAt = at(11))

    @Test fun winner_isRemindedInTheLast12Hours() {
        assertTrue("too early", Reminders.due(listOf(won), won.wonAt!! + 35 * hour).isEmpty())
        val r = Reminders.due(listOf(won), won.wonAt + 36 * hour).single()
        assertEquals("12 hours left to book your spot", r.title)
        assertEquals(NotificationType.REMINDER, r.type)
        assertEquals(TapTarget.Lottery("two-jack/dec-2026"), tapTarget(r))
        assertTrue("too late", Reminders.due(listOf(won), won.wonAt + 48 * hour).isEmpty())
    }

    @Test fun aLateReminder_saysTheTimeReallyLeft_andIsTheSameOne() {
        val first = Reminders.due(listOf(won), won.wonAt!! + 36 * hour).single()
        val late = Reminders.due(listOf(won), won.wonAt + 47 * hour + 1).single()
        assertEquals("1 hour left to book your spot", late.title)
        assertEquals("the same ID, so it pops up once", first.id, late.id)
    }

    @Test fun someoneWhoBookedDeclinedOrIsWaiting_isNotRushed() {
        val now = won.wonAt!! + 40 * hour
        val far = stay.copy(checkInDay = today.toEpochDay() + 30, checkOutDay = today.toEpochDay() + 32)
        assertTrue(Reminders.due(listOf(far, won.copy(status = EntryStatus.DECLINED), won.copy(status = EntryStatus.WAITING), won.copy(wonAt = null)), now).isEmpty())
    }

    @Test fun guest_isRemindedTheDayBefore_fromTheMorning() {
        assertTrue("not at night", Reminders.due(listOf(stay), at(1)).isEmpty())
        val r = Reminders.due(listOf(stay), at(9)).single()
        assertEquals("Your trip is tomorrow", r.title)
        assertTrue(r.body.contains("Two Jack Lakeside"))
        assertEquals("the same ID all day", r.id, Reminders.due(listOf(stay), at(20)).single().id)
        assertTrue("not two days before", Reminders.due(listOf(stay), at(9, today.minusDays(1))).isEmpty())
        assertTrue("not on the day", Reminders.due(listOf(stay), at(9, today.plusDays(1))).isEmpty())
    }

    @Test fun aCancelledStay_hasNoReminder() {
        assertTrue(Reminders.due(listOf(stay.copy(status = EntryStatus.CANCELLED)), at(9)).isEmpty())
    }

    @Test fun reminders_followTheReservationSwitch() {
        assertTrue(NotificationPrefs().allows(NotificationType.REMINDER))
        assertFalse(NotificationPrefs(reservations = false).allows(NotificationType.REMINDER))
        assertFalse(NotificationPrefs(optOut = true).allows(NotificationType.REMINDER))
    }

    @Test fun severalWinsInOneLottery_giveOneReminder() {
        fun lottery(id: String, group: String) = Lottery(id, id.substringBefore('/'), id, "owner-1", 0L, 1L, winnerCount = 1, groupId = group)
        fun win(id: String, minutes: Int = 0) = won.copy(lotteryId = id, campsiteId = id.substringBefore('/'), campsiteName = id, wonAt = won.wonAt!! + minutes * 60_000L)
        val wins = listOf(win("c/dec", 20), win("a/dec"), win("b/dec"))
        val shared = wins.map { lottery(it.lotteryId, "grp-1") }
        val r = Reminders.due(wins, won.wonAt!! + 37 * hour, shared).single()
        assertEquals("the spot that runs out first sets the time", "11 hours left to book your spot", r.title)
        assertEquals("You won 3 campsites. Choose one and book your nights, or the spots go to other people.", r.body)
        assertEquals("the same ID before the later wins are due", Reminders.due(wins, won.wonAt + 36 * hour, shared).single().id, r.id)

        val apart = wins.map { lottery(it.lotteryId, "") }
        assertEquals("separate lotteries each remind", 3, Reminders.due(wins, won.wonAt + 37 * hour, apart).size)
        assertEquals("so do lotteries that can't be found", 3, Reminders.due(wins, won.wonAt + 37 * hour).size)
    }
}
