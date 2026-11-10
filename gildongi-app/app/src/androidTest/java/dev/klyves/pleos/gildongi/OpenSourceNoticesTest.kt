package dev.klyves.pleos.gildongi

import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.google.android.gms.oss.licenses.v2.OssLicensesMenuActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpenSourceNoticesTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun bundledFontNoticeShowsTheOriginalTextAndScrolls() {
        openNotices()
        compose.onNodeWithText(compose.activity.getString(R.string.font_license)).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("font-license-content").fetchSemanticsNodes().isNotEmpty()
        }
        val expectedText = compose.activity.assets.open("licenses/AstaSans-OFL.txt")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val content = compose.onNodeWithTag("font-license-content")
        content.assertIsDisplayed().assertTextEquals(expectedText)
        compose.onAllNodes(isDialog()).assertCountEquals(1)
        val body = compose.onNodeWithTag("about-dialog-body")
        body.performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> scroll(0f, 100_000f) }
        compose.waitForIdle()
        val range = body.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("The complete font notice must be scrollable", range.maxValue() > 0f)
        assertTrue(
            "The final license paragraph must be reachable",
            range.value() == range.maxValue(),
        )
        compose.onNodeWithText(
            compose.activity.getString(R.string.about_previous),
        ).assertIsDisplayed().performClick()
        compose.onNodeWithText(
            compose.activity.getString(R.string.library_licenses),
        ).assertIsDisplayed()
        compose.onAllNodes(isDialog()).assertCountEquals(1)
    }

    @Test
    fun fontPageRestoresWithoutStackingDialogsAndBackReturnsThroughTheSamePopup() {
        openNotices()
        compose.onNodeWithText(compose.activity.getString(R.string.font_license)).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("font-license-content").fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.recreate()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("font-license-content").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodes(isDialog()).assertCountEquals(1)

        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.onNodeWithTag("license-menu").assertIsDisplayed()
        compose.onAllNodes(isDialog()).assertCountEquals(1)
        compose.onNodeWithText(compose.activity.getString(R.string.about_previous)).performClick()
        compose.onNodeWithTag("about-intro").assertIsDisplayed()
        compose.onAllNodes(isDialog()).assertCountEquals(1)
        compose.onNodeWithText(compose.activity.getString(R.string.close_notice)).performClick()
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        compose.onNodeWithTag("home-screen").assertIsDisplayed()
    }

    @Test
    fun closeFromFontPageDismissesTheWholePopupAndReopeningStartsAtAbout() {
        openNotices()
        compose.onNodeWithText(compose.activity.getString(R.string.font_license)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.close_notice)).performClick()
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        compose.onNodeWithTag("home-screen").assertIsDisplayed()
        compose.onNodeWithTag("home-options").performClick()
        compose.onNodeWithTag("about-button").performClick()
        compose.onNodeWithTag("about-intro").assertIsDisplayed()
        compose.onAllNodes(isDialog()).assertCountEquals(1)
    }

    @Test
    fun libraryNoticeEntryShowsGeneratedLibraryNamesAndLicenseText() {
        val resources = compose.activity.resources
        val packageName = compose.activity.packageName
        val metadataId = resources.getIdentifier("third_party_license_metadata", "raw", packageName)
        val licensesId = resources.getIdentifier("third_party_licenses", "raw", packageName)
        assertTrue("Generated library license metadata must be packaged", metadataId != 0)
        assertTrue("Generated library license text must be packaged", licensesId != 0)
        val entries = resources.openRawResource(metadataId).bufferedReader().use { it.readLines() }
        assertFalse(
            "Submission builds must include actual license data",
            entries.any {
                "Debug License Info" in
                    it
            },
        )
        assertTrue("The dependency license list must not be empty", entries.isNotEmpty())
        val licenseBytes = resources.openRawResource(licensesId).use { it.readBytes() }
        // Some dependencies provide only a URL. Select a bundled full notice to verify its text.
        val (entryName, licenseText) = entries.asSequence().map { entry ->
            val (offset, length) = entry.substringBefore(' ').split(':').map(String::toInt)
            entry.substringAfter(' ') to
                licenseBytes.copyOfRange(offset, offset + length).toString(Charsets.UTF_8)
        }.first { (_, text) -> text.length > 200 && !text.trimStart().startsWith("http") }
        val expectedLine = licenseText.lineSequence().first { it.trim().length >= 30 }.trim()

        openNotices()
        compose.onNodeWithText(compose.activity.getString(R.string.library_licenses)).performClick()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        try {
            compose.waitUntil(timeoutMillis = 10_000) {
                var menuResumed = false
                instrumentation.runOnMainSync {
                    menuResumed = ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED).any { it is OssLicensesMenuActivity }
                }
                menuResumed
            }
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(entryName))
            compose.onNodeWithText(entryName).assertIsDisplayed().performClick()
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodesWithText(
                    expectedLine,
                    substring = true,
                ).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(expectedLine, substring = true).assertIsDisplayed()
        } finally {
            instrumentation.runOnMainSync {
                ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .filterIsInstance<OssLicensesMenuActivity>().forEach { it.finish() }
            }
        }
    }

    private fun openNotices() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("home-screen").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("home-options").performClick()
        compose.onNodeWithTag("about-button").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("about-dialog").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(compose.activity.getString(R.string.open_source_notices))
            .performScrollTo().performClick()
        compose.onAllNodes(isDialog()).assertCountEquals(1)
    }
    companion object {
        @JvmStatic
        @BeforeClass
        fun allowVehicleTestData() {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            for (permission in listOf(
                "android.car.permission.CAR_SPEED",
                "android.car.permission.CAR_ENERGY",
            )) {
                instrumentation.uiAutomation.grantRuntimePermission(
                    instrumentation.targetContext.packageName,
                    permission,
                )
            }
        }
    }
}
