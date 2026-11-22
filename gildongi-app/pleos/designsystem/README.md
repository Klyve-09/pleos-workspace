# Pleos 공통 디자인 시스템

**기준:** 길동이앱·Pleos Compose 디자인 샘플이 함께 쓰는 독립 Android 라이브러리. 테마·폰트·표현 규칙·공통 컴포넌트 원본을 이 모듈 한곳에서 관리. Pleos 배포 공식 UI 라이브러리 아님.
관련 문서: [디자인 토큰](docs/design-tokens.md) · [컴포넌트 출처](docs/component-sources.md) · [컴포넌트 구현 현황](docs/component-catalog.md) · [`pleos/a2ui`](../a2ui/README.md)

- 의존: Vehicle SDK·A2UI 의존 없음. 둘 다 별도 연동 모듈에서 관리
- A2UI 컴포넌트 연결: [`pleos/a2ui`](../a2ui/README.md)
- 기반: 디자인 샘플 `e414503` 커밋의 테마·색상 대비 계약. 이후 Material 고정 색상 역할 보완도 샘플과 함께 반영

## 구성

| 파일·폴더 | 내용 |
|---|---|
| `PleosColors.kt` | 공식 가이드의 원본 팔레트·의미 토큰 |
| `PleosColorScheme.kt` | Material 색상 역할·콘텐츠 대비 보정 |
| `PleosTheme.kt` | Asta Sans · 기본·강조 Typography · 16/24/32dp 모서리 · standard 모션 |
| `PleosPresentation.kt` | 설정 앱과 비교해 보완한 화면용 글자 스타일(`PleosTextStyles`)·간격(`PleosSpacing`) |
| `components/` | 버튼·아이콘 버튼·토글 버튼·슬라이더·텍스트 필드·패널·팝업·체크박스·스위치·탭·공통 컨트롤 크기. 가이드 반영 범위·Material 어댑터 차이: [컴포넌트 출처](docs/component-sources.md) · [컴포넌트 구현 현황](docs/component-catalog.md) |
| `res/font` · `assets/licenses` | 앱에서 옮긴 동일한 Asta Sans·OFL 원문. APK 라이선스 경로 `assets/licenses/AstaSans-OFL.txt` |
| `design/` | [공식 다운로드 Figma 원본](design/Pleos_Connect_design_assets_215.fig) 무수정 보관. Figma Import로 코드와 비교 가능. 디자인 자료 권리는 원저작자 소유 |

**테마·A2UI 경계**
- 앱 `GildongiTheme`·디자인 카탈로그: 같은 `PleosTheme` 사용
- Material A2UI 텍스트: 이 테마 상속
- 버튼·카드·입력 필드·체크박스·슬라이더·탭의 A2UI 연결: 별도 `pleos/a2ui` 어댑터 담당
- 이 모듈: 일반 Compose API·콘텐츠 슬롯만 제공. A2UI 참조 안 함

**`PleosIconButton`**
- 용도: 소개·돌아가기·저장 같은 아이콘 전용 동작
- 접근성: `contentDescription`에 동작 이름, 내부 아이콘 설명은 `null` → 중복 읽기 방지
- 지원: `PleosControlSize` 100/80/64dp 크기 · 선택적 `selected` 상태
- 확인: 디자인 카탈로그 Actions → Icon button에서 크기·선택·클릭 동작
- 미제공: 비활성화·로딩 API

**`PleosPopup`**
- System Popup 가이드에 대응하는 앱 내부 모달
- 구성: 제목 · 선택 설명 · 스크롤 본문 · 고정 하단 버튼. 제목·하단 버튼은 본문 스크롤에 미포함
- 폭: Medium 760dp / Large 1200dp 최대 폭을 현재 앱 창에 맞춰 축소
- 버튼: 한 개 또는 두 개 · 가로·세로·자동 배치
- 닫기: 바깥 터치로 닫히지 않음. 닫기 버튼·시스템 Back 동작은 호출자가 결정
- 정보 페이지: 같은 팝업 안에서 본문만 전환 → 중첩 없이 구성
- 확인: 카탈로그 Popups → System Popup

## 화면용 글자와 간격

