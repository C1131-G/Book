package com.cibi.task.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cibi.task.CnotApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CaptureTest {
    @get:Rule val compose = createComposeRule()

    @Test fun createNoteFromHome() {
        val app = ApplicationProvider.getApplicationContext<CnotApplication>()
        val owner = UUID.randomUUID().toString()
        compose.setContent { AppleTheme { CnotHome(app, owner, {}, null) } }
        compose.onNodeWithContentDescription("New note").performClick()
        compose.onNodeWithText("Title").performTextInput("A private idea")
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("All notes").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("A private idea").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("A private idea").performScrollTo().assertIsDisplayed()
    }
}
