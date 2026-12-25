/**
 * BackgroundFailuresTest.kt (Rayner)
 *
 * Purpose: Unit tests for BackgroundFailures.kt: one failure doesn't stop the other work, stopped
 * work isn't mistaken for a failure, and an owner is told about a draw that stays stuck.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @author Rayner Dcunha
 */
class BackgroundFailuresTest {
    private val now = TestData.NOW
    private val broken = TestData.lottery(end = now - StuckDraws.AFTER_MS).copy(id = "broken", name = "Winter weekend")
    private val fine = broken.copy(id = "fine")

    private class OneBrokenDraw(private val store: InMemoryLodgeItStore) : LotteryRepository by store {
        override suspend fun runDrawIfDue(lotteryId: String, now: Long, random: kotlin.random.Random): Boolean =
            if (lotteryId == "broken") error("PERMISSION_DENIED") else store.runDrawIfDue(lotteryId, now, random)
    }

    @Test fun aFailure_givesTheFallback_andStoppedWorkStaysStopped() {
        assertEquals(7, orLog("A test", 7) { error("no connection") })
        assertEquals(3, orLog("A test", 7) { 3 })
        assertThrows(CancellationException::class.java) { orLog("A test", 7) { throw CancellationException("stopped") } }
    }

    @Test fun oneBrokenDraw_doesNotStopTheOthers() {
        val store = InMemoryLodgeItStore(LodgeItSnapshot(lotteries = listOf(broken, fine).associateBy { it.id }))
        assertEquals(1, runBlocking { DrawScheduler(OneBrokenDraw(store), FixedClock(now)).drawDue(listOf(broken, fine)) })
        assertEquals(LotteryStatus.DRAWN, store.snapshot.lotteries.getValue("fine").status)
        assertEquals(LotteryStatus.OPEN, store.snapshot.lotteries.getValue("broken").status)
    }

    @Test fun owner_isToldOnceADrawStaysStuck() {
        val n = StuckDraws.notices(listOf(broken), "owner-1", now).single()
        assertEquals("Your draw didn't finish", n.title)
        assertEquals("The results of Winter weekend haven't gone out. Open LodgeIt to try again.", n.body)
        assertEquals("opening the app retries it", TapTarget.App, tapTarget(n))
        assertEquals("the same ID on every pass", n.id, StuckDraws.notices(listOf(broken), "owner-1", now + 900_000L).single().id)
        assertTrue("one failed try isn't stuck", StuckDraws.notices(listOf(broken.copy(registrationEnd = now - 60_000L)), "owner-1", now).isEmpty())
    }
}
