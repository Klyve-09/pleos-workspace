# Pleos A2UI

`dev.klyves.pleos.a2ui` · `:pleos:a2ui`
**사용:** 길동이앱 · 컴포넌트 카탈로그
**제공:** Android 라이브러리. AndroidX A2UI **1.0.0-alpha02** · JSON **v0.9.1** 고정
관련 문서: 설계·경계 [ADR 0010](../../../docs/adr.md#adr-0010)

## 빌드·의존성

- 별도 Gradle 루트 아님. 두 소비자의 settings에서 이 디렉터리를 `:pleos:a2ui`로 포함 → `implementation(project(":pleos:a2ui"))`
- 산출물: 각 빌드의 `build/pleos/a2ui/outputs/aar/a2ui-debug.aar`
- 의존: 공통 디자인 시스템
- 참조 안 함: Vehicle SDK · Gleo · Jev · 앱의 추천 기능

| 항목 | 기준 |
|---|---|
| namespace | `dev.klyves.pleos.a2ui` |
| SDK·JVM | compileSdk 37.1 · minSdk 28 · JVM 17 |
| Compose | Runtime·UI·Foundation·Animation 1.13.0-alpha03 |
| Material·BOM | Material 3 1.5.0-rc01 · Compose BOM 2026.09.00 |
| 실행 검증 | Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a |

- SDK·에뮬레이터·샘플 코드를 런타임에 내려받지 않음

## 컴포넌트 계약

- 카탈로그 ID: `urn:dev.klyves.pleos:a2ui:catalog:v1`
- 자체 ID 사용: 표준 Basic Catalog 전체 구현이 아님
- 표준 컴포넌트의 속성·바인딩·검사: AndroidX 인터페이스 준수

| 컴포넌트 | 구현 |
|---|---|
| Text, Icon, Row, Column, Divider | 공식 구현 + PleosTheme |
| List | 공식 구현 + 최대 480dp viewport; template의 상대 경로 바인딩 지원 |
| Card | Pleos 색상·모서리·테두리·간격, 자식 컴포넌트 렌더링 |
| Button | PleosButton 콘텐츠 슬롯, primary/default, borderless는 테마가 적용된 Material TextButton. 자식 준비 상태·checks로 입력 제한 |
| TextField | PleosTextField, 양방향 바인딩·checks·정규식·Short/Long/Number/Obscured |
| CheckBox, Slider | 공통 Pleos 컨트롤, 바인딩과 검사 오류 표시. Slider는 연속 값이며 잘못된 범위를 오류로 보고 |
| Tabs | PleosTabs + 선택한 자식. 선택 상태는 클라이언트에 유지 |
| Image | `PleosA2uiImageRenderer`를 제공한 경우에만 등록. URL·리소스 해석과 로딩은 호스트 책임 |

- 등록 수: 기본 12개 · Image 제공 시 13개
- 미지원(스키마 미등록): Video · AudioPlayer · Modal · ChoicePicker · DateTimeInput
- openUrl 미등록
- 추가 컴포넌트: `additionalComponents` + 별도 `catalogId`로 등록
- 앱의 여행·출근 전용 카드: 앱 소유

## 사용

- 호스트: 바깥에 `PleosTheme`·배경 Surface 적용

```kotlin
val catalog = remember { pleosA2uiCatalog() }
val session = rememberPleosA2uiSession(catalog)
LaunchedEffect(session) {
    session.setSurface(
        "example",
        JSONArray().put(PleosA2uiProtocol.component(
            "root", "Text", "text" to PleosA2uiProtocol.path("/title"),
        )),
        JSONObject().put("title", "길동이앱"),
    )
}
PleosA2uiContent(session, onAction = { event -> /* host validates and handles */ })
```

**프로토콜**
- `PleosA2uiProtocol`: JSON 문자열 안전 조립. 앱 내용·동작 결정 안 함
- `setSurface`: 최초 create → 데이터 → 컴포넌트 순서로 큐 등록. 이후 같은 Surface 갱신
- 루트 데이터 교체 → 사용자가 편집 중인 폼은 `submit(PleosA2uiProtocol.updateData(id, value, "/path"))`로 필요한 경로만 갱신
- JSONL 전송: 호스트가 한 메시지씩 나누어 submit

**세션**
- 메인 스레드에서 사용
- 직접 생성 시 부모 CoroutineScope·close 관리 필요
- `rememberPleosA2uiSession`: Composable 이탈 시 작업·미처리 이벤트 취소
- actions: 단일 소비자 스트림. `PleosA2uiContent`가 소비 → 별도 수집과 함께 사용 금지
- 콜백: 최신 호스트 핸들러 사용
- 오류: hasError·지역화된 화면으로 표시. 복구는 새 세션에서 진행

## 경계

- 호스트 책임: 비즈니스 상태 저장·복원 · 현재 추천 맥락 revision 확인 · 차량 제한 · 네트워크·이미지 정책
- 앱이 주행 화면에서 카드 제거 시 해당 Composable의 세션도 정리
- 원문 JSON·위치·음성 기록 안 함

## 검증

- 카탈로그의 `A2UI · Pleos` 항목: 실제 라이브러리 사용
- `A2uiIntegrationTest`: 입력 검사 · 버튼 · 상대 경로 목록 · 탭 · 삭제/재생성 · 오류 복구 · 수명 종료 · 야간 및 좁은 창
- 앱의 Home·JourneyContext 테스트: 저장/다음/복원 · Gleo 경계
- 실행 결과: [앱 검증](../../../docs/verification.md)에 기록
