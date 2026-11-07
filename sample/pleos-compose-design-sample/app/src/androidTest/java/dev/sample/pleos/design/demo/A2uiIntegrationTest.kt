package dev.sample.pleos.design.demo

import android.graphics.Bitmap
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.a2ui.PleosA2uiContent
import dev.klyves.pleos.a2ui.PleosA2uiProtocol
import dev.klyves.pleos.a2ui.PleosA2uiSession
import dev.klyves.pleos.a2ui.pleosA2uiCatalog
import dev.klyves.pleos.a2ui.rememberPleosA2uiSession
import dev.klyves.pleos.designsystem.theme.AstaSans
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.sample.pleos.design.demo.demos.a2ui.A2uiExamples
import dev.sample.pleos.design.demo.demos.a2ui.DemoSurfaceId
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class A2uiIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun catalogWorkbenchReplaysMessagesDeletesAndRecoversFromVersionErrors() {
        compose.onNodeWithTag("catalog-search").performTextReplacement("A2UI")
        compose.onNodeWithTag("catalog-list").performScrollToNode(hasTestTag("entry-a2ui-components"))
        compose.onNodeWithTag("entry-a2ui-components").performClick()
        waitForText("Pleos A2UI 미리보기")
        screenshot("a2ui-card-light.png")
        compose.onNodeWithTag("a2ui-update").performScrollTo().performClick()
        waitForText("데이터 갱신 1")
        compose.onNodeWithTag("a2ui-delete").performScrollTo().performClick()
        compose.onNodeWithTag("a2ui-empty").assertExists()
        compose.onNodeWithTag("a2ui-create").performScrollTo().performClick()
        waitForText("Pleos A2UI 미리보기")
        compose.onNodeWithTag("a2ui-invalid").performScrollTo().performClick()
        waitForText(compose.activity.getString(dev.klyves.pleos.a2ui.R.string.pleos_a2ui_error))
        compose.onNodeWithTag("reset-demo").performScrollTo().performClick()
        waitForText("Pleos A2UI 미리보기")
        compose.onNodeWithTag("theme-cycle").performClick().performClick()
        compose.onNodeWithTag("theme-dark").assertExists()
        compose.onNodeWithText("Pleos A2UI 미리보기").performScrollTo().assertIsDisplayed()
        screenshot("a2ui-card-dark.png")
        compose.onNodeWithTag("a2ui-code-1").performScrollTo().performClick()
        compose.onNodeWithText("코드 복사").performScrollTo().performClick()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(android.content.ClipboardManager::class.java)
            val schema = JSONObject(clipboard.primaryClip!!.getItemAt(0).text.toString()).toString()
            assertTrue(schema.contains("urn:dev.klyves.pleos:a2ui:catalog:v1"))
            assertTrue(schema.contains("TextField"))
            assertFalse(schema.contains("\"Video\""))
        }
    }

    @Test fun inputBindingsChecksAndActionsUseTheSharedPleosComponents() {
        val events = mutableListOf<A2uiClientEventMessage>()
        val session = fixture(1, onAction = { events += it })
        compose.onNodeWithText("보내기").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("출근 중")
        compose.onNodeWithText("선택 확인").performScrollTo().performClick()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(75f) }
        compose.onNodeWithText("보내기").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(10_000) { events.isNotEmpty() }
        compose.runOnIdle {
            val event = events.single()
            assertEquals("submitForm", event.type)
            assertEquals("출근 중", event.context["note"])
            assertEquals(true, event.context["checked"])
            assertEquals(75.0, (event.context["level"] as Number).toDouble(), 0.01)
            assertFalse(session.hasError.value)
            session.submit(PleosA2uiProtocol.updateData(DemoSurfaceId, "서버 갱신", "/title"))
        }
        waitForText("서버 갱신")
        compose.onNode(hasSetTextAction()).assertTextContains("출근 중")
        compose.runOnIdle {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                compose.activity.window.insetsController?.hide(android.view.WindowInsets.Type.ime())
            }
        }
        screenshot("a2ui-form.png")
    }

    @Test fun templatesHaveIndependentScopesAndTabsSurviveDataUpdates() {
        val session = fixture(2)
        waitForText("첫 번째 항목")
        compose.onNodeWithText("두 번째 항목").assertExists()
        compose.onNodeWithText("설명").performClick()
        waitForText("탭 선택은 클라이언트가 관리합니다.")
        compose.runOnIdle { session.submit(PleosA2uiProtocol.updateData(DemoSurfaceId, "갱신된 제목", "/title")) }
        waitForText("갱신된 제목")
        compose.onNodeWithText("탭 선택은 클라이언트가 관리합니다.").assertExists()
        compose.onNodeWithText("목록").performClick()
        compose.runOnIdle {
            session.submit(PleosA2uiProtocol.updateData(DemoSurfaceId,
                JSONArray().put(JSONObject().put("name", "변경된 항목")), "/items"))
        }
        waitForText("변경된 항목")
        compose.onNodeWithText("두 번째 항목").assertDoesNotExist()
        assertFalse(session.hasError.value)
    }

    @Test fun unsupportedComponentsFailExplicitlyAndClosedSessionsCannotApplyMoreMessages() {
        val visible = mutableStateOf(true)
        val session = fixture(1, visible = visible)
        compose.runOnIdle {
            session.submit(PleosA2uiProtocol.updateComponents(DemoSurfaceId,
                JSONArray().put(PleosA2uiProtocol.component("root", "Video", "url" to "https://example.invalid/video"))))
        }
        compose.waitUntil(10_000) { session.hasError.value }
        waitForText(compose.activity.getString(dev.klyves.pleos.a2ui.R.string.pleos_a2ui_error))
        compose.runOnIdle { visible.value = false }
        compose.runOnIdle {
            assertFalse(session.submit(PleosA2uiProtocol.updateData(DemoSurfaceId, "late", "/title")))
        }
    }

    @Test fun rawTransportDeletionCanBeFollowedByHostSurfaceRecreation() {
        val session = fixture(1)
        compose.runOnIdle { session.submit(PleosA2uiProtocol.deleteSurface(DemoSurfaceId)) }
        compose.waitUntil(10_000) { session.surfaces.value.isEmpty() }
        compose.runOnIdle {
            assertTrue(session.setSurface(DemoSurfaceId, A2uiExamples.components(2), A2uiExamples.data()))
        }
        waitForText("첫 번째 항목")
        compose.runOnIdle { assertFalse(session.hasError.value) }
    }

    @Test fun boundedListsAndPleosFontsRenderInNarrowNightWindows() {
        fixture(2, narrow = true)
        waitForText("Pleos A2UI 미리보기")
        compose.onNodeWithText("Pleos A2UI 미리보기").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(getLayout(layouts))
            assertEquals(AstaSans, layouts.single().layoutInput.style.fontFamily)
        }
        compose.onNodeWithText("두 번째 항목").performScrollTo().assertIsDisplayed()
        screenshot("a2ui-tabs-narrow.png")
    }

    private fun fixture(
        example: Int,
        visible: androidx.compose.runtime.MutableState<Boolean> = mutableStateOf(true),
        narrow: Boolean = false,
        onAction: (A2uiClientEventMessage) -> Unit = {},
    ): PleosA2uiSession {
        val catalog = pleosA2uiCatalog()
        var result: PleosA2uiSession? = null
        compose.runOnUiThread {
            compose.activity.setContentView(ComposeView(compose.activity).apply {
                setContent {
                    PleosTheme(darkTheme = narrow) {
                        Surface(Modifier.fillMaxSize(), color = PleosTheme.colors.background) {
                          Box(Modifier.fillMaxSize()) {
                            Column((if (narrow) Modifier.requiredSize(628.dp, 855.dp) else Modifier.fillMaxSize())
                                .verticalScroll(rememberScrollState())) {
                                if (visible.value) {
                                    val session = rememberPleosA2uiSession(catalog)
                                    result = session
                                    LaunchedEffect(session) { session.setSurface(DemoSurfaceId, A2uiExamples.components(example), A2uiExamples.data()) }
                                    PleosA2uiContent(session, onAction = onAction)
                                }
                            }
                          }
                        }
                    }
                }
            })
        }
        waitForText("Pleos A2UI 미리보기")
        return checkNotNull(result)
    }

    private fun waitForText(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun screenshot(name: String) {
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val destination = java.io.File(compose.activity.filesDir, name)
        destination.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
}
