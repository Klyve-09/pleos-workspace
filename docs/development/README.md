# 현재 구현

2026-11-14 기준. 계약은 [ADR](../adr/README.md), 확인 범위는 [검증 기록](../verification/README.md)을 따릅니다.

| 영역 | 구현 범위 |
|---|---|
| 진입 | Gleo 이동 상황 접수·선택 목적지 안내, 최근 이동 한 건·24시간 미만, 계속하기·종료·복원 |
| 여정 | 차량·위치·Kakao 안내 취합, 신선도·불일치 검사, 이벤트 감지 |
| 장소 | 정차 중 자동 조회·만료 후 갱신, Gleo 명시 요청, Travel·Commute Agent |
| 선택 | Kakao·TourAPI 실제 후보 → 경로 검증 → Jev 선택. Claude는 조회 도구 선택 보조 |
| 출력 | A2UI 카드·사진·출처·짧은 TTS, 핀·정차 중 명시적 목적지 확인 |
| 차량 행동 | 이동 상황·차량·경로에 따른 22종 제안, 정차 화면·정차/D 주행/D·0 자동 음성 |

## 구조

앱 코드는 `gildongi-app/app/`, 재사용 라이브러리는 `gildongi-app/pleos/`에 둡니다. 앱은 샘플에 의존하지 않습니다.

- `input`·`ui`·`context`: Gleo 입력·화면·통합 여정 상태.
- `agent`: Travel·Commute 정책과 공통 엔진. 요청별 한 Agent 선택.
- `app`·`output`·`data`·`a2ui`: 실행 연결·출력 정책·외부 어댑터·렌더링.
- Runner는 요청·취소, 출력 Controller는 카드·지도·음성 수명을 관리합니다.

상세 패키지는 [앱 README](../../gildongi-app/README.md#코드와-공통-모듈), 의존 경계는 [ADR 0019·0020](../adr/README.md#adr-0019)을 봅니다.

## 차량 Agent 행동 추천

점검·에너지 준비를 우선합니다. 이동 시간·도착 임박·야간·온도·와이퍼·명시된 동행으로 휴식·주차·숙박을 제안합니다. 미지원·오래된 정보는 제외합니다. 장소 찾기를 선택하면 장소 Agent로 연결합니다.

- 화면 조작: P·유효 차속 0·UX 제한 없음.
- 자동 음성: 정차·D 주행·D·0, 내비 음성 종료 후 한 번.
- 반복 억제: 같은 여정·맥락의 같은 제안.
- 중단: 후진·음수 차속·신호 미확인·화면 이탈.

상세 조건은 [ADR 0022](../adr/README.md#adr-0022)를 따릅니다.

## 진행 순서와 완료 기준

1. 최신 APK의 통합 회귀·성능·음성·UI·추천 품질을 보완합니다([남은 이슈](remaining-issues.md)).
2. 개인화 입력·전체 여행/출근 시나리오의 계약을 확정합니다.
3. [다중 Agent 조율·복합 추천](agent-coordination.md)을 확장합니다.
4. 변경 APK로 여행 시연과 [제출 자료](../submission/README.md)를 갱신합니다.

기능 변경 후 빌드·Lint·관련 검사와 에뮬레이터 실행 결과를 기록합니다.

```sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
```

실행은 [환경 설정](../setup/README.md), GPS·차량 입력은 [데모 안내](../../apk/데모_주행_매뉴얼.md)를 따릅니다. 직접 STT·주행 중 장소 자동 추천·경유지 추가·길안내 자동 재개는 현재 범위 밖입니다.
