# 길동이앱 · Gildongi App

여행이나 출근처럼 지금 이동 상황에 맞는 내용을 추천하는 차량용 맞춤 추천 앱입니다. 현대자동차그룹 차량용 앱 개발 공모전 출품작으로, Pleos Connect에서 실행합니다.

최근 이동 확인과 Gleo 계속하기, Kakao 내장형 지도·길안내, 차량 정보를 지원합니다. 정차 중 음성이나 화면으로 추천을 요청하면 Gleo로 받은 문장에 맞춰 TourAPI의 관광명소·행사·숙박을 함께 조회합니다. 자동차 경로를 확인한 후보 중 Jev가 고른 장소의 정보와 이용 조건을 확인한 사진을 카드에 표시합니다.

## 실행 방법

저장소 전체를 체크아웃하고 Android Studio에서 `gildongi-app/`을 엽니다. 공통 모듈 `pleos/`도 빌드에 필요합니다. 앱 브랜드 벡터는 앱 리소스에 포함됩니다.

저장소 루트에서 에뮬레이터를 실행합니다. 부팅이 끝날 때까지 이 터미널을 유지합니다.

```sh
./scripts/start-emulator.sh
```

별도 터미널에서 빌드·설치·실행합니다.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start --user current -n dev.klyves.pleos.gildongi/.MainActivity
```

런처에서는 **길동이앱**을 선택합니다. 새 실행에서는 이전 이동을 확인하거나 새 이동 상황을 기다립니다. Gleo 호출 이름은 **길동이**이며 **길동이 앱으로 안양으로 출근중**처럼 이동 상황을 전달하거나 **길동이 앱으로 이전 안내 계속해**로 최근 이동 맥락을 이어갑니다. 활성 여정이 있고 정차 상태라면 **길동이 앱으로 추천해줘**라고 말하세요. 앱이 추천 카드를 열고 같은 장소 이름과 이유를 짧게 읽어 줍니다.

## 테스트 환경과 설정

| 항목 | 기준 |
|---|---|
| 실행 대상 | Pleos Connect v2.1.0, Android 14 / API 34, arm64-v8a, Cold boot |
| 빌드 | Gradle 9.8.0, AGP 9.4.1, Kotlin 2.4.20, Java·Kotlin 타깃 17 |
| Android SDK | minSdk 28, compileSdk 37.1, targetSdk 35, Build Tools 36.0.0 |
| UI | Jetpack Compose, Pleos 디자인 시스템, A2UI alpha02 / v0.9.1 |

터미널 환경은 `scripts/env.sh`로 설정합니다. Gradle launcher는 JDK 17, 저장소의 daemon 설정은 JDK 25를 사용합니다. 설치·장치 설정은 [개발 환경 안내](docs/setup.md)를 봅니다.

처음 실행할 때 **차량 정보 접근 허용**과 **위치 사용 허용**을 진행합니다. 지도·경로 요청에는 네트워크와 Kakao 네이티브 앱 키가 필요합니다. Git 제외 `gildongi-app/local.properties`에 `kakao.nativeAppKey=발급받은_네이티브_앱_키`를 설정하고 Kakao에 앱 패키지·서명 키 해시를 등록합니다. 기본 실행·차량 정보·TTS에는 Jev 설정이 필요하지 않습니다.

실제 추천을 시연하려면 debug 앱에 모델 설정을 전달합니다. 행사·숙박 조회와 TourAPI 장소 정보에는 `TOUR_API_KEY`를 함께 설정합니다. [정차 중 추천 시연](gildongi-app/README.md#정차-중-추천-시연)

차량 정보는 실제 SDK 수신값입니다. 확인된 P·0km/h·플랫폼 UX 제한 없음 상태에서 카드와 지도 조작을 제공하고 주행·신호 대기·상태 미확인 때는 지도·안내를 읽기 전용으로 표시합니다. 검증 범위와 한계는 [검증 기록](gildongi-app/docs/verification.md)에 있습니다.

소스는 입력(`input`)·화면(`ui`)·여정 상태(`context`)·추천(`agent`)·A2UI(`a2ui`)로 나뉩니다. 실제 폴더 구조와 Travel·Commute의 구현 범위는 [코드 구조 안내](gildongi-app/README.md#코드와-공통-모듈)에서 확인할 수 있습니다.

## APK

현재는 debug APK만 사용합니다. 경로는 `gildongi-app/app/build/outputs/apk/debug/app-debug.apk`이며 Git에는 포함하지 않습니다. release APK는 팀명·키스토어 확정 후 준비합니다.

빌드·진단·심사용 산출물 명령은 [프로젝트 안내](gildongi-app/README.md)를 봅니다.
