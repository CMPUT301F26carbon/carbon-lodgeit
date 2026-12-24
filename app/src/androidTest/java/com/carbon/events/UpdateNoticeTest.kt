/**
 * UpdateNoticeTest.kt (Rayner)
 *
 * Purpose: UI tests for the "Update available" message: shown only when there is an update, and
 * Later puts it away.
 *
 * Outstanding issues: none known.
 */
package com.carbon.events

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

/**
 * @author Rayner Dcunha
 */
class UpdateNoticeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun anUpdate_isOffered_andLaterPutsItAway() {
        compose.setContent { LodgeItTheme { UpdateNotice { AppUpdate(1042, "https://github.com/x.apk") } } }
        compose.onNodeWithText("Update available").assertIsDisplayed()
        compose.onNodeWithText("Later").performClick()
        compose.onNodeWithText("Update available").assertDoesNotExist()
    }

    @Test fun withoutAnUpdate_nothingShows() {
        compose.setContent { LodgeItTheme { UpdateNotice { null } } }
        compose.onNodeWithText("Update available").assertDoesNotExist()
    }
}
