# Gleo가 전달한 이동 상황 문장을 제목과 추천 맥락에 함께 반영한다

2026-11-10 후속. 정차 중 화면에서 추천을 요청하거나 Gleo의 `RECOMMEND_CURRENT_JOURNEY`를 호출하면 현재 문장을 사용한다. 접수와 추천의 경계 및 결과 조건은 [ADR 0015](0015-recommendation-agent.md#gleo-추천-요청)를 따른다.

2026-11-08 후속: [ADR 0013](0013-app-entry-and-recent-journey.md)이 최근 이동 한 건 보관, 아이콘 실행 안내, Gleo 계속하기를 추가한다. 아래 내용 중 해당 범위는 후속 결정을 따른다.

2026-11-08: 앱 내부 STT → Jev 명령 경로는 제거했다([ADR 0011](0011-gleo-only-voice-entry.md)). 아래 Gleo 계약은 유지하며, 기존 음성 정책과의 관계 절은 당시 두 경로를 분리했던 근거다.

Gleo Interface의 `OPEN_JOURNEY_CONTEXT` Activity Action에서 필수 문자열 `situationText`를 받는다. 앱 표시명은 `길동이앱` / `Gildongi App`, Gleo 호출 이름은 `길동이`, 앱 패키지는 `dev.klyves.pleos.gildongi`이다. 프로젝트·폴더명은 `gildongi-app`, 코드 접두사는 `Gildongi`를 사용한다. `가는 중`과 같은 일반 이동 상황 표현과 앱 호출 이름을 구분하기 위해 2026-11-07에 이름을 맞췄다. 앱과 공통 모듈의 패키지 접두사는 `dev.klyves.pleos`이며, Schema의 `packageName`도 같은 앱 ID를 사용한다.

현재 제출용 debug APK의 Schema는 `gildongi-app/app/src/debug/assets/schema.json`에 두고 `invokeWord`는 `길동이`로 설정한다. `.diagnostics` 변형이 같은 호출 이름으로 등록되지 않도록 debug 소스 세트에만 포함한다. release 지원 시 해당 변형의 Schema 등록을 별도로 결정한다.

## 입력과 상태

- JSON `ACTION_PARAM`, 이중 JSON, 개별 extra와 짧은/패키지 포함 Action 이름을 지원한다. 검증된 Gleo 샘플에서 통신 부분만 `pleos/gleo`로 추출해 함께 사용한다.
- 문자열을 trim하고 연속 공백을 한 칸으로 정리한다. 정리 후 200 Unicode 문자까지 받는다. 누락·공백은 `asking`, 잘못된 타입·JSON·길이 초과는 `fail`이다. 오류가 나면 이전 상태를 유지한다.
- Activity 범위 `JourneyContextViewModel`의 SavedStateHandle이 현재 문장과 revision을 소유한다. 같은 Android 작업의 화면/프로세스 복원에 사용하며 이동 이력을 영구 저장하지 않는다. launcher 실행은 이동 상황을 덮어쓰지 않는다.
- 새 유효 요청마다 revision을 증가시킨다. 같은 문장 재요청도 접수한다. 화면 재생성에서는 기존 Intent와 Callback을 재실행하지 않는다. 공개 Gleo 규약에 요청 ID가 없으므로 전역 exactly-once를 보장하지 않는다.
- 제목과 `RecommendationContext`는 같은 `JourneyContext`에서 나온다. Gleo가 정리해 전달한 문장이지 STT 원문이 아니므로 실제 연동 검증은 핵심 정보 보존을 기준으로 한다.

## 추천과 Callback

현재 범위는 추천 맥락 전달까지다. 새 입력을 받은 화면에서는 기존 강릉 미리보기 카드·경로·목적지·도착 시간을 해당 입력의 실제 정보로 보여 주지 않는다. 추천이 없는 상태와 수신한 문장을 표시한다. 기존 아이콘 실행의 미리보기는 유지한다.

성공 Callback은 현재 문장 반영을 뜻하며, 추천 생성이나 실제 화면 프레임 표시 완료를 뜻하지 않는다. `data`에는 `situationText`, `contextRevision`, `recommendationState="context_received"`를 넣는다. 추천 처리와 독립적으로 Gleo의 7초 제한 안에 응답한다. Broadcast 전송 성공은 Gleo의 최종 응답 수락을 보장하지 않는다.

향후 추천 기능은 같은 revision의 맥락을 소비하며, 새 이동 상황 이후 도착한 이전 revision의 추천 결과는 버린다. 문장만으로 목적지 좌표, 이동 목적, 동승자나 차량의 이동 상태를 확정하지 않는다. 카드 조립·후보 선택·차량 상태 제한은 ADR 0001·0005를 따른다.

## 기존 음성 정책과의 관계

ADR 0002의 앱 내부 STT→Jev 명령 해석과 Gleo 진입을 분리한다. ADR 0003과 이를 재확인한 ADR 0005의 "Jev 미연결 시 음성 명령 비활성화"는 기존 앱 내부 명령에 적용한다. 이미 Gleo가 전달한 이동 상황 문장 접수에는 Jev 연결을 요구하지 않는다. 이는 Gleo 자체의 오프라인 인식·호출을 보장한다는 뜻이 아니다. 이후 추천의 온라인·오프라인 동작은 각 추천 기능의 정책을 따른다.

## 검증

실제 Activity Intent를 사용한 계측 테스트로 Schema/수신부 일치, 최초 실행과 추가 Intent, 한국어 문장 전달, 추천 맥락 일치, 잘못된 입력 시 상태 보존, 개별 extra의 초기 상태 오염 방지, 재생성 중복 방지와 동일 문장 재요청을 확인한다. ADB·계측 결과와 실제 Gleo 음성 해석·Callback 수락 검증은 구분한다.
