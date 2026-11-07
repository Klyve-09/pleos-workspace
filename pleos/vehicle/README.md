# Pleos 차량 데이터

`dev.klyves.pleos.vehicle`은 Vehicle SDK 2.3.2와 AAOS Car API의 읽기 전용 데이터 수집을 제공합니다. 앱의 추천·장면·화면 제한 정책은 포함하지 않습니다.

- `VehicleConnection`: Vehicle 초기화·해제의 단일 소유자. `api`로 필요한 타입 지정 SDK API를 호출합니다. 초기화 반환을 개별 기능의 준비 완료로 해석하지 않습니다.
- `VehicleMonitor`: 차속(m/s), 선택 기어, 주행 가능 거리(m), EV·연료 잔량(%), `CarUxRestrictions` 수신.
- `VehicleSignal`: 값과 `WAITING / AVAILABLE / UNAVAILABLE / PERMISSION_REQUIRED / UNSUPPORTED / ERROR` 상태를 분리합니다. 없는 값을 0으로 바꾸지 않습니다.

차속·기어·주행 가능 거리는 `CarPropertyManager`의 `PERF_VEHICLE_SPEED`, `GEAR_SELECTION`, `RANGE_REMAINING`을 사용합니다. 숨김·deprecated Pleos API는 사용하지 않습니다. EV·연료 잔량은 Capability의 읽기 지원 확인 후 SDK 조회·구독을 수행합니다.

## 사용

저장소의 소비 Gradle 프로젝트에서 이 디렉터리를 `:pleos:vehicle`로 포함합니다. Android compileSdk 35 이상, minSdk 28 이상이 필요합니다. API 28과 Automotive가 아닌 환경에서는 모니터가 지원 불가를 전달합니다.

```kotlin
val monitor = VehicleMonitor(applicationContext) { snapshot -> /* update app state */ }
monitor.start() // foreground, main thread
monitor.stop()  // background: invalidate callbacks, unregister listeners, disconnect
monitor.close() // destroy the owner, including its worker
```

`stop()` 후 `start()`로 재연결할 수 있습니다. `close()` 후에는 새 객체를 만듭니다. Binder 등록·해제는 직렬 작업 스레드에서 처리하며 결과는 메인 스레드로 전달합니다. 이전 세션의 콜백은 버립니다. 차속이 3초 넘게 갱신되지 않으면 사용 불가로 바꿉니다. 같은 값의 반복 이벤트는 내부 수신 시각만 갱신합니다.

소비 앱에서 사용하는 신호의 권한을 선언합니다.

- 차속: `android.car.permission.CAR_SPEED` (런타임 권한)
- 기어: `android.car.permission.CAR_POWERTRAIN`
- 주행 가능 거리: `android.car.permission.CAR_ENERGY` (런타임 권한)
- EV·연료 잔량: `pleos.car.permission.CAR_ENERGY`

`android.car`는 컴파일 시 `useLibrary`로 참조하고 매니페스트에는 선택 라이브러리로 선언합니다. 검증한 Pleos Connect v2.1.0은 Car API를 boot classpath로 제공하며 `android.car` 공유 라이브러리 이름을 필수로 선언하면 설치를 거부합니다. 소비 앱의 권한 요청 후에는 모니터를 재시작합니다.

길동이앱과 두 Vehicle 샘플이 같은 모듈을 사용합니다. 큰 샘플의 탐색용 리플렉션 코드는 공통 모듈로 가져오지 않습니다. 검증 절차는 [개발 환경 안내](../../docs/setup.md), 결정은 [ADR 0008](../../docs/adr/0008-vehicle-signals-and-speech-integration.md)을 봅니다.
