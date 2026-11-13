# 일산역 → 서울역 데모

하나의 **50분 주행 파일**을 여행 중·출근 중 맥락으로 각각 재생한다. 커피 휴식, 차량 정체를 가정한 D/0 구간, 추천을 표시할 P/0 구간을 포함한다. 상세 대본·기대 결과는 [시연 시나리오](SCENARIO.md)를 따른다.

녹화 모드는 매분 앞부분에 P·0 정차를 배치한다. 기본 설정에서는 영상 `00:05·01:05·02:05·03:05·04:05·05:05`에 장소 추천을 요청하며, 각 요청 뒤 최소 40초 동안 정차 상태를 유지한다. 실제 카드 성공·보류 결과는 [검증 기록](VERIFICATION.md)을 확인한다.

| 파일 | 용도 |
|---|---|
| [SCENARIO.md](SCENARIO.md) | 녹화 순서, 여행/출근 비교, 성공 조건 |
| [scenario.json](scenario.json) | 장면·이동 상황 문장·피드 구간·녹화 발췌 구간의 원본 |
| [ilsan-seoul-50min.gpx](ilsan-seoul-50min.gpx) | 위치·시각 3,001개, 1초 간격·3,000초 |
| [vehicle.csv](vehicle.csv) | GPX와 같은 시각의 기어·차속·잔량·주행 가능 거리·피드 구간 |
| [route.geojson](route.geojson) | OSRM/OSM 경로 형상·조회 출처·좌표 보정 정보 |
| [replay.py](replay.py) | GPS와 차량 입력 동시 재생, 맥락 전환, 정차 중 반복 추천 요청 |
| [generate.py](generate.py) | 저장된 경로·장면에서 GPX/CSV 재생성. 네트워크 불필요 |
| [test_replay.py](test_replay.py) | 매분 요청·정차 유지·D/0 제한·생성 데이터 일치 검사 |
| [VERIFICATION.md](VERIFICATION.md) | 실제 확인한 범위와 남은 녹화 전 확인 |

## 입력의 의미

- 경로는 일산역 주변 도로 → 고양대로 → 서오릉로 → 은평로 → 통일로 → 서울역 주변 도로다. 원본 OSRM 경로는 약 25.04km이며 1초 간격으로 보간한 GPS 변위 합은 약 25.00km다.
- **50분은 커피 휴식 5분·추천 정차·신호 대기/정체를 포함한 합성 시연 시간**이다. 실측 주행·현재 교통정보·Kakao ETA가 아니다. 앱의 남은 거리·시간은 실제 Kakao 안내에서 받는다.
- 커피 휴식·도착 전 P 구간은 경로 위에 설정한 정차 장면이다. 실제 카페·주차 장소를 확인한 좌표가 아니며, 이 파일을 실제 장소 후보로 앱에 넣지 않는다. 휴식 중 카페 후보는 앱에서 별도로 조회한다.
- 차량이 많다는 것은 대본의 설정이다. 앱은 차속·기어로 **주행 / D·0 신호 대기 / P·0 정차**를 구분한다. 차량 대수나 정체 원인을 감지하는 기능으로 설명하지 않는다.
- CSV/JSON은 이 폴더의 호스트 재생기 입력이다. Pleos Virtual Console에서 직접 가져오는 공식 차량 제어 파일 형식은 아니다. 재생기가 콘솔 HTTP API로 차량값을 주입한다.

## 준비

저장소 루트에서 실행한다. Python 3.9 이상과 Android SDK의 `adb`가 필요하다. 기존 `scripts/replay-gildongi-route.py`의 GPX·콘솔 공통 코드를 사용하므로 저장소 전체가 필요하다.

```sh
source scripts/env.sh
./scripts/start-emulator.sh
```

