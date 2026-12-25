/**
 * Odds.kt (Rayner)
 *
 * Purpose: Someone's chance of winning a lottery as things stand, for the lottery page.
 *
 * Outstanding issues: it changes as people join and leave, and leaves out the chance of being
 * offered a spot someone gives back.
 */
package com.carbon.events

/**
 * Chances in a draw where everyone's is the same.
 *
 * @author Rayner Dcunha
 */
object Odds {
    /**
     * The chance in [lottery] in words, e.g. "About 12%". Someone who hasn't [joined] is counted in,
     * as they would be after joining; null when the list is full without them.
     */
    fun text(lottery: Lottery, joined: Boolean): String? {
        val cap = lottery.waitlistCap
        if (!joined && cap != null && lottery.entrantCount >= cap) return null
        val people = if (joined) lottery.entrantCount.coerceAtLeast(1) else lottery.entrantCount + 1
        if (lottery.winnerCount >= people) return "Everyone wins so far"
        val percent = Math.round(lottery.winnerCount * 100.0 / people).toInt()
        return if (percent < 1) "Under 1%" else "About ${percent.coerceAtMost(99)}%"
    }
}
