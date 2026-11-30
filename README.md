# StructLens

**Structural Intelligence for Everyone.**

In many parts of the world, families build and expand their homes without access to structural
engineering expertise. StructLens is a Kotlin Multiplatform app that guides a homeowner through a
preliminary structural screening and explains what a professional should verify first.

> StructLens provides preliminary structural screening and educational guidance. It does not certify
> structural safety or replace an on-site assessment by a qualified structural engineer. Its rules are a
> prototype and have not been validated by independent professionals.

One codebase runs on Android, Desktop (JVM) and iOS. The domain model, the rule engine, persistence and
the whole user interface are shared Kotlin; each platform adds only a launcher of a few lines.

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
in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## What works today

In the app, on all three platforms:

- Welcome screen, list of assessments, and a building profile form where every question can stay unknown.
- A deterministic rule engine with 17 rules that turns the profile and recorded observations into
  findings with a review priority, competing hypotheses, limitations and what is still missing.
- A findings screen and a report screen: counts per priority, ordered next steps, unknowns, limitations.
- A built-in demo case, labelled as synthetic data.
- Assessments saved as one JSON file each; the same file is the storage and the portable format.
- English and Spanish, switchable at runtime.

Implemented and tested in shared code, but **not yet reachable from the user interface**:

- Photo import that strips metadata (location, device) in pure Kotlin before a photo is stored.
- The AI agent loop: a provider-agnostic port, a validated tool set that rejects any attempt to set a
  priority or declare the building safe, and a scripted agent used by tests.
- The inspection plan (which photographs are still needed and why), the interview log, and contradiction
  detection between owner statements and observations.

Not available yet:

- **No AI provider is connected.** There is no network code and no place to enter a key, so no live AI
  analysis happens. Everything the app shows today comes from the profile, the demo case and the rules.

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

Runs the shared test suite (141 tests at the time of writing) on the JVM.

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

### What was verified, and what was not

| Step | Status |
| --- | --- |
| `:shared:jvmTest` | Verified: all tests pass. |
| Desktop | Compiles (`:desktopApp:compileKotlin`). Launching with `:desktopApp:run` was not re-checked for this README. |
| Android | The debug APK builds (`:androidApp:assembleDebug`). Installing and launching on a device was not re-checked for this README. |
| iOS simulator | Verified with the commands above: builds, installs and shows the welcome screen. Navigation beyond the first screen, the camera and the photo picker were not exercised. |
| iOS device | Not verified. No signing team is configured in the Xcode project. |
| Clean clone | Not verified. All checks ran in a working copy with warm Gradle caches. |

### Try the demo case without an AI key

No key is needed for anything the app does today. On the welcome screen choose **Explore the demo case**.
It opens a synthetic two-storey home with an unassessed added storey, a wall crack and an unclear column
photo, and shows the findings and the report the rule engine produces for it. The case is labelled as
synthetic data; it does not describe a real building or a live AI analysis.

### Add an AI key

Not available yet. The design is that the user supplies their own provider key at runtime and that no key
is ever bundled with the app or committed to this repository; the screen and the provider connection for
it are not merged.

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

Result at commit `cd508ee` (lines include blank lines and comments):

| Source set | Kotlin lines | Files | What it contains |
| --- | ---: | ---: | --- |
| `shared/src/commonMain` | 7,539 | 57 | Domain, rule engine, agent, storage, evidence, all UI |
| `shared/src/androidMain` | 24 | 2 | Camera launcher, locale switch |
| `shared/src/jvmMain` | 20 | 2 | Camera launcher (none on desktop), locale switch |
| `shared/src/iosMain` | 42 | 3 | Camera launcher, locale switch, `MainViewController` |
| `androidApp` | 14 | 1 | `MainActivity` |
| `desktopApp` | 21 | 1 | `main()` and the window |
| **Production Kotlin** | **7,660** | **66** | |
| `shared/src/commonTest` | 3,218 | 20 | Shared tests |
| `shared/src/jvmTest` | 35 | 1 | One JVM-only test |

`commonMain` holds 7,539 of the 7,660 production Kotlin lines: **98.4%**. The iOS launcher adds 30 lines
of Swift. Of the 3,253 lines of tests, 3,218 (98.9%) are in `commonTest` and run against the same shared
code on every target.

## Project layout

- `shared/` — Kotlin Multiplatform module for android, jvm, iosArm64 and iosSimulatorArm64.
  - `core/domain` — immutable, serializable model.
  - `core/assessment` — rule engine, rules, inspection plan, report, contradiction detection.
  - `core/knowledge` — published references, cited by title and publisher only.
  - `core/storage` — JSON file per assessment and the observable app state.
  - `core/evidence` — photo import and metadata stripping.
  - `core/agent` — AI agent port, turn loop and validated tools.
  - `designsystem`, `features/*` — shared Compose Multiplatform UI.
- `androidApp/`, `desktopApp/`, `iosApp/` — launchers that call the shared `App()`.
- `docs/` — architecture and methodology.

## Development

```
./gradlew spotlessApply    # format with ktlint, official Kotlin style
./gradlew spotlessCheck    # check formatting
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
