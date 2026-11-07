# Pleos 한국어 음성 인식

`dev.klyves.pleos.stt.PleosSpeechRecognizer`는 SpeechToText 3.3.1의 `ON_DEVICE`, `ko-KR` 마이크 인식을 제공합니다. STT 샘플의 검토용 모듈이며 명령 해석·Jev·Gleo·앱 화면에는 의존하지 않습니다. 길동이앱에서는 직접 STT를 제거하고 Gleo로 이동 상황을 받습니다([ADR 0011](../../docs/adr/0011-gleo-only-voice-entry.md)).

소비 프로젝트에서 `:pleos:stt`로 포함합니다. `STT_SERVICE` 권한은 모듈 매니페스트에서 병합됩니다. Pleos 음성 서비스와 한국어 모델이 필요하며 앱이 직접 녹음하지 않습니다.

```kotlin
val recognizer = PleosSpeechRecognizer(applicationContext) { state -> /* render state */ }
recognizer.start()     // optional: prepare without listening
recognizer.recognize() // explicit user request; a fresh SDK client for this utterance
recognizer.stop()      // cancel, release microphone, discard late results
recognizer.close()     // foreground owner stops
```

모든 공개 메서드는 메인 스레드에서 호출합니다. 상태 콜백도 메인 스레드입니다. 초기화는 8초, 인식 요청은 15초 제한을 둡니다. `onEndedRecognition`은 최종 결과를 뜻하지 않으므로 `PROCESSING` 상태로 기다립니다. `COMPLETE`만 최종 인식 결과이며, 중복 최종 이벤트와 이전 요청·해제 후 이벤트는 무시합니다. 원문은 Logcat에 쓰지 않습니다.

마이크를 자동으로 켜거나 앱 명령을 직접 실행하지 않습니다. 앱은 TTS와의 조정, 최종 결과 소비, 온라인 명령 해석 정책을 소유합니다. [STT 샘플](../../sample/pleos-sample-stt-app/README.md)과 [ADR 0008](../../docs/adr/0008-vehicle-signals-and-speech-integration.md)을 참고하세요.

직접 마이크 주입 검증은 에뮬레이터 native 종료 현상으로 사용자 요청에 따라 보류했습니다. 모듈과 샘플의 빌드·Lint는 통과했으며 전체 음성 명령 경로의 검증 완료를 뜻하지 않습니다. [현상 기록](../../docs/research/pleos-emulator-stt-injection-crash.md)을 봅니다.
