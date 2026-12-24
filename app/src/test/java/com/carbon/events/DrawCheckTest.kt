/**
 * DrawCheckTest.kt (Rayner)
 *
 * Purpose: Unit tests for DrawCheck.kt: an entrant's phone works out their ticket the way the draw
 * server does, and says whether their result matches the draw's published record.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * @author Rayner Dcunha
 */
class DrawCheckTest {
    private val people = (1..30).map { "guest-$it" }
    private val byTicket = people.sortedBy { DrawCheck.ticket(it, "seed") }
    private val proof = DrawProof("seed", winners = 4, tickets = byTicket.map { DrawCheck.ticket(it, "seed") })

    @Test fun ticket_isWorkedOutTheSameWayAsOnTheServer() {
        assertEquals("541ea4e8c67fb9b6", DrawCheck.ticket("maya", "seed"))
    }

    @Test fun winnersAndTheRest_matchTheirPlace() {
        assertEquals(DrawCheckResult.Matches(place = 4, of = 30, winners = 4), DrawCheck.check(proof, 4, byTicket[3], EntryStatus.WON))
        assertEquals(DrawCheckResult.Matches(place = 5, of = 30, winners = 4), DrawCheck.check(proof, 4, byTicket[4], EntryStatus.LOST))
    }

    @Test fun someoneOfferedASpotLater_isNotAMistake() {
        val later = DrawCheck.check(proof, 4, byTicket[9], EntryStatus.WON) as DrawCheckResult.Matches
        assertEquals("Your ticket came 10th of 30. The first 4 won, and you got a spot someone gave back.", later.text(EntryStatus.WON))
    }

    @Test fun aResultThatDoesNotFollow_isCaught() {
        assertEquals("a winning ticket marked not selected", DrawCheckResult.Differs, DrawCheck.check(proof, 4, byTicket[0], EntryStatus.LOST))
        assertEquals("someone left out of the draw", DrawCheckResult.Differs, DrawCheck.check(proof, 4, "left-out", EntryStatus.LOST))
        assertEquals("tickets out of order", DrawCheckResult.Differs, DrawCheck.check(proof.copy(tickets = proof.tickets.reversed()), 4, byTicket[9], EntryStatus.LOST))
        assertEquals("another number of winners", DrawCheckResult.Differs, DrawCheck.check(proof, 5, byTicket[9], EntryStatus.LOST))
    }

    @Test fun nothingToCheck_beforeTheDraw_orWithoutARecord() {
        assertNull(DrawCheck.check(proof, 4, byTicket[0], EntryStatus.WAITING))
        assertNull(DrawCheck.check(null, 4, byTicket[0], EntryStatus.WON))
    }

    @Test fun text_saysThePlaceInWords() {
        fun said(place: Int, winners: Int, status: EntryStatus) = DrawCheckResult.Matches(place, 30, winners).text(status)
        assertEquals("Your ticket came 1st of 30. The first ticket won, which matches your result.", said(1, 1, EntryStatus.WON))
        assertEquals("Your ticket came 22nd of 30. The first 4 won, which matches your result.", said(22, 4, EntryStatus.LOST))
        assertEquals("Your ticket came 11th of 30. The first 4 won, which matches your result.", said(11, 4, EntryStatus.LOST))
    }

    @Test fun store_givesTheRecordOfItsLottery() {
        val store = InMemoryLodgeItStore(LodgeItSnapshot(drawProofs = mapOf("two-jack/dec-2026" to proof)))
        assertEquals(proof, runBlocking { store.observeDrawProof("two-jack/dec-2026").first() })
        assertNull(runBlocking { store.observeDrawProof("two-jack/jan-2027").first() })
    }
}
