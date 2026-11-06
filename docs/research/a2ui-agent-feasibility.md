# A2UI 렌더러와 에이전트 구성의 실현 가능성 사실 확인

2026-11-07 정리: 시험용 소스가 있던 `prototypes/`를 삭제했습니다. 이 문서의 probe 소스 경로·실행 명령은 당시 실험 기록이며 현재 실행 안내가 아닙니다. 측정 결과와 로그 참조는 근거로 남깁니다.

조사일: 2026-10-30. 대상은 `androidx.a2ui.compose` 1.0.0-alpha02(2026-10-21), A2UI 명세 v0.9.1, Pleos Connect Emulator v2.1.0, 공모전 사이트 https://appdevchallenge.auto-hmg.io/ 입니다.

이 문서는 사실만 모읍니다. 무엇을 쓸지는 정하지 않습니다.

각 항목의 첫 줄에 결론을 **됨 / 조건부 / 안 됨 / 불명** 중 하나로 적습니다.

이미 조사한 내용은 다시 적지 않고 해당 줄을 가리킵니다.
- Pleos LLM SDK 제공 종료: `docs/research/voice-location-gleo-emulator.md:159` (4절 "Gleo Interface의 구조". 이 파일은 다른 에이전트가 고치고 있어 줄번호가 바뀔 수 있음)
- Gleo Interface 구조: 같은 문서 4절
- DO를 선언하지 않은 앱은 주행 중 쓸 수 없음: `docs/research/pleos-sdk-gaps.md:140`

## 출처 표기

| 약어 | 가리키는 곳 |
|---|---|
| `DOC` | `https://document.pleos.ai/docs/pleos-only/` |
| `EMU` | `https://document.pleos.ai/docs/connect/guide/getting-started/application-development/` |
| `CON` | `https://appdevchallenge.auto-hmg.io/` |
| `GM` | Google Maven `https://dl.google.com/android/maven2/` |
| `AVD` | `~/.config/.android/avd/Pleos_Connect_v2_1.avd/config.ini` |
| `IMG` | `~/Android/Sdk/system-images/android-34/pleos_car_emulator/x86_64/` |
| `SAMPLE` | `samples/vehicle-sdk/` |

## 조사 방법과 한계

- 에뮬레이터와 adb는 쓰지 않았습니다. 파일, 웹 문서, Maven 아티팩트만 읽었습니다.
- A2UI 아티팩트 5개는 `GM`에서 받았습니다.
  - 대상: `compose-runtime`, `compose-ui`, `a2ui-engine`, `a2ui-model`, `material3-a2ui`, 모두 1.0.0-alpha02
  - 읽은 것: AAR 안의 `AndroidManifest.xml`과 `META-INF/com/android/build/gradle/aar-metadata.properties`, POM
- 시스템 이미지는 다음 순서로 확인했습니다.
  1. `IMG/system.img`의 GPT에서 `super` 파티션 머리 부분을 잘라 `lpdump`로 동적 파티션 위치를 읽었습니다.
  2. `system`, `system_ext`, `product` 파티션의 앱 폴더를 `debugfs ls`로 나열했습니다.
  3. 같은 이미지 전체에서 패키지 이름 문자열을 바이트 검색했습니다.
  - 이 방법은 줄번호가 없습니다.
- 공모전 사이트에서 읽은 것은 다음과 같습니다.
  - 가이드 페이지 9개: overview, schedule, submission, development, judging-awards, rules, help, FAQ, 약관
  - 공지 3건, 페이지가 불러오는 JS 묶음 11개, 접수양식 DOCX
  - 키워드(네트워크, 인터넷, 외부, API, LLM, AI, 비용, 키)로 검색했습니다.
- document.pleos.ai는 앱 심사·등록·설계 가이드 17쪽을 받아 `<article>` 본문만 읽었습니다.
- 웹 자료 일부는 하위 조사 에이전트가 모았습니다. 결정에 쓰일 사실은 원문을 다시 열어 확인했습니다. 다시 확인한 곳에는 "(재확인)"을 붙였습니다.

---

## 1. A2UI Compose 요구 사항과 Pleos 앱과의 공존

### 1-1. 라이브러리가 요구하는 것

**결론: 됨 (요구 사항 확인됨).** 런타임 최소 API는 24이고, 빌드에는 compileSdk 37.1, AGP 9.1.0 이상, Kotlin 2.2 계열이 필요합니다.

| 항목 | 값 | 근거 |
|---|---|---|
| minSdk | 5개 모두 `minSdkVersion="24"` | `GM`androidx/a2ui/…, androidx/compose/material3/material3-a2ui/1.0.0-alpha02 의 AAR 매니페스트 |
| 최소 compileSdk | `minCompileSdk=37`에 `minCompileMinorSdk=1`(`compose-runtime`, `compose-ui`, `material3-a2ui`). `a2ui-engine`과 `a2ui-model`은 `minCompileMinorSdk=0` | 같은 AAR의 `aar-metadata.properties` |
| 최소 AGP | `minAndroidGradlePluginVersion=9.1.0` (5개 모두) | 같은 파일 |
| Kotlin | POM의 `kotlin-stdlib` 2.2.20. 클래스의 `kotlin.Metadata`는 `mv=[2,2,0]`(`A2uiMessageProcessorKt.class`를 `javap`로 확인) | `GM`…/compose-ui-1.0.0-alpha02.pom |
| Compose | `androidx.compose.ui:ui`, `runtime`, `foundation`, `animation` **1.13.0-alpha03** | 같은 POM들 |
| material3 | `material3-a2ui`가 `androidx.compose.material3:material3`를 **`[1.5.0-alpha28]`** 로 고정 지정합니다(범위가 아닌 단일 버전). 앱의 material3 버전도 이 버전이 됩니다. | `GM`…/material3-a2ui-1.0.0-alpha02.pom |
| 기타 의존성 | `lifecycle-runtime` 2.10.0, `core`/`core-ktx` 1.19.0, `kotlinx-serialization-json` 1.7.3, `kotlinx-coroutines-core` 1.9.0 | 같은 POM들 |
| 릴리스 노트 문구 | "`compileSdk` for Compose libraries updated to 37.1. This will require transitively updating `compileSdk` for all apps and libraries using Compose." | https://developer.android.com/jetpack/androidx/releases/a2ui-compose |
| 지원 명세 | "version 0.9.1" | https://developer.android.com/develop/ui/compose/agentic |
| Compose BOM | 릴리스 노트와 개요 페이지에 BOM 버전 언급이 없습니다. 위 Compose 1.13.0-alpha03이 실제 하한입니다. | 위 두 페이지 |

### 1-2. "compileSdk 37.1"의 뜻

**결론: 됨 (뜻 확인됨).** 37.1은 Android 17(API 37)의 마이너 SDK 릴리스입니다. 빌드할 때만 필요하고, 앱이 설치되는 기기의 API 레벨과는 관계가 없습니다.

