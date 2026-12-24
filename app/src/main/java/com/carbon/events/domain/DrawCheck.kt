/**
 * DrawCheck.kt (Rayner)
 *
 * Purpose: Lets an entrant check a draw on their own phone. The draw server publishes a seed and
 * everyone's tickets in order, without names; the first ones won. A ticket is worked out from the
 * seed and the person's own ID, so they can find theirs and see that the result follows.
 *
 * Outstanding issues: only draws the server ran have a record, not ones an owner's phone ran. It
 * shows a result follows from the seed, not how the seed was chosen.
 */
package com.carbon.events

import java.security.MessageDigest

/**
 * The published record of a draw.
 *
 * @property seed the random text the draw used.
 * @property winners how many tickets won.
 * @property tickets every ticket in the draw, in order; the first [winners] won.
 *
 * @author Rayner Dcunha
 */
data class DrawProof(val seed: String, val winners: Int, val tickets: List<String>)

/**
 * What checking a draw found.
 *
 * @author Rayner Dcunha
 */
sealed interface DrawCheckResult {
    /**
     * The result follows from the record.
     *
     * @property place where this person's ticket came, from 1.
     * @property of how many tickets there were.
     * @property winners how many won.
     */
    data class Matches(val place: Int, val of: Int, val winners: Int) : DrawCheckResult {
        /** The finding in a sentence or two, for someone whose entry is now [status]. */
        fun text(status: EntryStatus): String {
            val won = if (winners == 1) "The first ticket won" else "The first $winners won"
            val end = if (place > winners && status != EntryStatus.LOST) "and you got a spot someone gave back." else "which matches your result."
            return "Your ticket came ${ordinal(place)} of $of. $won, $end"
        }
    }

    /** The result doesn't follow from the record. */
    data object Differs : DrawCheckResult
}

/**
 * Checks one person's result against a draw's record.
 *
 * @author Rayner Dcunha
 */
object DrawCheck {
    private const val TICKET_LENGTH = 16

    /** [entrantId]'s ticket: the start of the SHA-256 of "seed:id", the same as in server/rules.mjs. */
    fun ticket(entrantId: String, seed: String): String =
        MessageDigest.getInstance("SHA-256").digest("$seed:$entrantId".toByteArray()).joinToString("") { "%02x".format(it) }.take(TICKET_LENGTH)

    /**
     * Whether [entrantId], whose entry is now [status], got what [proof] says, in a lottery with
     * [winnerCount] winners. Null when there is nothing to check yet.
     */
    fun check(proof: DrawProof?, winnerCount: Int, entrantId: String, status: EntryStatus): DrawCheckResult? {
        if (proof == null || status == EntryStatus.WAITING) return null
        val place = proof.tickets.indexOf(ticket(entrantId, proof.seed)) + 1
        val inOrder = proof.tickets.zipWithNext().all { (a, b) -> a < b }
        if (place == 0 || !inOrder || proof.winners != winnerCount) return DrawCheckResult.Differs
        if (place <= proof.winners && status == EntryStatus.LOST) return DrawCheckResult.Differs
        return DrawCheckResult.Matches(place, proof.tickets.size, proof.winners)
    }
}

/** "1st", "2nd", "11th", "22nd". */
internal fun ordinal(n: Int): String = "$n" + when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}
