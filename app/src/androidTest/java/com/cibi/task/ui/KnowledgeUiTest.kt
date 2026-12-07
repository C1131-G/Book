package com.cibi.task.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cibi.task.CnotApplication
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class KnowledgeUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun createsTopicAndFindsItByDescription() {
        val app = ApplicationProvider.getApplicationContext<CnotApplication>()
        val owner = UUID.randomUUID().toString()
        compose.setContent { AppleTheme { CnotHome(app, owner, {}, null) } }
        compose.onNodeWithText("New topic").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Topic name").performTextInput("Dream ideas")
        compose.onNodeWithText("Description").performTextInput("night images")
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("All topics").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Dream ideas").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Search").performClick()
        compose.onNodeWithText("Search your notes").performTextInput("night images")
        compose.onNodeWithText("Dream ideas").performScrollTo().assertIsDisplayed()
    }

    @Test fun connectsTopicToExistingNote() {
        val app = ApplicationProvider.getApplicationContext<CnotApplication>()
        val owner = UUID.randomUUID().toString()
        compose.setContent { AppleTheme { CnotHome(app, owner, {}, null) } }
        compose.onNodeWithContentDescription("New note").performClick()
        compose.onNodeWithText("Title").performTextInput("First note")
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("All notes").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("First note").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("New topic").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Topic name").performTextInput("First topic")
        compose.onNodeWithText("Connect to…").performScrollTo().performClick()
        compose.onNodeWithText("First note · Note").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Remove").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Remove").assertIsDisplayed()
    }

    @Test fun tappingGraphPointOpensItem() {
        val selected = mutableListOf<String>()
        val node =
            com.cibi.task.data
                .GraphNode("topic", "one", "My topic")
        compose.setContent { AppleTheme { GraphScreen(listOf(node), emptyList(), {}, { selected.add(it.id) }) } }
        compose.onNodeWithContentDescription("Connections graph. Use the list below to open items.").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(listOf("one"), selected) }
    }

    @Test fun graphListOpensSelectedItem() {
        val selected = mutableListOf<String>()
        val node =
            com.cibi.task.data
                .GraphNode("topic", "one", "My topic")
        compose.setContent { AppleTheme { GraphScreen(listOf(node), emptyList(), {}, { selected.add(it.id) }) } }
        compose.onNodeWithText("Zoom in").performScrollTo().performClick()
        compose.onNodeWithText("Reset view").performClick()
        compose.onNodeWithText("My topic · Topic").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("one"), selected) }
    }
}
