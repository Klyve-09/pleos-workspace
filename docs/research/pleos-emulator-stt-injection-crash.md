# 직접 STT 오디오 주입 검증 보류

2026-11-08 후속 결정: 길동이앱에서 직접 STT와 전용 계측 시험·`verify-gildongi-voice.py`를 제거했다([ADR 0011](../adr/0011-gleo-only-voice-entry.md)). 공통 STT 모듈도 제거하고 인식기는 STT 샘플 내부로 옮겼다. 아래 실행 조건·플래그는 제거 전의 재현 기록이며 현재 앱의 검증 절차가 아니다. STT 샘플은 별도 검토용으로 남긴다.

2026-11-07, 사용자 요청에 따라 앱의 직접 STT 검증을 보류한다. 앱 기능의 기본값이나 기기 마이크·Gleo 설정을 끄는 변경은 하지 않는다. 개발 시나리오는 기존 Gleo 이동 상황 진입, 실제 차량 정보, TTS 읽기로 진행한다. STT 공통 모듈과 샘플은 분리된 상태로 보존하며 향후 이슈 보고 결과에 따라 제거 여부를 결정한다. 외부 이슈는 아직 등록하지 않았다.

## 확인한 환경과 현상

- macOS 26.5.2, Macmini9,1 / ARM64
- Android Emulator 37.1.11.0, build 15917651
- Pleos Connect v2.1.0 / Android 14 / API 34 / arm64-v8a / 사용자 10
- SpeechToText SDK 3.3.1, `ON_DEVICE`, `ko-KR`
- 인증된 에뮬레이터 로컬 gRPC `injectAudio`, mono / PCM16 / 16kHz, `MODE_UNSPECIFIED`

SDK의 실제 `request()` 마이크 경로에 녹음 파일을 주입했다. 첫 시험에서는 최종 문자열 `찾아줘`를 받았지만 기준 문장 `카드를 닫아줘`의 의미가 보존되지 않았다. 이후 더 긴 문장으로 STT → Jev → 카드 닫기 전체 경로를 검증하던 중 에뮬레이터 프로세스가 종료됐다. 이 전체 경로는 통과로 기록하지 않는다.

macOS 크래시 보고서에서 종료 대상은 `qemu-system-aarch64`, 예외는 `EXC_BAD_ACCESS / SIGSEGV`였다. faulting thread `MainLoopThread`의 스택은 다음과 같다.

```text
android::qemu::my_microphone_avail(void*)
fwd_run_in
audio_run
audio_timer
timerlist_run_timers
```

동일 호스트의 두 크래시 보고서와 당시 에뮬레이터 로그를 확보했다. 직접 관측한 위치는 에뮬레이터의 마이크 처리 코드다. 주입 스트림과 마이크 수명의 경합 여부, SDK 자체의 결함 여부, 물리 마이크 직접 발화에서도 재현되는지는 확인하지 않았다. 한 번 받은 최종 문자열만으로 명령 처리나 한국어 정확도를 검증했다고 보지 않는다.

## 당시 검증 범위

- 차량 P·D·신호 대기·40km/h·R, 실제 SDK 값·카드 제한, TTS 완료·중지 후 재생, Gleo Intent 수신은 별도로 검증한다.
- 직접 STT 계측 시험은 기본 실행에서 건너뛴다. `testDirectStt=true`, 외부 주입용 `injectAudio=true` 또는 `voiceAudio=true`는 향후 재현 검증 때만 명시한다.
- `scripts/verify-gildongi-voice.py`도 `--run-microphone-repro`를 지정하지 않으면 실행하지 않는다. 이는 테스트 도구의 실행 조건이며 앱의 마이크 기능 설정이 아니다.
- Gleo가 마이크로 인식하고 앱에 Intent를 전달하는 기존 진입은 유지한다. 이번 변경에서 Gleo 발화 인식을 새로 검증한 것은 아니다.

원본은 git에서 제외된 `logs/sdk-integration-20261107/`와 macOS `~/Library/Logs/DiagnosticReports/qemu-system-aarch64-2026-11-07-*.ips`에 있다. 원본에는 실행 환경 정보가 있으므로 이슈 보고 시 필요한 스택과 재현 조건만 골라 첨부한다. API 키는 재현이나 보고에 필요하지 않다.
