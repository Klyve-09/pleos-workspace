# 길동이앱에서 장소 추천을 처리하고 Jev가 후보를 고른다

2026-11-09. [3단계 플랜](../../gildongi-app/docs/step-3-recommendation-agent-plan.md)의 실행 위치를 `gildongi-app/app`으로 정한다.

공통 AI Recommendation이 Trip Context Engine·Event Detection Engine의 입력과 사용자 요청을 받아 Travel·Commute 정책을 실행한다. 앱에서 POI 조회, 경로 검증, 개인화 순위, Jev 선택 요청과 공통 결과 조립을 처리한다. 결과를 A2UI Adapter + Safety Policy에 넘기고 화면과 TTS는 현재 여정·경로·차량 제한에 따라 전달한다. Gleo 접수 Callback은 추천 작업과 독립적으로 반환한다.

- Kakao 내장형 SDK의 기존 인증과 위치를 활용해 POI 검색과 독립 후보 경로 평가를 우선 검증한다. 후보 평가 중 활성 안내와 지도는 기존 소유자가 유지한다. SDK로 필요한 검색이나 독립 평가를 할 수 없으면 별도 REST 키를 사용하는 앱의 Kakao API 직접 호출을 검토한다.
- Travel은 유효한 현재 위치 주변의 관광명소·식당·카페에서 자동차 접근이 검증된 후보를 고른다. Commute는 확인된 목적지·유효한 ETA가 있을 때 목적지 주변의 주차장·편의점을 조회하고 직행 대비 우회 조건을 검사한다. 출근 기준 시각과 실시간 시설 상태는 별도의 근거가 필요하다.
- Jev는 검증된 후보 중 하나를 선택하거나 추천 없음·보류를 반환한다. 앱은 임시 후보 ID와 필요한 수치만 보내고 선택 범위와 확신도를 검사한다. [ADR 0003](0003-offline-behavior.md)의 오프라인 판단은 실제 후보와 도달 가능성이 확인된 정차 정책에 적용한다. 일반 장소 추천에서 모델 연결이 실패하면 일시 오류나 보류를 표시한다.
- Claude는 고정 조회로 처리하기 어려운 요청에 한해 앱이 등록한 조회 도구의 선택을 보조한다. 앱에서 인수·도구·호출 한도를 확인한다. [ADR 0001](0001-judgment-pipeline.md)의 검증·선택·카드 조립 분리와 [ADR 0004](0004-defer-on-device-models.md)의 APK 모델 미탑재 원칙을 따른다. 앱의 차량 제어와 안내 시작은 기존 차량 제한과 사용자 확인에 따른다.

Jev와 Claude는 앱의 공급자 어댑터가 HTTPS로 직접 호출한다. 개발·심사 debug 실행에는 `sample/a2ui-compose-sample/local.properties`에 준비된 모델 키를 앱 전용 비백업 저장소로 런타임에 전달한다. 샘플 앱과 Gradle 모듈은 개발 의존성에 포함하지 않는다. 키 값은 저장소·APK·BuildConfig·assets·로그에 포함하지 않는다. 키 미설정은 추천에서 구분해 처리한다. 공급자 권한·쿼터·모델 접근은 에뮬레이터의 실제 호출로 검증한다.
