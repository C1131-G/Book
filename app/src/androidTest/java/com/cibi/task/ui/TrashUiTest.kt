package com.cibi.task.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
class TrashUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun noteCanBeMovedToTrashAndRestored() {
        val app = ApplicationProvider.getApplicationContext<CnotApplication>()
        val owner = UUID.randomUUID().toString()
        compose.setContent { AppleTheme { CnotHome(app, owner, {}, null) } }
        compose.onNodeWithText("New note").performClick()
        compose.onNodeWithText("Title").performTextInput("Restore me")
        compose.onNodeWithText("Move to trash").performScrollTo().performClick()
        compose.onNodeWithText("Move note to trash?").assertIsDisplayed()
        compose.onAllNodesWithText("Move to trash")[1].performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Settings").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Settings").performScrollTo().performClick()
        compose.onNodeWithText("Trash").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Restore me").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Restore me").performClick()
        compose.onNodeWithText("Restore").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Trash is empty.").fetchSemanticsNodes().isNotEmpty() }
    }
}