- 출처: 디자인 카탈로그 `CatalogPresentation.kt`에서 검증한 표시 규칙을 공통 API로 이전
- 성격: Pleos 설정 앱과 크기를 비교해 정한 앱 표현 규칙. 공식 가이드 원본 Typography와 구분
- 제외: 카탈로그의 메뉴 폭·반응형 분기점

| `PleosTextStyles` | 용도 | 글자 크기 / 행간 |
| --- | --- | --- |
| `heading` | 화면 제목 | 56 / 72sp |
| `section` | 구역 제목 | 36 / 48sp |
| `body` | 본문·메뉴 | 32 / 44sp |
| `supporting` | 설명 | 28 / 42sp |
| `caption` | 상태·보조 정보 | 26 / 36sp |
| `code` | 코드·로그 | 26 / 40sp, Monospace |

| `PleosSpacing` | 용도 | 값 |
| --- | --- | --- |
| `heading` | 제목–설명 | 16dp |
| `paragraph` | 문단 | 24dp |
| `panel` | 패널 간격·안쪽 여백 | 32dp |
| `section` | 큰 구역 간격 | 40dp |

- 단위: 글자 sp · 여백 dp. 시스템 글꼴 배율 따름
- 사용: `PleosTheme` 안에서 사용(아래 예). 길동이앱 화면 제목·설명·오류 대체 화면에 연결
- 기존 A2UI 내부 Text/Column의 역할 매핑·간격: SDK 구현 유지. 이 API 추가만으로 바뀌지 않음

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

- 길동이앱: Gradle 루트 아래 `pleos/designsystem/`를 `:pleos:designsystem`으로 포함
- 디자인 샘플: `gildongi-app/pleos/designsystem/` 소스 사용

```kotlin
include(":pleos:designsystem")
```

| 항목 | 기준 |
|---|---|
| 앱 모듈 의존성 | `implementation(project(":pleos:designsystem"))` |
| 공통 API 패키지 | `dev.klyves.pleos.designsystem` |
| 빌드 조건 | 저장소 전체 필요. Maven 배포 미설정 |
| 라이브러리 선언 | Compose BOM 2026.09.00 · Material 3 1.5.0-rc01. 소비 프로젝트 버전 카탈로그에 의존 안 함 |
| 플러그인 버전 | Gradle·Android·Kotlin 플러그인은 각 소비 프로젝트에서 관리 |
| 소비 프로젝트 기본 환경 | Gradle 9.8.0 / AGP 9.4.1 / Kotlin 2.4.20 / JDK 17 / compileSdk 37.1 / minSdk 28 (두 프로젝트 공통) |

## 검증

- 앱 빌드·Lint·계측 결과: [길동이앱 검증 기록](../../../docs/verification.md)에 기록
- 유지 기준: [디자인 토큰과 보정 정책](docs/design-tokens.md)
- 단위 테스트: 색상 쌍·세 가지 콘텐츠 표면의 대비 확인. 모든 배경·상태의 가독성 보장 아님
- 공식 문서 출처·확인일: 해당 문서에 기록

저장소 루트에서 실행.

```sh
./gildongi-app/gradlew -p gildongi-app \
  :pleos:designsystem:assembleDebug :pleos:designsystem:testDebugUnitTest \
  :pleos:designsystem:lintDebug :app:assembleDebug :app:lintDebug
./sample/pleos-compose-design-sample/gradlew -p sample/pleos-compose-design-sample \
  :pleos:designsystem:testDebugUnitTest :pleos:designsystem:lintDebug \
  :app:assembleDebug :app:lintDebug :app:connectedDebugAndroidTest
```

- 산출물 분리: 같은 소스를 두 Gradle 빌드가 사용 → 각 소비 프로젝트의 `build/pleos/designsystem/`에 분리
- AAR: `gildongi-app/build/pleos/designsystem/outputs/aar/designsystem-debug.aar` 또는 `sample/pleos-compose-design-sample/build/pleos/designsystem/outputs/aar/designsystem-debug.aar`
- 앱 APK: 각 프로젝트의 `app/build/outputs/apk/debug/app-debug.apk`
