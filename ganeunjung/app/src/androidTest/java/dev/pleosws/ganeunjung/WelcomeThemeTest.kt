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
    fun welcomeA2uiTextInheritsThePleosFontAndReadableSize() {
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
        compose.onNodeWithText(compose.activity.getString(R.string.journey_ready_body)).assertIsDisplayed()
    }
}
