# StructLens

**Structural Intelligence for Everyone.**

In many parts of the world, families build and expand their homes without access to structural
engineering expertise. StructLens is a Kotlin Multiplatform app that guides a homeowner through a
preliminary structural screening and explains what a professional should verify first.

> StructLens provides preliminary structural screening and educational guidance. It does not certify
> structural safety or replace an on-site assessment by a qualified structural engineer. Its rules are a
> prototype and have not been validated by independent professionals.

One codebase runs on Android, Desktop (JVM) and iOS. The domain model, the rule engine, persistence and
the whole user interface are shared Kotlin. Platform code is limited to the launchers, the camera and
photo picker, the locale switch and the storage of the provider key.

## Why

A homeowner who sees a crack, or who added a storey years ago, usually has two options: ignore it or pay
for an inspection without knowing whether it is needed. StructLens sits before that decision. It never
answers "is my house safe?". It answers "what should a professional look at first, and what is still
unknown?", and it shows where every statement came from.

## How it works

```
Photos / answers ──► AI agent ──(typed tools)──► Domain state ──► Rule engine ──► Findings ──► Report
                        ▲                            │
                        └──── reads state, asks ─────┘
```

**The AI proposes, the engine decides.** A model can only call typed tools that record the quality of a
photograph, an observation, or an answer. Findings and priorities come exclusively from deterministic
Kotlin rules, so the same assessment always gives the same result and a model cannot declare a building
safe. Unknown information stays unknown and is never read as good news.

The method, the full list of rules and what each rule does **not** conclude are in
[docs/METHODOLOGY_AND_SAFETY.md](docs/METHODOLOGY_AND_SAFETY.md). The architecture and decision log are
in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), and what the model can and cannot do is in
[docs/AI_AGENT.md](docs/AI_AGENT.md).

## The flow

1. **Profile.** The owner describes the building. Every question accepts "Not sure".
2. **Inspection.** The app asks for one photograph at a time, following the inspection plan, and keeps
   an interview log. With a provider key, the owner can send a photo for analysis and answer follow-up
   questions.
3. **Findings.** The rule engine turns everything recorded into findings with a review priority.
4. **Report.** Counts per priority, ordered next steps, what is still unknown, and the limits.

If a sign of possible immediate danger is reported, the inspection stops asking for photographs and shows
conservative safety guidance instead.

## What works today

In the app:

- Welcome screen, list of assessments, and the four-step flow above, in a phone layout and a wide layout
  with a navigation rail.
- A deterministic rule engine with 17 rules. Each finding has a review priority, competing hypotheses,
  limitations, what is still missing, and a trace of where it came from.
- Photos can be imported and viewed. Location and other metadata are stripped in pure Kotlin before a
  photo is stored. JPEG, PNG and WebP are accepted.
- The inspection plan shows which photographs are still needed and which need a retake.
- A safety interrupt screen that replaces the inspection when immediate danger was reported.
- Settings for the AI provider key, the model and a privacy option, plus deleting all saved assessments.
- A built-in demo case, labelled as synthetic data, that shows the whole flow without a key.
- Assessments saved as one JSON file each, with their photos in a folder next to it.
- English and Spanish, switchable at runtime. Findings are written by the rule engine and are shown in
  English for now.

AI analysis:

- The agent talks to OpenRouter and is reachable once a key is entered in Settings. A photo is sent only
  after the owner agrees for that photo, and the interview only after the owner agrees to share answers.
- The model can only propose typed tool calls. Every call is validated; a call that tries to set a
  priority or declare the building safe is rejected. Details are in [docs/AI_AGENT.md](docs/AI_AGENT.md).
- Without a key, photos are stored unreviewed, no questions are asked, and the app says so. The rule
  engine then reports that the photographs have not been reviewed.
