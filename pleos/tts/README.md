# Pleos 한국어 음성 출력

`dev.klyves.pleos.tts.PleosSpeechPlayer`는 TextToSpeech 3.3.1의 `ON_DEVICE`, `ko-KR` 음성 출력을 제공합니다. 길동이앱과 TTS 샘플이 함께 사용합니다.

소비 프로젝트에서 `:pleos:tts`로 포함합니다. `TTS_SERVICE` 권한은 모듈 매니페스트에서 병합됩니다. Pleos 음성 서비스와 한국어 모델이 필요하며 Jev 자격 증명은 사용하지 않습니다.

```kotlin
val player = PleosSpeechPlayer(applicationContext) { state -> /* render state */ }
player.start()            // optional: prepare without playing
player.speak("차량 정보입니다.")
player.stop()
player.close()
```

공개 메서드와 상태 콜백은 메인 스레드입니다. 문장 전체를 `speak(text, true)`로 보내며 SDK 완료·중지·오류를 구분합니다. 초기화는 8초, 재생 응답은 60초를 상한으로 둡니다. 새 발화와 중지는 이전 SDK 객체를 해제하고 늦은 콜백을 무시합니다. 화면 복귀 시 자동 재생하지 않습니다.

읽을 문장, 끼어들기·우선순위, 다른 음성과의 순서 조정은 소비 앱의 책임입니다. 이 모듈은 오디오 포커스를 직접 요청하지 않으며, SDK 내부 처리 여부는 길동이앱 [4단계 플랜](../../gildongi-app/docs/step-4-common-a2ui-renderer-plan.md)에서 확인합니다. `COMPLETE`는 SDK 보고이며 물리 스피커 청취를 보장하지 않습니다. [TTS 샘플](../../sample/pleos-sample-tts-app/README.md)과 [ADR 0008](../../docs/adr/0008-vehicle-signals-and-speech-integration.md)을 참고하세요.
