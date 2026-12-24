/**
 * CampsitePhotoFirestorePersistenceTest.kt (Rayner)
 *
 * Purpose: Campsite photos against the security rules on the local Firebase emulators, never the
 * production project (enabled only when FIRESTORE_EMULATOR and AUTH_EMULATOR are set): lists carry
 * only the small photo, the campsite's own page gets the full one, only its owner or an admin can
 * change it, and it goes when the photo or the campsite is removed.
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
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.util.UUID

/**
 * An owner with a photographed campsite, and a stranger.
 *
 * @author Rayner Dcunha
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class CampsitePhotoFirestorePersistenceTest {
    private val tag = UUID.randomUUID().toString().take(6)
    private val pw = "campfire8"
    private fun step(name: String, ok: Boolean, detail: String = "") = assertTrue(if (detail.isBlank()) name else "$name — $detail", ok)
    private fun <T> call(block: suspend () -> T): T = runBlocking(Dispatchers.IO) { withTimeout(30_000) { block() } }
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

    private fun Who.photoDoc(site: String) = db.collection(Paths.CAMPSITES).document(site).collection(Paths.MEDIA).document(Paths.PHOTO)
    private fun Who.fullPhoto(site: String): String? = call { photoDoc(site).get(Source.SERVER).await().getString("photo") }

    @Test fun listsCarryTheSmallPhoto_andTheCampsitePageGetsTheFullOne() {
        assumeTrue(System.getenv("FIRESTORE_EMULATOR") != null && System.getenv("AUTH_EMULATOR") != null)
        val now = System.currentTimeMillis()
        val owner = Who("Parks Lodge").signUp(Role.OWNER, "dev-owner-$tag")
        val stranger = Who("Riley").signUp(Role.OWNER, "dev-stranger-$tag")
        val site = call {
            owner.store.createCampsite(Campsite("", owner.id, "Parks Lodge", "Photo Bay $tag", "Banff, AB", maxOccupancy = 6, createdAt = now, imageBase64 = "small", fullPhoto = "full"))
        }

        val listed = call { stranger.store.observeCampsitesByOwner(owner.id).first { it.isNotEmpty() } }.single()
        step("the list has the small photo only", listed.imageBase64 == "small" && listed.fullPhoto == null, "$listed")
        val opened = call { stranger.store.observeCampsite(site).first { it?.fullPhoto != null } }!!
        step("the campsite's page gets the full photo", opened.largePhoto == "full" && opened.imageBase64 == "small")

        call { owner.store.updateCampsite(listed.copy(name = "Photo Cove $tag")) }
        step("an edit from a list keeps the full photo", owner.fullPhoto(site) == "full")
        step("a stranger can't replace the photo", attempt { stranger.photoDoc(site).set(mapOf("photo" to "theirs")).await() }.isFailure)
        step("a stranger can't delete it", attempt { stranger.photoDoc(site).delete().await() }.isFailure)
        step("nothing but the photo can be kept there", attempt { owner.db.collection(Paths.CAMPSITES).document(site).collection(Paths.MEDIA).document("other").set(mapOf("photo" to "x")).await() }.isFailure)
        step("an oversized photo is refused", attempt { owner.photoDoc(site).set(mapOf("photo" to "x".repeat(900_001))).await() }.isFailure)

        call { owner.store.updateCampsite(listed.copy(imageBase64 = "small 2", fullPhoto = "full 2")) }
        step("the owner replaces both", owner.fullPhoto(site) == "full 2")
        call { owner.store.updateCampsite(listed.copy(imageBase64 = null)) }
        step("removing the photo removes the full one too", owner.fullPhoto(site) == null)

        call { owner.store.updateCampsite(listed.copy(imageBase64 = "small 3", fullPhoto = "full 3")) }
        call { owner.store.deleteCampsite(site) }
        step("deleting the campsite deletes its photo", owner.fullPhoto(site) == null)
    }
}
