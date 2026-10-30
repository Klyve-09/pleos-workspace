# AndroidX A2UI 기본 데모

공식 AndroidX A2UI Compose 렌더러와 Material 3 기본 카탈로그를 사용합니다. 서버나 API 키 없이 로컬에서 A2UI v0.9.1 메시지를 만들어 화면을 표시합니다. 버튼 이벤트를 받으면 데이터 모델의 값을 바꾸고 화면에 횟수를 표시합니다.

- `createSurface` → `updateDataModel` → `updateComponents` 순서로 화면을 구성합니다.
- 버튼의 `increment` 이벤트를 받아 `updateDataModel`로 텍스트를 갱신합니다.
- 렌더러는 `androidx.a2ui` 1.0.0-alpha01입니다. 샘플은 학습용이며 AI 서버를 포함하지 않습니다.

Android Studio에서 이 폴더를 열거나 `./gradlew :app:assembleDebug`를 실행하세요. Android SDK 37.1과 JDK 25 Gradle 데몬을 사용합니다(Gradle이 설정에 따라 내려받을 수 있음). 앱은 API 24 이상에서 실행됩니다.
