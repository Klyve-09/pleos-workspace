package dev.sample.pleos.design.demo.catalog.data

enum class ImplementationStatus(val label: String, val isAvailable: Boolean) {
    PARTIAL("부분 구현", true), ADAPTED("테마 어댑터", true), PLANNED("미구현", false),
    SAMPLE("샘플", true), FOUNDATION("기초", true),
}

data class CatalogCategory(val id: String, val title: String)

data class CatalogEntry(
    val id: String,
    val categoryId: String,
    val title: String,
    val description: String,
    val status: ImplementationStatus,
    val sourcePath: String? = null,
    val guideUrl: String? = null,
    val searchTerms: String = "",
    val official: Boolean = true,
)

val CatalogCategories = listOf(
    CatalogCategory("actions", "Actions"), CatalogCategory("bar", "Bar"),
    CatalogCategory("controllers", "Controllers"), CatalogCategory("indicator", "Indicator"),
    CatalogCategory("dropdown", "Dropdown"), CatalogCategory("fields", "Fields"),
    CatalogCategory("page-navigation", "Page Navigation"), CatalogCategory("popups", "Popups"),
    CatalogCategory("tabs", "Tabs"), CatalogCategory("selections", "Selections"),
    CatalogCategory("spinner", "Spinner"), CatalogCategory("system-notification", "System Notification"),
    CatalogCategory("toast", "Toast"), CatalogCategory("widgets", "Widgets"),
    CatalogCategory("foundations", "Foundations"), CatalogCategory("layout", "Sample Layout"),
    CatalogCategory("a2ui", "A2UI"),
)

private const val Guide = "https://document.pleos.ai/docs/connect/guide/docs-design/"
private const val Source = "pleos/designsystem/src/main/java/dev/klyves/pleos/designsystem/"

private fun entry(
    id: String, category: String, title: String, description: String,
    status: ImplementationStatus = ImplementationStatus.PLANNED,
    source: String? = null, guide: String = "components/$category", aliases: String = "",
) = CatalogEntry(id, category, title, description, status,
    source?.let { Source + "components/" + it }, Guide + guide, aliases)

val CatalogEntries = listOf(
    CatalogEntry("a2ui-components", "a2ui", "A2UI · Pleos", "공통 렌더러·데이터 바인딩·이벤트와 JSONL·스키마", ImplementationStatus.SAMPLE,
        "pleos/a2ui/src/main/java/dev/klyves/pleos/a2ui/PleosA2uiCatalog.kt", searchTerms = "에이투유아이 A2UI 카드 입력 탭 목록", official = false),
    entry("basic-button", "actions", "Basic button", "크기·위계·활성화·로딩·아이콘과 클릭 이벤트", ImplementationStatus.PARTIAL,
        "actions/PleosButton.kt", "components/actions/basic-button", "기본 버튼"),
    entry("toggle-button", "actions", "Toggle button", "크기·활성화·선택 상태와 변경 이벤트", ImplementationStatus.PARTIAL,
        "actions/PleosToggleButton.kt", "components/actions/toggle-button", "토글 버튼"),
    entry("text-button", "actions", "Text button", "텍스트 버튼", guide = "components/actions/text-button"),
    entry("icon-button", "actions", "Icon button", "크기·선택 상태·접근성 이름과 클릭 이벤트", ImplementationStatus.PARTIAL,
        "actions/PleosIconButton.kt", "components/actions/icon-button", "아이콘 버튼"),
    entry("keypad", "actions", "Keypad", "키 배열과 입력 동작", guide = "components/actions/keypad", aliases = "키패드"),
    entry("window-bar", "bar", "Window bar", "시스템 창 크기 변경과 드래그 핸들"),
    entry("scroll-bar", "bar", "Scroll bar", "스크롤 위치와 드래그 제어"),
    entry("slider", "controllers", "Continuous Slider", "값 변경·범위·활성화와 드래그 이벤트", ImplementationStatus.ADAPTED,
        "controllers/PleosSlider.kt", aliases = "슬라이더 음량"),
    entry("centered-slider", "controllers", "Centered Slider", "중앙을 기준으로 조절하는 슬라이더"),
    entry("stepper", "controllers", "Stepper", "증가·감소 버튼과 현재 값"),
    entry("indicator", "indicator", "Indicator", "상태 표시기"),
    entry("dropdown", "dropdown", "Dropdown", "옵션 목록 선택"),
    entry("text-field", "fields", "Text Field", "입력·오류·보조 문구와 활성화 상태", ImplementationStatus.ADAPTED,
        "fields/PleosTextField.kt", "components/fields/text-field", "텍스트 입력 필드"),
    entry("number-field", "fields", "Number Field", "숫자 입력과 범위 처리", guide = "components/fields/number-field"),
    entry("page-navigation", "page-navigation", "Page Navigation", "화면 깊이와 주요 메뉴 이동"),
    entry("system-popup", "popups", "System Popup", "제목·스크롤 본문·고정 버튼과 크기·배치", ImplementationStatus.PARTIAL,
        "popups/PleosPopup.kt", "components/popups/system-popup", "팝업 다이얼로그"),
    entry("toast-popup", "popups", "Toast Popup", "토스트 팝업", guide = "components/popups/toast-popup"),
    entry("tabs", "tabs", "Tabs", "항목 수와 탭 선택 이벤트", ImplementationStatus.PARTIAL,
        "tabs/PleosTabs.kt", "components/segmented-menu", "탭"),
    entry("checkbox", "selections", "Checkbox", "체크 상태·활성화와 선택 이벤트", ImplementationStatus.PARTIAL,
        "selections/PleosCheckbox.kt", "components/selections/checkbox", "체크박스"),
    entry("radio", "selections", "Radio button", "그룹 안의 단일 선택", guide = "components/selections/radio"),
    entry("switch", "selections", "Switch", "켜짐·꺼짐·활성화와 변경 이벤트", ImplementationStatus.ADAPTED,
        "selections/PleosSwitch.kt", "components/selections/switches", "스위치"),
    entry("spinner", "spinner", "Spinner", "진행 상태 표시"),
    entry("system-notification", "system-notification", "System Notification", "시스템 알림", guide = "components/notification/system-notification"),
    entry("toast", "toast", "Toast", "짧은 안내 메시지"),
    entry("widgets", "widgets", "Widgets", "위젯 컨테이너와 상호작용"),
    CatalogEntry("colors", "foundations", "Colors", "색상 역할과 현재 테마의 HEX 값", ImplementationStatus.FOUNDATION,
        Source + "theme/PleosColors.kt", Guide + "foundations/colors", "색상 토큰", official = false),
    CatalogEntry("typography", "foundations", "Typography", "Asta Sans 스타일·크기·행간", ImplementationStatus.FOUNDATION,
        Source + "theme/PleosTheme.kt", Guide + "foundations/typography", "글꼴 폰트 타이포그래피", official = false),
    CatalogEntry("panel", "layout", "Panel", "샘플용 패널의 내용과 배치", ImplementationStatus.SAMPLE,
        Source + "components/layout/PleosPanel.kt", searchTerms = "패널 레이아웃", official = false),
)
