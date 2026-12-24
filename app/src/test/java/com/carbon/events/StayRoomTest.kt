/**
 * StayRoomTest.kt (Rayner)
 *
 * Purpose: Unit tests for StayRoom in BookingRules.kt: how many stays a lottery has room for, and
 * when its owner is warned about picking more winners than that.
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
class StayRoomTest {
    private val site = TestData.campsite().copy(name = "Two Jack", minNights = 1, maxOccupancy = 6)
    private fun warning(nights: Long, winners: Int, spots: Int = 1, vararg sites: Campsite = arrayOf(site)) =
        StayRoom.warning(sites.toList(), 100L, 100L + nights, winners) { spots }

    @Test fun room_isTheMostStaysThatFit() {
        assertEquals("three one-night stays", 3, StayRoom.stays(3, 1, 1))
        assertEquals("two spots a night", 6, StayRoom.stays(3, 2, 1))
        assertEquals("a third night is too short for a second stay", 1, StayRoom.stays(3, 1, 2))
        assertEquals(0, StayRoom.stays(3, 1, 4))
    }

    @Test fun moreWinnersThanRoom_warns() {
        assertEquals("Two Jack has room for at most 3 stays in this period, so 17 of 20 winners could have nothing to book.", warning(nights = 3, winners = 20))
        assertEquals("Two Jack has room for at most 1 stay in this period, so 1 of 2 winners could have nothing to book.", warning(nights = 1, winners = 2))
        assertNull(warning(nights = 3, winners = 3))
        assertNull(warning(nights = 3, winners = 6, spots = 2))
    }

    @Test fun severalCampsites_warnAboutTheTightestOne() {
        val long = site.copy(id = "long", name = "Bow River", minNights = 3)
        assertEquals("Bow River has room for at most 2 stays in this period, so 2 of 4 winners could have nothing to book.", warning(6, 4, 1, site, long))
    }

    @Test fun aPeriodShorterThanTheShortestStay_isPointedOut() {
        assertEquals("Two Jack takes stays of at least 4 nights, so nobody can book in this period.", warning(3, 1, 1, site.copy(minNights = 4)))
    }

    @Test fun noWarning_untilThereIsAPeriodAndACampsite() {
        assertNull(StayRoom.warning(listOf(site), null, 105L, 99) { 1 })
        assertNull(StayRoom.warning(emptyList(), 100L, 105L, 99) { 1 })
    }
}
