package dev.sample.pleos.design.demo.demos.foundations

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.sample.pleos.design.demo.catalog.ui.ChoiceControl
import dev.sample.pleos.design.demo.catalog.ui.DemoWorkbench
import dev.sample.pleos.design.demo.catalog.ui.EventLabel
import dev.klyves.pleos.designsystem.theme.PleosTheme
import java.util.Locale

private data class InspectedColor(
    val name: String,
    val label: String,
    val token: String,
    val color: Color,
    val use: String,
    val expression: String = "PleosTheme.colors.$name",
)

@Composable
fun ColorsDemo() {
    var groupIndex by rememberSaveable { mutableIntStateOf(0) }
    var roleIndex by rememberSaveable { mutableIntStateOf(0) }
    val colors = PleosTheme.colors
    val material = MaterialTheme.colorScheme
    val groups = listOf(
        listOf(
            InspectedColor("background", "배경", "background_primary → basic_50", colors.background, "화면의 기본 배경"),
            InspectedColor("surface", "기본 표면", "surface_basic", colors.surface, "패널과 콘텐츠 표면"),
            InspectedColor("surfaceVariant", "높은 표면", "surface_high → basic_100", colors.surfaceVariant, "표면 계층 구분"),
            InspectedColor("border", "테두리", "surface_accent → basic_200 · 샘플 역할", colors.border, "영역 경계 표시"),
        ),
        listOf(
            InspectedColor("onSurface", "기본 텍스트", "text primary · 100%", colors.onSurface, "제목과 주요 본문"),
            InspectedColor("onSurfaceVariant", "보조 텍스트", "text secondary · 84%", colors.onSurfaceVariant, "보조 설명"),
            InspectedColor("onSurfaceTertiary", "세 번째 텍스트", "text tertiary · 64%", colors.onSurfaceTertiary, "덜 강조하는 설명"),
            InspectedColor("onSurfaceDisabled", "비활성 텍스트", "text quaternary · 32%", colors.onSurfaceDisabled, "비활성 상태의 텍스트"),
        ),
        listOf(
            InspectedColor("primary", "채움 버튼", "button_filled_enabled → basic_600", colors.primary, "Filled 버튼 배경"),
            InspectedColor("onPrimary", "채움 버튼 내용", "샘플의 버튼 대비색", colors.onPrimary, "Filled 버튼의 텍스트와 아이콘"),
            InspectedColor("neutral", "기본 버튼", "button_basic_enabled · 샘플 Dark 적응", colors.neutral, "Basic 버튼 배경"),
            InspectedColor("onNeutral", "기본 버튼 내용", "샘플의 버튼 대비색", colors.onNeutral, "Basic 버튼의 텍스트와 아이콘"),
        ),
        listOf(
            InspectedColor("informativeActive", "활성", "informative_active", colors.informativeActive, "활성 상태 강조"),
            InspectedColor("informativePositive", "긍정", "informative_positive", colors.informativePositive, "긍정 상태 강조"),
            InspectedColor("error", "오류", "informative_negative → error · 샘플 역할", colors.error, "오류와 부정 상태"),
            InspectedColor("informativeAutonomousDriving", "자율주행", "informative_autonomous_driving", colors.informativeAutonomousDriving, "자율주행 상태 강조"),
        ),
        listOf(
            InspectedColor("error", "오류 글자·아이콘", "원본 negative에서 콘텐츠 대비 보정", material.error, "기본·배경·높은 표면에서 4.5:1 이상", "MaterialTheme.colorScheme.error"),
            InspectedColor("tertiary", "강조 글자·아이콘", "원본 positive에서 콘텐츠 대비 보정", material.tertiary, "기본·배경·높은 표면에서 4.5:1 이상", "MaterialTheme.colorScheme.tertiary"),
            InspectedColor("outline", "입력·선택 경계", "원본 보조 텍스트에서 콘텐츠 대비 보정", material.outline, "활성 입력·선택 컨트롤의 경계", "MaterialTheme.colorScheme.outline"),
            InspectedColor("surfaceContainer", "Material 표면", "surface_high → Material 표면 역할", material.surfaceContainer, "Material 컴포넌트의 중립 표면", "MaterialTheme.colorScheme.surfaceContainer"),
        ),
    )
    val roles = groups[groupIndex]
    val role = roles[roleIndex]
    val hex = String.format(Locale.ROOT, "#%08X", role.color.toArgb())

    DemoWorkbench(
        code = """
            val color = ${role.expression}
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(color)
            )
        """.trimIndent(),
        onReset = {
            groupIndex = 0
            roleIndex = 0
        },
        preview = {
            Text(role.label, style = MaterialTheme.typography.titleSmall)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .background(role.color, RoundedCornerShape(16.dp))
                    .testTag("preview-color"),
            )
            EventLabel(role.expression)
            EventLabel("토큰: ${role.token}")
            EventLabel("ARGB: $hex · Alpha ${(role.color.alpha * 100).toInt()}%", Modifier.testTag("color-state"))
            EventLabel(role.use)
        },
        controls = {
            ChoiceControl(
                label = "역할 그룹",
                options = listOf("표면", "텍스트", "버튼", "상태", "Material 적용"),
                selectedIndex = groupIndex,
                onSelected = {
                    groupIndex = it
                    roleIndex = 0
                },
                tag = "control-color-group",
            )
            ChoiceControl(
                label = "색상 역할",
                options = roles.map { it.label },
                selectedIndex = roleIndex,
                onSelected = { roleIndex = it },
                tag = "control-color-role",
            )
            EventLabel("현재 테마의 값을 표시합니다. Alpha 색상은 미리보기 표면에 합성됩니다.")
        },
    )
}
