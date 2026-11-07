package dev.sample.pleos.design.demo

import android.graphics.Bitmap
import android.util.Base64
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Rule
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import dev.sample.pleos.design.demo.catalog.CatalogApp

/** Navigates the catalog and exercises isolated component demos on narrow and wide windows. */
@RunWith(AndroidJUnit4::class)
class DesignLabTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun catalogSearchAndAvailabilityFilterDoNotOpenPreviews() {
        compose.onNodeWithTag("catalog-home").assertExists()
        compose.onNodeWithTag("filter-implemented").assertIsOn()
        compose.onNodeWithTag("preview-button").assertDoesNotExist()
        compose.onNodeWithTag("preview-text-field").assertDoesNotExist()
        saveScreenshot("catalog-home.png")

        search("Basic button")
        compose.onNodeWithTag("catalog-list").performScrollToNode(hasTestTag("entry-basic-button"))
        compose.onNodeWithTag("entry-basic-button").assertExists()
        compose.onNodeWithTag("entry-toggle-button").assertDoesNotExist()

        search("no-such-component-1234")
        compose.onNodeWithTag("catalog-empty").assertTextEquals("검색 결과가 없습니다.")
        compose.onNodeWithTag("entry-basic-button").assertDoesNotExist()

        search("Text button")
        compose.onNodeWithTag("catalog-empty").assertExists()
        compose.onNodeWithTag("entry-text-button").assertDoesNotExist()
        compose.onNodeWithTag("filter-implemented").performClick().assertIsOff()
        compose.onNodeWithTag("catalog-list").performScrollToNode(hasTestTag("entry-text-button"))
        compose.onNodeWithTag("entry-text-button").assertIsNotEnabled().assertHasNoClickAction()
        compose.onNodeWithTag("detail-text-button").assertDoesNotExist()
    }

    @Test
    fun backNavigationRestoresSearchAndIndividualDemoState() {
        search("Basic button")
        openDetail("basic-button")
        compose.onNodeWithTag("detail-basic-button").assertExists()
        compose.onNodeWithTag("preview-toggle").assertDoesNotExist()
        compose.onNodeWithTag("preview-text-field").assertDoesNotExist()
        tapDetail("preview-button")
        reveal(hasTestTag("button-count"))
        compose.onNodeWithTag("button-count").assertTextEquals("클릭 1회")
        saveScreenshot("button-detail.png")

        pressBack()
        compose.onNodeWithTag("catalog-home").assertExists()
        compose.onNodeWithTag("catalog-search").assertTextContains("Basic button")
        openDetail("basic-button")
        reveal(hasTestTag("button-count"))
        compose.onNodeWithTag("button-count").assertTextEquals("클릭 1회")
        tapDetail("reset-demo")
        reveal(hasTestTag("button-count"))
        compose.onNodeWithTag("button-count").assertTextEquals("클릭 0회")
        backToCatalog()
        compose.onNodeWithTag("catalog-search").assertTextContains("Basic button")
    }

    @Test
    fun buttonAndToggleControlsBlockInteractionAndResetDefaults() {
        openDetail("basic-button")
        tapDetail("preview-button")
        tapDetail("control-enabled")
        reveal(hasTestTag("preview-button"))
        compose.onNodeWithTag("preview-button").assertIsNotEnabled().performTouchInput { click() }
        reveal(hasTestTag("button-count"))
        compose.onNodeWithTag("button-count").assertTextEquals("클릭 1회")

        tapDetail("control-enabled")
        tapDetail("control-loading")
        reveal(hasTestTag("preview-button"))
        compose.onNodeWithTag("preview-button").assertIsNotEnabled().performTouchInput { click() }
        reveal(hasTestTag("button-count"))
        compose.onNodeWithTag("button-count").assertTextEquals("클릭 1회")
        choose("control-size-0")
        choose("control-style-1")
        tapDetail("control-leading")
        tapDetail("control-trailing")
        tapDetail("reset-demo")
        reveal(hasTestTag("control-enabled"))
        compose.onNodeWithTag("control-enabled").assertIsOn()
        reveal(hasTestTag("control-loading"))
        compose.onNodeWithTag("control-loading").assertIsOff()
        reveal(hasTestTag("control-size"))
        compose.onNodeWithTag("control-size-1").performScrollTo().assertIsSelected()
        reveal(hasTestTag("preview-button"))
        compose.onNodeWithTag("preview-button").assertIsEnabled()
        compose.onNodeWithTag("button-count").assertTextEquals("클릭 0회")

        backToCatalog()
        openDetail("toggle-button")
        reveal(hasTestTag("preview-toggle"))
        compose.onNodeWithTag("preview-toggle").assertIsOff().performClick().assertIsOn()
        reveal(hasTestTag("toggle-state"))
        compose.onNodeWithTag("toggle-state").assertTextEquals("선택 상태: 켜짐")
        tapDetail("control-enabled")
        reveal(hasTestTag("preview-toggle"))
        compose.onNodeWithTag("preview-toggle").assertIsNotEnabled()
        tapDetail("reset-demo")
        reveal(hasTestTag("preview-toggle"))
        compose.onNodeWithTag("preview-toggle").assertIsEnabled().assertIsOff()
    }

    @Test
    fun textFieldErrorCheckboxAndSwitchHaveIndependentDetails() {
        openDetail("text-field")
        reveal(hasTestTag("preview-text-field"))
        compose.onNodeWithTag("preview-text-field").performTextInput("테스트")
        closeSoftKeyboard()
        tapDetail("control-error")
        reveal(hasTestTag("preview-text-field"))
        compose.onNodeWithText("입력 값을 확인해 주세요.").assertExists()
        reveal(hasTestTag("text-state"))
        compose.onNodeWithTag("text-state").assertTextEquals("입력: 테스트 · 3자")
        saveScreenshot("field-detail.png")

        backToCatalog()
        openDetail("checkbox")
        reveal(hasTestTag("preview-checkbox"))
        compose.onNodeWithTag("preview-checkbox").assertIsOff().performClick().assertIsOn()
        reveal(hasTestTag("selection-state"))
        compose.onNodeWithTag("selection-state").assertTextEquals("checked = true · enabled = true")

        backToCatalog()
        openDetail("switch")
        compose.onNodeWithTag("preview-checkbox").assertDoesNotExist()
        reveal(hasTestTag("preview-switch"))
        compose.onNodeWithTag("preview-switch").assertIsOff().performClick().assertIsOn()
        tapDetail("reset-demo")
        reveal(hasTestTag("preview-switch"))
        compose.onNodeWithTag("preview-switch").assertIsOff()
    }

    @Test
    fun tabSelectionClampsToItemCountAndSliderPresetsUpdateValue() {
        openDetail("tabs")
        val settingsTab = hasText("설정") and hasAnyAncestor(hasTestTag("preview-tabs"))
        reveal(hasTestTag("preview-tabs"))
        compose.onNode(settingsTab).performScrollTo().performClick().assertIsSelected()
        reveal(hasTestTag("tab-state"))
        compose.onNodeWithTag("tab-state").assertTextEquals("선택: 설정 (3 / 3)")
        choose("control-count-0")
        reveal(hasTestTag("tab-state"))
        compose.onNodeWithTag("tab-state").assertTextEquals("선택: 미디어 (2 / 2)")
        tapDetail("reset-demo")
        reveal(hasTestTag("tab-state"))
        compose.onNodeWithTag("tab-state").assertTextEquals("선택: 내비 (1 / 3)")

        backToCatalog()
        openDetail("slider")
        choose("control-value-2")
        reveal(hasTestTag("slider-state"))
        compose.onNodeWithTag("slider-state").assertTextEquals("값: 75 / 100")
        tapDetail("reset-demo")
        reveal(hasTestTag("slider-state"))
        compose.onNodeWithTag("slider-state").assertTextEquals("값: 50 / 100")
    }

    @Test
    fun themeChoicePersistsAcrossCatalogAndDetailNavigation() {
        compose.onNodeWithTag("theme-cycle").assertTextEquals("시스템").performClick()
        compose.onNodeWithTag("theme-cycle").assertTextEquals("주간")
        compose.onNodeWithTag("theme-light").assertExists()
        openDetail("basic-button")
        compose.onNodeWithTag("theme-cycle").assertTextEquals("주간").performClick()
        compose.onNodeWithTag("theme-cycle").assertTextEquals("야간")
        compose.onNodeWithTag("theme-dark").assertExists()
        backToCatalog()
        compose.onNodeWithTag("theme-cycle").assertTextEquals("야간")
        compose.onNodeWithTag("theme-dark").assertExists()
        saveScreenshot("catalog-dark.png")
        compose.onNodeWithTag("theme-cycle").performClick().assertTextEquals("시스템")
    }

    @Test
    fun materialColorsAndExpressiveTypographyCanBeInspectedAndReset() {
        openDetail("colors")
        choose("control-color-group-4")
        reveal(hasText("MaterialTheme.colorScheme.error"))
        compose.onNodeWithText("MaterialTheme.colorScheme.error").assertExists()
        saveScreenshot("material-colors.png")
        backToCatalog()

        openDetail("typography")
        tapDetail("control-typography-emphasis")
        reveal(hasTestTag("typography-state"))
        compose.onNodeWithTag("typography-state").assertTextContains("headlineLargeEmphasized", substring = true)
        saveScreenshot("expressive-typography.png")
        backToCatalog()
        openDetail("typography")
        reveal(hasTestTag("control-typography-emphasis"))
        compose.onNodeWithTag("control-typography-emphasis").assertIsOn()
        tapDetail("reset-demo")
        reveal(hasTestTag("control-typography-emphasis"))
        compose.onNodeWithTag("control-typography-emphasis").assertIsOff()
        reveal(hasTestTag("typography-state"))
        compose.onNodeWithTag("typography-state").assertTextContains("headlineLarge ·", substring = true)
    }

    @Test
    fun narrowCatalogWithLargerTextKeepsSearchAndControlsReachable() {
        compose.runOnUiThread {
            val configuration = Configuration(compose.activity.resources.configuration).apply { fontScale = 1.3f }
            val context = ContextThemeWrapper(compose.activity, compose.activity.theme).apply {
                applyOverrideConfiguration(configuration)
            }
            val view = ComposeView(context).apply {
                setContent {
                  androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalConfiguration provides configuration,
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                        context.resources.displayMetrics.density, 1.3f,
                    ),
                  ) {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.requiredSize(628.dp, 855.dp)) { CatalogApp() }
                    }
                  }
                }
            }
            compose.activity.setContentView(view)
        }
        compose.onNodeWithTag("catalog-title").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(getLayout(layouts))
            assertTrue("The rendered text must use the larger font configuration", layouts.single().layoutInput.density.fontScale >= 1.29f)
        }
        compose.onNodeWithTag("category-all").assertExists()
        search("Basic button")
        saveScreenshot("catalog-narrow-large-font.png")
        openDetail("basic-button")
        tapDetail("control-leading")
        tapDetail("control-trailing")
        tapDetail("preview-button")
        reveal(hasTestTag("button-count"))
        compose.onNodeWithTag("button-count").assertTextEquals("클릭 1회")
        saveScreenshot("button-narrow-large-font.png")
        backToCatalog()
        compose.onNodeWithTag("catalog-search").assertTextContains("Basic button")
    }

    private fun search(query: String) {
        compose.onNodeWithTag("catalog-search").performTextReplacement(query)
        closeSoftKeyboard()
    }

    private fun openDetail(id: String) {
        compose.onNodeWithTag("catalog-list").performScrollToNode(hasTestTag("entry-$id"))
        compose.onNodeWithTag("entry-$id").performClick()
        compose.onNodeWithTag("detail-$id").assertExists()
    }

    private fun backToCatalog() {
        compose.onNodeWithTag("catalog-back").performClick()
        compose.onNodeWithTag("catalog-home").assertExists()
    }

    private fun reveal(matcher: SemanticsMatcher) {
        compose.onNode(matcher).performScrollTo()
    }

    private fun tapDetail(tag: String) {
        reveal(hasTestTag(tag))
        compose.onNodeWithTag(tag).performClick()
    }

    private fun choose(tag: String) {
        // Reveal the group in the vertical viewport before scrolling its horizontal chip row.
        reveal(hasTestTag(tag.substringBeforeLast("-")))
        compose.onNodeWithTag(tag).performScrollTo().performClick().assertIsSelected()
    }

    private fun saveScreenshot(name: String) {
        val output = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val directory = if (output != null) File(output, "screenshots") else
            File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "screenshots")
        directory.mkdirs()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        // ASCII transport avoids binary transcoding by the device's test-output collector.
        val bytes = ByteArrayOutputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            it.toByteArray()
        }
        File(directory, "$name.b64").writeText(Base64.encodeToString(bytes, Base64.NO_WRAP))
    }
}
