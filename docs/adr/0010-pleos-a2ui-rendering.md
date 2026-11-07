# A2UI는 alpha02·v0.9.1로 고정하고 Pleos 어댑터와 앱의 카드 조립을 분리한다

2026-11-08. AndroidX A2UI `1.0.0-alpha02`, JSON 프로토콜 `v0.9.1`을 채택한다. Pleos Connect v2.1.0은 Android 14/API 34이고, A2UI AAR의 minSdk는 24이므로 앱의 minSdk 28과 호환된다. compileSdk 37.1은 빌드 요구사항이다. AGP 9.4.1, Gradle 9.8.0, JDK 17, Kotlin Compose 플러그인 2.4.20, Material 3 1.5.0-rc01을 유지한다. Compose Runtime·UI·Foundation·Animation과 개발용 Tooling·UI 테스트는 1.13.0-alpha03으로 정렬한다.

공식 AndroidX의 지원 범위는 v0.9.1이며, 라이브러리의 1.0.0 버전 번호가 프로토콜 v1.0 지원을 뜻하지 않는다. 샘플의 v0.10·v1.0 렌더러와 JSON을 섞거나 AOSP 스냅샷을 함께 컴파일하지 않는다.

## 소유 범위

ADR 0006에 따라 `pleos/a2ui`를 독립 Android 라이브러리로 둔다. namespace는 `dev.klyves.pleos.a2ui`다. 디자인 시스템과 공식 AndroidX에 의존하며, Vehicle·Gleo·Jev·지도·추천에는 의존하지 않는다. 디자인 시스템은 A2UI를 참조하지 않는다. 각 소비 프로젝트의 `build/pleos/a2ui`에 산출물을 분리한다.

공통 카탈로그는 Pleos 버튼·카드·입력 필드·체크박스·슬라이더·탭을 AndroidX Basic Catalog 인터페이스에 연결한다. Text·Icon·Row·Column·List·Divider는 공식 구현과 Pleos 테마를 함께 사용한다. List의 최대 높이는 480dp로 제한해 외부 세로 스크롤 안에서도 유한한 viewport를 보장한다. Button의 child 참조를 처리하기 위해 디자인 시스템에 콘텐츠 슬롯 오버로드를 제공한다. 입력 필드의 키보드·여러 줄·가림 표현도 디자인 시스템의 일반 Compose 옵션이다.

기본 카탈로그 ID는 `urn:dev.klyves.pleos:a2ui:catalog:v1`이다. 기본 등록은 12개이며 Image는 호스트가 렌더러를 제공할 때만 추가한다. Video·AudioPlayer·Modal·ChoicePicker·DateTimeInput과 외부 URL 함수는 등록하지 않는다. 구현하지 않은 컴포넌트를 빈 화면으로 제공하지 않는다. 앱이 새 컴포넌트를 추가할 때는 별도 catalogId를 사용한다. 스키마는 실제 등록 정보에서 내보낸다.

## 수명과 상태

`PleosA2uiSession`은 파서·프로세서·Surface 목록·오류·사용자 이벤트를 소유한다. 메인 스레드에서 호출하며, 부모 CoroutineScope 취소나 close 이후 메시지를 받지 않는다. 화면에서 사용할 때 `rememberPleosA2uiSession`이 이탈 시 정리한다. setSurface는 최초 생성 뒤 같은 Surface의 데이터와 컴포넌트를 갱신한다. 데이터 패치는 submit(updateDataModel)으로 전달한다. 프레임·JSONL 분리와 네트워크 재시도는 전송 계층의 책임이다.

앱의 비즈니스 상태를 A2UI 데이터 모델에만 저장하지 않는다. 길동이앱의 선택·저장 상태는 기존 SavedStateHandle이 유지하고, 재생성된 Surface는 그 상태로 복원한다. 파싱·스키마·렌더링 오류는 한국어/영어 대체 화면으로 표시하며 원문을 로그에 남기지 않는다. 오류 세션은 호스트가 새 수명으로 다시 만든다.

## 길동이앱과 카탈로그

앱 전용 `GildongiRecommendation` 컴포넌트는 추천 미리보기의 기존 Compose 표현을 사용한다. 앱이 지역화한 문자열·저장 상태·현재 카드 ID를 데이터 모델에 넣고 저장·다음 선택을 A2UI 이벤트로 받는다. 현재 카드 ID·추천 맥락 revision·차량 표시 상태를 검사한 뒤 기존 상태 처리에 전달한다. 이전 카드·이전 세션의 이벤트는 현재 카드에 적용하지 않는다.

ADR 0007~0009를 유지한다. Gleo가 전달한 이동 상황은 추천이 없는 수신 화면을 유지하며, 자동 추천·목적지 추출·경로 변경을 추가하지 않는다. 확인된 P·0km/h·UX 제한 없음 상태에서만 카드가 존재한다. 제한 화면으로 바뀌면 Surface와 이벤트 수명을 끝낸다. 모델은 카드를 생성하지 않는다(ADR 0001·0005).

디자인 카탈로그에는 별도 A2UI 항목을 둔다. 카드·입력·탭/목록, 로컬 이미지, 양방향 바인딩, 입력 검사, 이벤트, 데이터 갱신·삭제·재생성·버전 오류 복구를 공통 모듈로 시연한다. JSONL과 등록 스키마를 확인·복사할 수 있다. 기존 25개 공식 Pleos 가이드 항목의 구현 수와 A2UI 지원 수는 별개다.

## 검증

두 소비자의 assembleDebug·lintDebug, 디자인 시스템 단위 테스트, 앱 포맷 검사를 수행한다. Pleos Connect v2.1.0/API 34에서 공통 렌더러·카탈로그 UI·앱 저장/다음/복원·Gleo 맥락 보존·차량 제한을 확인한다. 직접 STT 오디오 주입은 기존 보류 결정을 유지한다. 결과와 범위는 각 소비자의 검증 문서에 남긴다.

근거: [AndroidX A2UI 릴리스](https://developer.android.com/jetpack/androidx/releases/a2ui-compose), [프로토콜 지원](https://developer.android.com/develop/ui/compose/agentic), [Pleos 개발 환경](https://document.pleos.ai/docs/connect/guide/getting-started/application-development/setup-connect-sdk-emulator).