부팅 후 별도 터미널에서 앱을 빌드·설치한다. 권한·지도 키·추천 모델 키는 [설정 안내](../../docs/setup.md)와 [앱 안내](../README.md#정차-중-추천-시연)를 따른다. 키를 데모 파일에 적지 않는다.

```sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
python3 gildongi-app/demo/replay.py --inspect
```

Extended Controls의 다른 경로 재생·기존 주행 재생기를 중지한다. 일반 Virtual Console 탭은 닫고 재생기가 제공하는 <http://127.0.0.1:8089/>를 사용한다. 일반 콘솔의 물리 계산이 차속을 덮어쓸 수 있다. `--no-monitor`로 화면 제공만 끌 수도 있다.

이전 통신 시험 뒤 지도 인증 오류가 나면 에뮬레이터의 프록시 설정도 확인한다. 이번 검증에서는 종료된 `10.0.2.2` 호스트 포트가 `global_http_proxy_host/port`에 남아 Kakao 인증을 막고 있었다. 해당 시험용 프록시를 해제한 뒤 같은 키·APK로 안내를 시작했다. 상세 환경과 결과는 [검증 기록](VERIFICATION.md)에 남긴다.

## 녹화용: 같은 파일로 여행 / 출근 각각 약 6분

```sh
python3 gildongi-app/demo/replay.py --recording --context commute --request-feeds --feed-interval 60
```

실행 직후 일산역 위치와 P/0을 계속 갱신하며 **“서울역 근처로 출근 중”**을 앱에 전달한다. 앱에서 차량·위치 권한을 확인하고 **목적지 선택 → 서울역 → 안내 시작**을 누른다. 안내·ETA가 준비되면 터미널에서 Enter를 눌러 재생한다. 녹화는 이 준비가 끝난 뒤 시작한다.

출근 편이 끝나면 마지막 P/0에서 화면을 확인하고 Enter로 입력을 복원한다. 다음 명령으로 같은 파일을 여행 맥락에서 재생한다. **새 맥락은 이전 경로를 지우므로 서울역 안내를 다시 시작한 뒤 Enter를 누른다.**

```sh
python3 gildongi-app/demo/replay.py --recording --context travel --request-feeds --feed-interval 60
```

녹화 모드는 원본의 여섯 구간 `00:00–01:00`, `08:00–09:00`, `31:45–32:45`, `37:30–38:30`, `43:15–44:15`, `49:00–50:00`을 **각각 1X**로 재생한다. 매분 처음 45초 이상은 P·0이며, 나머지에는 D/0 또는 주행을 보여 준다(마지막 분은 60초 정차). 합계 6분이며 준비·마지막 화면 확인 시간은 별도다. 구간 사이 GPS는 건너뛴다. 영상에는 **“50분 여정 중 주요 장면 발췌 / 합성 정차 입력”**을 표시한다. 연속 50분 주행이나 관측 이동 시간 검증으로 사용하지 않는다.

`--request-feeds --feed-interval 60`은 실제 재생 시간 기준 최소 60초 간격을 유지하고, 정차 진입·발췌 전환 후 5초를 기다려 장소 추천 Intent를 보낸다. 녹화 모드는 **6회 요청 기회**이며 기본 간격도 60초다. 같은 장소 재선택·후보 없음·모델 보류가 가능하다. 매분 요청할 수 있다는 뜻이며 매분 새 장소가 성공한다는 보장은 아니다. `--feed-interval 30`이면 녹화 중 12회 요청하지만 카드 촬영 도중 결과가 교체될 수 있다. `--inspect`에서도 녹화 요청 시각·최대 공백을 확인한다.

호스트가 사용자 요청을 대신 반복하는 **데모 시험 옵션**이다. 장소 추천의 자동 기능이나 실제 Gleo 음성 인식 검증을 뜻하지 않는다. 상단 차량 행동 제안은 활성 여정의 P·0·UX 제한 없음에서 **자동 표시·갱신**된다. 차량 추천 확인·다시 추천 버튼은 없다. 차량 행동은 기기 규칙 기반이며, 장소 추천의 Jev 판단과 구분한다. 상단 표시만으로 장소를 조회하거나 발화하지 않는다.

## debug 빌드의 TTS 자막

debug APK에서는 앱 TTS가 재생되는 동안 Home 하단에 발화 문장 전체가 자막으로 표시된다. 별도 실행 옵션은 없다. **더보기 → 차량 정보 읽기**로 바로 확인하거나 시작 안내·추천 낭독을 사용한다. 녹화 파일에 음성이 수록되지 않아도 화면 자막을 함께 촬영할 수 있다.

자막은 실제 TTS의 `PLAYING` 상태에서 표시되고 완료·중지·오류·포커스 상실·앱 이탈 때 사라진다. 음성 서비스가 재생에 실패하면 자막도 표시하지 않는다. 단어별 강조나 음성 인식 결과가 아니라 앱이 실제로 읽는 문장이다. Gleo 자체 응답과 Kakao 길안내 음성은 별도 경로여서 포함하지 않는다.

diagnostics에도 적용하며 release에는 표시하지 않는다. 기존 주행·신호 대기 중 추천/발화 제한은 유지하고, 이미 허용된 TTS 문장만 녹화용 읽기 전용 자막으로 표시한다.

## 전체 50분 재생

```sh
python3 gildongi-app/demo/replay.py --context travel --request-feeds --feed-interval 30
python3 gildongi-app/demo/replay.py --context commute --request-feeds --feed-interval 30
```

두 명령은 순서대로 실행한다. GPS·차속·기어·잔량 파일은 같고 이동 상황 문장만 다르다. 전체 재생은 1X 고정이며 가속 옵션이 없다. 시간 압축으로 GPS·차량 신호·이동 시간의 의미를 바꾸지 않는다.

## 일부 장면·수동 Gleo 검증

커피 휴식 위치를 고정해 음성·사진·카드를 준비하려면 다음 명령을 사용한다. 매초 GPS를 갱신하고 P/0을 유지한다. Ctrl+C로 종료·복원한다.

```sh
python3 gildongi-app/demo/replay.py --prepare --start-seconds 1650
```

실제 Gleo만 테스트할 때는 `--context`·`--request-feeds`를 빼고 **“길동이 앱으로 가족과 서울역까지 당일치기 여행 중”** 또는 **“길동이 앱으로 서울역 근처로 출근 중”**이라고 말한다. 이후 정차 중 **“길동이 앱으로 추천해줘”**를 사용한다. 상황 문장만으로 목적지가 설정되지는 않는다.

Gleo 진입 장면과 매분 반복 요청을 함께 촬영하려면 위 녹화 명령을 실행하고 **Enter 대기 중 실제 Gleo 발화 → 서울역 목적지 선택·안내 시작 → Enter** 순서로 진행한다. `--context`가 먼저 넣은 맥락은 새 Gleo 발화로 교체된다. 다음 편은 재생기 종료 후 같은 명령의 `--context`만 바꾸어 처음부터 실행한다. Gleo 인식과 이후 재생기의 반복 Intent는 별개로 기록한다.

연속성·정체 분류만 짧게 확인하는 예:

```sh
python3 gildongi-app/demo/replay.py --start-seconds 470 --duration 90 --no-wait
```

`--no-wait`는 준비·종료 Enter 대기를 생략한다. 자동화할 때 사용하고 안내 준비는 별도로 끝낸다. 다른 에뮬레이터는 `--serial emulator-5556`, 다른 콘솔 포트는 `--console-port`·`--monitor-port`로 지정한다.

## 파일 변경과 종료

장면·피드 구간은 `scenario.json`, 형상은 `route.geojson`을 수정한 뒤 재생성한다. GPX와 CSV를 따로 손으로 수정하지 않는다.

```sh
python3 gildongi-app/demo/generate.py
python3 gildongi-app/demo/replay.py --inspect
python3 -m unittest discover -s gildongi-app/demo -p 'test_*.py'
```

정상 종료·Ctrl+C·SIGTERM 때 변경한 차량값·기존 GPS를 복원한다. 기존 GPS가 없으면 마지막 좌표가 남았다고 결과에 기록한다. 최초 기어가 미확인이면 P로 복원한다. `--context`를 사용한 실행은 기존 최근 이동을 보관했다가 복원하고 앱을 종료한다. 실행 중 확정한 목적지·안내를 자동 재개하지 않는다.

실행별 `logs/gildongi-demo/<시각>/`에 입력 전후 값, 관측 기록, 결과를 저장한다. `completed`는 입력 재생 완료이며 AI 추천 성공·도착 판정 통과를 뜻하지 않는다. 복원 오류가 있으면 종료 코드 1과 `restore_errors`를 확인한다.

## 출처와 계약

경로 형상: [OpenStreetMap 기여자 · ODbL 1.0](https://www.openstreetmap.org/copyright), [OSRM API](https://project-osrm.org/docs/v5.24.0/api/). 2026-11-13 조회 결과를 저장했으며 재생 중 외부 경로 서버를 호출하지 않는다. 서울역은 앱 프리셋 `37.5547, 126.9707`을 요청했고 OSRM은 주변 도로로 약 76m 보정했다. Kakao가 선택한 경로와 다를 수 있다.

GPS 주입의 속도는 [Android Emulator Console](https://developer.android.com/studio/run/emulator-console#geo)의 knots 단위를 사용한다. 차량 콘솔은 정수 km/h를 요구하므로 CSV 차속을 반올림한다(오차 최대 0.5km/h). GPS 주입 속도도 같은 값으로 맞춘다.

추천·제한·목적지 계약은 [용어집](../../GLOSSARY.md), [ADR 0007·0008·0012·0015·0016·0017·0022](../../docs/adr/README.md)를 따른다. 녹화 지원 UI는 위의 debug 전용 TTS 자막이다.
