# 조사 요약

2026-11-13 정리. 2026-10-29–11-07의 기술 조사에서 현재 개발에 필요한 결과·한계만 남겼다. 초기 아이디어 비교·모델 목록·문의 초안·삭제된 probe 실행법은 제거했다. 아래는 당시 관측이며 최신 SDK·규정의 재확인 결과가 아니다. 현재 정책은 [설계 결정](../adr/README.md), 실행은 [환경 설정](../setup.md), 이후 실제 앱 검증은 [검증 기록](../../gildongi-app/docs/verification.md)을 따른다.

<a id="vehicle"></a>
## 차량 신호와 화면 제한

- 차속·기어·주행 가능 거리는 AAOS 공개 API를 사용한다. Pleos Vehicle의 숨김·deprecated 기어 API나 NORMAL/ECO/SPORT 주행 모드를 주행 여부로 사용하지 않는다. 앱의 실제 수신은 후속 검증에서 확인했다.
- 11-04 arm64 에뮬레이터에서 P·0은 UX 제한 `0x0`, D·0과 D·40km/h는 모두 `0x50`이었다. UX 값만으로 신호 대기·주행을 구별할 수 없다. DO를 선언하면 주행 중에도 시스템이 화면을 가리지 않아 앱의 제한 처리가 필요하다.
- 현재 앱은 유효 차속 0·P·UX 제한 없음에서만 카드를 허용한다. 신호 대기에 화면을 표시할 수 있었다는 관측은 제품 허용 정책이나 심사 승인을 뜻하지 않는다. InfoLINK의 규제 해제 조건을 Pleos Connect에 적용하지 않는다.
- 좌석 점유·벨트는 당시 5개 좌석이 지원됐고 3열은 미지원이었다. 콘솔 점유 입력은 네 영역뿐이며 벨트 변경·Auto Hold·주차 브레이크는 시험하지 못했다. 비공개 권한의 ADAS/DMS 텔테일은 일반 앱의 입력으로 삼지 않는다.
- 근거: 로컬 `logs/driving-restriction-20261104/`, `logs/voice-probe-loc-seat-20261031.txt`. 실차·다른 설치 경로·심사 결과는 별도 확인 대상이다.

<a id="voice"></a>
## 음성·Gleo·위치

- TTS 3.3.1 `ON_DEVICE`·`ko-KR`는 에뮬레이터에서 시작·완료 콜백을 확인했다. D·0과 D·40km/h에서도 완료됐으나 해당 시험은 스피커 청취·녹음을 검증하지 않았다. 서버 음성 모드의 자격 증명 발급·운영 동작은 확인하지 않았다.
- Gleo Intent·Callback·한 문장 음성 진입의 검증과 모든 실제 발화·물리 호출어 검증을 구분한다. 길동이앱은 직접 STT 대신 Gleo를 사용한다.
- 11-07 macOS/arm64, Emulator 37.1.11.0, Pleos v2.1.0/API 34, STT 3.3.1에서 gRPC PCM16·16kHz 오디오 주입 중 `qemu-system-aarch64`가 `EXC_BAD_ACCESS / SIGSEGV`로 종료됐다. faulting stack은 `my_microphone_avail → fwd_run_in → audio_run`이었다. STT → Jev → 카드 동작 전체는 미통과이며 SDK 결함·물리 마이크 재현 여부는 불명이다. 제거된 앱 주입 스크립트·플래그는 현재 실행 절차가 아니다.
- FusedLocation 1.1.3은 위치 콜백·주입 GPS 반영을 확인했다. 위치·차량 신호는 별개이며 GPS로 기어·차속을 확정하지 않는다.
- 근거: 로컬 `logs/voice-location-gleo-20261030.txt`, `logs/voice-probe-loc-seat-20261031.txt`, `logs/sdk-integration-20261107/` 및 macOS DiagnosticReports. 원본 로그는 Git 제외다.

<a id="navigation"></a>
## NaviHelper와 Kakao 선택 근거