- **Live analysis has been run once, in a limited way.** The automated tests replace the network with a
  mock. One run against the real OpenRouter API is recorded in
  [docs/AI_AGENT.md](docs/AI_AGENT.md#recorded-live-run): on 2026-11-30 the opt-in test completed a photo
  turn and an interview turn on the JVM with `anthropic/claude-haiku-5.5`, using an image drawn by the
  test, not a photo of a real building. That record does not cover real building photos, replies in
  Spanish, the explanation turn, or the Android and iOS network engines.

Known limits of this build are listed in [docs/AI_AGENT.md](docs/AI_AGENT.md); the most visible ones are
that the key is not persisted on iOS and is stored unencrypted, readable only by the current user, on
Desktop.

## Run it

All commands are run from the repository root after a clean clone.

### Requirements

| For | You need |
| --- | --- |
| Everything | JDK 17. The Gradle wrapper downloads Gradle 9.7.1 itself. |
| Android | Android SDK with platform 37, and `ANDROID_HOME` set or a `local.properties` file with `sdk.dir`. Minimum Android version: API 24. |
| iOS simulator | macOS with Xcode and an iOS simulator runtime. Built here with Xcode 27.2. |

The first build downloads Gradle, the Kotlin/Native compiler and all dependencies, so it needs a network
connection and takes several minutes. First-build times from a clean clone were not measured. The one
figure observed during development: the first iOS build took more than ten minutes on an Apple M5,
most of it linking the Kotlin framework; later builds are much faster.

### Tests

```
./gradlew :shared:jvmTest
```

Runs the shared test suite on the JVM: 201 tests at the time of writing. It includes 14 user-interface
tests that drive the real app without a window, so they also run on a machine with no display.

### Desktop

```
./gradlew :desktopApp:run
```

Assessments are stored in `~/.structlens/assessments`.

### Android

Start an emulator or connect a device with USB debugging, then:

```
./gradlew :androidApp:installDebug
```

Open "StructLens" from the launcher. To only build the APK, run `./gradlew :androidApp:assembleDebug`.

### iOS simulator

Replace the device name with one listed by `xcrun simctl list devices available`.

```
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -sdk iphonesimulator -destination 'platform=iOS Simulator,name=iPhone 18 Pro Max' \
  -derivedDataPath iosApp/build build

xcrun simctl boot "iPhone 18 Pro Max"
open -a Simulator
xcrun simctl install booted iosApp/build/Build/Products/Debug-iphonesimulator/StructLens.app
xcrun simctl launch booted io.github.jerrycode777.structlens
```

Xcode calls Gradle during the build to compile the shared Kotlin framework, so JDK 17 must be on the
path. You can also open `iosApp/iosApp.xcodeproj` in Xcode and press Run.

### iOS simulator UI tests

The Xcode project has a small XCUITest target that taps through the real app on a simulator:

```
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -sdk iphonesimulator -destination 'platform=iOS Simulator,name=iPhone 18 Pro Max' \
  -derivedDataPath iosApp/build
```

It runs three tests: the demo case with its findings and read-only inspection; a new assessment from the
profile to the inspection; and choosing a photo from the library, which must be stored as "not reviewed"
and open in the evidence viewer. The tests find controls by their English text, so the simulator has to
be set to English. The photo test is skipped with a message when the simulator's photo library is empty.
Each run leaves assessments named "Untitled building" in the simulator app.

### What was verified, and what was not

| Step | Status |
| --- | --- |
| `:shared:jvmTest` | Verified: all 201 tests pass, including the headless UI tests, which reach every screen and exercise both the wide and the narrow layout. The same task also passed in CI on `ubuntu-latest`, without a display. |
| Desktop | Compiles (`:desktopApp:compileKotlin`). The shared UI is exercised by the headless tests; launching the window with `:desktopApp:run` was not re-checked for this README. |
| Android | The debug APK builds (`:androidApp:assembleDebug`). Installing and launching on a device was not re-checked for this README. |
| iOS simulator | Verified on an iPhone 18 Pro Max simulator (iOS 27.0): the app builds, installs and launches, and the XCUITest target above passes. It covers welcome, the demo case's findings and inspection, a new assessment through the profile to the inspection, the system photo picker, importing a library photo as "not reviewed", and the evidence viewer. The app icon was checked on the home screen. Not exercised on iOS: the camera (the simulator has none), settings and saving a key, the report, Spanish, and the wide layout. |
| Photo metadata on iOS | Verified once by hand: a simulator sample photo with camera make and model, a date, a GPS block, XMP and Photoshop/IPTC segments was imported through the picker; the copy StructLens stored contained only the image data and its colour profile, and the image data was byte-identical to the original. |
| iOS device | Not verified. No signing team is configured in the Xcode project. |
| Live AI analysis | One recorded run of the opt-in JVM test against the real API, on a drawn test image; see [docs/AI_AGENT.md](docs/AI_AGENT.md#recorded-live-run). Not covered by that record: real building photos, and live turns started from the app on any platform. |
| Clean clone | Not verified. All checks ran in a working copy with warm Gradle caches. |

### Try the demo case without an AI key

On the welcome screen choose **Explore the demo case**. It opens a synthetic two-storey home with an
unassessed added storey, a wall crack and an unclear column photo. You can walk through its inspection
(the photos still needed and a recorded interview), open its evidence, and read the findings and the
report the rule engine produces. The demo is read-only and labelled as synthetic data on every screen
that shows it; it does not describe a real building or a live AI analysis.

You can also create your own assessment without a key: the profile, the photo import, the findings and
the report all work. Photos are then stored without being reviewed.

### Add an AI key

StructLens never ships a key. To enable AI analysis, open **Settings**, paste your own
[OpenRouter](https://openrouter.ai) key under "Your AI provider key" and save it. The key stays on the
device and is never written to this repository.

- **Model.** Leave the model field empty to use the default (`anthropic/claude-haiku-5.5`), or enter any
  OpenRouter model id that accepts images and tool calls.
- **Privacy.** "Only use providers that do not keep my data" is on by default. With it, a model that has
  no such provider fails instead of being routed elsewhere.
- **Consent.** Nothing is sent when a photo is added. Each photo is sent only when you choose "Send this
  photo for analysis" for it.

To check a key against the real API from the command line, without the app:

```
OPENROUTER_API_KEY=your-key ./gradlew :shared:jvmTest --tests '*LiveOpenRouterSmokeTest*' --rerun-tasks
```

Without the variable this test passes without doing anything. It uses a drawing, not a photo of a real
building, and it uses provider credit.

## Shared code

Measured, not estimated. Kotlin lines per source set, counted with:

```
for d in shared/src/commonMain shared/src/androidMain shared/src/jvmMain shared/src/iosMain \
         shared/src/commonTest shared/src/jvmTest androidApp/src desktopApp/src; do
  printf "%-26s %5s lines %3s files\n" "$d" \
    "$(find "$d" -name '*.kt' -exec cat {} + | wc -l | tr -d ' ')" \
    "$(find "$d" -name '*.kt' | wc -l | tr -d ' ')"
done
find iosApp -name '*.swift' -exec cat {} + | wc -l
```

Result at commit `4106c66` (lines include blank lines and comments):

| Source set | Kotlin lines | Files | What it contains |
| --- | ---: | ---: | --- |
| `shared/src/commonMain` | 10,251 | 79 | Domain, rule engine, agent, provider client, storage, evidence, all UI |
| `shared/src/androidMain` | 113 | 3 | Camera launcher, locale switch, key storage in the Android Keystore |
| `shared/src/jvmMain` | 92 | 3 | Camera launcher (none on desktop), locale switch, key storage in a user-only file |
| `shared/src/iosMain` | 49 | 4 | Camera launcher, locale switch, in-memory key storage, `MainViewController` |
| `androidApp` | 33 | 1 | `MainActivity` |
| `desktopApp` | 91 | 2 | `main()`, the window and its icon |
| **Production Kotlin** | **10,629** | **92** | |
| `shared/src/commonTest` | 4,530 | 26 | Shared tests, including the UI tests |
| `shared/src/jvmTest` | 316 | 4 | JVM-only tests |

`commonMain` holds 10,251 of the 10,629 production Kotlin lines: **96.4%**. The iOS launcher adds 30 lines
of Swift. Of the 4,846 lines of tests, 4,530 (93.5%) are in `commonTest` and run against the same shared
code.

## Project layout

- `shared/` — Kotlin Multiplatform module for android, jvm, iosArm64 and iosSimulatorArm64.
  - `core/domain` — immutable, serializable model.
  - `core/assessment` — rule engine, rules, inspection plan, report, contradiction detection.
  - `core/knowledge` — published references, cited by title and publisher only.
  - `core/storage` — JSON file per assessment and the observable app state.
  - `core/evidence` — photo import and metadata stripping.
  - `core/agent` — AI agent port, turn loop, validated tools, the OpenRouter client and key settings.
  - `designsystem`, `features/*` — shared Compose Multiplatform UI.
- `androidApp/`, `desktopApp/`, `iosApp/` — launchers that call the shared `App()`.
- `docs/` — architecture, methodology and the AI agent.

## Development

```
./gradlew spotlessApply    # format with ktlint, official Kotlin style
./gradlew spotlessCheck    # check formatting
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
