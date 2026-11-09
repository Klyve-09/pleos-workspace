# 기본 골격 이후 개발 진행 순서

목표는 현재 `gildongi-app/`을 기반으로 앱 실행 구조, 통합 여정 상태·이벤트 감지, 추천 Agent, 공통 A2UI Renderer, 추천 장소와 지도 연계, 여행·출근 시나리오를 순서대로 구현하고 Pleos Connect 에뮬레이터 데모까지 진행하는 것입니다. 2026-11-08에 단계 0의 문서·파일 정리를 마쳤으며 단계 1의 앱 실행 구조를 구현했습니다. [1단계 앱 실행 구조](step-1-app-entry-plan.md), [2단계 Trip Context Engine·Event Detection Engine](step-2-trip-context-event-detection-plan.md), [3단계 추천 Agent](step-3-recommendation-agent-plan.md), [4단계 공통 A2UI Renderer](step-4-common-a2ui-renderer-plan.md), [5단계 추천 장소와 지도 연계](step-5-recommendation-map-integration-plan.md)의 플랜을 작성했으며 1단계는 2026-11-09에 구현과 에뮬레이터 검증을 마쳤습니다. 2단계는 2026-11-09에 구현과 차량·GPS 통합 재생 검증을 마쳤습니다. 3단계는 앱 내부 AI Recommendation의 정차 중 명시 요청 경로를 구현하고 대표 실제 호출 검증을 마쳤습니다. 4~5단계는 플랜을 작성했습니다.

1~5단계의 범위·계약·완료 기준은 각 단계 플랜이 기준(SSOT)입니다. 이 문서와 용어집·README·공통 모듈 문서는 플랜을 요약하거나 참조하며, 내용이 다르면 플랜을 따르고 해당 문서를 고칩니다.

## 시작 기준

| 재사용할 기반 | 현재 범위 |
|---|---|
| 프로젝트·공통 모듈 | 앱과 `pleos/`의 책임 분리, debug 빌드·Lint·포맷 검사 |
| 화면 | Home·소개·라이선스, 주간·야간·한국어·영어, A2UI 미리보기 |
| 차량 | 실제 차속·기어·잔량·주행 가능 거리와 화면 제한 |
| 지도·길안내 | Kakao 내장형 SDK의 현재 위치·지도·경로·안내, Pleos FusedLocation 외부 GPS 입력 |
| 음성 | Gleo 이동 상황 접수, 차량 정보 TTS |

활성 이동의 정차 화면에서 Travel·Commute 장소 조회와 경로 검증, Jev 선택을 실행합니다. 별도의 렌더링 미리보기는 예시 데이터로 유지합니다.

에뮬레이터의 내비게이션 기준은 [ADR 0012](../../docs/adr/0012-embedded-kakao-navigation-for-emulator.md)의 Kakao 내장형 단일 경로입니다. NaviHelper와 기본 Navigation 앱의 GPS 이동을 데모의 전제 조건으로 두지 않습니다. 일산–군산 GPX로 위치·안내 갱신을 확인하고 여행·출근 추천을 이 경로 상태에 연결합니다.

## 진행 순서와 완료 기준