- Google SDK 저장소에 `platforms;android-37.1`("Android SDK Platform 37.1", api-level 37.1, extension-level 23)이 정식 채널(channel-0)로 올라와 있습니다. 37.0과 37.2도 있습니다(https://dl.google.com/android/repository/repository2-4.xml).
- AGP DSL로는 `compileSdk { version = release(37) { minorApiLevel = 1 } }`처럼 씁니다. 이 문법(`CompileSdkSpec`)은 AGP 8.13.0-alpha02에서 추가됐습니다(https://developer.android.com/reference/tools/gradle-api/com/android/build/api/dsl/CompileSdkSpec).
- compileSdk는 컴파일할 때 쓰는 API 범위입니다. 런타임에 설치 가능한 최소 API는 minSdk(24)가 정합니다. 따라서 API 34 이미지는 compileSdk 37.1 때문에 막히지 않습니다.
- **불명**: AGP가 37.1을 공식 지원하는지.
  - AGP 9.1.1 노트: "supports Android API level 37.0 and lower"(https://developer.android.com/build/releases/agp-9-1-0-release-notes)
  - AGP 9.4 노트: "The maximum API level that Android Gradle plugin 9.4 supports is API level 37"(https://developer.android.com/build/releases/gradle-plugin)
  - API 레벨별 최소 도구 표에는 37.0(AGP 9.1.1, Studio Panda 3 Patch 1)까지만 나옵니다(https://developer.android.com/build/releases/about-agp).
  - 37.1을 명시한 AGP 버전은 찾지 못했습니다. 실제로 빌드해 보지 않았습니다.

### 1-3. Pleos 에뮬레이터·샘플과 비교

**결론: 조건부.** 런타임 API는 맞습니다(이미지 API 34 ≥ minSdk 24, Pleos 요구 minSdk 28). 그러나 빌드 도구 전체를 올려야 합니다. 37.1과 AGP의 조합은 직접 빌드해 확인하지 않았습니다.

| 항목 | Pleos 쪽 현재 값 | A2UI가 요구하는 값 | 근거 |
|---|---|---|---|
| 에뮬레이터 API | 34 (Android 14), `ro.build.type=user` | minSdk 24 → 문제없음 | `IMG/build.prop:31,37,45`, `IMG/source.properties:4`, `AVD:129` |
| 이미지가 허용하는 최소 targetSdk | 28 | 해당 없음 | `IMG/build.prop:42` |
| Pleos 요구 minSdk | 28 이상 ("차량 사이버 보안 요건(사이닝 키 로테이션·리니지 지원)") | 24 이상이라 겹침 | `EMU`setup-connect-sdk-emulator |
| 샘플 AGP | 8.8.2 | 9.1.0 이상 | `SAMPLE/gradle/libs.versions.toml:2` |
| 샘플 Kotlin | 2.0.0 (`kotlin-android`, `kotlin-compose` 플러그인 적용) | A2UI 클래스 메타데이터는 `mv=[2,2,0]`입니다. "컴파일러 N은 메타데이터 N+1까지 읽는다"는 규칙(5-1절 LiteRT-LM 문서 인용의 "compiler version 2.2.0 can read versions up to 2.3.0")을 적용하면 컴파일러 2.1 이상이 필요합니다. 이 수치는 위 규칙으로 유도한 값이고 A2UI 문서에 적힌 값은 아닙니다. AGP 9.x는 KGP 2.2.10 이상을 런타임에 요구합니다. | `SAMPLE/gradle/libs.versions.toml:3`, `SAMPLE/build.gradle.kts:3-4` |
| 샘플 compileSdk / targetSdk / minSdk | 35 / 35 / 28 | compileSdk 37.1 | `SAMPLE/app/build.gradle.kts:7,14,18` |
| 샘플 Compose BOM | 2024.04.01 | Compose 1.13.0-alpha03, material3 1.5.0-alpha28 | `SAMPLE/gradle/libs.versions.toml:10` |
| Gradle | 8.10.2 (캐시에는 8.13도 있음) | AGP 9.1은 Gradle 9.3.1 이상 | `SAMPLE/gradle/wrapper/gradle-wrapper.properties:3`, AGP 9.1 노트 |
| Build Tools | 35.0.0 | AGP 9.1은 36.0.0 이상 | `docs/setup.md:41`, AGP 9.1 노트 |
| 설치된 SDK Platform | 34, 35 | 37.1 | `docs/setup.md:41` (`~/Android/Sdk/platforms`에도 android-34, android-35만 있음) |
| JDK | 17 | AGP 9.1은 JDK 17 | `docs/setup.md:40` |
| Android Studio | Rabbit 1, 2026.2.1 | Rabbit 1은 AGP 7.1–9.4와 호환 | `docs/setup.md:39`, https://developer.android.com/build/releases/about-agp |

**AGP 9의 Kotlin 변경 사항**
- AGP 9.0부터 기본으로 "built-in Kotlin"이 켜집니다. 그래서 `org.jetbrains.kotlin.android` 플러그인을 적용할 필요가 없습니다.
- 문서 원문은 "The `org.jetbrains.kotlin.android` plugin is not compatible with the new DSL"입니다. 끄려면 `android.builtInKotlin=false`를 씁니다.
- 출처: https://developer.android.com/build/releases/agp-9-0-0-release-notes
- 샘플은 이 플러그인을 적용하고 있습니다(`SAMPLE/build.gradle.kts:3`).

**Pleos SDK 쪽 제약**
- gradle 캐시의 Pleos AAR 11개(Vehicle 2.3.2, NaviHelper 3.0.5, TTS/STT 3.3.1, FusedLocation 1.1.3 등)는 모두 같은 값입니다.
  - `minSdkVersion="23"`, `minCompileSdk=1`, `minAndroidGradlePluginVersion=1.0.0`
  - 즉 compileSdk나 AGP 상한·하한을 걸지 않습니다.
  - 위치: `~/.gradle/caches/modules-2/files-2.1/ai.pleos.playground/`
- Vehicle 2.3.2 POM은 `kotlin-stdlib`과 `kotlin-reflect` 1.9.25, `core-ktx` 1.8.0에 의존합니다. A2UI와 같이 넣으면 Gradle 의존성 해석에서 stdlib은 2.2.20 이상으로 올라갑니다. `kotlin-reflect` 1.9.25가 함께 올라가는지와 그로 인한 문제는 빌드해 보지 않아 **불명**입니다.

**공모전 요구 환경**
- "Android API 28 이상, Gradle 8.0 이상, Java 또는 Kotlin"(`CON`guide/development, `CON`faq)
- 상한은 적혀 있지 않습니다.

---

## 2. 에이전트 쪽 구성

### 2-1. A2UI v0.9.1 명세가 정한 구조

**결론: 됨.** 명세는 전송 계층을 정하지 않습니다. 메시지 형식과 전송 계층이 지켜야 할 조건만 정합니다.

출처는 모두 https://a2ui.org/specification/v0.9.1-a2ui/ 입니다.

**서버→클라이언트 메시지**
- 네 종류가 있습니다: `createSurface`, `updateComponents`, `updateDataModel`, `deleteSurface`. 메시지 하나에 이 중 하나만 들어갑니다.
- 메시지마다 `"version": "v0.9.1"`이 붙습니다. `createSurface`에는 `surfaceId`, `catalogId`, 그리고 선택 항목 `sendDataModel`이 있습니다.

**전송 계층**
- 원문: "transport-agnostic … does not mandate a specific transport layer"
- 조건: 순서 보장, 메시지 경계(JSONL 줄바꿈, WebSocket 프레임, SSE 이벤트 등), 메타데이터
- 명세가 이름을 든 바인딩: A2A, AG-UI, MCP, SSE+JSON-RPC, WebSocket, REST

**클라이언트→에이전트 메시지**
- `action`: `name`, `surfaceId`, `sourceComponentId`, `timestamp`, `context`
- `error`: 예를 들어 `VALIDATION_FAILED`

**카탈로그 협상**
- 원문: "exchanged via Transport metadata or initialization payloads … rather than as first-class A2UI messages"
- 클라이언트는 `a2uiClientCapabilities.supportedCatalogIds`를 보냅니다.

**LLM에게 JSON을 만들게 하는 방법**
- v0.9는 "prompt-first"이고, 단점으로 "the LLM is not strictly constrained by the schema"라고 적혀 있습니다.
- 권장 흐름은 "prompt-generate-validate loop"입니다. 프롬프트에 스키마, 카탈로그, 예시를 넣고, 결과를 검증하고, 실패하면 오류를 되돌려 고치게 합니다.

### 2-2. 공식 에이전트 예시와 샘플 저장소

**결론: 됨.** 공식 예시는 서버 쪽 Python ADK와 Node.js 에이전트입니다. 모델은 Gemini이고, A2A 서버로 띄웁니다.

**저장소**
- 공식 저장소는 `a2ui-project/a2ui`입니다(옛 `google/A2UI`에서 옮겨짐). https://github.com/a2ui-project/a2ui
- `samples/agent/`에는 `adk`와 `node`가 있습니다. `samples/client/`에는 angular, flutter, lit, react가 있습니다.

**Python ADK 샘플 `restaurant_finder`**
- README 원문: "uses the Agent Development Kit (ADK) along with the A2A protocol … hosted as an A2A server"
- `localhost:10002`에서 agent card와 JSON-RPC를 제공합니다.
- 모델은 기본값 `gemini-3.6-flash`이고, 키는 `GEMINI_API_KEY`입니다.
- https://github.com/a2ui-project/a2ui/tree/main/samples/agent/adk/restaurant_finder

**Node 샘플**
- 의존성: `@a2a-js/sdk`, `@google/genai`
- 출력 형식은 `direct_json`과 Express DSL 중 고릅니다. `STUB_LLM=true`로 키 없이 돌릴 수 있습니다.
- https://github.com/a2ui-project/a2ui/tree/main/samples/agent/node/restaurant_finder

**ADK 공식 문서**
- 원문: "Supported in ADK Python"
- `A2uiSchemaManager.generate_system_prompt(...)`로 프롬프트를 만들고 `validator.validate`로 검증합니다.
- https://adk.dev/integrations/a2ui/

**Kotlin**
- 저장소에 `kotlin/agent_sdk_legacy`가 있습니다. JVM 21용이고 README가 없습니다.
- 의존성: `google-adk` 1.5.0, `google-genai` 1.43.0, `a2a-java-sdk-client`

**Genkit과 Firebase AI Logic**
- 로드맵에서 Genkit은 "Proposed"입니다(https://github.com/a2ui-project/a2ui/blob/main/docs/public/roadmap.md).
- 저장소에서 Firebase AI Logic 예시는 찾지 못했습니다.

**Android 공식 샘플 Jetpacker**
- 블로그: https://android-developers.googleblog.com/2026/09/android-agentic-workflows.html
- 코드: https://github.com/android/ai-samples/tree/main/jetpacker
- 구성은 클라우드 ADK 서버와 SSE입니다.
- 서버 `flight.py`는 A2UI 메시지(`"version": "v0.9"`)를 Python 코드로 직접 조립합니다. Gemini(`gemini-2.5-flash`, `response_schema`)는 데이터 JSON만 만듭니다.
- 앱은 OkHttp로 `/run_sse`를 읽어 `processInput`에 넣습니다.
- 앱 `libs.versions.toml`에는 `a2ui = "1.0.0-SNAPSHOT"`과 함께 `firebase-ai`, `mlkit-genai-prompt` 의존성이 있습니다. 그러나 이 둘을 A2UI 생성에 쓰는 코드 경로는 찾지 못했습니다(하위 조사).

**명세·구현 사이의 차이 (사실로만 적음)**
- MIME 타입
  - Node README: `application/a2ui+json`
  - ADK 문서: `application/json+a2ui`
- 카탈로그 ID
  - 명세 예시: `…/v0_9_1/catalogs/basic/catalog.json`
  - Compose alpha01: "Updated `A2uiBasicCatalogV1.CatalogId` from `.../v0_9_1/...` to `.../v0_9/...`"(https://developer.android.com/jetpack/androidx/releases/a2ui-compose)

### 2-3. 앱 안에서 Gemini API를 직접 불러 A2UI JSON을 받는 공식 예시

**결론: 안 됨 (공식 예시 없음).**

찾아본 범위는 다음과 같습니다.
- developer.android.com agentic 문서 6쪽(overview, manage-catalogs, render-surfaces, implement-components, testing, api-naming)
- androidx 릴리스 노트 2쪽
- androidx 소스의 A2UI 샘플
- `android/ai-samples`
- `google/adk-kotlin`
- a2ui 저장소

찾은 것은 다음과 같습니다.
- agentic 문서 본문에 Gemini, Firebase, Nano, A2A, WebSocket 언급이 없습니다.
- androidx 샘플 `A2uiSurfaceSamples.kt`는 "Simulate payloads received from an agent"라는 주석과 함께 메시지를 코드에 직접 넣습니다. LLM 호출이 없습니다(https://github.com/androidx/androidx/blob/androidx-main/compose/material3/material3-a2ui/samples/src/main/kotlin/androidx/compose/material3/a2ui/samples/A2uiSurfaceSamples.kt).
- ADK for Android(`google/adk-kotlin`)
  - Firebase AI(`gemini-flash-latest`)를 쓰는 채팅 에이전트 예시가 있습니다. A2UI 코드는 0건입니다(https://github.com/google/adk-kotlin/tree/main/examples).
  - developer.android.com/ai/adk 페이지는 A2UI를 안내하는 링크만 겁니다(https://developer.android.com/ai/adk).
- 가장 가까운 공식 예시는 Flutter입니다.
  - GenUI 코드랩: "Flutter, Firebase AI Logic, and the new genui package"(https://codelabs.developers.google.com/codelabs/genui-intro)
  - a2ui README는 GenUI가 "uses A2UI under the hood"라고 씁니다.

### 2-4. 렌더러가 메시지를 받는 방법

**결론: 됨 (단, 전송은 앱이 직접 만듦).** (재확인)

- render-surfaces 문서의 ViewModel 예시(https://developer.android.com/develop/ui/compose/agentic/render-surfaces)
  - 객체: `A2uiMessageParser()`, `A2uiMessageProcessor(catalogs = …)`
  - 처리 루프: `processor.collectMessages()`
  - 메시지 입력: `processor.processInput(parser, json)`
  - 화면 목록: `processor.activeSurfaces`
  - 에이전트로 보낼 이벤트: `processor.outboundEvents`
  - 화면 그리기: `A2uiSurface(surfaceModel = …)`
  - 입력 함수 주석은 "Called by your app's networking layer or business logic whenever a new A2UI protocol message arrives from the AI agent"입니다.
- manage-catalogs 문서 원문: "The A2UI libraries intentionally don't bundle external media and networking dependencies"(https://developer.android.com/develop/ui/compose/agentic/manage-catalogs)
- 이벤트를 JSON으로 바꾸는 공개 직렬화기는 API 파일에서 보이지 않습니다. `toPayloadMap()`은 capabilities와 data model에만 있습니다(https://github.com/androidx/androidx/blob/androidx-main/a2ui/a2ui-model/api/current.txt). Jetpacker는 이벤트를 `org.json`으로 직접 직렬화합니다.
- engine 쪽에 `A2uiInlineCatalog.toJsonSchemaString()`이 있어, 앱의 카탈로그를 JSON schema 문자열로 내보낼 수 있습니다(`a2ui-engine/api/current.txt`).

### 2-5. 온디바이스 Gemini Nano(AICore)

**결론: 안 됨 (이 에뮬레이터 이미지 기준).** AICore와 Google Play 서비스가 이미지에 없습니다. 공식 문서의 지원 기기 목록에도 차량 기기가 없습니다.

**이미지 정적 확인 (`IMG/system.img`)**
- `system`, `system_ext`, `product` 파티션의 `app`과 `priv-app` 폴더에 다음 폴더가 없습니다: AICore, GmsCore/PrebuiltGmsCore, Phonesky/Vending
- 이미지 전체 바이트 검색 결과
  - `com.google.android.aicore`와 `AICore`: 0건
  - `com.google.android.gms`: 319건, `PrebuiltGmsCore`: 2건. 이 문자열은 있지만 해당 앱 폴더는 없습니다. 프레임워크 안의 참조 문자열로 보입니다(추정).
- AVD 설정은 `PlayStore.enabled=no`, `tag.id=android-automotive`입니다(`AVD:1,127`).

**공식 문서**
- ML Kit GenAI Prompt API 지원 기기는 nano-v2~v4 휴대폰과 태블릿(Pixel 9~11, Galaxy S26·Z Fold7/8 등)입니다. 차량 기기는 없습니다(https://developers.google.com/ml-kit/genai).
- Prompt API 제약(https://developers.google.com/ml-kit/genai/prompt/android/get-started)
  - 입력은 "under 4000 tokens"
  - "not supported on devices with an unlocked bootloader"
  - 앱이 포그라운드일 때만 동작
- AICore가 에뮬레이터나 AAOS에서 동작한다는 공식 문서는 찾지 못했습니다. 공식 포럼 질문이 하나 있지만 답이 없습니다(https://discuss.ai.google.dev/t/is-there-any-official-emulator-simulator-workflow-for-gemini-nano-aicore-prompt-api-testing-on-android/147148).
- Gemini Nano로 A2UI를 만드는 공식 예시도 찾지 못했습니다.
- 대안 경로
  - Firebase AI Logic Hybrid API: 기기가 지원하지 않으면 클라우드로 넘어가는 모드(`PREFER_ON_DEVICE` 등)가 있습니다(https://developer.android.com/ai/gemini-nano).
  - ADK for Android: ML Kit `GenerativeModel`을 에이전트 모델로 감싸는 `GenaiPrompt`가 있습니다(https://developer.android.com/ai/adk).

---

## 3. 공모전 규칙

### 3-1. 외부 네트워크·외부 API(LLM API 포함) 사용 허용 여부

**결론: 불명.** 공모전 사이트에는 외부 네트워크나 LLM API를 허용하는 조항도, 금지하는 조항도 없습니다. Pleos 심사·보안 가이드는 외부 서버와 통신하는 앱을 전제로 한 규칙을 둡니다.

**공모전 사이트 (`CON`)**
- 위 "조사 방법"의 페이지 전부를 키워드로 검색했습니다. 네트워크·인터넷·LLM·외부 API를 다룬 문구가 0건입니다.
- 관련 조항은 둘뿐입니다.
  - 약관(`CON`terms): "출품작에 포함된 소스코드, 라이브러리, 데이터 … 적법하게 사용할 권한을 보유하여야 합니다", "오픈소스 구성 요소를 사용한 경우 지원자는 해당 라이선스를 준수하고 출처를 밝혀야 합니다"
  - FAQ: 쓸 수 있는 SDK로 "Vehicle SDK, NaviHelper SDK, TextToSpeech SDK, SpeechToText SDK, FusedLocation SDK"를 나열합니다. 이 밖의 API를 금지한다는 말은 없습니다(`CON`faq).

**Pleos 가이드 (`DOC`)**
- 앱 제출 가이드: "외부 서버와 연결이 필요한 앱인 경우 심사 중 바로 서비스 연결이 가능하도록 앱 제출 전 앱 운영에 필요한 구성 요소들을 미리 활성화해주시기 바랍니다."(`DOC`distribute/app-submission-guide)
- 앱 보안 가이드(`DOC`app-registration-guide/app-security-guide)
  - "외부 통신에는 HTTPS 등 암호화가 적용된 안전한 프로토콜을 사용해야 합니다"
  - "최소 TLS 1.2 이상"
  - "신뢰할 수 있는 서버와의 통신"
  - "서버로부터 전달받은 명령을 실행하는 기능이 있는 경우에는 명령의 출처, 유효성 및 무결성을 확인해야 합니다"
- 하드웨어 접근 정책: "주행 중 셀룰러 또는 Wi-Fi 연결이 끊기거나 대역폭이 급격히 낮아지는 상황에 대비해야 합니다." 캐싱, 재시도·타임아웃, 오프라인 안내 UI를 권장합니다(`DOC`vehicle-app-planning-guide/platform-api-architecture).
- 콘텐츠 안전: "사용자 제작 콘텐츠 또는 AI 생성 콘텐츠를 사용하는 앱은 위험하거나, 부적절한 콘텐츠 … 를 제작, 생성, 업로드, 공유해서는 안 됩니다."(`DOC`distribute/app-review-guide/review-content-safety)
- Android `INTERNET` 권한을 따로 승인받아야 한다는 문구는 없습니다. 승인 대상으로 명시된 것은 Vehicle SDK 퍼미션입니다(`DOC`distribute/app-review-guide/review-functionality-performance-stability).
  - 일반 규칙은 "접근권한을 서비스에 필요한 범위 내로 최소화해야 합니다"입니다(`DOC`…/review-user-privacy-security).

### 3-2. 심사 환경에서 네트워크가 되는가

**결론: 불명.**

- 1차는 서류 심사입니다. 2차는 2026.12.03–12.04 오프라인 PT입니다. 2차에서는 "실제 동작 가능한 앱 시연(에뮬레이터 구동 화면 또는 기기 시연)을 필수적으로 진행"합니다(`CON`notice/c0a1a000-2026-4923-8000-000000000006).
- 최종 10팀은 "전시 구동용 최종 APK"를 제출하고, 2027.02 행사에서 시연합니다(`CON`guide/rules).
- 발표장이나 전시장의 네트워크, 시연 장비(팀 노트북인지 주최 측 기기인지)에 대한 안내는 없습니다. "2차 PT 심사 기준"은 "추후 안내 예정"입니다(`CON`guide/judging-awards).

### 3-3. 비용·API 키 관리 규정

**결론: 불명 (공모전 규정 없음).** Pleos 보안 가이드에 키 관리 원칙만 있습니다.

- 공모전 사이트에는 비용 부담이나 API 키를 다룬 문구가 없습니다.
- 앱 보안 가이드(`DOC`app-registration-guide/app-security-guide)
  - "인증 토큰, 비밀 키 등 보안상 비밀로 관리해야 하는 정보가 소스코드, 리소스 또는 설정 파일에 하드코딩되지 않도록 해야 합니다"
  - "암호화 키는 Android Keystore 등 안전한 키 저장 및 관리 기능을 이용하여 보호"
  - "인증 토큰은 Authorization 헤더 등 URL에 노출되지 않는 적절한 방식으로 전달"
- 제출 방식도 관련이 있습니다.
  - GitHub 저장소(소스와 APK)로 제출하고, 비공개 저장소도 허용합니다(`CON`guide/submission).
  - 접수양식: "공유 링크와 첨부자료에도 개인정보·계정정보·개발자 실명이 노출되지 않도록 확인하세요"(`CON`downloads/contest-application-consent.docx)

### 3-4. 기술 활용성 기준이 Pleos SDK 사용을 요구하는가

**결론: 됨 (평가 항목이 Pleos SDK·API 활용을 봅니다).** 다만 쓰지 않으면 실격이라는 문구는 없습니다.

- 필수 평가 4항목 중 하나입니다. 원문: "기술 활용성: Pleos Playground에서 제공하는 SDK·API를 앱의 핵심 기능과 사용 경험에 적절히 활용했는가". 세부 배점은 공개하지 않습니다(`CON`guide/judging-awards).
- 다른 항목인 차량특화성은 "주행·정차 맥락 및 차량 기능과 유기적으로 결합되었는가"를 봅니다(같은 페이지).
- 접수양식 5번은 "Pleos Connect 환경에서 앱을 어떻게 구현할지 주요 개발 범위와 SDK/API 사용계획"을 쓰게 합니다(`CON`downloads/contest-application-consent.docx).
- A2UI나 외부 LLM 사용을 따로 평가한다는 문구는 없습니다.

### 3-5. 크기·성능 관련 수치 (5절과 같이 볼 값)

| 항목 | 값 | 근거 |
|---|---|---|
| APK 크기 (Pleos App Market) | "사용자가 다운로드할 압축된 최대 파일 크기는 600MB보다 작아야 합니다", 업로드 "최대 600 MB" | `DOC`distribute/app-review-guide/review-app-registration-info, `DOC`distribute/app-submission-guide |
| APK 크기 (공모전) | 공모전 자체 상한은 없습니다. "APK 파일이 GitHub 업로드 용량을 초과하는 경우, GitHub Releases에 등록한 후 해당 Release 페이지 주소를 제출" | `CON`guide/submission |
| GitHub 한도 | "GitHub blocks files larger than 100 MiB". Release 파일은 "each individual file must be smaller than the maximum file size limit for Git LFS on your plan" | https://docs.github.com/en/repositories/working-with-files/managing-large-files/about-large-files-on-github |
| RAM | "RAM 사용량은 400 MB 이하로 유지합니다." | `DOC`vehicle-app-planning-guide/performance-resource-mgmt |
| CPU | 내비가 아닌 앱은 주행 중 "5% 미만", 정차 중에는 모든 앱 "25% 이하" | 같은 페이지 |
| 응답 시간 | 터치 반응 0.25초 이하. 버튼 반응 2초 이내이고, 넘으면 동작 중임을 UI로 알려야 합니다. 실행과 콘텐츠 로드는 10초 이내. | `DOC`…/review-functionality-performance-stability |

---

## 4. Pleos 에뮬레이터에서 앱이 인터넷에 나갈 수 있는가

**결론: 조건부 (간접 근거만 있음).** Pleos 문서에는 에뮬레이터 네트워크에 대한 서술이 없습니다. 일반 Android 에뮬레이터 문서, AVD 설정, 이미지 구성, 다른 에이전트의 로그가 간접 근거입니다.

- [문서] Pleos 에뮬레이터 설치·설정 문서에는 네트워크나 Wi-Fi 항목이 없습니다. 다루는 것은 GPU 사양, 언어, 마이크, Cold boot, Bluetooth 동글 미지원입니다(`EMU`configure-pleos-connect-emulator, `EMU`setup-connect-sdk-emulator).
- [문서] Android 에뮬레이터 일반 문서(https://developer.android.com/studio/run/emulator-networking)
  - "Ethernet, API 15+: Internet and host access"
  - "Wi-Fi, API 25+: Simulated Wi-Fi access point (AndroidWifi)"
- [설정] AVD는 `runtime.network.speed=full`, `runtime.network.latency=none`입니다(`AVD:122-123`). 이미지 기능 목록에 `VirtioWifi = on`, `Mac80211hwsimUserspaceManaged = on`이 있습니다(`IMG/advancedFeatures.ini:9,21`).
- [정적] 이미지에 네트워크 관련 앱이 있습니다.
  - `system_ext/app`: `WifiService`
  - `system_ext/priv-app`: `CrpAvdWifiProvisioner`, `OemNetworkManager`
  - `system/priv-app`: `NetworkStack`
  - `product/app`: `PleosWebview`
- [실측 로그, 다른 에이전트] `logs/voice-probe-stt-mic-hostaudio-20261031.txt:174`
  - 2026-10-30 21:58:06 실행에서 ConnectivityService가 기본 네트워크를 바꾼 기록이 있습니다. 그 네트워크의 능력값은 `Capabilities: NOT_METERED&INTERNET&NOT_RESTRICTED&TRUSTED&NOT_VPN&VALIDATED`입니다.
  - 이 파일은 다른 에이전트가 쓰고 있어 줄번호가 바뀔 수 있습니다.
  - 주의: `VALIDATED`는 보통 Android의 인터넷 검사(probe)를 통과했다는 뜻입니다. 그러나 이미지 설정에서 검사를 끄면 실제로 확인하지 않고도 붙을 수 있습니다. 그래서 실제로 외부 서버에 닿는다는 증거로는 부족합니다.
  - 같은 로그에 DNS 서버 `10.0.2.3`(에뮬레이터 기본 가상 DNS)이 나옵니다(같은 파일 1276행 부근).
- [정적·참고] Gleo 앱은 부팅 시 서버 주소를 `connect-gw-coral.umos.ai`로 설정합니다(`logs/voice-location-gleo-20261030.txt:48`). 이 연결이 실제로 성공했는지는 확인하지 않았습니다.
- 확인하려면 앱에서 HTTPS 요청을 보내 보거나 `adb shell ping`으로 실측해야 합니다. 이번 조사 범위(에뮬레이터·adb 금지) 밖입니다.

---

## 5. 온디바이스 에이전트 가능성

### 5-1. LiteRT-LM을 앱에 라이브러리로 넣는 방법

**결론: 조건부.** 라이브러리는 있고, x86_64 바이너리와 minSdk 24도 맞습니다. 다만 0.17 이후 버전은 Kotlin 2.3 이상을 요구합니다.

| 항목 | 값 | 근거 |
|---|---|---|
| Maven 좌표 | `com.google.ai.edge.litertlm:litertlm-android` | (재확인) Gallery `Android/src/gradle/libs.versions.toml:81` (https://github.com/google-ai-edge/gallery/blob/af9bfd5f282527d7557905c40994269bc2c0de6e/Android/src/gradle/libs.versions.toml#L81) |
| 버전 | Gallery는 0.18.1(같은 파일 23행). Google Maven 메타데이터에는 0.19.0까지 있습니다. | (재확인) `GM`com/google/ai/edge/litertlm/litertlm-android/maven-metadata.xml |
| 라이선스 | Apache-2.0 | https://github.com/google-ai-edge/LiteRT-LM |
| minSdk | AAR 0.18.1 매니페스트 `minSdkVersion="24"` | (재확인) `GM`…/litertlm-android/0.18.1/litertlm-android-0.18.1.aar |
| ABI | `jni/arm64-v8a/liblitertlm_jni.so`(약 22MB), `jni/x86_64/liblitertlm_jni.so`(약 26MB). AAR 전체 약 20MB | (재확인) 같은 AAR 목록 |
| Kotlin 요구 | "`litertlm-android` 0.17.0, 0.17.1, 0.18.0 and 0.18.1 carry Kotlin metadata 2.4.0 … needs Kotlin 2.3 or newer … 0.16.1 carries metadata 2.3.0 and builds with Kotlin 2.2 or newer." | (재확인) https://github.com/google-ai-edge/LiteRT-LM/blob/90f1f148a84946dd043890b99639c8c430dfecca/docs/api/kotlin/getting_started.md#L72-L78 |
| 백엔드 | `Backend.CPU()`, `Backend.GPU()`, `Backend.NPU(…)`. GPU는 매니페스트에 `libOpenCL.so` 등을 `uses-native-library`로 선언해야 합니다. | https://developers.google.com/edge/litert-lm/android |
| 도구 호출 | `@Tool`/`@ToolParam`, `ToolSet`, `OpenApiTool` | 같은 페이지 |
| 구조화 출력 | `ResponseFormat.json(schema)`, `regex(pattern)`. `ConversationConfig.enableResponseFormat`으로 켭니다(LLGuidance). x86_64 지원은 PR #1588(2026-03 병합)에서 추가됐습니다. | https://github.com/google-ai-edge/LiteRT-LM/blob/90f1f148a84946dd043890b99639c8c430dfecca/kotlin/java/com/google/ai/edge/litertlm/ResponseFormat.kt, https://github.com/google-ai-edge/LiteRT-LM/pull/1588 |
| 도구와 구조화 출력의 동시 사용 | 안 됩니다. 자동 도구 호출이 켜져 있고 도구가 1개 이상이면, 도구 응답 턴이 아닌 메시지에서 `ResponseFormat`을 `null`로 돌립니다. C++ 문서도 "You can only choose *one* of these options"라고 씁니다. | (재확인) https://github.com/google-ai-edge/LiteRT-LM/blob/v0.18.1/kotlin/java/com/google/ai/edge/litertlm/Conversation.kt#L81-L91 |
| MediaPipe LLM Inference | "in maintenance-only mode", "We recommend migrating your Android projects to LiteRT-LM" | https://developers.google.com/edge/mediapipe/solutions/genai/llm_inference/android |

**같은 앱 안에서의 Kotlin 버전 하한 (나란히 적음)**
- 샘플: Kotlin 2.0.0(`SAMPLE/gradle/libs.versions.toml:3`)
- A2UI 1.0.0-alpha02: 메타데이터 `mv=[2,2,0]` → 컴파일러 2.1 이상(N+1 규칙으로 유도한 값)
- AGP 9.x: KGP 2.2.10 이상
- LiteRT-LM 0.18.1: Kotlin 2.3 이상 / 0.16.1: Kotlin 2.2 이상
- **불명**: AGP 9의 built-in Kotlin에서 KGP를 2.2.10보다 높여(예: 2.3) LiteRT-LM 0.18.1과 함께 쓸 수 있는지. 찾은 문서는 하한만 다룹니다("if you use a KGP version lower than 2.2.10, Gradle will automatically upgrade your KGP version to 2.2.10", https://developer.android.com/build/releases/agp-9-0-0-release-notes). 이 질문 없이 AGP 9.1 기본값(KGP 2.2.10)에 맞는 LiteRT-LM 버전은 0.16.1입니다(Kotlin 2.2 이상).
- **불명**: built-in Kotlin 아래에서 Compose 컴파일러 플러그인 버전이 KGP 버전에 묶이는지. 이번에 읽은 AGP 9.0 노트에는 언급이 없습니다.

### 5-2. Gallery의 Agent Skills, Function_Calling_Guide.md, 시각 요약 카드

**결론: 안 됨 (A2UI와 관련 없음).** Gallery 저장소에서 A2UI 언급을 찾지 못했습니다. 카드는 WebView나 이미지로 그립니다.

- Gallery 앱 설정
  - `minSdk = 31`(재확인, `Android/src/app/build.gradle.kts:37`). README는 "Android 12 and up"이라고 씁니다.
  - ML Kit GenAI(`mlkit-genai-prompt`, AICore 경로)도 의존성에 들어 있습니다(같은 파일 132–147행, 하위 조사).
- Agent Skills
  - README 원문: "augment model capabilities with tools like Wikipedia for fact-grounding, interactive maps, and rich visual summary cards"(https://github.com/google-ai-edge/gallery/blob/af9bfd5f282527d7557905c40994269bc2c0de6e/README.md#L35)
  - 동작: 스킬은 `SKILL.md`의 지시로 LLM이 `run_js` 도구를 부르게 합니다. 숨은 WebView가 스킬의 `index.html`을 실행합니다. 결과는 텍스트, base64 이미지, 웹뷰 중 하나입니다(https://github.com/google-ai-edge/gallery/blob/af9bfd5f282527d7557905c40994269bc2c0de6e/skills/README.md).
  - "visual summary card"는 이 이미지나 웹뷰 결과를 말하는 것으로 보입니다(추정).
- `Function_Calling_Guide.md`(저장소 루트)
  - Mobile Actions(FunctionGemma 파인튜닝 모델)에 함수를 추가하는 절차입니다.
  - 순서: `ActionType`에 항목 추가 → `MobileActionsTools.kt`에 `@Tool` 함수 추가 → `performAction` 구현 → 필요하면 시스템 프롬프트 수정
  - https://github.com/google-ai-edge/gallery/blob/af9bfd5f282527d7557905c40994269bc2c0de6e/Function_Calling_Guide.md
- 카드형 JSON 사례
  - XR Language Teacher가 `ResponseFormat`으로 카드 JSON 스키마를 강제합니다. A2UI 형식은 아닙니다.
  - https://github.com/google-ai-edge/gallery/blob/af9bfd5f282527d7557905c40994269bc2c0de6e/Android/src/app/src/main/java/com/google/ai/edge/gallery/customtasks/xrlanguageteacher/viewmodels/XrLanguageTeacherLessonController.kt#L187-L188

### 5-3. 쓸 수 있는 모델과 Pleos 한도

**결론: 조건부.** 아래 수치는 모두 arm64 실기기 측정값입니다. x86_64나 RAM 4GB 기기의 수치는 없습니다. 비교 대상인 Pleos 한도는 RAM 400MB 이하("RAM 사용량은 400 MB 이하로 유지합니다"), APK 600MB 미만입니다.

| 모델 | `.litertlm` 크기 | 공개 수치 (기기) | 도구 호출·JSON 관련 공식 서술 | 라이선스 |
|---|---|---|---|---|
| Gemma 4 E2B | 2,588MB (GPU용 2,008MB) | Galaxy S26 Ultra CPU: prefill 557, decode 46.9 tok/s, CPU 메모리 1,733MB / GPU: 3,808, 52.1 tok/s, 676MB. "weight footprint in memory can be as low as 0.8 GB" | "Native support for structured tool use" | Apache-2.0 (재확인: HF 카드 `license: apache-2.0`, `license_link: …/gemma_4_license`) |
| Gemma 4 E4B | 3,659MB (GPU용 2,969MB) | S26 Ultra CPU: 195, 17.7 tok/s, 3,283MB / GPU: 1,293, 22.1 tok/s, 710MB | 위와 같음 | Apache-2.0 |
| Gemma 3n E2B | int4 3,656MB | S24 Ultra CPU: 110.5, 16.1 tok/s (메모리 불명) | 불명 | Gemma Terms of Use (HF gated) |
| Gemma 3n E4B | int4 4,920MB | 불명 | 불명 | Gemma Terms of Use |
| Gemma 3 1B | int4 584MB | S24 Ultra CPU: 322, 47 tok/s, 1,138MB | 불명 | Gemma Terms of Use |
| Gemma 3 270M | q8 304MB | 불명 | 불명 | Gemma Terms of Use |
| FunctionGemma 270M (mobile-actions 파인튜닝판) | 289MB | Pixel 7 Pro: prefill 1916, decode 142 tok/s (블로그) | "intended to be fine-tuned for your specific function-calling task", "not intended for use as a direct dialogue model". BFCL Simple 61.6 | Gemma Terms of Use |

**출처**
- https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm
- https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm
- https://huggingface.co/google/gemma-4-E2B-it
- https://huggingface.co/google/gemma-3n-E2B-it-litert-lm
- https://huggingface.co/litert-community/Gemma3-1B-IT
- https://huggingface.co/litert-community/gemma-3-270m-it
- https://huggingface.co/google/functiongemma-270m-it
- https://developers.googleblog.com/on-device-function-calling-in-google-ai-edge-gallery/

수치는 재확인하지 않았습니다(Gemma 4 라이선스만 재확인).

**Gemma Terms of Use 요점** (https://ai.google.dev/gemma/terms)
- 재배포할 때 사용 제한 조항을 넣고, 받는 사람에게 약관 사본을 주어야 합니다.
- 고지문을 붙여야 합니다.
- "Google claims no rights in Outputs"
- 공모전 약관도 오픈소스 라이선스 준수와 출처 표기를 요구합니다(3-1절).

### 5-4. 작은 모델이 A2UI v0.9.1 JSON을 안정적으로 만든다는 근거

**결론: 불명.** 그런 근거는 찾지 못했습니다. 찾은 것은 클라우드나 데스크톱에서 중간 DSL을 평가한 자료뿐이고, 결과도 부정적이거나 표본이 작습니다.

- 이슈 #2550 댓글의 평가 (재확인, https://github.com/a2ui-project/a2ui/issues/2550, OPEN)
  - 조건: Gemma 4 E2B, "Ollama serving `ollama/gemma4:e2b` offline", "Apple Silicon host", 채점 모델 `gemini-3.5-flash`
  - Express 형식: "Algorithmic Validity … 0.0% (0/10)"
  - Vertical 형식: "80.0% (4/5)", 평균 7.8초, 243.8토큰
  - 남은 실패: "emitted raw JSON containing `updateComponents`, but omitted the companion `createSurface` message required by protocol v0.9.1"
  - 작성자는 "I've kicked off an automated agent"라고 밝혔습니다. 기기 위(LiteRT-LM)에서 돌린 평가가 아닙니다.
- 관련 PR과 제안
  - Vertical PR #2551은 닫혔고, 대체 PR #2866·#2867은 미병합입니다(하위 조사).
  - Express 제안서 원문: "Small local models, such as Gemma 4 E2B and E4B, operate with limited context windows…"(https://github.com/a2ui-project/a2ui/blob/main/specification/proposals/express/a2ui_express.md)
  - 이슈 #2569 "Make the express format perform well with Gemma 2B models"는 OPEN이고 결과가 없습니다(https://github.com/a2ui-project/a2ui/issues/2569).
- 큰 모델의 결과: Express 형식에서 gemma-4-26b-a4b 9/10, 31b 9/10이 나왔습니다. 클라우드 API로 돌린 결과입니다(https://github.com/a2ui-project/a2ui/pull/2549).
- 참고 (사실 연결이지 평가 결과는 아님)
  - LiteRT-LM의 `ResponseFormat.json(schema)`로 출력을 JSON schema에 맞게 강제할 수 있습니다(5-1절).
  - A2UI engine은 카탈로그를 JSON schema로 내보냅니다(2-4절).
  - 이 둘을 이어 붙인 사례는 찾지 못했습니다.

### 5-5. x86_64 에뮬레이터에서 LiteRT-LM이 CPU로 도는가와 속도

**결론: 불명.** x86_64 바이너리는 들어 있습니다. 그러나 에뮬레이터에서 성공했다는 보고는 없고, 실패 보고만 있습니다. 속도 보고도 없습니다.

- AAR에 `jni/x86_64/liblitertlm_jni.so`가 있습니다(5-1절, 재확인).
- Gallery 이슈 #543 (재확인, OPEN, 2026-04-03, https://github.com/google-ai-edge/gallery/issues/543)
  - 원문: "Android Emulators or older physical devices that lack advanced CPU instructions … or OpenCL support"
  - 증상: "unhandled SIGILL (Fatal signal 4: Illegal Instruction) from the native LiteRT engine". 환경은 Android 16입니다.
  - 원인이 AVX 같은 명령어를 에뮬레이터 CPU가 노출하지 않아서라는 것은 추정입니다. 메인테이너의 원인 분석은 없습니다.
- LiteRT-LM 이슈 #1448 메인테이너 답변: "we generally don't recommend running non-cpu backends with emulators as there are missing libraries/capabilities". CPU 백엔드가 된다고 확인한 문장은 아닙니다(https://github.com/google-ai-edge/LiteRT-LM/issues/1448).
- MediaPipe(구 런타임) 메인테이너, 2024-10: "We do not yet support x86 on Android, which unfortunately means … we do not support emulators."(https://github.com/google-ai-edge/mediapipe/issues/5535)
- 이 노트북
  - 호스트 CPU: AMD Ryzen AI 9 365, 20스레드, RAM 30GB
  - 플래그: `avx`, `avx2`, `avx512f`, `avx_vnni`, `fma`, `f16c` (`/proc/cpuinfo`)
  - 에뮬레이터 게스트 CPU가 이 명령어를 노출하는지는 adb 없이 확인할 수 없어 **불명**입니다.

**Pleos AVD 설정과 비교**

| 항목 | 값 | 근거 |
|---|---|---|
| AVD RAM | 4096MB | `AVD:136` |
| AVD CPU | 4코어 | `AVD:137` |
| Pleos 문서의 권장 RAM | "Emulated Performance 항목에서 RAM Size를 4 GB로 설정합니다." | `EMU`setup-connect-sdk-emulator |
| 시스템 이미지 기본값 | `avd_config_ini.hw.ramSize=8192` (문서의 4GB와 다름) | `IMG/source.properties:12` |
| VM 힙 | `vm.heapSize=80M` | `AVD:134` |

- 5-3절의 CPU 메모리(Gemma 4 E2B 1,733MB, Gemma 3 1B 1,138MB)는 arm64 기기 수치입니다.
- 4GB 게스트 안에서는 이미 Gleo, 내비, 음성 서비스가 상주합니다(`docs/research/voice-location-gleo-emulator.md` 1·4절). 그 상태에서 남는 메모리는 측정하지 않았습니다.

### 5-6. 모델 파일을 APK에 넣을지 내려받을지에 따른 크기 문제

**결론: 조건부.** 공모전 자체 상한은 없습니다. Pleos 마켓 상한은 600MB이고, GitHub 일반 파일 상한은 100MiB입니다.

| 경로 | 관련 한도 | 근거 |
|---|---|---|
| 저장소에 APK 커밋 | "GitHub blocks files larger than 100 MiB" | 3-5절 |
| GitHub Releases | 파일마다 요금제의 Git LFS 최대 크기 이하. 공모전은 용량을 넘으면 Releases 주소를 내라고 합니다. | 3-5절, `CON`guide/submission |
| Pleos App Market | 압축 다운로드 600MB 미만 | 3-5절 |
| 앱 첫 실행 때 모델 내려받기 | 앱 크기 제한과는 무관합니다. 대신 에뮬레이터의 인터넷 연결(4절, 조건부)과 심사장 네트워크(3-2절, 불명)에 기댑니다. 심사 가이드에는 "심사 중 바로 서비스 연결이 가능하도록" 하라는 문구, "10초 이내에 콘텐츠를 로드", 임시 파일 금지 조항이 있습니다. | `DOC`distribute/app-submission-guide, `DOC`…/review-functionality-performance-stability |
| Gemma 3 계열과 FunctionGemma 내려받기 | HF에서 gated라 받으려면 로그인과 약관 동의가 필요합니다(하위 조사). | 5-3절 출처 |

모델 크기와 한도를 비교하면 다음과 같습니다.
- 600MB 아래인 모델: Gemma 3 1B(584MB), Gemma 3 270M(304MB), FunctionGemma 270M(289MB)
- 100MiB 아래인 모델: 없음
- 600MB를 넘는 모델: Gemma 4·3n 계열 전부(2GB 이상)

### 5-7. 참고: Gleo의 LLM 실행 파일과 실차 하드웨어

**결론: 불명 (실차 SoC·RAM 공개 정보 없음).**

- Gleo AI 앱 APK 안에 `libllama.so`, `libggml*.so`가 있습니다(`docs/research/voice-location-gleo-emulator.md:163`, 4절 "에뮬레이터에 Gleo AI가 있는가"). Gleo가 온디바이스 LLM을 실제로 어느 범위까지 쓰는지는 확인하지 않았습니다.
- 현대차그룹 보도자료(2026-04-30)는 Gleo AI가 "built on a large language model"이라고만 쓰고, 칩과 메모리는 말하지 않습니다(https://www.hyundai.com/worldwide/en/newsroom/detail/0000001168).
- 2026-05 기사는 "하이브리드 AI 아키텍처"라고 쓰고, 온디바이스 확대는 향후 계획으로 다룹니다(https://www.heraldk.com/article/2026052016554565137).
- 삼성 Exynos Auto V920
  - 2023-06 발표: 현대차 "next-generation IVI"용으로 공급(https://www.businesswire.com/news/home/20230607005629/en/)
  - Pleos Connect와 직접 연결한 공식 자료는 찾지 못했습니다.
- 실차 Pleos Connect 기기의 RAM: 불명

---

## 확인하지 못한 것 (실측이나 문의가 필요)

1. compileSdk 37.1 + AGP 9.1~9.4 + Vehicle SDK 2.3.2를 한 모듈에서 빌드할 수 있는지. 확인하려면 빌드해 봐야 합니다.
2. 에뮬레이터 앱이 외부 HTTPS 서버에 실제로 닿는지. 확인하려면 앱 요청이나 `adb shell ping`이 필요합니다.
3. ~~에뮬레이터 게스트 CPU가 AVX2를 노출하는지, LiteRT-LM CPU 백엔드가 x86_64 게스트에서 SIGILL 없이 도는지, 그 속도.~~ 아래 "실측 (2026-10-31)"에서 확인했습니다.
4. 2차 PT·전시장의 네트워크 제공 여부, 시연 장비, 외부 LLM API 사용 허용 여부. 사무국 appdevchallenge@hyundai-partners.com에 물어봐야 합니다.

---

## 실측 (2026-10-31)

시험 앱 `prototypes/llm-probe/`(LiteRT-LM `litertlm-android` 0.16.1, Kotlin 2.2.20, AGP 8.8.2, compileSdk 35, minSdk 28)를 Pleos Connect 에뮬레이터 v2.1.0(x86_64, API 34, RAM 4GB, 4코어, `./scripts/start-emulator.sh` 창 모드)에 설치해 CPU 백엔드(4스레드)로 돌렸습니다. 모델은 `downloads/`(git 제외)에 받고 `adb push`로 `/data/local/tmp/llm/`에 넣었습니다. APK에는 넣지 않았습니다. 앱은 `adb shell am start -n dev.pleosws.llmprobe/.MainActivity --es model <경로> --ei runs 5 --ez json <true|false>`로 움직입니다. 수치는 LiteRT-LM `getBenchmarkInfo()`와 `Debug.getPss()`, `dumpsys meminfo` 값입니다. AVD와 시스템 설정은 바꾸지 않았고, 끝난 뒤 Virtual Console 값을 되돌리고 에뮬레이터를 껐습니다.

| 항목 | 결론 | 한 줄 요약 |
|---|---|---|
| LiteRT-LM이 x86_64 에뮬레이터 CPU에서 도는가 | **동작함** | SIGILL 없이 로드·생성됩니다. 게스트 CPU는 AVX까지만 노출하고 AVX2·FMA는 없습니다. |
| 속도 | **동작함** | Gemma 4 E2B: 첫 로드 4.0초(캐시 후 0.6초), 첫 토큰 약 1.5초, 디코드 약 20 tok/s, 프리필 약 125 tok/s. 응답 하나(약 100토큰)에 약 6.7초. |
| 메모리 | **조건부** | Gemma 4 E2B 실행 중 앱 PSS 약 1.58GB(모델 파일 매핑 약 1.16GB + 네이티브 힙 약 366MB). Pleos 지침 "RAM 400MB 이하"를 PSS 기준으로는 넘습니다. |
| Gemma 3(270M, 1B) | **안 됨(사람 필요)** | Hugging Face에서 gated(라이선스 동의 + 토큰)라 받지 않았습니다. |
| 판단 품질(JSON + 횡성 선택) | **동작함**(Gemma 4 E2B) / **안 됨**(Qwen3 0.6B) | Gemma 4 E2B는 유효 JSON 5/5, 횡성 선택 5/5(스키마 강제 없이). Qwen3 0.6B는 유효 2/5, 횡성 0/5. |
| Virtual Console HTTP로 주행 값 바꾸기 | **동작함** | gear, speed, Odometer, Remaining Range, Battery SOC, Seat Occupancy 모두 `PUT`으로 바뀌고 콘솔 읽기로 확인됐습니다. 앱 SDK 쪽 수신은 이번에 보지 않았습니다. |

### 1. 런타임과 CPU

- 게스트 `/proc/cpuinfo` 플래그에 `avx`, `f16c`, `sse4_2`는 있고 `avx2`, `fma`, `avx512f`는 없습니다(`logs/llm-probe-cpu-20261031.txt:21`). 호스트(AMD Ryzen AI 9 365)는 `fma avx f16c avx2 avx512f`를 모두 가집니다(`:31-32`). 에뮬레이터가 AVX2를 게스트에 넘기지 않습니다.
- 그래도 LiteRT-LM 0.16.1 x86_64 네이티브 라이브러리는 SIGILL 없이 돌았습니다. 세 번의 실행 로그에 `Fatal signal`·`SIGILL`이 없습니다(`logs/llm-probe-qwen3-0.6b-20261031.txt`, `logs/llm-probe-gemma4-e2b-20261031.txt`, `logs/llm-probe-gemma4-e2b-nojson-20261031.txt`). 앞서 조사한 gallery #543의 SIGILL(Android 16)은 이 환경에서 재현되지 않았습니다.
- 빌드: Kotlin 2.2.20 + AGP 8.8.2 + Gradle 8.10.2 + compileSdk 35 조합으로 0.16.1이 문제없이 빌드됐습니다. APK는 약 28MB(네이티브 라이브러리 포함, 모델 제외)입니다.
- 앱이 `/data/local/tmp/llm/`의 모델 파일(권한 644)을 경로로 바로 읽었습니다.

### 2. 모델과 받기 조건

| 모델 | 파일 | 크기 | 받기 |
|---|---|---|---|
| Gemma 4 E2B | `litert-community/gemma-4-E2B-it-litert-lm` `gemma-4-E2B-it.litertlm` | 2,588MB | 공개(gated 아님), Apache-2.0 |
| Qwen3 0.6B | `litert-community/Qwen3-0.6B` `Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm` | 345MB | 공개 |
| Qwen2.5 1.5B | `litert-community/Qwen2.5-1.5B-Instruct` `…_q8_ekv4096.litertlm` | 1,598MB | 공개(받았지만 시간 관계로 돌리지 않음) |
| Gemma 3 270M / 1B | `litert-community/gemma-3-270m-it`, `Gemma3-1B-IT` | 304MB / 584MB | **gated**(`gated=auto`, 파일 요청 시 HTTP 401). 사람이 Hugging Face에서 Gemma 라이선스에 동의하고 토큰을 발급해야 합니다. |

### 3. 속도와 메모리

| 모델 | 로드 | 첫 토큰 | 프리필 | 디코드 | 앱 PSS | 근거 |
|---|---|---|---|---|---|---|
| Qwen3 0.6B (JSON 강제) | 1.97초 | 2.2~3.0초 | 74~100 tok/s | 25~29 tok/s | 약 1.24~1.28GB | `logs/llm-probe-qwen3-0.6b-20261031.txt:1404,1787,2029,2216,2507,3837` |
| Gemma 4 E2B (JSON 강제) | 4.05초(첫 로드) | 1.4~3.1초 | 61~141 tok/s | 16~20 tok/s | 약 0.9~1.83GB | `logs/llm-probe-gemma4-e2b-20261031.txt:1766,2192,2560,2868,3149,3517` |
| Gemma 4 E2B (강제 없음) | 0.61초(캐시 후) | 1.46~1.66초 | 117~133 tok/s | 20.7~22.4 tok/s | 약 1.49~1.63GB | `logs/llm-probe-gemma4-e2b-nojson-20261031.txt:1512,1769,2032,2367,2624,2915` |

- 실행 중 `dumpsys meminfo`(Gemma 4 E2B, 두 번째 응답 중): TOTAL PSS 1,584,057KB, 그중 `Other mmap` 1,163,626KB(모델 파일 매핑, clean), Native Heap 366,480KB. 그때 게스트 MemAvailable은 1,780,644KB였습니다(`logs/llm-probe-gemma4-e2b-meminfo-20261031.txt:20,28,36,52`).
- 해석(실측 아님): 모델 매핑은 파일에서 다시 읽을 수 있는 clean 페이지라 메모리가 부족하면 버려질 수 있습니다. 그러나 Pleos 지침 "RAM 사용량은 400 MB 이하"가 무엇을 재는지(PSS, RSS, 힙)는 문서에 없어서, 심사에서 문제가 될지는 **불명**입니다. 엔진을 닫은 뒤 PSS는 약 180MB로 내려갔습니다(`logs/llm-probe-gemma4-e2b-20261031.txt` 실행 직후 `dumpsys`, 이 줄은 로그 파일 밖 콘솔 출력이라 근거 줄 없음).
- 첫 로드 4초 뒤 두 번째 로드가 0.6초로 줄어든 것은 `cacheDir`에 캐시가 생겼기 때문으로 보입니다.

### 4. 판단 품질 맛보기

같은 상황(가족 5명, 남은 거리 180km, 주행 가능 거리 150km, 배터리 41%, 횡성 40km 앞 급속충전 있음, 평창 95km 앞 충전 없음, 14:10)을 시스템 지시 + 사용자 메시지로 주고 `{"stop","reason","actions","speak"}` JSON 하나를 요구했습니다. 온도 0.7, 시드 1~5.

| 모델·방식 | 유효 JSON | 횡성 선택 | 근거 |
|---|---|---|---|
| Qwen3 0.6B, `ResponseFormat.json(schema)` 강제, 생각 끔 | 2/5 | 0/5 | `logs/llm-probe-qwen3-0.6b-20261031.txt:1788,2030,2217,2508,3839,4101` |
| Gemma 4 E2B, 스키마 강제 | 5/5 | 4/5 | `logs/llm-probe-gemma4-e2b-20261031.txt:2193,2561,2869,3150,3518,3519` |
| Gemma 4 E2B, 강제 없음(코드 블록 안 JSON을 앱이 잘라 냄) | 5/5 | 5/5 | `logs/llm-probe-gemma4-e2b-nojson-20261031.txt:1770,2033,2368,2625,2916,2918` |

- Gemma 4 E2B는 이유("주행 가능 거리를 고려하여 급속충전이 가능한 횡성에서…")와 읽어 줄 문장("잠시 횡성에서 충전하고 쉬어가겠습니다.")도 자연스러운 한국어로 냈습니다.
- 스키마 강제(LLGuidance)를 켜면 두 모델 모두 첫 필드에 `"stop":", "` 같은 깨진 값이 나오는 경우가 있었습니다(Qwen3 5/5, Gemma 4 1/5). 강제 없이 받은 뒤 앱이 파싱·검증하는 쪽이 이번 표본에서는 더 좋았습니다. 표본이 5개라 일반화할 수 없습니다.
- Qwen3 0.6B는 상황 문장을 그대로 베끼거나 엉뚱한 정차지(`"profile"`)를 냈습니다. 이 크기는 판단용으로 쓰기 어렵습니다.
- A2UI JSON을 모델이 직접 만드는 시험은 하지 않았습니다.

### 5. Virtual Console HTTP 카탈로그와 쓰기

`POST /browser/session?client=pleos-cli` 뒤 `GET /vehicle/catalog`를 받아 저장했습니다(`logs/vc-catalog-20261031.json`, 보기 좋게 바꾼 `logs/vc-catalog-20261031.pretty.json`). 쓰기는 `scripts/vehicle-state.py`처럼 쿼리 문자열 `PUT`입니다.

| 항목 | 카탈로그 id | 쓰기 호출 | 읽기 확인 | 근거 |
|---|---|---|---|---|
| 기어 | `gear-selection` | `PUT /vehicle/gear?gear=Drive` (Park/Reverse/Neutral/Drive) | `GET /vehicle/gear` → `actual.value=Drive` | `logs/vc-catalog-20261031.pretty.json:39-49`, `logs/vc-writes-20261031.txt:10,12` |
| 차속 | 카탈로그에 **없음** | `PUT /vehicle/controls?speed=40` | `GET /vehicle/controls` → `speed_kph=40` | `logs/vc-writes-20261031.txt:11,13` |
| 누적 주행 거리 | `perf-odometer` | `PUT /vehicle/odometer?traveled_distance_km=12345` (0~1,000,000, 1km 단위) | `GET /vehicle/odometer` → `traveled_distance_km=12345` | `logs/vc-catalog-20261031.pretty.json:597-614`, `logs/vc-writes-20261031.txt:6,14` |
| 주행 가능 거리 | `range-remaining` | `PUT /vehicle/odometer?remaining_range_m=150000` (1,000m 단위) | `remaining_range_m=150000` | `logs/vc-catalog-20261031.pretty.json:646-663`, `logs/vc-writes-20261031.txt:7,14` |
| 배터리 SOC | `ev-battery-soc` | `PUT /vehicle/ev-battery?field=soc&value=41` | `GET /vehicle/ev-battery` → `state_of_charge=41` | `logs/vc-catalog-20261031.pretty.json:697-717`, `logs/vc-writes-20261031.txt:8,15` |
| 착좌 | `seat-occupancy` | `PUT /vehicle/seat?kind=occupied&area=rear_left&value=true` | `GET /vehicle/seat` → `occupied.rear_left=true` | `logs/vc-catalog-20261031.pretty.json:2393-2440`, `logs/vc-writes-20261031.txt:9,17` |

- 착좌 영역은 콘솔에서 `driver`, `passenger`, `rear_left`, `rear_right` 네 곳뿐입니다. 앞선 실측에서 VHAL은 `ROW_2_CENTER`까지 다섯 곳을 지원했으므로(`voice-location-gleo-emulator.md` 실측 2), 2열 가운데 자리는 콘솔로 바꿀 수 없습니다.
- 차속 쓰기는 카탈로그에 없는 필드입니다. 콘솔 웹 UI가 바뀌면 함께 바뀔 수 있습니다.
- 이번에는 콘솔의 읽기 값만 확인했고, 앱이 Vehicle SDK로 같은 값을 받는지는 보지 않았습니다(기어·차속은 앞선 실측에서 주행 상태 전환까지 확인).

---

## 실측 3: FunctionGemma (2026-10-31)

시험 앱 `prototypes/llm-probe/`에 함수 호출 모드(`FcProbe.kt`)를 더해 Pleos 에뮬레이터 v2.1.0(x86_64, API 34, RAM 4GB, 헤드리스)에서 LiteRT-LM 0.16.1 CPU 4스레드로 돌렸습니다. 발화 목록은 `prototypes/llm-probe/fc-cases.tsv`입니다. 로그는 `logs/`(git 제외)에 있습니다.

| 항목 | 결론 | 요약 |
|---|---|---|
| 모델 받기 | **동작함** | 공개 변환본을 토큰 없이 받음. 라이선스는 Apache가 아니라 Gemma 이용약관 |
| 속도 | **동작함** | 로드 1.5초, 명령 하나 평균 1.1초 |
| 메모리 | **조건부** | PSS 552MB(2회차). Native Heap 198MB, 모델 매핑 311MB |
| 한국어 명령 → 함수 | **안 됨** | 함수 이름 4/20, 인자까지 3/20 |
| 영어 명령 → 함수 | **조건부** | 함수 이름 14/20, 인자까지 13/20 |
| 런타임의 호출 파싱 | **안 됨** | `toolCalls`가 비어 옴. 출력 문자열을 앱이 직접 파싱해야 함 |
| 앱 HTTPS | **동작함** | `huggingface.co` 200, TLS 1.3 |

### 1. 모델

- 받은 파일: `soniqo/FunctionGemma-270M-LiteRT-LM`의 `model.litertlm`(297,212,528바이트, SHA-256 `67ca5996…ba671c`). 원본 `google/functiongemma-270m-it`를 바꾸지 않은 dynamic-INT8 변환본이라고 모델 카드에 적혀 있습니다. 저장소는 gated가 아니고, 라이선스 표시는 `gemma`입니다. `downloads/llm/functiongemma-270m-it.litertlm`(git 제외)에 두었습니다.
- 다른 후보: `warped-community/functiongemma-270m-litert-lm`은 공개이고 Mobile Actions 파인튜닝본(288,964,608바이트)입니다. `litert-community/functiongemma-270m-ft-mobile-actions`는 `gated=auto`, 원본 `google/functiongemma-270m-it`는 `gated=manual`입니다(HF API 조회). 원본을 받으려면 사람이 HF에서 약관에 동의하고 토큰을 발급해야 합니다.
- 같은 모델 카드의 참고 수치: 자체 LoRA 어댑터를 붙인 휴대폰 제어 명령에서 arm64 에뮬레이터 정확도 88.2%, 평균 208ms. 우리 기반 모델 실측과는 조건이 다릅니다.

### 2. 속도와 메모리: 속도는 동작함, 메모리는 조건부

- 로드 1,509ms(`logs/fc-probe-functiongemma-20261031.txt:3`). 처음 실행 때는 1,769ms였습니다(XNNPACK 캐시 생성 전, 로그는 2회차로 덮어씀).
- 명령 40개 평균: 응답 1,105ms, 첫 토큰 0.65초, 디코드 46.4 tok/s(`:86`). Gemma 4 E2B(응답 6.7초, 20 tok/s)보다 6배쯤 빠릅니다.
- 메모리(2회차, DONE 뒤 엔진이 살아 있을 때): TOTAL PSS 552,106kB, Native Heap 197,684kB, Other mmap(모델 파일 매핑) 310,516kB(`logs/fc-probe-meminfo-20261031.txt:8,20,28,36`). 1회차에서는 같은 시점에 PSS 약 958MB, Native Heap 약 358MB, Other mmap 약 557MB를 봤습니다(로그를 덮어써서 근거 파일은 없음). 실행마다 차이가 큽니다.
- Pleos 지침 "RAM 400MB 이하"를 PSS 기준으로 보면 두 번 모두 넘고, Native Heap 기준으로 보면 두 번 모두 아래입니다. 앱 프로세스의 `/proc/<pid>/smaps`는 user 빌드에서 `Permission denied`라 매핑을 더 나누지 못했습니다.

### 3. 함수 호출 정확도: 한국어는 안 됨, 영어는 조건부

- 선언한 함수 7개: `select_stop(name)`, `skip_stop()`, `add_checklist_item(item)`, `start_navigation(destination)`, `read_summary()`, `set_charge_target(percent)`, `dismiss_card()`. LiteRT-LM의 `OpenApiTool`로 넘겨 모델 템플릿이 선언 형식을 만들게 했습니다. 시스템 문장은 모델 카드의 "You are a model that can do function calling with the following functions"입니다. 탐욕 디코딩(topK=1, temperature 0)을 썼고, 파인튜닝은 하지 않았습니다.
- 결과(`logs/fc-probe-functiongemma-20261031.txt:84,85`, 사례별 줄은 같은 파일의 `CASE`):

| 언어 | 함수 이름 맞음 | 인자까지 맞음 | 호출 없음 | 형식이 어긋남 |
|---|---|---|---|---|
| 한국어 20 | 4 | 3 | 9 | 0 |
| 영어 20 | 14 | 13 | 3 | 1 |

- 한국어에서 맞은 것은 "충전 80퍼까지", "남은 거 읽어줘", "이 카드 닫아"뿐입니다. "다음 휴게소는 건너뛰어"는 `start_navigation(destination:건너뛰어)`로, "평창에서 쉬자"는 `read_summary()`로 갔습니다. 9개는 호출 없이 영어 문장으로 거절하거나 설명했습니다. 예: "간식 사기 추가해"에 "I cannot generate or manage personalized suggestions…"(`logs/fc-probe-functiongemma-20261031.txt:21`).
- 영어에서 틀린 유형: "Pass on this stop"이 `select_stop(name:Pass on)`, "Just drive past the next one"과 "Navigate to Gangneung Station"이 엉뚱한 함수로 갔습니다. "Charge the battery to 90%"는 함수는 맞지만 값이 50으로 나왔습니다. 형식 어긋남 1건은 같은 호출을 세 번 낸 경우입니다(`logs/fc-probe-functiongemma-20261031.txt:53`).
- 형식: 런타임이 FunctionGemma 출력(`<start_function_call>call:name{arg:<escape>값<escape>}<end_function_call>`)을 `Message.toolCalls`로 바꿔 주지 않았습니다. 1회차는 이 때문에 모두 "호출 없음"으로 집계됐고, 2회차부터 출력 문자열을 앱에서 정규식으로 파싱했습니다(`FcProbe.kt`의 `CALL`). 실제 앱에서도 파서를 직접 둬야 합니다.

### 4. 앱 프로세스의 HTTPS: 동작함

- 시험 앱(INTERNET 권한)에서 `https://huggingface.co` GET → `code=200 cipher=TLS_AES_128_GCM_SHA256`, 176,667바이트(`logs/fc-probe-net-20261031.txt:2`). 같은 날 셸에서 8.8.8.8 ping, `api.typesafe.ai`·`huggingface.co` DNS, HTTP 200도 확인했습니다(`logs/net-check-20261031.txt`).

### 남은 확인

1. 우리 함수와 한국어 구어체로 파인튜닝한 뒤의 정확도. 모델 카드의 LoRA 사례(88%)가 참고가 됩니다.
2. 한국어 발화를 영어로 바꿔 넣는 방식(번역 단계 추가)이 쓸 만한지. 이번 결과에서 영어가 한국어보다 크게 낫습니다.
3. 메모리 실행 간 차이(552MB↔958MB)의 원인. Pleos RAM 지침이 무엇을 재는지(문의 14번 ③).
