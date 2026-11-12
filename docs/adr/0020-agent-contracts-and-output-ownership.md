# 추천 요청 실행·Agent·출력 제어와 UI 연결의 소유자를 분리한다

2026-11-12. [ADR 0019](0019-visible-app-package-boundaries.md)의 실제 패키지 경계를 바탕으로 남아 있던 코드 책임을 분리한다. 폴더 정리 뒤에도 `GildongiRecommendations`가 요청 실행·공급자 생성·카드·지도·목적지 확인을 함께 소유하고 UI가 구체 실행 객체와 공급자를 참조하고 있었다.

## 소유자와 계약

| 구성 | 책임 |
|---|---|
| `app/recommendation/GildongiRecommendationRunner` | 입력 준비·접수, 진행 요청 한 건, 작업 취소, 이전 여정·수집·경로·위치의 응답 거절 |
| `agent/contract/GildongiAgentInput` | 요청 ID·출처·유형, 여정/접수/수집/경로 식별자, 관측 시각·통합 상태·감지 이벤트와 이벤트 보관 기준 |
| `agent/contract/GildongiAgentResult` | 입력 식별자와 실행 Agent, 실제 사용한 준비 조건, 공통 결과·조회 시각. 다른 요청의 결과는 적용하지 않음 |
| `agent/travel/GildongiTravelAgent`, `agent/commute/GildongiCommuteAgent` | 공통 인터페이스에서 입력 준비·필수 조건·조회 계획과 공통 엔진 실행 담당 |
| `agent/routing/GildongiJourneyRouter` | 앱이 등록한 Agent의 우선순위로 요청에 참여할 한 Agent 선택. 구체 Agent 목록은 앱 조립 지점에서 주입 |
| `agent/runtime/RecommendationEngine` | 준비된 정책의 조회·경로 평가·규칙 검증·Jev 선택 실행. 구체 Travel·Commute 클래스를 참조하지 않음 |
| `agent/policy` | 조회 키워드·Claude에 허용한 유형, Jev 선택 기준·확신도·후보 ID 검증과 공통 맥락 근거 검사 |
| `output/recommendation/GildongiRecommendationOutputController` | 카드 보관·선택·저장·만료·복원, 지도 핀, 명시적 목적지 확인, 출력 상태·이벤트 갱신 번호 |
| `output/speech/GildongiRecommendationSpeechController` | 추천 읽기·Gleo 결과 음성의 문장·대기·중단과 내비게이션 음성 조정 |
| `app/recommendation/GildongiRecommendations` | Runner와 출력 Controller를 연결하는 얇은 애플리케이션 진입점 |
| `app/di` | 구체 Kakao·TourAPI·모델·사진·Coil 어댑터와 공통 엔진·Agent·포트 생성·연결 |


```mermaid
flowchart TD
    Input["Gleo·UI의 명시 요청"] --> Runner["Recommendation Runner"]
    Context["Context Engine의 상태·이벤트"] --> Contract["AgentInput: 요청·여정·수집·경로 ID"]
    Contract --> Runner
    Runner --> Router["등록 Agent 선택"]
    Router --> Agent["Travel / Commute Agent"]
    Agent --> Engine["공통 엔진·규칙·선택 정책"]
    Engine <--> Data["조회·경로·모델 포트 / 데이터 어댑터"]
    Engine --> Result["AgentResult"]
    Result --> Output["출력 Controller: 카드·핀·목적지 확인"]
    Output --> UI["UI 상태·명령 포트"]
    UI --> A2UI["A2UI Catalog·Renderer"]
    Output --> Speech["추천 음성 Controller"]
```

감지 이벤트는 같은 요청의 읽기 전용 근거로 전달한다. 이벤트만으로 추천·음성·길안내를 자동 실행하지 않는다. 모델에 보내는 내용은 기존처럼 임시 후보 ID와 필요한 경로·유형·행사 수치로 제한하며 이동 상황 문장·장소 이름·좌표를 추가하지 않는다.

## 공급자와 UI 의존 관계

- 장소 공급자는 `GildongiPlaceQuery`의 검색 중심·유형·반경·키워드·행사 기간을 API에 매핑한다. 경로 공급자는 `GildongiRouteQuery`에 전달한 끝점 검사 조건을 따른다. 공급자 구현이 Travel·Commute 정책을 참조하거나 출근 반경을 별도로 결정하지 않는다.
- Jev 공급자는 `GildongiSelectionRequest`를 직렬화하고 타입을 확인한 응답을 반환한다. 선택 기준·0.70 확신도 경계·허용 후보 ID 검증은 Agent 정책이 소유한다. Claude 공급자도 Agent가 전달한 허용 유형과 요청 문장을 사용한다.
- `ui/contract/GildongiRecommendationUi`, `GildongiNavigationUi`가 화면 상태와 명령·지도 뷰 연결을 정의한다. UI는 구체 앱 실행 소유자를 참조하지 않는다.
- 사진·상세 조회와 이미지 요청은 `GildongiPlaceContent`, `GildongiPhotoImages` 포트로 주입한다. UI 호스트는 현재 카드에 묶인 작업 수명을 유지하고 데이터 어댑터를 직접 생성하지 않는다. 네이티브 카드와 A2UI 카탈로그·렌더러의 역할은 ADR 0019를 유지한다.
- 문자열 리소스와 표시 라벨은 `output/presentation`이 소유한다. 장소 좌표 거리 계산은 기존 Android 구현을 유지하므로 이 결정이 Agent 전체의 순수 JVM 모듈화를 뜻하지는 않는다.
- 빌드 경계 검사에 UI → 앱/데이터 구현, 데이터 → 구체 Agent 정책/실행, 요청 실행 → 데이터 생성과 출력 → 추천 실행의 금지 import를 추가한다.

## 기존 동작과 확장 범위

여정당 진행 요청 한 건, 공통 추천의 기본 8초·Claude 보조 10초, 후보 경로 평가 상한, 조회 실패·보류·키 없음, 정차 제한과 오래된 응답 무효화를 유지한다. 장소 결과 60초·이동 요약 15초, 카드 네 장·저장 20건, 경로가 없던 카드만 구성 변경 뒤 재검증해 복원하는 계약도 유지한다. 차량 제한을 각 실행·확인·낭독 시점에 다시 검사한다.

한 요청에는 등록된 Agent 한 개를 실행한다. 기존 문장 우선순위를 유지하기 위해 명시적 여행 단서는 출퇴근 단서보다 우선하고, 출근 목적지는 실제 안내에서만 가져온다. 여러 Agent의 기여 결과를 조율하는 Coordinator·복합 추천·Daily·Business와 이벤트 기반 자동 추천은 후속 범위다. [6단계 플랜](../../gildongi-app/docs/step-6-recommendation-agent-coordination-plan.md)의 A와 요청별 등록·선택·입출력 기반을 구현하되 전체 Coordinator 완료로 기록하지 않는다.

공통 Pleos 모듈·직접 STT 금지·Gleo 진입과 Callback·후보 선택·카드·목적지·음성의 기존 기능 계약을 유지한다. 검증 범위는 [검증 기록](../../gildongi-app/docs/verification.md)을 따른다.
