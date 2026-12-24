/**
 * UpdateNoticeTest.kt (Rayner)
 *
 * Purpose: UI tests for updating the app: the message shows once for each version, and Profile's
 * "Update app" still offers a version someone said Later to.
 *
 * Outstanding issues: downloading and installing need a published build, so they are checked by hand.
 */
package com.carbon.events

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * @author Rayner Dcunha
 */
class UpdateNoticeTest {
    @get:Rule val compose = createComposeRule()
    private var build by mutableIntStateOf(1042)
    private var opened by mutableIntStateOf(1)

    private fun forget() {
        InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("app_update", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Before fun setUp() = forget()
    @After fun tearDown() = forget()

    private fun found() = UpdateResult.Available(AppUpdate(build, "https://example.com/x.apk"))

    @Test fun later_putsThatVersionAwayForGood_butNotTheNextOne() {
        compose.setContent { LodgeItTheme { key(opened) { UpdateNotice { found() } } } }
        compose.onNodeWithText("Update available").assertIsDisplayed()
        compose.onNodeWithTag("update_later").performClick()
        compose.onNodeWithText("Update available").assertDoesNotExist()
        opened++
        compose.waitForIdle()
        compose.onNodeWithText("Update available").assertDoesNotExist()
        build++
        opened++
        compose.waitForIdle()
        compose.onNodeWithText("Update available").assertIsDisplayed()
    }

    @Test fun profile_stillOffersAVersionPutAwayBefore() {
        SkippedUpdate.remember(InstrumentationRegistry.getInstrumentation().targetContext, AppUpdate(1042, ""))
        compose.setContent { LodgeItTheme { UpdateAppDialog(onClose = {}) { found() } } }
        compose.onNodeWithTag("update_now").assertIsDisplayed()
    }

    @Test fun profile_saysWhenThereIsNothingNewer() {
        compose.setContent { LodgeItTheme { UpdateAppDialog(onClose = {}) { UpdateResult.UpToDate } } }
        compose.onNodeWithText("You have the newest version.").assertIsDisplayed()
        compose.onNodeWithTag("update_now").assertDoesNotExist()
    }
}
