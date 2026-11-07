# 길동이앱의 음성 진입은 Gleo로 받고 직접 STT를 제거한다

2026-11-08. 사용자 요청에 따라 길동이앱에서 직접 STT와 STT → Jev 음성 명령 경로를 제거한다. 음성으로 이동 상황을 전달하는 진입은 기존 Gleo Interface를 사용한다.

## 근거와 적용 범위

직접 STT 마이크 주입 시험에서 에뮬레이터의 `my_microphone_avail()` native 종료가 관측됐고 전체 명령 경로는 검증하지 못했다. 반면 Gleo의 이동 상황 Intent·Callback과 한 문장의 실제 음성 진입은 기존 검증 기록이 있다. 이것은 해당 환경에서의 관측이며 Pleos STT SDK 전체가 미지원이라는 판단은 아니다([현상 기록](../research/pleos-emulator-stt-injection-crash.md), [검증 기록](../../gildongi-app/docs/verification.md)).

ADR 0002의 앱 내부 STT → Jev 해석, ADR 0003·0005의 해당 명령에 대한 Jev 연결 조건, ADR 0008의 길동이앱 STT 어댑터 보존·검증 보류 결정을 이 범위에서 대체한다. Jev의 향후 추천 후보 선택 정책, 차량 상태별 화면 제한, TTS 정책은 변경하지 않는다.

## 결정

- 길동이앱의 STT 모듈 포함·의존성, 인식기·인식 상태, 음성 명령 버튼·문구, Jev 음성 중계 클라이언트·빌드 설정을 제거한다. 중계 시험에만 쓰던 debug loopback HTTP 예외도 제거한다.
- 음성 명령에서만 사용하던 카드 닫기 상태·이벤트와 직접 STT 계측 시험·전용 마이크 주입 스크립트를 제거한다. 추천 미리보기의 터치 저장·다음 선택과 상태 복원은 유지한다.
- `pleos/stt`와 STT 샘플, 로컬 Jev 중계 도구는 별도 검토용으로 남긴다. 길동이앱은 이들에 의존하지 않는다.
- 차량 정보 읽기·중지 등 한국어 TTS 출력은 유지한다. 길동이앱은 STT 서비스·녹음 권한을 요청하거나 직접 마이크를 열지 않는다. 시스템 Gleo의 마이크·설정은 변경하지 않는다.
- Gleo의 `길동이` 호출 이름, `OPEN_JOURNEY_CONTEXT`, 필수 `situationText`, 제목·추천 맥락·Callback 의미는 ADR 0007을 유지한다. 현재 Gleo 지원 범위는 이동 상황 전달이며 카드 닫기·요약 읽기 등 기존 STT 명령을 새 Gleo Action으로 추가하지 않는다.

## 검증 기준

앱의 assembleDebug·lintDebug·포맷 검사와 기존 단위·계측 테스트를 실행한다. APK의 병합 매니페스트·DEX와 런타임 의존성에서 직접 STT 권한·클래스·SDK가 없는지 확인한다. Pleos 에뮬레이터에서 Gleo Intent의 최초·추가 진입, 제목·추천 맥락·Callback, 추천 미리보기의 저장·다음·복원, 차량 제한과 TTS 완료·중지 후 재생을 확인한다. 실제 Gleo 발화 인식 검증은 Intent 시험과 구분해 기록한다.
