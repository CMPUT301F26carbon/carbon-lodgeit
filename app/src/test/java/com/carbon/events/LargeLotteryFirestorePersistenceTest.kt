/**
 * LargeLotteryFirestorePersistenceTest.kt (Rayner)
 *
 * Purpose: Lotteries with many people, against the security rules on the local Firebase emulators,
 * never the production project (enabled only when FIRESTORE_EMULATOR and AUTH_EMULATOR are set).
 * Firestore allows at most 20 rule lookups in one write, so results, re-draws, expired spots,
 * follower notices, announcements and campsite removals are each tried with 30 people.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events


import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * An owner whose campsite has [PEOPLE] people on its waiting list and as many followers.
 *
 * @author Rayner Dcunha
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class LargeLotteryFirestorePersistenceTest {
    private val tag = UUID.randomUUID().toString().take(6)
    private val pw = "campfire8"
    private fun step(name: String, ok: Boolean, detail: String = "") = assertTrue(if (detail.isBlank()) name else "$name — $detail", ok)
    private fun <T> call(block: suspend () -> T): T = runBlocking(Dispatchers.IO) { withTimeout(90_000) { block() } }
    private fun <T> attempt(block: suspend () -> T): Result<T> = runCatching { call(block) }

    inner class Who(val name: String) {
        val db: FirebaseFirestore; val auth: FirebaseAuthStore; val store: FirestoreLodgeItStore
        lateinit var id: String
        val email = "${name.lowercase().replace(" ", "")}-$tag@example.com"
        init {
            val o = FirebaseOptions.Builder().setProjectId("demo-carbon-events").setApplicationId("1:1:android:1").setApiKey("emulator-only").build()
            val app = FirebaseApp.initializeApp(ApplicationProvider.getApplicationContext(), o, "flow-${UUID.randomUUID()}")
            db = FirebaseFirestore.getInstance(app)
            val (h, p) = System.getenv("FIRESTORE_EMULATOR")!!.split(":"); db.useEmulator(h, p.toInt())
            db.firestoreSettings = FirebaseFirestoreSettings.Builder().setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
            val fa = FirebaseAuth.getInstance(app); val (ah, ap) = System.getenv("AUTH_EMULATOR")!!.split(":"); fa.useEmulator(ah, ap.toInt())
            auth = FirebaseAuthStore(fa); store = FirestoreLodgeItStore(db)
        }
        fun signUp(role: Role = Role.ENTRANT, device: String? = null): Who {
            val acc = call { auth.signUp(email, pw) }
            id = call { store.createProfile(UserProfile("", name, email, activeRole = role, authUid = acc.uid, createdAt = System.currentTimeMillis()),
                device?.let { TrustedDevice(it, "", "Pixel", System.currentTimeMillis()) }) }
            return this
        }
    }

    private val now = System.currentTimeMillis()
    private val today = dayOf(now)
    private val people = (1..PEOPLE).map { "guest-$it-$tag" }
    private lateinit var owner: Who
    private lateinit var site: String

    @Before fun openCampsite() {
        assumeTrue(System.getenv("FIRESTORE_EMULATOR") != null && System.getenv("AUTH_EMULATOR") != null)
        owner = Who("Parks Lodge").signUp(Role.OWNER, "dev-owner-$tag")
        site = call { owner.store.createCampsite(Campsite("", owner.id, "Parks Lodge", "Bow River $tag", "Banff, AB", maxOccupancy = 6, createdAt = now)) }
    }

    /** Writes documents as the emulator's admin, past the rules, so 30 people don't each have to sign up. */
    private fun seed(docs: Map<String, Map<String, Any>>) {
        val (h, p) = System.getenv("FIRESTORE_EMULATOR")!!.split(":")
        fun value(v: Any) = when (v) {
            is Boolean -> """{"booleanValue":$v}"""
            is Int -> """{"integerValue":"$v"}"""
            is List<*> -> """{"arrayValue":{"values":[${v.joinToString(",") { """{"stringValue":"$it"}""" }}]}}"""
            is Long -> """{"timestampValue":"${java.time.Instant.ofEpochMilli(v)}"}"""
            else -> """{"stringValue":"$v"}"""
        }
        val writes = docs.map { (path, fields) ->
            val name = "projects/demo-carbon-events/databases/(default)/documents/$path"
            val json = fields.map { (k, v) -> "\"$k\":${value(v)}" }.joinToString(",")
            val mask = fields.keys.joinToString(",") { "\"$it\"" }
            """{"update":{"name":"$name","fields":{$json}},"updateMask":{"fieldPaths":[$mask]}}"""
        }
        val c = URL("http://$h:$p/v1/projects/demo-carbon-events/databases/(default)/documents:commit").openConnection(java.net.Proxy.NO_PROXY) as HttpURLConnection
        c.requestMethod = "POST"; c.setRequestProperty("Authorization", "Bearer owner"); c.setRequestProperty("Content-Type", "application/json"); c.doOutput = true
        c.outputStream.use { it.write("""{"writes":[${writes.joinToString(",")}]}""".toByteArray()) }
        check(c.responseCode == 200) { "seed ${c.responseCode} ${c.errorStream?.bufferedReader()?.readText()}" }
    }

    /** A lottery whose registration has closed, with everyone in [people] on it as [status]. */
    private fun lottery(winners: Int, status: EntryStatus = EntryStatus.WAITING, lot: Map<String, Any> = emptyMap(), entry: Map<String, Any> = emptyMap()): String {
        val id = call {
            owner.store.createLottery(Lottery("", site, "Bow River $tag", owner.id, now - 100_000, now - 1_000, winnerCount = winners,
                bookingStartDay = today + 2, bookingEndDay = today + 9))
        }
        val key = Paths.keyOf(id)
        val path = "campsites/$site/lotteries/$key"
        seed(people.associate {
            "$path/entrants/$it" to mapOf("userId" to it, "userName" to it, "joinedAt" to now - 50_000, "status" to status.word(),
                "campsiteId" to site, "lotteryId" to key, "ownerId" to owner.id) + entry
        } + (path to mapOf("entrantCount" to PEOPLE) + lot))
        return id
    }

    private fun entries(lotteryId: String) = call { owner.store.observeEntries(lotteryId).first { it.size == PEOPLE } }

    /** How many notifications [id] has, read as the emulator's admin. */
    private fun notices(id: String): Int {
        val (h, p) = System.getenv("FIRESTORE_EMULATOR")!!.split(":")
        val c = URL("http://$h:$p/v1/projects/demo-carbon-events/databases/(default)/documents/users/$id/notifications").openConnection(java.net.Proxy.NO_PROXY) as HttpURLConnection
        c.setRequestProperty("Authorization", "Bearer owner")
        return "\"title\"".toRegex().findAll(c.inputStream.bufferedReader().readText()).count()
    }

    /** How many of [people] have been told something. */
    private fun notified(): Int = people.count { notices(it) > 0 }

    @Test fun drawsAndTellsEveryone() {
        val id = lottery(winners = 5)
        val drew = attempt { owner.store.runDrawIfDue(id, System.currentTimeMillis()) }
        step("the draw runs", drew.getOrNull() == true, drew.exceptionOrNull()?.message.orEmpty())
        val after = entries(id)
        step("5 won and the rest didn't", after.count { it.status == EntryStatus.WON } == 5 && after.count { it.status == EntryStatus.LOST } == PEOPLE - 5)
        step("everyone is told", notified() == PEOPLE, "${notified()} of $PEOPLE")
    }

    @Test fun aDrawCutShort_tellsEveryoneLater_andNobodyTwice() {
        val id = lottery(winners = 5, status = EntryStatus.LOST, lot = mapOf("status" to "drawn", "drawnAt" to now, "noticesPending" to true))
        val sent = attempt { owner.store.sendDrawNotices(id, now) }
        step("the rest are told", sent.isSuccess && notified() == PEOPLE, "${notified()} of $PEOPLE ${sent.exceptionOrNull()?.message.orEmpty()}")
        val lot = call { owner.store.observeLottery(id).first { it?.noticesPending == false } }!!
        step("nothing is left to send", !lot.noticesPending)
        seed(mapOf("campsites/$site/lotteries/${Paths.keyOf(id)}" to mapOf("noticesPending" to true)))
        val again = attempt { owner.store.sendDrawNotices(id, now) }
        step("trying again is harmless", again.isSuccess, again.exceptionOrNull()?.message.orEmpty())
        step("nobody is told twice", notices(people.first()) == 1, "${notices(people.first())}")
    }

    @Test fun offersManySpotsGivenBack() {
        val id = lottery(winners = 25, status = EntryStatus.LOST, lot = mapOf("status" to "drawn", "spotsFree" to 25))
        val filled = attempt { owner.store.fillFreeSpots(id, System.currentTimeMillis()) }
        step("25 spots are offered", filled.getOrNull() == 25, "${filled.getOrNull()} ${filled.exceptionOrNull()?.message.orEmpty()}")
        step("25 won", entries(id).count { it.status == EntryStatus.WON } == 25)
        step("each is told", notified() == 25, "${notified()} of 25")
    }

    @Test fun takesBackManyUnbookedSpots() {
        val id = lottery(winners = PEOPLE, status = EntryStatus.WON, lot = mapOf("status" to "drawn"), entry = mapOf("wonAt" to now - 49 * 3_600_000L))
        val expired = attempt { owner.store.expireUnbookedWinners(id, System.currentTimeMillis()) }
        step("every spot comes back", expired.getOrNull() == PEOPLE, "${expired.getOrNull()} ${expired.exceptionOrNull()?.message.orEmpty()}")
        val lot = call { owner.store.observeLottery(id).first { it?.spotsFree == PEOPLE } }!!
        step("the lottery has them free", lot.spotsFree == PEOPLE)
        step("each is told", notified() == PEOPLE, "${notified()} of $PEOPLE")
    }

    @Test fun tellsEveryFollowerAboutANewLottery() {
        seed(people.associate { "campsites/$site/followers/$it" to mapOf("userName" to it, "followedAt" to now) })
        val told = attempt { owner.store.notifyFollowers(Lottery("$site/nov-2026", site, "Bow River $tag", owner.id, now, now + 86_400_000, winnerCount = 1), now) }
        step("the notice goes out", told.getOrNull() == PEOPLE, "${told.getOrNull()} ${told.exceptionOrNull()?.message.orEmpty()}")
        step("every follower has it", notified() == PEOPLE, "${notified()} of $PEOPLE")
    }

    @Test fun announcesToTheWholeWaitlist() {
        val id = lottery(winners = 5)
        val lot = call { owner.store.observeLottery(id).first { it != null } }!!
        val sent = attempt { owner.store.sendAnnouncement(lot, Audience.ALL, "Gates open at 2 pm.", now) }
        step("the announcement goes out", sent.getOrNull() == PEOPLE, "${sent.getOrNull()} ${sent.exceptionOrNull()?.message.orEmpty()}")
        val chats = call { owner.db.collection("chats").whereEqualTo("ownerId", owner.id).get().await() }.size()
        step("everyone's conversation has it", chats == PEOPLE, "$chats of $PEOPLE")
    }

    @Test fun removesACampsiteWithAFullWaitlist() {
        lottery(winners = 5)
        val gone = attempt { owner.store.deleteCampsite(site, System.currentTimeMillis()) }
        step("the campsite is removed", gone.isSuccess, gone.exceptionOrNull()?.message.orEmpty())
        step("everyone on the list is told", notified() == PEOPLE, "${notified()} of $PEOPLE")
    }

    @Test fun theDrawsRecord_isPublic_andOnlyTheServerWritesIt() {
        val id = lottery(winners = 2)
        val path = "campsites/$site/lotteries/${Paths.keyOf(id)}/proof/draw"
        val stranger = Who("Riley").signUp()
        step("the owner can't write one", attempt { owner.db.document(path).set(mapOf("seed" to "mine")).await() }.isFailure)
        seed(mapOf(path to mapOf("seed" to "s", "winners" to 2, "tickets" to listOf("a", "b", "c"))))
        val proof = call { stranger.store.observeDrawProof(id).first { it != null } }
        step("anyone can read it", proof == DrawProof("s", 2, listOf("a", "b", "c")), "$proof")
        step("the owner can't delete it", attempt { owner.db.document(path).delete().await() }.isFailure)
    }

    private companion object {
        const val PEOPLE = 30
    }
}
