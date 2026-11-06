# Google AI Edge Gallery (Android)

## Android 11 태블릿

이 저장소의 샘플은 Android 11(API 30)부터 설치할 수 있습니다. Android 11에서는 시스템
스플래시가 로고 애니메이션을 재생하지 않으므로 앱 안의 `LegacySplashScreen`에서 기존
`splash_screen_animated_icon`을 직접 재생합니다. 약 2.6초의 애니메이션이 끝나면 앱 화면으로
넘어가고, 완료 콜백이 오지 않아도 4초 후에는 진행합니다. 배경은 앱의 라이트·다크 테마를
따릅니다. Android 12 이상은 기존 시스템 스플래시를 사용합니다.

저장소 루트에서 빌드합니다.

```sh
source scripts/env.sh
./sample/google-ai-edge-gallery/Android/src/gradlew \
  -p sample/google-ai-edge-gallery/Android/src :app:assembleDebug :app:lintDebug
```

APK는 `src/app/build/outputs/apk/debug/app-debug.apk`입니다. ADB 장치 ID를 지정해
설치하고 실행합니다.

```sh
adb -s DEVICE_SERIAL install -r sample/google-ai-edge-gallery/Android/src/app/build/outputs/apk/debug/app-debug.apk
adb -s DEVICE_SERIAL shell am force-stop com.google.aiedge.gallery
adb -s DEVICE_SERIAL shell am start -n com.google.aiedge.gallery/com.google.ai.edge.gallery.MainActivity
```

## 검증 기록 — 2026-11-07

- Galaxy Tab SM-T725N, Android 11(API 30): 라이트·다크 모드에서 콜드 스타트 녹화로
  로고 애니메이션과 홈 진입 확인. 최종 APK를 태블릿에 재설치한 후 재검증했습니다.
- Pleos 에뮬레이터, Android 14(API 34): 기존 시스템 스플래시 경로에서 약관 안내 화면까지
  정상 진입을 확인했습니다.
- `assembleDebug` 성공. `NewApi`, `UseCompatLoadingForDrawables`만 선택한 lint도 통과했습니다.
- 전체 `lintDebug`는 기존 오류 31건으로 실패합니다. 이전 API 30 전체 검사 보고서와
  비교해 새 오류는 없으며, `NewApi` 오류는 0건입니다.
- 테마 전환 직후 앱을 즉시 재시작하는 검증 중 기존 모델 목록 초기화의 동시 실행 오류가
  한 번 발생했습니다. 테마 전환이 끝난 뒤의 콜드 스타트는 두 모드 모두 정상 동작했습니다.
