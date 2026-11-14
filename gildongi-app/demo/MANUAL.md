# 길동이앱 데모 테스트 매뉴얼

일산역 → 서울역 경로의 **출근·여행 추천** 비교 · 약 20분 소요

모든 명령: 저장소 루트(`pleos-workspace`)에서 실행

## 0. 준비물

- Pleos 에뮬레이터·Android SDK가 설치된 Mac ([설정 안내](../../docs/setup.md))
- 담당자에게 받은 debug APK 또는 빌드용 `gildongi-app/local.properties`
- 마이크

## 1. 에뮬레이터와 앱 준비

1. **터미널 1**에서 에뮬레이터 실행

   ```sh
   source scripts/env.sh
   ./scripts/start-emulator.sh
   ```

2. 홈 화면 표시 후 **터미널 2**에서 실행

   ```sh
   source scripts/env.sh
   ```

3. **APK 준비 — 한 가지 선택**

   - **받은 APK:** `gildongi-app/app/build/outputs/apk/debug/app-debug.apk`에 배치
   - **직접 빌드:** `gildongi-app/local.properties`에 전달받은 키 입력 후 실행

     ```sh
     ./gildongi-app/gradlew -p gildongi-app :app:assembleDebug
     ```

4. APK 설치

   ```sh
   adb -s emulator-5554 install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
   ```

5. **길동이앱** 실행 → 차량 정보·위치 권한 허용
6. **Extended Controls → Microphone**에서 호스트 마이크 입력 활성화

## 2. 주행 파일과 차량 연결

1. **⋯(Extended Controls) → Location → Routes** 열기
2. **IMPORT GPX/KML**에서 `gildongi-app/demo/ilsan-seoul-50min.gpx` 선택
3. 재생 속도 **1X** 설정 → **Play 전 대기**
4. **터미널 2**에서 출발 위치(일산역) 입력

   ```sh
   adb -s emulator-5554 emu geo fix 126.769984 37.682464
   ```

5. 브라우저의 `127.0.0.1:8088` Virtual Console 탭 종료
6. **터미널 3**에서 실행 → 테스트 종료까지 유지

   ```sh
   python3 gildongi-app/demo/follow.py
   ```

7. 준비 완료 문구 확인

   ```text
   [00:00] 출발 전 · 피드 확인 → P·0 (재생 대기: GPS가 움직이면 따라감)
   ```

차량 상태 확인: <http://127.0.0.1:8089/>

## 3. 출근 테스트

시작 전: 화면 왼쪽 위 **P·0** 확인

| 순서 | 할 일 | 확인할 것 |
|---|---|---|
| 1 | “**글레오, 길동이앱으로 서울역까지 출근중 안내해**” | ☐ 제목: “서울역까지 출근중”<br>☐ 서울역 경로·남은 거리·시간 표시<br>☐ 안내 음성 뒤 차량 제안 낭독 |
| 2 | “**글레오, 길동이앱으로 추천해줘**” | ☐ 서울역 근처 **주차장 또는 편의점** 카드<br>☐ 장소 이름 낭독·하단 자막 |
| 3 | Extended Controls에서 **Play** | ☐ 약 50초 뒤 **D**, 속도 상승<br>☐ “주행 중” 표시·추천 카드 숨김 |
| 4 | (선택) 8분 45초까지 재생 | ☐ 8:00: **P**, 정차 화면<br>☐ 8:45: **D·0**, 추천 숨김 |

## 4. 초기화

1. Extended Controls에서 **Stop** 선택
2. **터미널 2**에서 출발 위치 재입력

   ```sh
   adb -s emulator-5554 emu geo fix 126.769984 37.682464
   ```

3. **터미널 3**의 `[00:00] 출발 전 … → P·0` 확인

## 5. 여행 테스트

| 순서 | 할 일 | 확인할 것 |
|---|---|---|
| 1 | “**글레오, 길동이앱으로 서울역까지 여행중 안내해**” | ☐ 제목: “서울역까지 여행중”<br>☐ 서울역 안내 시작 |
| 2 | “**글레오, 길동이앱으로 추천해줘**” | ☐ 일산역 근처 **카페·음식점·관광지** 카드 |
| 3 | Extended Controls에서 **Play** | ☐ 약 50초 뒤 “주행 중” 표시·추천 카드 숨김 |

**비교:** 출근 → *목적지 근처 주차장* · 여행 → *현재 위치 근처 쉴 곳*

추천 장소: 실행마다 달라질 수 있음

선택 발화: “글레오, 길동이앱으로 **가족과** 서울역까지 여행중 안내해” → 오른쪽 위 **“함께 쉬어 가기”** 제안 확인

## 6. 끝내기

1. **터미널 3**에서 **Ctrl+C** 입력
2. **“차량값 복원 완료”** 확인

## 문제 해결

| 증상 | 조치 |
|---|---|
| 음성 반응 없음 | Microphone에서 호스트 마이크 활성화 → “글레오”로 호출 |
| 제목만 변경·안내 없음 | **P·0** 확인 → 발화 끝에 “**안내해**” 추가 |
| 지도만 이동·차량은 P·0·추천 없음 | GPX **Stop** → 터미널 3의 `follow.py` 실행 확인 → 출발 위치 재입력 → 정차 중 추천 요청 |
| “추천 설정 확인”·추천 실패 | 담당자에게 키 만료·최신 APK 확인 / 직접 빌드: `local.properties` 추천 키 확인 후 다시 빌드·설치 |
| 위치·차량 정보 권한 요청 | 앱 화면에서 허용 |
| “충전·주유 필요” 계속 표시 | 터미널 3의 `follow.py` 실행 확인 |
| “다른 Virtual Console 화면이 열려 있습니다” | 브라우저의 `127.0.0.1:8088` 탭 종료 후 재실행 |
| Play 후 계속 P·0 | GPX 선택·재생 상태 확인 / 출발 전 정차 약 50초 |
| 주행 중 갑자기 D·0 | Extended Controls에서 **Play** 재개 |

상세 안내: [README](README.md)