- 11-01 Android 14/API 34·사용자 10, NaviHelper 3.0.5·NaviService 3.0.4에서 샘플 API 17개 중 15개는 콜백/화면 응답을 확인했다. 경로 옵션 변경·재탐색 두 개는 요청 도착만 확인했고 완료 콜백은 미확인이다. 지도 타일·실제 회전 안내까지 통과했다는 뜻은 아니다.
- 이전 GPS 주입에서는 FusedLocation이 갱신되는 동안 기본 내비 앱이 NMEA 체크섬 불일치를 기록하고 위치·남은 수치를 갱신하지 않았다. API 응답 성공과 GPS 주행 성공을 구분한다. NaviHelper 전체나 실차의 미지원 판정은 아니다.
- 앱은 이후 Kakao 내장형 SDK로 통일했다. 가짜 진행값을 표시하던 초기 대안은 사용하지 않는다. GPX → FusedLocation → Kakao 실제 갱신의 후속 결과는 앱 검증 기록에 있다.
- 근거: 로컬 `logs/navi-runtime-test/report.json`, `logs/voice-probe-navi-drive-20261031.txt`.

<a id="models"></a>
## A2UI·모델 선택 근거

- 공식 AndroidX A2UI alpha02·v0.9.1을 채택했다. 카드 JSON·문장은 앱이 조립하며 작은 모델의 직접 A2UI 생성은 검증하지 않았다. Gemini Nano/AICore의 Pleos 지원도 확인하지 않았다.
- 10-31 x86_64/API 34·4GB·CPU 4스레드, LiteRT-LM 0.16.1 시험에서 Qwen3 0.6B는 정차 선택 0/5, Gemma 4 E2B는 스키마 강제 없이 5/5였으나 실행 PSS 약 1.58GB였다. 5건 표본을 일반 정확도로 보지 않는다.
- FunctionGemma 270M은 한국어 함수·인자 완전 일치 3/20, 영어 13/20, 평균 약 1.1초, 2회차 PSS 약 552MB였다. 런타임 `toolCalls`는 비어 있어 직접 파싱했다. 당시 RAM 지침의 측정 기준은 미확인이었다. 정확도·메모리·통합 비용 때문에 APK 모델 탑재를 보류했다.
- 초기 Jev 정차 선택 시험은 36/36, 끼어들기 판단은 24/36이었다. 선택과 안전 판단을 분리한 근거이며 현재 모든 추천의 정확도를 보증하지 않는다.
- 시험 앱 HTTPS 요청은 TLS 1.3·HTTP 200을 확인했다. 심사장 네트워크·공급자 권한·쿼터까지 보장하는 결과는 아니다.
- 근거: 로컬 `logs/llm-probe-*-20261031.txt`, `logs/fc-probe-functiongemma-20261031.txt`, `logs/fc-probe-meminfo-20261031.txt`, `logs/fc-probe-net-20261031.txt`, `logs/jev-probe-20261031.txt`.

<a id="submission"></a>
## 참가 확인과 남은 문의

- 10-31 문서에 반영한 사용자 제공 사무국 회신 기준, 성인·고등학생 팀은 **일반(스타트업 포함) 부문**으로 참가한다. 1차는 기획서·개인정보 동의서, 2차 본선 진출 및 최종 수상 시 법정대리인 동의서·가족관계증명 서류를 준비한다. 회신 캡처 자체 날짜는 확인되지 않았다.
- 서명 서류·연락처·가족관계증명은 Git 제외 `submission/`에만 둔다. 당시 공지의 현대자동차그룹 임직원 수상 제외 조건도 제출 전 확인한다.
- 외부 AI API 사용 조건, 심사장 네트워크, 2차 PT 참석 인원은 기존 조사에서 확정하지 못했다. 문의 초안이 있었지만 발송·회신 완료로 기록하지 않는다. 변경 가능한 일정·규정은 [공모전 공식 사이트](https://appdevchallenge.auto-hmg.io/)의 최신 공지를 확인한다.
