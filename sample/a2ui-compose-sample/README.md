# A2UI Compose Sample

A small, interactive [A2UI](https://a2ui.org/) demo on Android, using the official AndroidX renderer (`androidx.a2ui` / `material3-a2ui` `1.0.0-alpha01`, protocol v0.9.1).

Three agents implement the same `Agent` interface:

- **`FakeAgent`** (the default): no network and no setup. The coffee flow is hard-coded in Kotlin, and it answers with the same A2UI JSON a real agent would send.
- **`ClaudeAgent`** (opt-in): a brew troubleshooter. You describe what's wrong with your coffee, and a real LLM designs each screen to fit the problem. See [Use a real LLM (Claude)](#use-a-real-llm-claude).
- **`JevAgent`** (opt-in): Jev classifies the brewing method and taste, and the app builds a localized troubleshooting screen from those typed decisions. See [Use Jev (TypeSafe)](#use-jev-typesafe).

In each mode, you can watch user input turn into agent output turn into components. Fake uses a
scripted order flow. Claude generates complete screens. Jev makes narrow decisions about the
coffee problem, while application code owns the screen structure and advice.

## Demo

|`FakeAgent`|`ClaudeAgent`|
|:---:|:---:|
|https://github.com/user-attachments/assets/c237d74f-df62-4f54-873e-1206fafb72f4|https://github.com/user-attachments/assets/54b8f9a9-b07a-42c5-95b4-687ded96de7e|








## Flow (`FakeAgent`)

```
   Agent ──JSON──▶ A2uiMessageParser ─▶ A2uiMessageProcessor ─▶ activeSurfaces ─▶ A2uiSurface (Compose)
    ▲                                            │
    └──────────── outboundEvents (button tap) ◀──┘
```

A multi-turn order. Each step ends with a button, because in A2UI **changing an input only updates the local data model; the agent hears about it when an action (a Button) fires**. The button's event context carries the current selections, and the agent picks the next UI from them:

| User does | Event (context) | Agent responds with |
|---|---|---|
| Opens the app | – | Coffee type radios (Hot / Cold) |
| Picks a type, taps Next | `chooseType` (`type`) | Add-in chips for that type: Hot → Half & half, Milk. Cold → Sweetener, Ice |
| Picks add-ins, taps Next | `chooseAddIns` (`type`, `addIns`) | Sweetness slider if Sweetener was picked, otherwise checkout |
| Sets sweetness, taps Next | `chooseSweetness` (`+ sweetness`) | Checkout: To go checkbox + Place order |
| Taps Place order | `placeOrder` (`+ toGo`) | Order summary + Start a new order (replaces the selection steps) |
| Taps Start a new order | `startOver` (none) | Resets the data model and shows the coffee type radios again |

The agent is stateless, like an LLM: every turn it re-sends the whole component tree for the steps reached so far (components are replaced by ID). Changing an earlier answer and tapping that step's Next again rebuilds everything after it. Each reply is a short stream (a "Thinking…" prompt, a delay, then the new UI), and a newer tap cancels a reply still in progress.

The stock Material 3 catalog renders a single-choice `ChoicePicker` as a dropdown. `RadioChoicePicker` replaces it with radio buttons and hands every other variant to the stock renderer. The agent's JSON doesn't change; the client decides how a component looks.

Source is under `app/src/main/java/com/example/a2uisample/`, in three packages: `agent` (the agent side of the conversation), `ui` (the client: renderer wiring and screen) and `ui.catalog` (client-owned component renderers).

| File | Role |
|---|---|
| `agent/Agent.kt` | The shared `Agent` interface and `createAgent()`, which selects a mode from `local.properties` |
| `agent/FakeAgent.kt` | The offline "model": decides the next step from each event in Kotlin and builds the A2UI messages |
| `agent/ClaudeAgent.kt` | The troubleshooter: sends each event and the session so far to Claude, validates the A2UI JSON it returns, and retries once if the JSON is invalid |
| `agent/JevAgent.kt` | Tracks the coffee diagnosis session and routes Jev decisions to localized A2UI screens |
| `agent/TypeSafeJevClient.kt` | Cancellable, bearer-authenticated HTTPS calls to TypeSafe System One |
| `agent/JevProtocol.kt` | Typed questions, choices, probability validation, and confidence handling |
| `agent/JevCoffeeUi.kt` | Application-owned diagnosis, recipe, clarification, and result screens |
| `agent/TroubleshooterPrompt.kt` | Claude's system prompt: role, output rules, a short UI description, the renderer's catalog as JSON Schema, and the example replies |
| `resources/troubleshooter/*.json` | Example replies the prompt includes. `start.json` is also the opening screen. Checked by `TroubleshooterExamplesTest` |
| `agent/A2uiMessages.kt` | Builders for the envelope, `createSurface` and `updateDataModel` messages all agents use |
| `ui/AgenticUiViewModel.kt` | Parser, Material 3 catalog (with the override), processor, both directions of traffic |
| `ui/catalog/RadioChoicePicker.kt` | Custom `ChoicePicker` renderer (radio buttons) plugged into the catalog |
| `ui/AgenticUiScreen.kt` | Renders each active surface with `A2uiSurface` |
| `MainActivity.kt` | Hosts `AgenticUiScreen` in a `MaterialTheme` |

## Run

Requires Android SDK Platform **37.1** (`android sdk install platforms/android-37.1`) and JDK 17+.

```sh
./gradlew :app:installDebug
adb logcat -s A2UI   # see every message in both directions
```

In the log, each turn is a `client -> agent` event followed by the agent's messages. For example, tapping Next after picking Sweetener logs:

```
client -> agent: A2uiClientEventMessage(type=chooseAddIns, ..., context={type=[cold], addIns=[sweetener]})
agent -> client: updateDataModel  /prompt = "Thinking…"
agent -> client: updateDataModel  /prompt = "How sweet should it be?"
agent -> client: updateComponents root.children += sweetness_slider, sweetness_next
```

(The `agent -> client` lines are shortened here. The log prints the full JSON.)

## Language / 한국어 지원

The app follows the device or per-app language. Korean uses `app/src/main/res/values-ko/strings.xml`;
English and unsupported languages fall back to `app/src/main/res/values/strings.xml`.
Android 13+ also lists English and Korean in the system's app language settings.

한국어 환경에서는 오프라인 커피 주문과 Claude/Jev 커피 추출 도우미의 제목, 안내, 입력창,
버튼, 주문 요약, 로딩 및 오류 메시지가 한국어로 표시됩니다. Claude의 시스템 프롬프트에도
한국어로 화면을 생성하도록 지시하며, 예제 화면도 같은 언어로 전달합니다.

The A2UI JSON files in `app/src/main/resources/troubleshooter/` use `@string/...` references for
display text. `TroubleshooterExamples` resolves these references through Android resources before
the JSON reaches the renderer or Claude. When adding a reference, also add its `R.string` ID to
`STRING_RESOURCES` in that class. Keep protocol keys, component IDs, event names, binding paths and
option values unchanged; translate only display text. Locale-specific resources and prompts are
selected when the UI creates its agent.

After changing translations, rebuild and run `./gradlew :app:installDebug`. To check Korean and
English examples, fallback resources, and the Korean offline order flow on a connected device:
`./gradlew :app:connectedDebugAndroidTest`.

## Agent modes

Set `AGENT_MODE` in the project-root `local.properties` and rebuild:

| Value | Behavior |
|---|---|
| `auto` (default) | Claude when `ANTHROPIC_API_KEY` is present; otherwise Jev when `TYPESAFE_API_KEY` is present; otherwise Fake |
| `fake` | Offline coffee order, even when keys are present |
| `claude` | Claude troubleshooter; requires `ANTHROPIC_API_KEY` |
| `jev` | Jev troubleshooter; requires `TYPESAFE_API_KEY` |

Invalid modes and explicitly selected modes without their API key fail at build configuration with
a setup message. If both keys are configured, use `AGENT_MODE=jev` to choose Jev.

## Use a real LLM (Claude)

With `ClaudeAgent`, the app becomes a brew troubleshooter. Describe the problem in your own words, for example "my espresso is sour and runs in 18 seconds". Claude replies with a diagnosis card, a recipe card with concrete changes, and only the inputs it needs to hear how the next brew went (a shot-time slider for espresso, a brew-time one for pour-over, taste chips). If your description is too vague, it asks a couple of questions with pickers first. Report back and it adjusts the recipe, building on what you already tried.

There is no scripted flow. The prompt follows the pattern the [A2UI agent SDK](https://github.com/google/A2UI) uses: a one-line role, output rules, a short UI description ("if you can't diagnose yet, ask like CLARIFY_EXAMPLE"), the catalog schema, and complete example replies. The examples do most of the work: Claude copies their structure and picks its own components, ids and event names. `TroubleshooterExamplesTest` runs the examples through the A2UI parser, so a broken example can't teach Claude a broken pattern. Run it with `./gradlew :app:connectedDebugAndroidTest`, since the parser needs a device.

1. Create an API key at [console.anthropic.com](https://console.anthropic.com/).
2. Add it to `local.properties` in the project root. The file is gitignored, so the key stays on your machine.

   ```properties
   AGENT_MODE=claude
   ANTHROPIC_API_KEY=sk-ant-...
   ```
3. Rebuild and run: `./gradlew :app:installDebug`.

To use a different model, also set `ANTHROPIC_MODEL` in `local.properties`, for example `ANTHROPIC_MODEL=claude-sonnet-5-5`. The default is `claude-haiku-4-5`, the cheapest and fastest. To switch back to `FakeAgent`, set `AGENT_MODE=fake` and rebuild.

**Cost.** The opening screen comes from `start.json`, so it costs nothing. Each tap after that is one request: the system prompt (about 11K tokens, cached after the first request) plus the session so far, capped at the last 6 turns, and the new event. On Haiku 4.5 that's about 1K output tokens per turn, roughly a cent. Start over clears the session. Logcat prints the token counts for every turn.

**How a turn works.** The app shows "Thinking…" right away, then sends the event (`{"name":"reportResult","context":{...}}`) to Claude, after the earlier turns of the session. Before anything reaches the renderer, it checks the reply with the same `A2uiMessageParser` the renderer uses. If the reply isn't valid A2UI, the app sends the error back to Claude and asks once more. API errors (a bad key, no network) appear in the prompt text instead of crashing.

**Things to know:**

- The key is compiled into the debug APK. That's fine on your own device, but don't share the APK. A production app would call the LLM through its own server instead.
- A turn takes a few seconds while Claude writes the full component tree.
- Wording and layout can vary a little between runs. That comes with letting the LLM write the UI.

## Use Jev (TypeSafe)

[TypeSafe Jev](https://docs.typesafe.ai/introduction) answers typed questions rather than generating
free-form UI JSON. This integration uses the official
[System One API](https://docs.typesafe.ai/api/system-one) directly and refers to
[jev-android](https://github.com/dougsong/jev-android) for the Android HTTP and decision-validation
pattern. The app continues to use its existing A2UI renderer and Android 24+ support. It does not
need an accessibility service because it operates only the coffee screens inside this app.

1. Get an API key from the [TypeSafe console](https://console.typesafe.ai/), following the
   [quick start](https://docs.typesafe.ai/introduction/quickstart).
2. Add the following to the existing project-root `local.properties`, keeping `sdk.dir`:

   ```properties
   AGENT_MODE=jev
   TYPESAFE_API_KEY=your-typesafe-api-key
   TYPESAFE_MODEL=jev-1.14.0
   ```

   `TYPESAFE_MODEL` is optional; the default is pinned to `jev-1.14.0`. Another model ID or alias
   supported by your account can be set here. See [models](https://docs.typesafe.ai/models).
3. Rebuild and install with `./gradlew :app:installDebug`.
4. Describe a coffee problem, for example `에스프레소가 시고 18초 만에 추출돼요.`, then tap **진단하기**.

Each diagnosis turn sends `POST https://api.typesafe.ai/v1/systemone` with bearer authentication.
Three independent Choice questions classify coffee relevance, brewing method, and the current
taste. The state contains the original description, the known brewing method, the current button
event, and up to six earlier events. The app validates the returned choices, numeric confidence,
and complete probability distributions before using the result. Unknown or low-confidence
classifications show method/taste pickers. Explicit selections and the latest feedback take
precedence over older descriptions. **처음부터** clears the session without a network call.

Jev selects among espresso, pour-over, French press, drip, and cold brew, and sour, bitter, weak,
astringent, flat, or balanced taste. Kotlin code turns those decisions into localized diagnosis
and recipe cards, an optional espresso time slider, and taste feedback controls. Advice comes
from `values/strings.xml` and `values-ko/strings.xml`; Jev does not write new advice or generate
arbitrary component layouts. Long screens can scroll.

The default confidence floor is `0.6` in `JevAgent`. This is a sample routing rule, not an evaluated
quality guarantee. TypeSafe notes that English is its strongest language and recommends testing
other languages on your own data. Check Korean descriptions with your account before relying on
the classifications. A new user action cancels a pending request; HTTP errors and malformed
responses show localized errors without automatic retries. As with the Claude sample, keys are
compiled into the APK for personal development; a distributed app should keep them on a server.

Run `./gradlew :app:connectedDebugAndroidTest :app:lintDebug` to check mode selection, the wire
contract, HTTP request/error/cancellation behavior, session routing, and every supported method
and taste screen in English and Korean. The Jev tests use local fixtures and interceptors and do
not contact TypeSafe or require an API key.
