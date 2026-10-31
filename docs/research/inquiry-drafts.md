# 문의 초안 (2026-10-31)

질문 12번과 14번에 따른 초안입니다. 보내는 일은 대표자(아빠)가 2026-11-02(월)까지 직접 합니다.

2026-10-31 수정: 온디바이스 모델을 넣지 않기로 해서 Pleos 문의의 RAM 항목을 뺐습니다. 음성 명령도 외부 AI API로 처리하게 되어 사무국 문의 1번에 그 내용을 넣었습니다.

## 1. 공모전 사무국

제목: 출품작의 외부 API 사용과 심사 환경 네트워크 문의

안녕하세요. 일반 부문 출품을 준비 중인 팀입니다. 아래 두 가지를 여쭙니다.

1. 앱이 핵심 판단(정차 위치 선택, 음성 명령 해석)을 외부 AI API(HTTPS)로 처리하고, 네트워크가 없으면 기기 안의 규칙과 터치 입력으로 대신 동작하도록 설계하려 합니다. 이렇게 외부 API를 쓰는 구성이 출품 규정에 어긋나지 않는지 궁금합니다. API 키는 앱에 넣지 않고 팀이 운영하는 중계 서버에만 둡니다.
2. 1차 심사(APK 실행)와 2차 PT 심사 환경에서 에뮬레이터나 시연 기기가 인터넷에 연결되는지 궁금합니다.

감사합니다.

## 2. Pleos 개발자 지원

제목: Pleos Connect Emulator v2.1.0의 내비 위치 갱신 문의

안녕하세요. Pleos Connect 앱을 개발 중입니다. 한 가지를 여쭙니다.

에뮬레이터 v2.1.0에서 `adb emu geo fix`로 위치를 넣으면 FusedLocation은 갱신되지만, 내장 내비 앱은 위치가 움직이지 않습니다. 로그를 보면 에뮬레이터 GNSS가 만든 NMEA 문장의 체크섬(`*47`)이 실제 값(`78`)과 달라서, 내비 앱의 `NmeaParser.validateChecksum`이 문장을 버립니다.

```
W/GpsLocationSource: Invalid NMEA message: $GPGGA,125405,3725.7999,N,12705.2799,E,1,6,,0.0,M,0.,M,,,*47
W/GpsLocationSource: java.lang.IllegalArgumentException: NMEA checksum mismatch: expected=47, actual=78
    at ai.umos.maps.android.navigation.app.data.manager.NmeaParser.validateChecksum(NmeaParser.kt:97)
```

이 때문에 NaviHelper의 남은 시간과 거리가 경로 시작 시점의 값에서 바뀌지 않습니다. 에뮬레이터에서 내비 모의 주행을 하는 공식 방법이 있는지, 또는 이 문제를 고칠 계획이 있는지 궁금합니다.

감사합니다.
