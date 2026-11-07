# Pleos 공통 디자인 시스템

길동이앱과 Pleos Compose 디자인 샘플이 함께 사용하는 독립 Android 라이브러리입니다. 테마·폰트·표현 규칙과 공통 컴포넌트의 원본을 이 모듈 한곳에서 관리합니다. Vehicle SDK와 A2UI는 별도 연동 모듈에서 관리하며 이 모듈은 해당 의존성을 갖지 않습니다. A2UI 컴포넌트 연결은 [`pleos/a2ui`](../a2ui/README.md)를 봅니다. Pleos가 배포하는 공식 UI 라이브러리는 아닙니다.

- 기반: 디자인 샘플의 `e414503` 커밋에 포함된 테마·색상 대비 계약. 이후 Material 고정 색상 역할 보완도 샘플과 함께 반영했습니다.
- `PleosColors.kt`: 공식 가이드의 원본 팔레트와 의미 토큰.
- `PleosColorScheme.kt`: Material 색상 역할과 콘텐츠 대비 보정.
- `PleosTheme.kt`: Asta Sans, 기본·강조 Typography, 16/24/32dp 모서리, standard 모션.
- `PleosPresentation.kt`: 설정 앱과 비교해 보완한 화면용 글자 스타일(`PleosTextStyles`)과 간격(`PleosSpacing`).
- `components/`: 버튼·아이콘 버튼·토글 버튼·슬라이더·텍스트 필드·패널·팝업·체크박스·스위치·탭과 공통 컨트롤 크기. 가이드 반영 범위와 Material 어댑터의 차이는 [컴포넌트 출처](docs/component-sources.md)와 [컴포넌트 구현 현황](docs/component-catalog.md)를 봅니다.
- `res/font`와 `assets/licenses`: 앱에서 옮긴 동일한 Asta Sans와 OFL 원문. APK의 라이선스 경로는 `assets/licenses/AstaSans-OFL.txt`입니다.
- `design/`: [공식 다운로드 Figma 원본](design/Pleos_Connect_design_assets_215.fig)을 수정 없이 보관합니다. Figma에서 Import해 코드와 비교할 수 있으며, 디자인 자료의 권리는 원저작자에게 있습니다.

앱의 `GildongiTheme`과 디자인 카탈로그는 같은 `PleosTheme`을 사용합니다. Material A2UI 텍스트는 이 테마를 상속합니다. 버튼·카드·입력 필드·체크박스·슬라이더·탭의 A2UI 연결은 별도 `pleos/a2ui` 어댑터가 담당합니다. 이 모듈은 일반 Compose API와 콘텐츠 슬롯만 제공하며 A2UI를 참조하지 않습니다.

`PleosIconButton`은 소개·돌아가기·저장 같은 아이콘 전용 동작에 사용합니다. `contentDescription`으로 동작 이름을 제공하고 내부 아이콘의 설명은 `null`로 두어 중복 읽기를 피합니다. `PleosControlSize`의 100/80/64dp 크기와 선택적 `selected` 상태를 지원하며, 디자인 카탈로그의 Actions → Icon button에서 크기와 선택·클릭 동작을 확인할 수 있습니다. 비활성화·로딩 API는 아직 제공하지 않습니다.

`PleosPopup`은 System Popup 가이드에 대응하는 앱 내부 모달입니다. 제목·선택 설명·스크롤 본문·고정 하단 버튼을 제공하며 Medium 760dp / Large 1200dp 최대 폭을 현재 앱 창에 맞춰 줄입니다. 한 개 또는 두 개 버튼과 가로·세로·자동 배치를 지원합니다. 제목과 하단 버튼은 본문 스크롤에 포함하지 않습니다. 바깥 터치로 닫히지 않으며 닫기 버튼과 시스템 Back의 동작은 호출자가 정합니다. 같은 팝업 안에서 본문만 전환하면 정보 페이지를 중첩 없이 구성할 수 있습니다. 카탈로그의 Popups → System Popup에서 확인할 수 있습니다.

## 화면용 글자와 간격

디자인 카탈로그의 `CatalogPresentation.kt`에서 검증한 표시 규칙을 공통 API로 옮겼습니다. Pleos 설정 앱과 크기를 비교해 정한 앱 표현 규칙이며, 공식 가이드의 원본 Typography와 구분합니다. 카탈로그의 메뉴 폭과 반응형 분기점은 포함하지 않습니다.

