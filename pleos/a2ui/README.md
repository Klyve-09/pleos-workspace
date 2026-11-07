# Pleos A2UI

길동이앱과 컴포넌트 카탈로그가 함께 사용하는 Android 라이브러리입니다. AndroidX A2UI **1.0.0-alpha02**, JSON **v0.9.1**에 고정합니다. 공통 디자인 시스템에 의존하며 Vehicle SDK·Gleo·Jev·앱의 추천 기능은 참조하지 않습니다. 설계와 경계는 [ADR 0010](../../docs/adr/0010-pleos-a2ui-rendering.md)을 봅니다.

## 빌드와 의존 관계

별도 Gradle 루트가 아닙니다. 두 소비자의 settings에서 이 디렉터리를 `:pleos:a2ui`로 포함하며 `implementation(project(":pleos:a2ui"))`를 사용합니다. 각 빌드의 `build/pleos/a2ui/outputs/aar/a2ui-debug.aar`에 산출물을 분리합니다.

- namespace: `dev.klyves.pleos.a2ui`
- compileSdk 37.1, minSdk 28, JVM 17
- Compose Runtime·UI·Foundation·Animation 1.13.0-alpha03
- Material 3 1.5.0-rc01, Compose BOM 2026.09.00
- 실행 검증: Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a
- SDK·에뮬레이터·샘플 코드를 런타임에 내려받지 않습니다.

## 컴포넌트 계약

카탈로그 ID: `urn:dev.klyves.pleos:a2ui:catalog:v1`. 표준 Basic Catalog 전체를 구현했다는 의미가 아니므로 자체 ID를 사용합니다. 표준 컴포넌트의 속성·바인딩·검사는 AndroidX 인터페이스를 따릅니다.

| 컴포넌트 | 구현 |
| --- | --- |
| Text, Icon, Row, Column, Divider | 공식 구현 + PleosTheme |
| List | 공식 구현 + 최대 480dp viewport; template의 상대 경로 바인딩 지원 |
| Card | Pleos 색상·모서리·테두리·간격, 자식 컴포넌트 렌더링 |
| Button | PleosButton 콘텐츠 슬롯, primary/default, borderless는 테마가 적용된 Material TextButton. 자식 준비 상태·checks로 입력 제한 |
| TextField | PleosTextField, 양방향 바인딩·checks·정규식·Short/Long/Number/Obscured |
| CheckBox, Slider | 공통 Pleos 컨트롤, 바인딩과 검사 오류 표시. Slider는 연속 값이며 잘못된 범위를 오류로 보고 |
| Tabs | PleosTabs + 선택한 자식. 선택 상태는 클라이언트에 유지 |
| Image | `PleosA2uiImageRenderer`를 제공한 경우에만 등록. URL·리소스 해석과 로딩은 호스트 책임 |

기본 12개, Image 제공 시 13개입니다. Video·AudioPlayer·Modal·ChoicePicker·DateTimeInput은 미지원이며 스키마에 등록하지 않습니다. openUrl도 등록하지 않습니다. 추가 컴포넌트는 `additionalComponents`와 별도 `catalogId`로 등록합니다. 앱의 여행·출근 전용 카드는 앱에 둡니다.

## 사용

호스트는 바깥에 `PleosTheme`과 배경 Surface를 적용합니다.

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

`PleosA2uiProtocol`은 JSON 문자열을 안전하게 조립하며 앱 내용이나 동작을 결정하지 않습니다. `setSurface`는 최초 create → 데이터 → 컴포넌트 순서로 큐에 넣고 이후에는 같은 Surface를 갱신합니다. 루트 데이터를 교체하므로 사용자가 편집 중인 폼에는 `submit(PleosA2uiProtocol.updateData(id, value, "/path"))`로 필요한 경로만 갱신합니다. JSONL 전송은 호스트가 한 메시지씩 나누어 submit합니다.

세션은 메인 스레드에서 사용합니다. 직접 생성하면 부모 CoroutineScope와 close를 관리해야 합니다. `rememberPleosA2uiSession`은 Composable 이탈 시 작업과 미처리 이벤트를 취소합니다. actions는 단일 소비자 스트림이며 `PleosA2uiContent`가 이를 소비하므로 별도 수집과 함께 사용하지 않습니다. 콜백은 최신 호스트 핸들러를 사용합니다. 오류는 hasError와 지역화된 화면으로 표시하고, 복구는 새 세션에서 진행합니다.

비즈니스 상태의 저장·복원, 현재 추천 맥락 revision 확인, 차량 제한, 네트워크·이미지 정책은 호스트 책임입니다. 앱이 주행 화면에서 카드를 제거하면 해당 Composable의 세션도 정리됩니다. 원문 JSON·위치·음성을 이 모듈에서 기록하지 않습니다.

## 확인

카탈로그의 `A2UI · Pleos` 항목은 실제 라이브러리를 사용합니다. `A2uiIntegrationTest`가 입력 검사·버튼·상대 경로 목록·탭·삭제/재생성·오류 복구·수명 종료·야간 및 좁은 창을 검사합니다. 앱의 Home·JourneyContext 테스트는 저장/다음/복원과 Gleo 경계를 검사합니다. 실행 결과는 [카탈로그 검증](../../sample/pleos-compose-design-sample/docs/verification.md)과 [앱 검증](../../gildongi-app/docs/verification.md)에 기록합니다.
