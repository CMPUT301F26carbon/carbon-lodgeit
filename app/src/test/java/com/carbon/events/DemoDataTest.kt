/**
 * DemoDataTest.kt (Rayner)
 *
 * Purpose: Unit tests for DemoData.kt: both demo people can sign in, the camper has something to
 * join, wait for, book and review, and the data follows the app's own rules.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @author Rayner Dcunha
 */
class DemoDataTest {
    private val now = TestData.NOW
    private val demo = DemoData.snapshot(now)
    private val store = InMemoryLodgeItStore(demo)

    private fun person(role: Role): UserProfile = runBlocking {
        val account = DemoData.auth().signIn(DemoData.email(role), DemoData.PASSWORD)
        store.observeProfileForAccount(account.uid).first()!!
    }

    @Test fun theCamperAndTheOwner_canBothSignIn() {
        assertEquals(Role.ENTRANT, person(Role.ENTRANT).activeRole)
        assertEquals(Role.OWNER, person(Role.OWNER).activeRole)
        assertNull("nobody is signed in at first", runBlocking { DemoData.auth().observeAccount().first() })
    }

    @Test fun theCamper_hasSomethingToJoinWaitForBookAndReview() {
        val camper = person(Role.ENTRANT)
        val mine = demo.entries.filter { it.entrantId == camper.id }.associateBy { it.lotteryId }
        val actions = demo.lotteries.values.map { lotteryAction(it, mine[it.id], now) }
        assertTrue("one to join", LotteryAction.CAN_JOIN in actions)
        assertTrue("one to wait for", LotteryAction.JOINED in actions)
        assertTrue("one opening later", LotteryAction.UPCOMING in actions)
        assertTrue("a win to book in time", mine.values.any { Reminders.needsBooking(it) && now < it.wonAt!! + LotteryDrawer.REPLY_HOURS * 3_600_000L })
        assertTrue("a stay to review", mine.values.any { RatingPolicy.canRate(it, dayOf(now)) })
    }

    @Test fun theFirstDraw_runsMinutesAfterTheAppOpens() {
        val later = now + DemoData.DRAW_AFTER_MS
        val due = demo.lotteries.values.filter { it.isDrawDue(later) }
        assertEquals(1, due.size)
        assertTrue("nothing is due at the start", demo.lotteries.values.none { it.isDrawDue(now) })
        assertEquals(1, runBlocking { DrawScheduler(store, FixedClock(later)).drawDue(demo.lotteries.values.toList()) })
        assertEquals(due.single().winnerCount, store.snapshot.entries.count { it.lotteryId == due.single().id && it.status == EntryStatus.WON })
    }

    @Test fun everything_followsTheAppsOwnRules() {
        demo.lotteries.values.forEach { lot ->
            val site = demo.campsites.getValue(lot.campsiteId)
            assertNull(lot.title, StayPeriods.problem(lot, demo.lotteries.values.toList(), site.maxOccupancy))
            assertEquals(lot.title, demo.entries.count { it.lotteryId == lot.id }, lot.entrantCount)
            assertTrue(lot.title, demo.entries.count { it.lotteryId == lot.id && it.status == EntryStatus.WON } <= lot.winnerCount)
        }
        demo.ratings.forEach { assertTrue(it.campsiteId in demo.campsites) }
        assertNotNull(demo.chats.values.single().lotteryKey.let { key -> demo.lotteries.keys.firstOrNull { Paths.keyOf(it) == key } })
    }
}
