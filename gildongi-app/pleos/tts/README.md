# Pleos 한국어 음성 출력

`dev.klyves.pleos.tts` · `:pleos:tts`
**사용:** 길동이앱 · TTS 샘플
**제공:** `dev.klyves.pleos.tts.PleosSpeechPlayer` — TextToSpeech 3.3.1 `ON_DEVICE`·`ko-KR` 음성 출력

## 빌드·의존성

- 포함: 소비 프로젝트에서 `:pleos:tts`
- 권한: `TTS_SERVICE`는 모듈 매니페스트에서 병합
- 필요: Pleos 음성 서비스 · 한국어 모델
- Jev 자격 증명 사용 안 함

## 사용

```kotlin
val player = PleosSpeechPlayer(applicationContext) { state -> /* render state */ }
player.start()            // optional: prepare without playing
player.speak("차량 정보입니다.")
player.stop()
player.close()
```

- 스레드: 공개 메서드·상태 콜백 모두 메인 스레드
- 재생: 문장 전체를 `speak(text, true)`로 전송. SDK 완료·중지·오류 구분
- 상한: 초기화 8초 · 재생 응답 60초
- 새 발화·중지: 이전 SDK 객체 해제, 늦은 콜백 무시
- 화면 복귀 시 자동 재생 안 함

## 경계

- 소비 앱 책임: 읽을 문장 · 끼어들기·우선순위 · 다른 음성과의 순서 조정
- 오디오 포커스 직접 요청 안 함. 앱의 포커스·중단 정책은 길동이앱 [출력 계약](../../../docs/adr.md#adr-0016)
- `COMPLETE`: SDK 보고. 물리 스피커 청취 보장 없음
- TTS 엔진 기준: [ADR 0016](../../../docs/adr.md#adr-0016)