| `PleosTextStyles` | 용도 | 글자 크기 / 행간 |
| --- | --- | --- |
| `heading` | 화면 제목 | 56 / 72sp |
| `section` | 구역 제목 | 36 / 48sp |
| `body` | 본문·메뉴 | 32 / 44sp |
| `supporting` | 설명 | 28 / 42sp |
| `caption` | 상태·보조 정보 | 26 / 36sp |
| `code` | 코드·로그 | 26 / 40sp, Monospace |

`PleosSpacing.heading`은 제목–설명 16dp, `paragraph`는 문단 24dp, `panel`은 패널 간격·안쪽 여백 32dp, `section`은 큰 구역 간격 40dp입니다. 글자는 sp, 여백은 dp를 사용하며 시스템의 글꼴 배율을 따릅니다.

다음처럼 `PleosTheme` 안에서 사용합니다. 길동이앱의 화면 제목·설명과 오류 대체 화면에도 연결했습니다. 기존 A2UI 내부 Text/Column의 역할 매핑과 간격은 SDK 구현을 유지하며, 이 API를 추가하는 것만으로 바뀌지는 않습니다.

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.klyves.pleos.designsystem.theme.PleosTheme

PleosTheme {
    Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.heading)) {
        Text("화면 제목", style = PleosTextStyles.heading)
        Text("설명 문장", style = PleosTextStyles.supporting)
    }
}
```

## 앱에서 사용하기

두 앱의 `settings.gradle.kts`는 같은 소스 폴더를 `:pleos:designsystem`으로 포함합니다. 다음은 `gildongi-app/` 기준이며, 디자인 샘플은 상대 경로를 `../../pleos`로 사용합니다.

```kotlin
include(":pleos:designsystem")
project(":pleos").projectDir = file("../pleos")
project(":pleos:designsystem").projectDir = file("../pleos/designsystem")
```

각 앱 모듈의 의존성은 `implementation(project(":pleos:designsystem"))`입니다. 공통 API 패키지는 `dev.klyves.pleos.designsystem`입니다. 저장소 전체가 있어야 빌드할 수 있으며, 현재 Maven 배포는 설정하지 않았습니다.

라이브러리는 소비 프로젝트의 버전 카탈로그에 의존하지 않고 Compose BOM 2026.09.00과 Material 3 1.5.0-rc01을 선언합니다. Gradle·Android·Kotlin 플러그인 버전은 각 소비 프로젝트에서 관리합니다. 두 소비 프로젝트의 기본 환경은 Gradle 9.8.0 / AGP 9.4.1 / Kotlin 2.4.20 / JDK 17 / compileSdk 37.1 / minSdk 28입니다.

## 검증

[2026-11-07 두 소비자 통합 검증 기록](docs/verification.md)에 빌드·Lint·단위 테스트·에뮬레이터 UI 테스트와 실제 실행 결과를 기록했습니다.

[디자인 토큰과 보정 정책](docs/design-tokens.md)을 기준으로 유지합니다. 색상 쌍과 세 가지 콘텐츠 표면의 대비는 단위 테스트로 확인하며, 모든 배경·상태의 가독성을 보장하는 의미는 아닙니다. 공식 문서의 출처와 확인일은 해당 문서에 기록합니다.

저장소 루트에서 실행합니다.

```sh
./gildongi-app/gradlew -p gildongi-app \
  :pleos:designsystem:assembleDebug :pleos:designsystem:testDebugUnitTest \
  :pleos:designsystem:lintDebug :app:assembleDebug :app:lintDebug
./sample/pleos-compose-design-sample/gradlew -p sample/pleos-compose-design-sample \
  :pleos:designsystem:testDebugUnitTest :pleos:designsystem:lintDebug \
  :app:assembleDebug :app:lintDebug :app:connectedDebugAndroidTest
```

같은 소스를 두 Gradle 빌드가 사용하므로 빌드 결과물은 각 소비 프로젝트의 `build/pleos/designsystem/`에 분리합니다. AAR은 `gildongi-app/build/pleos/designsystem/outputs/aar/designsystem-debug.aar` 또는 `sample/pleos-compose-design-sample/build/pleos/designsystem/outputs/aar/designsystem-debug.aar`에 생성됩니다. 앱 APK 경로는 각 프로젝트의 `app/build/outputs/apk/debug/app-debug.apk`입니다.
