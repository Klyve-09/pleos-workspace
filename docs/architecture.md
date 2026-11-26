# 길동이앱 아키텍처

**기준:** 여행 중·출근 중 맞춤 추천의 시스템 경계, 여정 진입·종료, 장소 추천·목적지 확인·차량 행동 제안 흐름.
용어·세부 동작: [용어집](../GLOSSARY.md) · [설계 결정](adr.md)

## 목차

**UI/UX** · [입력 흐름](#ui-ux)

**C4 Model** · [C1 시스템 컨텍스트](#c4-system-context) · [C2 컨테이너](#c4-container) · [C3 컴포넌트](#c4-component)

**BPMN**

| draw.io 페이지 | 흐름 | draw.io 페이지 | 흐름 |
| ---: | --- | ---: | --- |
| 1 | [정차 중 장소 추천](#bpmn-parked-place-recommendation) | 10 | [장소 조회·Jev 실패와 새 요청](#bpmn-place-api-jev-recovery) |
| 2 | [Gleo 이동 상황 접수·이전 이동 계속](#bpmn-gleo-journey-entry) | 11 | [추천 카드 선택 칩 처리](#bpmn-recommendation-card-actions) |
| 3 | [추천 카드 목적지 확인·Kakao 길안내](#bpmn-recommendation-card-navigation) | 12 | [추천 핀 선택·카드 표시](#bpmn-recommendation-pin-selection) |
| 4 | [차량 행동 제안 평가·전달](#bpmn-vehicle-advice-delivery) | 13 | [지도에서 목적지 선택·Kakao 길안내](#bpmn-direct-map-destination) |
| 5 | [아이콘 새 실행·이전 이동 확인](#bpmn-icon-launch-journey-entry) | 14 | [최초 권한·지도와 위치 초기화·재연결](#bpmn-map-location-initialization) |
| 6 | [정차 중 이동 마치기](#bpmn-parked-end-journey) | 15 | [Kakao 길안내 조작](#bpmn-kakao-guidance-controls) |
| 7 | [차량 상태 전환·카드와 지도 조작](#bpmn-vehicle-state-interaction) | 16 | [화면 이탈·복귀와 추천 카드 복원](#bpmn-foreground-lifecycle) |
| 8 | [Kakao 경로 변경·목적지 도착 표시](#bpmn-kakao-route-arrival) | 17 | [Gleo·추천·내비 음성 우선순위와 중단](#bpmn-speech-priority) |
| 9 | [차량·위치·경로 신호 단절·복구](#bpmn-trip-signal-recovery) | 18 | [실제 장소 사진·출처 검증과 텍스트 카드](#bpmn-place-photo-resolution) |

<a id="ui-ux"></a>

## 입력 흐름

[draw.io 편집 원본](<architecture/ui-ux/길동이앱 입력흐름.drawio>) · 현재 구현 검토 초안

![Gleo 음성 명령·앱 아이콘·Home 터치에서 운전자 동작과 앱 반응으로 이어지는 흐름](<architecture/ui-ux/길동이앱 입력흐름.svg>)

[ADR 0007 이동 상황 접수](adr.md#adr-0007) · [ADR 0011 Gleo 음성 진입](adr.md#adr-0011) · [ADR 0013 최근 이동](adr.md#adr-0013) · [ADR 0008 차량 제한](adr.md#adr-0008) · [ADR 0021 Home 배치](adr.md#adr-0021) · [검증 기록](verification.md)

<a id="c4-system-context"></a>

## C1 시스템 컨텍스트

![운전자와 길동이앱, Gleo·AAOS 차량 서비스·Pleos·Kakao·TourAPI·Jev·Claude의 관계](architecture/c4model/c4-system-context.svg)

- 운전자: 화면에서 추천 확인 또는 Gleo로 음성 명령
- 길동이앱: 차량·위치·경로 취합 → 실제 장소 후보 조회 → 규칙 검증 → Jev에 판단 요청
- Claude: 일부 요청에서 조회 도구 선택 보조
- 근거: [ADR 0007](adr.md#adr-0007) · [ADR 0014](adr.md#adr-0014) · [ADR 0015](adr.md#adr-0015)

<a id="c4-container"></a>

## C2 컨테이너

![길동이앱 경계 안의 AAOS 앱과 최근 이동 저장 파일, 외부 서비스별 연결](architecture/c4model/c4-container.svg)

- AAOS 앱: 여정 상태 · 추천 · 카드·지도·음성 출력 처리
- 최근 이동: Android `AtomicFile`로 사용자별 한 건을 앱 내부에 저장
- 최근 이동 계속 → 추천 맥락 재활성화
- 근거: [ADR 0013](adr.md#adr-0013) · [ADR 0019](adr.md#adr-0019)

<a id="c4-component"></a>

## C3 컴포넌트

![AAOS 앱 내부의 Gleo 입력, Trip Context Engine, Runner, 추천 Agent, 출력 Controller 연결](architecture/c4model/c4-component.svg)

- Gleo 입력: 이동 상황 접수·이전 이동 계속 → 여정 입력. 명시 추천 요청 → 앱 실행 연결
- Runner: Trip Context Engine이 제공하는 통합 여정 상태 기반으로 요청 실행
- Router: 요청별로 Travel·Commute Agent 중 하나 선택
- 출력 Controller: Runner가 전달한 결과 재검증 → Home에 카드·상태 전달
- 근거: [ADR 0007](adr.md#adr-0007) · [ADR 0014](adr.md#adr-0014) · [ADR 0019](adr.md#adr-0019)

<a id="bpmn-parked-place-recommendation"></a>

## BPMN · 정차 중 장소 추천

![정차 중 자동 조회와 Gleo 명시 요청부터 규칙 검증, Jev 판단, 카드 표시·보관·폐기까지의 흐름](architecture/bpmn/parked-place-recommendation.svg)

**자동 조회**
- 시작: 활성 여정의 앞화면 · 정차와 UX 제한 없음 1.5초 유지 · 지도·위치·출근 경로 준비 조건 충족
- 유효 카드 있으면 유지, 만료 후 갱신
- 출발·화면 이탈 시 진행 중인 자동 조회 취소

**Gleo 명시 요청**
- 시작: `RECOMMEND_CURRENT_JOURNEY`
- 복귀 준비 대기 ≤4.5초. 접수 Callback은 시작 결과 전달
- 이동 상황 접수(`OPEN_JOURNEY_CONTEXT`) 계약: [ADR 0007](adr.md#adr-0007)

**추천 및 출력**
- Travel·Commute Agent 중 하나가 실제 후보 조회 → 규칙 검증 통과 후보만 Jev에 전달
- 결과 반영 전 유효성 확인
- Gleo 조회 중 정차가 해제돼도 결과가 유효하면 대기 카드로 보관 가능 → 다음 정차에서 재검증 후 표시
- 근거: [ADR 0015](adr.md#adr-0015) · [ADR 0016](adr.md#adr-0016)

<a id="bpmn-gleo-journey-entry"></a>

## BPMN · Gleo 이동 상황 접수·이전 이동 계속

![Gleo의 이동 상황 접수와 이전 이동 계속에서 추천 맥락 활성화와 Callback 전송까지의 흐름](architecture/bpmn/gleo-journey-entry.svg)

**이동 상황 접수**(`OPEN_JOURNEY_CONTEXT`)
- 필수 `situationText`: 공백 정리 후 최대 200 Unicode 문자로 검증
- 유효 시 새 여정·추천 맥락 활성화, 이전 목적지·경로 삭제
- 같은 발화의 명시 안내 요청으로 Gleo가 `destinationName` 전달 시: 정차·위치·지도 준비 확인 → Kakao 안내 시도
- 안내 상태: 접수 Callback의 `navigationState`
- 근거: [ADR 0007](adr.md#adr-0007) · [ADR 0009](adr.md#adr-0009)

**이전 이동 계속**(`CONTINUE_JOURNEY_CONTEXT`)
- 이미 활성인 여정: ID·갱신 번호·시각 유지
- 활성 여정 없음: 사용자별 최근 이동 한 건이 미종료 · 미래 시각 아님 · 24시간 미만이면 추천 맥락 재활성화
- 후보 없음·부적격 → `asking`. 조회 오류·더 최신 요청에 의한 대체 → `fail`
- 근거: [ADR 0013](adr.md#adr-0013)

<a id="bpmn-recommendation-card-navigation"></a>

## BPMN · 추천 카드 목적지 확인·Kakao 길안내

![추천 카드의 목적지 선택과 명시 확정부터 Kakao SDK 시작 콜백, 오류, 취소까지의 흐름](architecture/bpmn/recommendation-card-navigation.svg)

**목적지 선택**
- 조건: 정차 중 플랫폼 UX 제한 없음 · 카드·장소 좌표·지도 상태 유효
- 카드의 **목적지 선택** → 장소명·주소, 변경 대상인 기존 안내 확인
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0016](adr.md#adr-0016)

**안내 시작**
- 재확인: 정차 · 카드 만료 · 위치 · 여정·경로·목적지·지도 상태
- 충족 시 기존 안내가 있으면 종료 → 검증한 접근 좌표를 Kakao SDK의 새 목적지로 전달
- 근거: [ADR 0009](adr.md#adr-0009) · [ADR 0016](adr.md#adr-0016)

**SDK 시작 콜백**
- 대기 ≤30초
- 유효한 시작 콜백 → **길안내 중** 상태·경로 표시
- SDK 오류·시간 초과 → 경로 오류
- 대기 중 조건 무효화 → 요청 취소
- 근거: [ADR 0016](adr.md#adr-0016)

<a id="bpmn-vehicle-advice-delivery"></a>

## BPMN · 차량 행동 제안 평가·전달

![활성 여정에서 차량 행동 제안을 평가하고 정차 중 카드와 정차·D 주행·신호 대기의 자동 TTS로 전달하는 흐름](architecture/bpmn/vehicle-advice-delivery.svg)

**평가**
- 근거 입력: 활성 여정의 앞화면에서 유효한 차량·경로 관측 · 이동 상황 · 한국 시각
- 기기 규칙 22종이 우선순위에 따라 최대 4개 제안
- 평가·자동 음성 중단: 후진 · 음수 차속 · P 기어와 비영 차속의 모순 · 필수 차량 신호의 누락·만료
- 근거: [ADR 0014](adr.md#adr-0014) · [ADR 0022](adr.md#adr-0022)

**카드**
- 정차 중 플랫폼 UX 제한 없을 때 표시·갱신
- 선택 칩 동작 전 정차·결과 유효성 재확인
- 해당 카드에서 장소 찾기 선택 → 장소 추천 Agent 연결
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0022](adr.md#adr-0022)

**자동 TTS**
- 대상: 정차 또는 D 기어의 주행·신호 대기에서 최우선 제안
- 정보 부족·제안 없음 안내: 정차 중 음성 대상
- 오디오 포커스 요청: 후보 유효 · 내비 계산·음성 없음 · 1.5초 유지 조건 충족
- 같은 여정·추천 맥락·제안 종류는 자동 음성 한 번만 시도
- 재생 중단: 내비 계산·음성 시작 · 포커스 상실 · 결과 무효화 · 화면 이탈
- 근거: [ADR 0022](adr.md#adr-0022)

<a id="bpmn-icon-launch-journey-entry"></a>

## BPMN · 아이콘 새 실행·이전 이동 확인

![앱 아이콘 실행에서 최근 이동 또는 복원 상태를 확인하고, 시작 TTS 후 Gleo로 이전 이동을 계속하거나 새 이동 상황을 접수하는 흐름](architecture/bpmn/icon-launch-journey-entry.svg)

**새 실행**
- 복원한 작업 상태 우선 사용
- 준비 중이면 사용자별 최근 이동 한 건 조회(≤2초)
- 이전 이동 확인 대상: 미종료 · 미래 시각 아님 · 24시간 미만 기록
- 후보 없음·조회 실패 → 새 이동 상황 대기
- 근거: [ADR 0013](adr.md#adr-0013)

**시작 TTS**
- 요청 조건: Home `RESUMED` · 이전 이동 확인 또는 새 이동 상황 대기 상태 · 시작 안내 미처리
- 재생 요청 전 처리 여부 기록 → 복귀·재생성 시 자동 안내 반복 방지
- 안내 내용: 이전 이동 확인 → 이동 상황 문장·계속하기 발화. 새 이동 대기 → 이동 상황 발화 예시
- 근거: [ADR 0013](adr.md#adr-0013)

**Gleo 여정 진입**
- 이전 이동 계속 발화 → 기록 유효성 재확인 → 추천 맥락 재활성화
- 새 이동 상황 발화 → 유효한 문장으로 새 여정 활성화
- 이전 이동 확인 중에도 새 이동 상황 발화 가능
- 근거: [Gleo 여정 진입 BPMN](architecture/bpmn/gleo-journey-entry.svg) · [ADR 0007](adr.md#adr-0007) · [ADR 0013](adr.md#adr-0013)

<a id="bpmn-parked-end-journey"></a>

## BPMN · 정차 중 이동 마치기

![정차 중 이동 마치기를 선택한 뒤 여정을 종료하고 앱 상태를 정리하며 종료 기록을 비동기로 저장하는 흐름](architecture/bpmn/parked-end-journey.svg)

**이동 마치기**
- 확인: 정차·플랫폼 UX 제한 · 활성 여정 · 갱신 번호
- 처리 가능 시 새 이동 상황 대기로 전환 → 최근 이동에 종료 여부(`ended=true`)·갱신 시각 반영해 저장 요청 등록
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0013](adr.md#adr-0013)

**앱 상태 정리**
- 시점: 저장 요청 등록 직후
- 앱 TTS·대기 중인 음성 응답 중지
- 진행 중인 장소 추천 · 카드·목적지 확인·차량 행동 제안 정리
- 통합 여정 상태 동기화, Kakao 길안내·대기 경로 요청 종료
- 근거: [ADR 0009](adr.md#adr-0009) · [ADR 0016](adr.md#adr-0016) · [ADR 0022](adr.md#adr-0022)

**종료 기록 저장**
- 별도 순차 처리
- 사용자별 최근 이동 파일을 `AtomicFile`로 갱신. 저장 결과는 최신 요청에만 반영
- 저장된 종료 기록은 다음 실행의 계속하기 후보에서 제외
- 저장 실패 시 앱의 종료 상태 유지, 정차 화면에 오류 표시
- 근거: [ADR 0013](adr.md#adr-0013)

<a id="bpmn-vehicle-state-interaction"></a>

## BPMN · 차량 상태 전환·카드와 지도 조작

![차속·기어·UX 제한으로 조작 허용 여부를 판정하고 주행 중과 신호 대기의 제한 화면에서 정차 화면으로 복귀하는 흐름](architecture/bpmn/vehicle-state-interaction.svg)

**상태 판정**
- 시점: AAOS 차속·기어와 플랫폼 UX 제한 신호 갱신마다
- 조작 허용: P 기어 · 유효 차속 0 · UX 제한 없음
- 조작 제한: 주행 중(비영 차속) · 신호 대기(D/0) · 신호 미확인 · 그 밖의 제한 상태
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0014](adr.md#adr-0014)

**조작 제한**
- 추천 카드·추천 핀 숨김, 목적지 확인 닫음
- 지도 읽기 전용. 상태 줄·이미 시작된 길안내 유지
- 진행 중인 자동 장소 조회 취소
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0015](adr.md#adr-0015) · [ADR 0016](adr.md#adr-0016) · [ADR 0021](adr.md#adr-0021)

**정차 복귀**
- 지도 조작·추천 영역 다시 허용
- 여정·맥락·경로·위치·만료 조건 재확인 → 유효한 카드 표시, 지도에 표시 가능한 장소의 추천 핀 복원
- 유효 카드 없음 → 정차 1.5초 유지와 여정·앞화면·지도·위치 등 자동 조회 조건 확인
- 근거: [ADR 0015](adr.md#adr-0015) · [ADR 0016](adr.md#adr-0016)

<a id="bpmn-kakao-route-arrival"></a>

## BPMN · Kakao 경로 변경·목적지 도착 표시

![Kakao 경로 변경과 길안내 종료에 따른 통합 여정 상태·추천 재검증, 그리고 Goal 안내 문구 표시 흐름](architecture/bpmn/kakao-route-arrival.svg)

**경로 변경**
- 현재 안내 세션의 콜백 반영
- 새 경로 → 경로 번호 증가, 이전 진행 정보·보정 위치 초기화
- Trip Context Engine: 현재 경로 번호의 진행 정보 취합, 경로 변경을 감지 이벤트로 기록
- 근거: [ADR 0009](adr.md#adr-0009) · [ADR 0014](adr.md#adr-0014)

**목적지 도착 표시**
- Kakao 안내 방향 코드 `Goal`을 화면 문구로 표시
- SDK 길안내 종료 콜백 → 종료 사유 `UNKNOWN` 기록, 목적지·경로·진행 정보 비움
- 활성 여정 종료: **이동 마치기**에서 처리
- 실제 도착: 검증 기록의 후속 확인 항목
- 근거: [ADR 0009](adr.md#adr-0009) · [ADR 0013](adr.md#adr-0013) · [검증 기록](verification.md)

**추천 갱신**
- 통합 여정 상태 기준으로 차량 행동 제안 재평가
- 현재 상태와 맞지 않는 추천 요청 취소, 무효 카드 제거
- 새 장소 추천: 정차 자동 조회 조건 충족 시 시작
- 출근 장소 추천: 안내 중인 목적지·유효한 ETA도 필요
- 근거: [ADR 0014](adr.md#adr-0014) · [ADR 0015](adr.md#adr-0015) · [ADR 0016](adr.md#adr-0016) · [ADR 0022](adr.md#adr-0022)

<a id="bpmn-trip-signal-recovery"></a>

## BPMN · 차량·위치·경로 신호 단절·복구

![차량·위치·경로 신호의 유효성을 확인해 관련 추천을 보류하고 새 관측으로 통합 여정 상태와 추천을 재평가하는 흐름](architecture/bpmn/trip-signal-recovery.svg)

**신호 판정**
- 입력: 차량·위치·Kakao 경로 입력 · 500ms 타이머
- 신선도 기준: 차속 3초 · 주행 가능 거리 5초 · 위치·경로 진행 정보 15초
- 경로 진행 정보: 현재 경로 번호·유효한 위치도 필요
- 통합 여정 상태의 신호 가용성 변경 → 감지 이벤트 기록
- 근거: [ADR 0014](adr.md#adr-0014)

**단절·만료**
- 필요한 근거가 부족한 장소 조회 · 관련 ETA·에너지 감지 보류
- 진행 중인 요청 취소·카드 제거 전 현재 상태에서의 유효성 확인
- 목적지·경로 동일 · 위치·카드 유효 → 일시적 ETA 공백 중에도 기존 장소 카드 유지
- 차량 행동 제안: 허용 상태에서 유효한 근거로 재평가
- 근거: [ADR 0014](adr.md#adr-0014) · [ADR 0015](adr.md#adr-0015) · [ADR 0016](adr.md#adr-0016) · [ADR 0022](adr.md#adr-0022)

**복구 후 재평가**
- 시작: 새 관측의 유효성·차량·GPS 불일치 해소 여부 확인 → 통합 여정 상태 갱신
- 유효 카드 유지
- 새 장소 조회: 정차 1.5초 유지와 활성 여정·앞화면·위치·지도 등 자동 조회 조건 충족 시 시작
- 출근 장소 추천: 안내 중인 목적지·유효한 ETA도 필요
- 근거: [ADR 0014](adr.md#adr-0014) · [ADR 0015](adr.md#adr-0015)

<a id="bpmn-place-api-jev-recovery"></a>

## BPMN · 장소 조회·Jev 실패와 새 요청

![장소 조회·Jev 오류와 판단 보류의 화면 상태 및 연결 복구 후 새 추천 요청 처리](architecture/bpmn/place-api-jev-recovery.svg)

**오류·판단 보류**: 정차 Home에서 상태 문구로 표시

| 원인 | 상태 | 문구 |
|---|---|---|
| 통신·공급자 오류 · 요청 시간 초과 | `UNAVAILABLE` | 잠시 추천할 수 없어요 |
| 필수 키 누락 · 전달된 HTTP 401·403 | `NEEDS_KEY` | 추천 설정 확인 |
| Jev의 판단 보류 · 선택값·확신도 검증 실패 | `DEFERRED` | 추천 정보가 부족해요 |

- 근거: [ADR 0001](adr.md#adr-0001) · [ADR 0015](adr.md#adr-0015) · [ADR 0019](adr.md#adr-0019)

**부분 조회 성공**
- 실제 후보 확보 시 해당 후보의 경로 검증 계속
- 검증 통과 후보만 Jev에 전달. 현재 요청·여정 맥락에 맞는 결과 반영
- 근거: [ADR 0001](adr.md#adr-0001) · [ADR 0015](adr.md#adr-0015) · [ADR 0016](adr.md#adr-0016)

**복구 후 새 요청**
- 같은 정차에서 실패·보류 요청의 자동 반복 억제 정책 적용
- Gleo 등으로 새 명시 요청 수신 → 활성 여정·정차·지도·위치·필요한 경로 정보부터 확인
- 시작 조건 충족 → 새 요청 ID로 장소 조회 → 경로 검증 → Jev 판단
- 근거: [ADR 0015](adr.md#adr-0015) · [ADR 0019](adr.md#adr-0019)

<a id="bpmn-recommendation-card-actions"></a>

## BPMN · 추천 카드 선택 칩 처리

![추천 카드의 공통 유효성 검사와 다음 추천, 장소 저장, 지도에서 보기, 추천 읽어주기의 조건과 처리 흐름](architecture/bpmn/recommendation-card-actions.svg)

**공통 확인**
- 선택 칩 누름 → 현재 카드 ID·출력 갱신 번호 · 여정·맥락·수집·경로·만료 상태 재확인
- 처리 조건: 정차 중 플랫폼 UX 제한 없음
- A2UI 이벤트: 현재 화면·허용 동작도 확인
- Compose 복구 카드도 공통 출력 Controller로 전달
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0010](adr.md#adr-0010) · [ADR 0016](adr.md#adr-0016)

| 선택 칩 | 조건과 처리 |
|---|---|
| **다음 추천** | 유효 카드 ≥2장이면 다음 카드 표시. 마지막 카드 → 첫 카드 |
| **저장** | 미저장 장소 카드의 장소 ID·이름·저장 시각을 메모리에 보관, ‘저장됨’ 표시. 최대 20건, 초과 시 먼저 저장한 항목부터 제거 |
| **지도에서 보기** | 유효한 장소 ID·좌표 · 준비된 지도·현재 위치·추천 핀 확인 → 현재 위치·추천 핀이 한 화면에 들어오도록 Kakao 지도 화면 맞춤 |
| **추천 읽어주기** | 장소 카드·이동 요약 낭독. 경로 탐색·길안내 중 제한. 현재 카드·재생 조건 재확인 → 일시 오디오 포커스 획득 시 Pleos TTS로 낭독 |

<a id="bpmn-recommendation-pin-selection"></a>

## BPMN · 추천 핀 선택·카드 표시

![Kakao 지도에서 추천 핀을 선택하면 정차 여부와 지도 세대를 확인하고 해당 추천 카드를 표시하는 흐름](architecture/bpmn/recommendation-pin-selection.svg)

**핀 선택 접수**
- 현재 Kakao 지도에 표시된 조작 가능 추천 핀의 이벤트 수신
- 추천 핀의 공급자 장소 ID·이벤트가 발생한 지도 세대를 출력 Controller에 전달
- 근거: [ADR 0009](adr.md#adr-0009) · [ADR 0016](adr.md#adr-0016)

**선택 조건 확인**
- 통합 여정 상태 기준으로 만료·무효 카드 정리
- 확인: 정차·플랫폼 UX 제한 없음 · 활성 여정·앞화면 수집 · 지도 준비 · 이벤트와 현재 지도의 세대 일치
- 미충족 → 핀 선택 처리 종료
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0016](adr.md#adr-0016)

**카드 표시**
- 유효 카드에서 핀과 같은 공급자 장소 ID 검색 → Home 카드·선택 핀 강조 갱신
- 일치 항목 여러 개 → 목록의 마지막 카드 선택
- 해당 카드 이미 표시 중 · 일치 카드 없음 → 선택 처리 종료
- 목적지 확정: **안내 시작** 흐름에서 처리
- 근거: [ADR 0016](adr.md#adr-0016)

<a id="bpmn-direct-map-destination"></a>

## BPMN · 지도에서 목적지 선택·Kakao 길안내

![정차 중 지도에서 목적지를 입력하고 지도·위치 상태를 다시 확인해 Kakao 길안내를 시작하는 흐름](architecture/bpmn/direct-map-destination.svg)

**목적지 선택**
- 열기 조건: 정차 중 플랫폼 UX 제한 없음 · 위치 권한·지도·현재 위치 준비
- 길안내 중: **길안내 옵션**에서 열기
- 입력: 예시 목적지 선택 또는 이름·위도·경도 직접 입력
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0009](adr.md#adr-0009)

**안내 시작**
- 선택 조건: 목적지 이름·WGS84 좌표 유효
- 재확인: 앞화면 · 정차 · 위치 권한 · 지도 · 현재 위치 · 여정 세대
- 충족 시 진행 중인 길안내 종료 → Kakao에 새 경로 탐색 요청
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0009](adr.md#adr-0009)

**길안내 시작 콜백**
- 대기 ≤30초
- 현재 지도 세대·위치 유효 → 새 경로·길안내 상태 표시
- 시간 초과·SDK 오류 → 길안내 오류 표시
- 상태 변경으로 요청 조건 무효화 · 사용자 취소 → 대기 요청 정리
- 근거: [ADR 0009](adr.md#adr-0009)

<a id="bpmn-map-location-initialization"></a>

## BPMN · 최초 권한·지도와 위치 초기화·재연결

![최초 차량·위치 권한 요청, 지도와 위치 초기화, 준비 실패 후 다시 연결하는 흐름](architecture/bpmn/map-location-initialization.svg)

**최초 권한 요청**
- 표시 조건: 앞화면 · P 기어 · 플랫폼 UX 제한 없음. 차속 권한을 이미 받았으면 유효 차속 0도 확인
- 확인 대상: 아직 요청하지 않은 차속·에너지 권한 · 위치 권한
- Android 정확한 위치·대략적 위치는 함께 요청. 정확한 위치를 요청하거나 이미 허용된 경우 Pleos 위치 권한도 확인
- 거절한 권한: 시스템 앱 권한에서 변경 가능
- 근거: [ADR 0008](adr.md#adr-0008)

**초기화**
- Android 정확한 위치 권한 확인 → Pleos FusedLocation 구독 → 마지막 위치 요청
- Kakao SDK: 인증 후 지도 뷰에 연결. 검증된 위치는 Kakao 외부 GPS에 전달
- 권한 요청 결과: 차량 권한 획득 → 차량 연결 재시작. 위치 권한 획득 → 지도·위치 연결 재시작
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0009](adr.md#adr-0009)

**다시 연결**
- 제공 조건: 위치 권한 있음 · 정차 조작 허용 · 지도 오류·설정 필요 또는 위치 오류·만료 상태
- 진행 중인 연결 해제 → 권한 확인부터 재시작
- 권한 필요 · 위치 미지원 · 초기 위치 수신 대기: 해당 상태 표시
- 근거: [ADR 0009](adr.md#adr-0009)

<a id="bpmn-kakao-guidance-controls"></a>

## BPMN · Kakao 길안내 조작

![정차 중 경로 탐색 취소, 길안내 종료, 전체 경로 보기, 현재 위치 추적을 선택하는 흐름](architecture/bpmn/kakao-guidance-controls.svg)

**탐색 취소**
- 경로 탐색 중 표시. 현재 요청 무효화 → 경로 상태 정리 → **경로 탐색 취소** 상태 표시
- 길안내 중: **길안내 옵션** 열기 가능. **안내 종료** 선택 → 활성 안내·경로·진행 정보 정리, 현재 이동 맥락 유지
- 탐색 취소·안내 종료 허용: 정차 중 플랫폼 UX 제한 없음
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0009](adr.md#adr-0009) · [ADR 0013](adr.md#adr-0013)

**전체 경로**
- 준비된 지도·현재 경로·지도 크기 확인 → 지도 화면을 경로에 맞춤
- **현재 위치**: 지도·현재 위치 준비 시 내 위치를 따라가는 모드로 복귀
- 근거: [ADR 0009](adr.md#adr-0009)

<a id="bpmn-foreground-lifecycle"></a>

## BPMN · 화면 이탈·복귀와 추천 카드 복원

![화면 이탈 때 수집·길안내·추천 출력을 정리하고 화면 재생성 뒤 유효 카드를 조건부로 복원하는 흐름](architecture/bpmn/foreground-lifecycle.svg)

**화면 이탈**
- 장소 조회·대기 음성 취소, 카드·핀·목적지 확인 정리
- 종료: 길안내 · 지도·위치 연결 · 통합 여정 상태 수집 · 차량 구독 · TTS
- 구성 변경으로 화면 재생성 시: 유효하고 경로가 없던 추천 카드·선택 정보를 메모리에 보관
- 근거: [ADR 0008](adr.md#adr-0008) · [ADR 0009](adr.md#adr-0009) · [ADR 0016](adr.md#adr-0016)

**복귀**
- 현재 이동 맥락으로 새 수집 시작
- 복원 후보 있음 → 정차·앞화면 수집·필요한 위치 신호 대기 → 여정·맥락·경로·위치·만료 재검증
- 통과 카드 중 이전 선택 또는 마지막 카드 표시
- 길안내: 새 목적지 확인·시작 요청을 통해 시작
- 근거: [ADR 0009](adr.md#adr-0009) · [ADR 0016](adr.md#adr-0016)

<a id="bpmn-speech-priority"></a>

## BPMN · Gleo·추천·내비 음성 우선순위와 중단

![앱 TTS 요청의 재생 조건, 내비 음성과의 조율, 일시 오디오 포커스 및 중단 처리](architecture/bpmn/speech-priority.svg)

**장소 추천 음성**
- 정차에서 유효한 결과 확인
- 경로 탐색·내비·앱 음성 종료 대기: 자동 장소 추천 ≤8초 · 명시 Gleo 추천 요청 결과 ≤3초
- 수동 카드 낭독: 경로 탐색·길안내 중 제한
- Gleo 프로토콜 응답: 별도 Callback으로 전송
- 근거: [ADR 0011](adr.md#adr-0011) · [ADR 0016](adr.md#adr-0016)

**차량 행동 음성**
- 확인: 유효한 제안 1.5초 유지 · 내비 계산·음성 없음 · 다른 앱 TTS 없음 · 대기 중인 추천 응답 없음
- Kakao 길안내 중 음성 재생 여부 확인 불가 → 대기
- 같은 여정·맥락·제안 종류의 자동 낭독은 한 번만 시도
- 근거: [ADR 0016](adr.md#adr-0016) · [ADR 0022](adr.md#adr-0022)

**재생과 중단**
- 한 Pleos TTS 재생기 · 일시 오디오 포커스 사용
- 포커스 거절 → 무음 종료
- 재생 중단: 포커스 상실 · 새 Gleo Intent · 화면 이탈. 추천 음성은 결과 무효화·내비 음성 시작도 감시
- 데모 자막: 실제 재생 중인 앱 발화 표시, 재생 종료 시 삭제
- 근거: [ADR 0016](adr.md#adr-0016) · [ADR 0022](adr.md#adr-0022)

<a id="bpmn-place-photo-resolution"></a>

## BPMN · 실제 장소 사진·출처 검증과 텍스트 카드

![텍스트 장소 카드 표시, TourAPI와 Wikimedia 사진 검증, 로드 실패 시 텍스트 유지 흐름](architecture/bpmn/place-photo-resolution.svg)

**사진 조회**
- 조회 중 텍스트 카드 먼저 표시
- 이름·유효 좌표가 있는 장소: TourAPI 사진 우선 → 일치하는 허용 사진 없으면 Wikimedia
- TourAPI 확인: 이름 · 도로명과 건물 번호 · 100m 이내 좌표 · 공공누리 Type1·Type3
- Wikimedia 확인: 이름·100m 이내 좌표가 한 곳에 일치 · 저작자·출처·허용 라이선스
- 근거: [ADR 0018](adr.md#adr-0018)

**사진 표시**
- 현재 카드와 장소 ID 일치 시 Coil로 이미지 크기·디코딩 검증 → 원본 비율·출처 정보 함께 표시
- 조회·이미지 로드 실패 → 텍스트 카드 유지
- 카드 교체·만료 시 요청 취소
- 추천 순위·음성·만료 시점: 사진 결과와 관계없이 기존 카드 정책
- 근거: [ADR 0016](adr.md#adr-0016) · [ADR 0018](adr.md#adr-0018)

## 다이어그램 수정

- 편집: draw.io Desktop에서 [UI/UX 원본](<architecture/ui-ux/길동이앱 입력흐름.drawio>)·[C4 원본](architecture/c4model/gildongi-c4.drawio)·[BPMN 원본](architecture/bpmn/gildongi-bpmn.drawio)의 각 페이지
- 갱신: 수정한 페이지를 **File → Export as → SVG**로 내보내 이 문서가 참조하는 SVG 교체
