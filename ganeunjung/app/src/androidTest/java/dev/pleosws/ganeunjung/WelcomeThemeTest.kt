package dev.pleosws.ganeunjung

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.pleosws.designsystem.theme.AstaSans
import dev.pleosws.designsystem.theme.PleosSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WelcomeThemeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun recreatingActivityReturnsToWelcomeAfterStartup() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("welcome-a2ui").fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.recreate()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("welcome-a2ui").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("welcome-a2ui").assertIsDisplayed()
        compose.onNodeWithText(
            compose.activity.getString(R.string.journey_ready_title),
        ).assertIsDisplayed()
    }

    @Test
    fun sharedScreenPresentationKeepsTheWelcomeA2uiContentReadable() {
        val title = compose.activity.getString(R.string.journey_ready_title)
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("welcome-a2ui").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("welcome-a2ui").assertIsDisplayed()
        compose.onNodeWithText(title).assertIsDisplayed().performSemanticsAction(
            SemanticsActions.GetTextLayoutResult,
        ) { getLayout ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(getLayout(layouts))
            val style = layouts.single().layoutInput.style
            assertEquals(AstaSans, style.fontFamily)
            assertTrue("A2UI title must retain the vehicle text scale", style.fontSize.value >= 20f)
        }
        compose.onNodeWithText(
            compose.activity.getString(R.string.journey_ready_body),
        ).assertIsDisplayed()

        val appTitle = compose.onNodeWithText(compose.activity.getString(R.string.app_name))
        val description = compose.onNodeWithText(
            compose.activity.getString(R.string.app_description),
        )
        appTitle.assertIsDisplayed().performSemanticsAction(
            SemanticsActions.GetTextLayoutResult,
        ) { getLayout ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(getLayout(layouts))
            val style = layouts.single().layoutInput.style
            assertEquals(AstaSans, style.fontFamily)
            assertTrue(
                "The screen heading must use the enlarged text scale",
                style.fontSize.value >= 48f,
            )
        }
        description.assertIsDisplayed().performSemanticsAction(
            SemanticsActions.GetTextLayoutResult,
        ) { getLayout ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(getLayout(layouts))
            val style = layouts.single().layoutInput.style
            assertEquals(AstaSans, style.fontFamily)
            assertTrue("Supporting text must remain legible", style.fontSize.value >= 26f)
            assertTrue(
                "Supporting text needs room between lines",
                style.lineHeight.value >= style.fontSize.value * 1.4f,
            )
        }
        val actualGap = description.fetchSemanticsNode().boundsInRoot.top -
            appTitle.fetchSemanticsNode().boundsInRoot.bottom
        val headingGap = with(compose.density) { PleosSpacing.heading.toPx() }
        assertTrue(
            "The shared heading gap must reach the rendered screen",
            actualGap >= headingGap - 1f,
        )
    }
}
