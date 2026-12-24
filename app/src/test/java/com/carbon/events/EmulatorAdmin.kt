/**
 * EmulatorAdmin.kt (Rayner)
 *
 * Purpose: Changes documents on the local Firestore emulator past the security rules, for tests that
 * need a state time would bring about, like a stay that has ended. Never the production project.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import java.net.HttpURLConnection
import java.net.URL

/**
 * The emulator's own admin, which the security rules don't apply to.
 *
 * @author Rayner Dcunha
 */
object EmulatorAdmin {
    /** Sets text [fields] on the document at [path], leaving the rest of it alone. */
    fun set(path: String, fields: Map<String, String>) {
        val (h, p) = System.getenv("FIRESTORE_EMULATOR")!!.split(":")
        val name = "projects/demo-carbon-events/databases/(default)/documents/$path"
        val json = fields.map { (k, v) -> """"$k":{"stringValue":"$v"}""" }.joinToString(",")
        val mask = fields.keys.joinToString(",") { "\"$it\"" }
        val body = """{"writes":[{"update":{"name":"$name","fields":{$json}},"updateMask":{"fieldPaths":[$mask]}}]}"""
        val c = URL("http://$h:$p/v1/projects/demo-carbon-events/databases/(default)/documents:commit").openConnection(java.net.Proxy.NO_PROXY) as HttpURLConnection
        c.requestMethod = "POST"; c.setRequestProperty("Authorization", "Bearer owner"); c.setRequestProperty("Content-Type", "application/json"); c.doOutput = true
        c.outputStream.use { it.write(body.toByteArray()) }
        check(c.responseCode == 200) { "admin write ${c.responseCode} ${c.errorStream?.bufferedReader()?.readText()}" }
    }

    /** Moves [guestId]'s booked nights in [lotteryId] into the past, checked out yesterday. */
    fun finishStay(lotteryId: String, guestId: String) {
        val today = java.time.LocalDate.now(java.time.ZoneOffset.UTC)
        set("campsites/${Paths.campsiteOf(lotteryId)}/lotteries/${Paths.keyOf(lotteryId)}/entrants/$guestId",
            mapOf("checkIn" to today.minusDays(3).toString(), "checkOut" to today.minusDays(1).toString()))
    }
}
