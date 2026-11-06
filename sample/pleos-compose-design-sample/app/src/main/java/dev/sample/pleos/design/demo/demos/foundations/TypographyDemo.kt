package dev.sample.pleos.design.demo.demos.foundations

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import dev.sample.pleos.design.demo.catalog.ui.ChoiceControl
import dev.sample.pleos.design.demo.catalog.ui.BooleanControl
import dev.sample.pleos.design.demo.catalog.ui.CatalogTypography
import dev.sample.pleos.design.demo.catalog.ui.CatalogLayout
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.sample.pleos.design.demo.catalog.ui.EventLabel
import dev.sample.pleos.design.ui.theme.PleosTheme

private val TypographySamples = listOf(
    "다음 목적지로 출발합니다",
    "Ready for your next journey",
    "Pleos와 함께하는 드라이브 123",
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TypographyDemo() {
    var emphasized by rememberSaveable { mutableStateOf(false) }
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var sizeIndex by rememberSaveable { mutableIntStateOf(0) }
    var sampleIndex by rememberSaveable { mutableIntStateOf(0) }
    var sampleText by rememberSaveable { mutableStateOf(TypographySamples[0]) }
    val typography = PleosTheme.typography
    val styles = when (categoryIndex) {
        0 -> listOf(typography.headlineLarge, typography.headlineMedium, typography.headlineSmall)
        1 -> listOf(typography.titleLarge, typography.titleMedium, typography.titleSmall)
        2 -> listOf(typography.bodyLarge, typography.bodyMedium, typography.bodySmall)
        else -> listOf(typography.labelMedium, typography.labelSmall)
    }
    val styleNames = when (categoryIndex) {
        0 -> listOf("headlineLarge", "headlineMedium", "headlineSmall")
        1 -> listOf("titleLarge", "titleMedium", "titleSmall")
        2 -> listOf("bodyLarge", "bodyMedium", "bodySmall")
        else -> listOf("labelMedium", "labelSmall")
    }
    val sizeNames = if (categoryIndex == 3) listOf("Medium", "Small") else listOf("Large", "Medium", "Small")
    val emphasizedStyles = when (categoryIndex) {
        0 -> listOf(typography.headlineLargeEmphasized, typography.headlineMediumEmphasized, typography.headlineSmallEmphasized)
        1 -> listOf(typography.titleLargeEmphasized, typography.titleMediumEmphasized, typography.titleSmallEmphasized)
        2 -> listOf(typography.bodyLargeEmphasized, typography.bodyMediumEmphasized, typography.bodySmallEmphasized)
        else -> listOf(typography.labelMediumEmphasized, typography.labelSmallEmphasized)
    }
    val style = if (emphasized) emphasizedStyles[sizeIndex] else styles[sizeIndex]
    val styleName = styleNames[sizeIndex] + if (emphasized) "Emphasized" else ""
    val compactStyle = CatalogTypography.body
    val escapedText = sampleText
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
        .replace("\t", "\\t")
        .replace("\$", "\\\$")

    DemoWorkbench(
        code = """
            Text(
                text = "$escapedText",
                style = PleosTheme.typography.$styleName,
                color = PleosTheme.colors.onSurface,
            )
        """.trimIndent(),
        onReset = {
            categoryIndex = 0
            sizeIndex = 0
            sampleIndex = 0
            sampleText = TypographySamples[0]
            emphasized = false
        },
        preview = {
            Text(
                text = sampleText,
                style = style,
                color = PleosTheme.colors.onSurface,
                modifier = Modifier.fillMaxWidth().testTag("preview-typography"),
            )
            EventLabel(
                text = "$styleName · ${style.fontSize.value.toInt()}sp / 행간 ${style.lineHeight.value.toInt()}sp · Weight ${(style.fontWeight ?: FontWeight.Normal).weight}",
                modifier = Modifier.testTag("typography-state"),
            )
            EventLabel("Asta Sans · 시스템 글꼴 배율을 따릅니다.")
        },
        controls = {
            BooleanControl("Expressive 강조", emphasized, { emphasized = it }, "control-typography-emphasis")
            ChoiceControl(
                label = "스타일 분류",
                options = listOf("Headline", "Title", "Body", "Label"),
                selectedIndex = categoryIndex,
                onSelected = {
                    categoryIndex = it
                    sizeIndex = 0
                },
                tag = "control-typography-category",
            )
            ChoiceControl(
                label = "크기",
                options = sizeNames,
                selectedIndex = sizeIndex,
                onSelected = { sizeIndex = it },
                tag = "control-typography-size",
            )
            ChoiceControl(
                label = "문구 예제",
                options = listOf("한국어", "English", "혼합"),
                selectedIndex = sampleIndex,
                onSelected = {
                    sampleIndex = it
                    sampleText = TypographySamples[it]
                },
                tag = "control-typography-sample",
            )
            OutlinedTextField(
                value = sampleText,
                onValueChange = { sampleText = it; sampleIndex = -1 },
                label = { Text("미리보기 문구", style = compactStyle) },
                textStyle = compactStyle,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().heightIn(min = CatalogLayout.touchTarget).testTag("control-sample-text"),
            )
        },
    )
}
