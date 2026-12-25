/**
 * OddsTest.kt (Rayner)
 *
 * Purpose: Unit tests for Odds.kt: someone's chance in a lottery as things stand, before and after
 * they join, and when there is nothing useful to say.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * @author Rayner Dcunha
 */
class OddsTest {
    private fun lottery(entered: Int, winners: Int, cap: Int? = null) = TestData.lottery().copy(entrantCount = entered, winnerCount = winners, waitlistCap = cap)

    @Test fun beforeJoining_countsYouIn() {
        assertEquals("About 12%", Odds.text(lottery(entered = 41, winners = 5), joined = false))
        assertEquals("the same once you have joined", "About 12%", Odds.text(lottery(entered = 42, winners = 5), joined = true))
    }

    @Test fun enoughSpots_meansEveryoneGetsIn() {
        assertEquals("Everyone wins so far", Odds.text(lottery(entered = 0, winners = 1), joined = false))
        assertEquals("Everyone wins so far", Odds.text(lottery(entered = 5, winners = 5), joined = true))
        assertEquals("one more person than spots", "About 83%", Odds.text(lottery(entered = 5, winners = 5), joined = false))
    }

    @Test fun neverRoundsToNothingOrToCertain() {
        assertEquals("Under 1%", Odds.text(lottery(entered = 500, winners = 1), joined = true))
        assertEquals("About 99%", Odds.text(lottery(entered = 1000, winners = 999), joined = true))
    }

    @Test fun aFullList_hasNoOddsForSomeoneOutsideIt() {
        assertNull(Odds.text(lottery(entered = 10, winners = 2, cap = 10), joined = false))
        assertEquals("About 20%", Odds.text(lottery(entered = 10, winners = 2, cap = 10), joined = true))
    }

    @Test fun thePage_showsOddsOnlyToSomeoneInTheLotteryOrAbleToJoin() {
        val full = lottery(entered = 10, winners = 2, cap = 10)
        assertEquals("About 20%", oddsOf(lottery(entered = 9, winners = 2), "page", LotteryAction.CAN_JOIN))
        assertEquals("the lottery they are in", "About 20%", oddsOf(full, full.id, LotteryAction.JOINED))
        assertNull("another campsite that may have skipped them", oddsOf(full, "page", LotteryAction.JOINED))
        listOf(LotteryAction.UPCOMING, LotteryAction.CLOSED, LotteryAction.WON, LotteryAction.ENDED).forEach { assertNull(oddsOf(full, full.id, it)) }
    }
}
