/**
 * UpdateCheckTest.kt (Rayner)
 *
 * Purpose: Unit tests for AppUpdate.kt: only a newer build published by this project is offered,
 * and only to phones it can be installed on.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * @author Rayner Dcunha
 */
class UpdateCheckTest {
    private val link = "https://github.com/CMPUT301F26carbon/carbon-lodgeit/releases/download/build-1042/lodgeit-master-1042.apk"
    private fun answer(tag: String = "build-1042", url: String = link) =
        """{"url":"https://api.github.com/x","tag_name":"$tag","assets":[{"name":"a.apk","browser_download_url":"$url"}]}"""

    @Test fun aNewerBuild_isOffered() {
        assertEquals(AppUpdate(1042, link), UpdateCheck.newer(answer(), installed = 1041))
    }

    @Test fun theSameOrANewerInstalledBuild_isLeftAlone() {
        assertNull(UpdateCheck.newer(answer(), installed = 1042))
        assertNull(UpdateCheck.newer(answer(), installed = 1050))
    }

    @Test fun anAndroidStudioBuild_isNeverOfferedOne() {
        assertNull(UpdateCheck.newer(answer(), installed = 1))
        assertEquals(UpdateResult.OtherKey, runBlocking { UpdateCheck.find(installed = 1) })
    }

    @Test fun anythingElse_isIgnored() {
        assertNull("another kind of release", UpdateCheck.newer(answer(tag = "v1.0"), installed = 1001))
        assertNull("a file from somewhere else", UpdateCheck.newer(answer(url = "https://example.com/lodgeit.apk"), installed = 1001))
        assertNull("no APK", UpdateCheck.newer(answer(url = "https://github.com/CMPUT301F26carbon/carbon-lodgeit/releases/download/build-1042/notes.txt"), installed = 1001))
        assertNull(UpdateCheck.newer("""{"message":"Not Found"}""", installed = 1001))
        assertNull(UpdateCheck.newer("", installed = 1001))
    }

    @Test fun theMessage_followsWhatWasFoundAndHowFarItGot() {
        val found = UpdateResult.Available(AppUpdate(1042, link))
        assertEquals("Looking for a newer version…", updateText(null, InstallState.Idle))
        assertEquals("You have the newest version.", updateText(UpdateResult.UpToDate, InstallState.Idle))
        assertEquals("Downloading… 40%", updateText(found, InstallState.Downloading(40)))
        assertEquals("no space", updateText(found, InstallState.Failed("no space")))
    }
}