| 단계 | 작업 | 완료 기준 |
|---|---|---|
| 0. 정리 (완료) | 중복 설명·과거 UI 이력·임시 로그·미사용 캡처 정리 | 현재 실행 방법·구현 범위·검증 결과를 문서에서 확인 가능 |
| 1. 앱 실행 구조 (완료) | [실행·이전 이동 확인·음성 선택·복귀·복원](step-1-app-entry-plan.md) 개발 | Gleo·아이콘 실행에서 이동 상황을 반영하고 음성으로 계속·새 이동을 선택하며 복귀 시 유지 |
| 2. 통합 여정 상태·이벤트 감지 (완료) | [Trip Context Engine·Event Detection Engine](step-2-trip-context-event-detection-plan.md)의 데이터 취합·기준 출처·불일치·감지 계약 개발 | 출처·유효성·불일치를 확인하고 같은 입력에서 예상 이벤트를 중복 없이 재현 |
| 3. 추천 Agent (완료) | [Jev 선택·Claude 조회 보조·Kakao POI·공통 추천 결과](step-3-recommendation-agent-plan.md) 개발 | 대표 실제 호출에서 Travel·Commute 추천과 Claude 조회 보조, 결과 보류·폐기 확인 |
| 4. 공통 A2UI Renderer | [우측 추천 카드·이미지·TTS·차량 상태별 표출](step-4-common-a2ui-renderer-plan.md) 개발 | Travel·Commute 공통 출력, 제한 전환·현재성·음성 충돌 확인 |
| 5. 추천 장소와 지도 연계 | [추천 핀·카드 선택 연동·차량 제한·목적지 확인](step-5-recommendation-map-integration-plan.md) 개발 | 같은 장소의 카드·핀 일치, 명시적 안내 시작, 제한·취소·늦은 결과 확인 |
| 5단계 구현 후 통합 검증 | [연결된 앱 전체를 같은 시나리오로 검증](step-5-recommendation-map-integration-plan.md#5단계-구현-후-통합-검증) | 네트워크 지연·단절·복구, 장시간 반복, P95·CPU·메모리 측정 결과 기록 |
| 6. 여행 중 | 입력·장면·추천 내용·성공 조건 확정 후 한 여정의 추천·선택·차량 상태별 전달 구현 | 출발 전 → 주행 중 → 경유지 정차 → 도착의 연결 확인 |
| 7. 출근 중 | 출근 시나리오·성공 조건과 신호 대기 전달 정책(별도 ADR) 확정 후 추천·전달 구현 | 출발 전 → 주행 중 → 신호 대기 → 도착의 연결 확인 |
| 8. 통합 | 새 Gleo 맥락·오래된 응답·권한·연결 오류·화면 복원 검증 | 이전 여정의 카드·경로가 새 맥락에 섞이지 않음 |
| 9. 데모 | Pleos 에뮬레이터 입력·진행 절차·대표 화면 정리 | 같은 debug APK로 두 시나리오를 반복 시연 가능 |

단계 1에서는 아이콘 실행 시 이전 이동 상황을 확인하고 TTS 안내와 Gleo로 계속·새 이동을 선택하는 실행 구조를 만듭니다. 단순 백그라운드 복귀에서는 기존 이동 상황을 유지하며 같은 질문을 반복하지 않습니다. 계속 요청의 목표 발화는 “글레오, 길동이 앱으로 이전 안내 계속해.”입니다.

1단계의 `CONTINUE_JOURNEY_CONTEXT`, 최근 이동 한 건 보관, 공통 Home 실행 상태와 시작 TTS를 구현했습니다. 기록은 마지막 갱신부터 24시간 미만인 진행 중 기록만 확인 후보로 제시하며, 정차 중 명시적으로 이동을 마칠 수 있습니다. 계약과 기존 정책의 확장은 [ADR 0013](../../docs/adr/0013-app-entry-and-recent-journey.md), 실제 검증 범위는 [검증 기록](verification.md)을 따릅니다. 자동 추천·목적지 추출·중단된 길안내 자동 재개는 후속 범위입니다. 표의 단계는 개발 순서이며 모든 단계의 구현 완료 표시가 아닙니다.

단계 2에서는 차량·위치·Kakao 길안내·현재 여정을 앱 공통 상태로 모으고 유의미한 변화를 감지합니다. 실제 차속·기어는 차량 신호를, UX 제한은 플랫폼을, 경로·남은 거리·시간은 Kakao를 기준으로 사용합니다. GPS·차량 입력 불일치와 신선도를 보존하며, 차량 신호가 없을 때 GPS 속도만으로 정차 조작을 허용하지 않습니다. 실제 추천·카드·TTS 전달은 후속 단계에서 연결합니다. 수집·감지 범위와 단독·통합·불일치 시험은 [2단계 플랜](step-2-trip-context-event-detection-plan.md)에 있습니다.

단계 3에서는 길동이앱 내부의 공통 AI Recommendation에 Travel·Commute 정책을 둡니다. Kakao SDK로 POI 조회와 독립 경로 평가를 우선 검증하고, 규칙 검증을 통과한 후보에 대해 앱에서 Jev를 직접 호출합니다. Claude는 필요한 경우 조회 도구 선택을 보조합니다. 앱은 공통 결과의 현재성·차량 제한을 검사해 최소 표시와 TTS에 연결합니다. 샘플 설정의 키 주입, 실패 처리와 추천 실행 상한은 [3단계 플랜](step-3-recommendation-agent-plan.md)을 따릅니다.

단계 4에서는 기존 `pleos/a2ui`와 `pleos/tts`를 바탕으로 우측 추천 영역, 반응형 카드 배치, 이미지·텍스트·음성 출력을 공통으로 연결합니다. 실제 차속 0·기어 P·플랫폼 UX 제한 없음이 확인된 정차에서만 상세 카드와 선택을 제공하며, 신호 대기·주행·차량 상태 미확인 때는 기존 제한 화면을 유지합니다. 사용자 요청 TTS·중지·오디오 포커스·대기 카드·이전 결과 무효화를 검증하고, 자동 음성 추천·신호 대기용 짧은 카드·새 Gleo 명령은 별도 정책 확장으로 구분합니다. 데이터·이미지 공급·출력 수명·검증 기준은 [4단계 플랜](step-4-common-a2ui-renderer-plan.md)에 있습니다.

단계 5에서는 같은 추천 장소를 우측 카드와 좌측 지도 핀에 연결합니다. 카드·핀 선택은 장소 미리보기로 처리하고, 실제 안내는 정차 중 목적지를 별도로 확인한 뒤 시작합니다. 현재 위치·활성 경로·확정 목적지와 추천 후보를 구분하며 제한 상태에서는 추천 탐색을 닫고 읽기 전용 지도를 유지합니다. 초기 범위는 단일 목적지 선택·변경이며, 최종 목적지를 유지하는 경유지 추가와 실제 계산에 따른 우회 정보·경로 비교는 후속 범위로 둡니다. 데이터 계약·기존 안내 변경·취소·검증 기준은 [5단계 플랜](step-5-recommendation-map-integration-plan.md)에 있습니다.

여행·출근 범위는 [ADR 0005](../../docs/adr/0005-recommendations-by-travel-situation.md), 차량 화면 제한과 신호 대기 전달은 [ADR 0008](../../docs/adr/0008-vehicle-signals-and-speech-integration.md)의 상태 줄 정책을 따릅니다. ADR 0005의 출근 중 신호 대기 TTS·짧은 카드와 여행 중 끼어들기는 장기 기획이며, 도입할 때 별도 ADR로 정하고 플랫폼 UX 제한을 유지합니다([4단계 플랜](step-4-common-a2ui-renderer-plan.md)). 직접 STT를 재도입하지 않습니다([ADR 0011](../../docs/adr/0011-gleo-only-voice-entry.md)).

각 단계는 debug 빌드·Lint와 해당 기능 검증 후 다음으로 진행합니다.

```sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
```

실행·설정은 [환경 안내](../../docs/setup.md), 최신 확인 범위는 [검증 기록](verification.md)을 봅니다. 차량 상태·GPS 입력을 재생하는 도구는 앱 바깥에 두며 미리보기·주입 시험·실제 SDK 결과를 구분합니다.
