# Pleos 차량 데이터

`dev.klyves.pleos.vehicle` · `:pleos:vehicle`
**사용:** 길동이앱 · 두 Vehicle 샘플 (같은 모듈)
**제공:** Vehicle SDK 2.3.2 · AAOS Car API 읽기 전용 데이터 수집

## 책임

| 구성 | 책임 |
|---|---|
| `VehicleConnection` | Vehicle 초기화·해제의 단일 소유자. `api`로 필요한 타입 지정 SDK API 호출. 초기화 반환 ≠ 개별 기능의 준비 완료 |
| `VehicleMonitor` | 차속(m/s) · 선택 기어 · 주행 가능 거리(m) · EV·연료 잔량(%) · `CarUxRestrictions` 수신 |
| `VehicleSignal` | 값과 `WAITING / AVAILABLE / UNAVAILABLE / PERMISSION_REQUIRED / UNSUPPORTED / ERROR` 상태 분리. 없는 값을 0으로 바꾸지 않음 |

- 차속·기어·주행 가능 거리: `CarPropertyManager`의 `PERF_VEHICLE_SPEED` · `GEAR_SELECTION` · `RANGE_REMAINING`
- EV·연료 잔량: Capability의 읽기 지원 확인 후 SDK 조회·구독
- 숨김·deprecated Pleos API 사용 안 함

## 빌드·의존성

- 포함: 저장소의 소비 Gradle 프로젝트에서 이 디렉터리를 `:pleos:vehicle`로 포함
- 요구: compileSdk ≥ 35 · minSdk ≥ 28
- API 28과 Automotive가 아닌 환경: 모니터가 지원 불가 전달

**권한** (소비 앱이 사용하는 신호만 선언)

| 신호 | 권한 |
|---|---|
| 차속 | `android.car.permission.CAR_SPEED` (런타임 권한) |
| 기어 | `android.car.permission.CAR_POWERTRAIN` |
| 주행 가능 거리 | `android.car.permission.CAR_ENERGY` (런타임 권한) |
| EV·연료 잔량 | `pleos.car.permission.CAR_ENERGY` |

**`android.car` 라이브러리**
- 컴파일: `useLibrary`로 참조. 매니페스트: 선택 라이브러리로 선언
- 검증한 Pleos Connect v2.1.0: Car API를 boot classpath로 제공. `android.car` 공유 라이브러리 이름을 필수로 선언하면 설치 거부
- 소비 앱의 권한 요청 후 모니터 재시작

## 사용

```kotlin
val monitor = VehicleMonitor(applicationContext) { snapshot -> /* update app state */ }
monitor.start() // foreground, main thread
monitor.stop()  // background: invalidate callbacks, unregister listeners, disconnect
monitor.close() // destroy the owner, including its worker
```

- 재연결: `stop()` 후 `start()`. `close()` 후에는 새 객체 생성
- 스레드: Binder 등록·해제는 직렬 작업 스레드, 결과는 메인 스레드로 전달
- 이전 세션의 콜백 폐기
- 차속 갱신이 3초 넘게 없으면 사용 불가로 전환
- 같은 값의 반복 이벤트: 내부 수신 시각만 갱신

## 선택적 차량 행동 근거 수집

- 생성: `VehicleMonitor(context, collectAdvice = true, onObservation = ..., onState = ...)` → 기존 연결로 `VehicleSnapshot.advice` 함께 제공
- 조회 (공개 Capability/get): 주행 시간 · 워셔액 · 엔진오일 · 브레이크액 · 문/창문 열림 · 실제 와이퍼 작동 · 실내 온도
- 기본 생성자: 이 추가 수집 안 함
- 주기 10초 · 조회 상한 4초. SDK 수신 시각·사용 불가 상태 보존

**제한**
- 착석: 현재 SDK 2.3.2의 착석 Boolean 변환이 검증한 서비스의 Empty/Occupied 값과 불일치 → `occupiedSeatAreas`는 `UNSUPPORTED`
- 온도: 지원 영역 중 최댓값. 설정 온도와 구분
- 부분 영역 조회 실패 시 전체 영역 상태를 정상으로 추정 안 함
- 사용 안 함: Tire 현재 공기압·통합 Telltales 같은 비공개 API · 차량 쓰기 API

## 경계

- 미포함: 앱의 추천·장면·화면 제한 정책
- 미포함: App의 추천 규칙 · 차속 기반 시간 누적
- 큰 샘플의 탐색용 리플렉션 코드는 공통 모듈로 가져오지 않음

## 검증

- 검증 절차: [개발 환경 안내](../../../docs/setup.md)
- 결정: [ADR 0008](../../../docs/adr.md#adr-0008)
