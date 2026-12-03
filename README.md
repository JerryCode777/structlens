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
photo picker, the locale switch, voice and the storage of the provider key.

## Screens

Real screens of the shared UI running in the **iOS simulator** (iPhone 18 Pro Max), captured through the
project's UI test target. They show the built-in demo case, which is synthetic. The same Compose code
draws these screens on Android and Desktop.

| Welcome | Findings | Inspection | Evidence | Report |
| --- | --- | --- | --- | --- |
| ![Welcome screen on iOS](docs/images/ios-welcome.png) | ![Findings of the demo case on iOS](docs/images/ios-findings.png) | ![Inspection of the demo case on iOS](docs/images/ios-inspection.png) | ![Evidence viewer on iOS](docs/images/ios-evidence.png) | ![Report on iOS](docs/images/ios-report.png) |
| The demo sketch and the two ways in. | A review priority, never a safety score, and the building sketch. | Photos taken, the next photo the plan asks for, and the interview. | An illustration of the synthetic demo, labelled as not a photo, with what was observed. | Counts per priority and the ordered next steps. |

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

**Three layers.** The rules are organised so that the tool works anywhere and can be made local. A
common core holds the signs and the owner questions that apply in any country, such as new damage, a
removed wall, the ground beside the building or added weight. A second layer follows how the home is
built: an adobe or plain brick home is asked for different photographs than one with columns and beams.
A third layer is for local context, where a rule tied to a territory and its published sources plugs in.
Peru is the first one and, in this version, only as a mechanism: its seismic zone table is empty until
its values are verified, so the report states no zone. With an unknown location the first two layers work
on their own. The core does not implement any country's standards. What is asked about the place, and
what is deliberately not stored, is in [docs/LOCATION.md](docs/LOCATION.md).

The method, the full list of rules and what each rule does **not** conclude are in
[docs/METHODOLOGY_AND_SAFETY.md](docs/METHODOLOGY_AND_SAFETY.md). The architecture and decision log are
in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), and what the model can and cannot do is in
[docs/AI_AGENT.md](docs/AI_AGENT.md).

## The flow

Every assessment is one path of five steps, shown in a step bar on each of its screens, with a summary
that says which step comes next:

1. **Photos.** The app asks for one photograph at a time, following the inspection plan, and keeps an
   interview log. With a provider key, the owner can send a photo for analysis and answer follow-up
   questions. Before the first photo the step shows only the photo to take.
2. **Details.** The owner describes the building: material, storeys, where it is, and what only the owner
   knows. Every question accepts "Not sure".
3. **Floor plan and drawings.** Optional: a plan drawn by hand, and photos of the building's drawings.
4. **Findings.** The rule engine turns everything recorded into findings with a review priority.
5. **Report.** Counts per priority, ordered next steps, the declared location, what is still unknown, and
   the limits.

If a sign of possible immediate danger is reported, the inspection stops asking for photographs and shows
conservative safety guidance instead.

## What works today

In the app:

- Welcome screen, list of assessments, and the five-step path above with its summary, in a phone layout
  and a wide layout with a navigation rail.
- A deterministic rule engine with 30 rules. Each finding has a review priority, competing hypotheses,
  limitations, what is still missing, and a trace of where it came from.
- Four of those rules work from what the owner knows and a photo does not show, asked in an optional
  section of the profile: damage that is new or followed an event, a wall or support that was removed,
  the ground the building stands on, and weight that was added. "Not sure" never produces one of these
  findings; it is listed in the report as unknown.
- Five more rules work from yes / no / not sure questions about where the building stands: flooding or a
  river nearby, asked of every building, and timber touching the ground, the base of earthen walls, a
  heavy roof on earthen walls and rust near the sea, asked when the declared kind of land or material
  calls for them. Only a "yes" produces a finding.
- The place is picked offline: a country, and for Peru a department on a tappable map or from a list, and
  a province. No address and no coordinates are stored.
- A floor plan drawn by hand on a whiteboard (pen, line, rectangle, eraser, words, a street mark, zoom and
  pan). What the drawing shows is proposed by an AI model through a closed tool, or by the app's own
  geometry without AI, drawn over the ink, corrected by the owner and used only once confirmed. One rule
  reads the confirmed plan: outline, inward corners, wall length in each direction, where the walls sit and
  how much of each side has no wall, with four screening findings whose thresholds are StructLens's own
  and unvalidated.
- The building's drawings, attached as photos of each sheet and kept apart from the evidence photos. The
  report lists them for the professional; an optional AI reading says only what kind of sheet each one
  is and what it shows, never a value from it. PDF files are not accepted yet.
- A sketch of what is known about the home, drawn as a small 3D scene that can be turned: a crisp line
  was seen in a photo, a dotted one was declared, a dashed one is unknown, and each finding is pinned on
  it. It takes its outline from the plan the owner drew, when there is one. It is not a survey or a
  structural model, and says so.
- A 3D model of the home raised from the confirmed plan: walls with their doors and windows, columns and
  storeys, drawn by a small 3D pipeline written in shared Kotlin on a Compose canvas. It can be turned,
  zoomed, lifted apart, cut away and reduced to its structure. Whatever was not drawn or declared is
  translucent and named as unknown; the model is not a survey and says so.
- Photos can be imported and viewed. Location and other metadata are stripped in pure Kotlin before a
  photo is stored. JPEG, PNG and WebP are accepted.
- The inspection plan shows which photographs are still needed and which need a retake.
- A safety interrupt screen that replaces the inspection when immediate danger was reported.
- Settings for the AI provider key, the model and a privacy option, plus deleting all saved assessments.
- Ten built-in demo cases, each labelled as synthetic data, that show the whole flow without a key: from
  a one-storey adobe home and a timber home on posts to a five-storey building over shops, including one
  where the rules find nothing to report and one where almost nothing is known.
- Assessments saved as one JSON file each, with their photos in a folder next to it.
- An assessment can be saved as a single file with its photos and imported on another device. The demo
  case is not exported or imported.
- The report can be exported as a page that opens in any browser, to print or save as PDF. Photos are
  not included in it.
- "Ask about this finding": with a key, the assistant explains what the rule engine recorded for a
  finding. It cannot change the finding or its priority.
- Voice, where the platform offers it: dictating an answer through the Android system dialog, and
  reading the assistant's reply aloud on Android and iOS. Desktop has neither. This code is compiled on
  every platform but has not been exercised on a device.
- English and Spanish, switchable at runtime. The switch covers the interface and everything the rule
  engine writes: findings, photo requests, the report and the demo case. Rule ids, priorities and the
  order of findings are the same in both languages.

AI analysis:

- The agent talks to OpenRouter and is reachable once a key is entered in Settings. A photo is sent only
  after the owner agrees for that photo, and the interview only after the owner agrees to share answers.
- The model can only propose typed tool calls. Every call is validated; a call that tries to set a
  priority or declare the building safe is rejected. Details are in [docs/AI_AGENT.md](docs/AI_AGENT.md).
- Without a key, photos are stored unreviewed, no questions are asked, and the app says so. The rule
  engine then reports that the photographs have not been reviewed.
- **Live analysis has been run a few times, in a limited way.** The automated tests replace the network
  with a mock. The runs against the real OpenRouter API are recorded in
  [docs/AI_AGENT.md](docs/AI_AGENT.md#recorded-live-run). On 2026-11-30, with
  `anthropic/claude-haiku-5.5`, the opt-in JVM test completed a photo turn and an interview turn on an
  image drawn by the test; a second run added an explanation of a finding answered in Spanish; a third
  confirmed two fixes made after reading that explanation. The same day one real photo analysis was made
  from the Android app on an emulator, through the consent card, with a key saved in Settings.
  Not covered by any live run: photos of real buildings, the iOS network engine, and live turns started
  from the Desktop app.

Known limits of this build are listed in [docs/AI_AGENT.md](docs/AI_AGENT.md); the most visible ones are
that the key is not persisted on iOS and is stored unencrypted, readable only by the current user, on
Desktop.

## Known limitations

These are limits of the current design, not bugs waiting for a fix.

- **The rules are a prototype.** They have not been validated by independent structural engineers or
  against real buildings.
- **No run on a physical device.** Everything was exercised on an Android emulator, an iOS simulator and
  a Mac. Windows and Linux desktops were not tried beyond the tests passing on Linux in CI.
- **Voice is unverified.** Dictation and read-aloud are compiled on every platform but have not been
  tried on a device. Desktop has neither, and iOS has read-aloud only. On Android, if the system closes
  the app while the dictation dialog is open, the dictated text is lost.
- **The provider key is not kept on iOS.** It lives in memory and has to be entered again after the app
  restarts. On Desktop it is stored in a file only the current user can read, not encrypted. On Android
  it is encrypted with a key held by the Android Keystore.
- **An assessment file has a size limit.** Photos are stored at full size, and one exported file can
  carry roughly 48 MB of them. When they do not fit, the export carries reduced copies (at most 2048
  pixels on the longest side) and says so; if even those do not fit, the assessment cannot be exported
  as one file.
- **Photo formats.** JPEG, PNG and WebP are accepted; HEIC is rejected. A PNG or WebP that depends on an
  embedded orientation tag is stored without it and may show rotated; photos from a camera are JPEG and
  keep their orientation.
- **Recorded words are not translated.** Switching the language rewrites what the rule engine writes,
  but not what was recorded: the owner's answers and the assistant's observations stay in the language
  they were written in, so a finding built on an observation can show a Spanish title over an English
  description. The published references keep their original titles.
- **The Spanish engine text has not been reviewed by a second reader.** It is checked by tests for
  completeness and for wording that reads as a verdict, not for style.
- **Live AI analysis is lightly exercised.** See "What works today"; no photo of a real building has been
  analysed.

## Run it

All commands are run from the repository root after a clean clone.

### Requirements

| For | You need |
| --- | --- |
| Everything | JDK 17. The Gradle wrapper downloads Gradle 9.7.1 itself. |
| Android | Android SDK with platform 37, and `ANDROID_HOME` set or a `local.properties` file with `sdk.dir`. Minimum Android version: API 24. |
| iOS simulator | macOS with Xcode and an iOS simulator runtime. Built here with Xcode 27.2. |

The first build downloads Gradle and all dependencies, so it needs a network connection. Measured once
on an Apple M5 from a fresh clone with an empty Gradle cache (the Kotlin/Native compiler was already
downloaded, so add its download on a new machine):

| Step, in this order | Time |
| --- | --- |
| `./gradlew :shared:jvmTest` (first command, downloads everything) | 9 min 32 s |
| `./gradlew :androidApp:assembleDebug` | 1 min 49 s |
| `./gradlew :androidApp:installDebug` | 4 s |
| iOS simulator build with `xcodebuild` | 6 min 27 s |
| iOS simulator UI tests with `xcodebuild test` | 2 min 45 s |

Later builds are much faster.

### Tests

```
./gradlew :shared:jvmTest
```

Runs the shared test suite on the JVM: 836 tests at commit `985c89e`. The `ui` test package holds 87 of
them: user-interface tests that drive the real app or one of its components without a window, so they
also run on a machine with no display. Some of them run with an analysis in progress, using a scripted
agent in place of the provider.

### Desktop

```
./gradlew :desktopApp:run
```

Assessments are stored in `~/.structlens/assessments`.

Packaging an installer is optional; running the app needs only the command above.
`./gradlew :desktopApp:packageDmg` (or `packageMsi`, `packageDeb` on their platforms) refuses to run on a
Homebrew JDK. Use another JDK 17 distribution such as Temurin for packaging, or add
`-Pcompose.desktop.packaging.checkJdkVendor=false` as a workaround. With that flag the macOS `.dmg` was
produced on a Homebrew JDK; the packaged app was not launched, and Windows and Linux packaging were not
tried.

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

xcrun simctl boot "iPhone 18 Pro Max"   # prints an error if it is already booted; that is harmless
open -a Simulator
xcrun simctl install booted iosApp/build/Build/Products/Debug-iphonesimulator/StructLens.app
xcrun simctl launch booted io.github.jerrycode777.structlens
```

Xcode calls Gradle during the build to compile the shared Kotlin framework, so JDK 17 must be on the
path. You can also open `iosApp/iosApp.xcodeproj` in Xcode and press Run. The app icon is drawn from
the same geometry as the desktop icon.

### iOS simulator UI tests

The Xcode project has a small XCUITest target that taps through the real app on a simulator:

```
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -sdk iphonesimulator -destination 'platform=iOS Simulator,name=iPhone 18 Pro Max' \
  -derivedDataPath iosApp/build
```

It runs four tests: the demo case with its findings and read-only inspection; a new assessment from the
profile to the inspection; choosing a photo on the welcome screen, which must open the photo library
without any form first; and choosing a photo from the library, which must be stored as "not reviewed"
and open in the evidence viewer. The tests find controls by their English text, so the simulator has to
be set to English. The photo test is skipped with a message when the simulator's photo library is empty.
Each run leaves assessments named "Untitled building" in the simulator app.

### What was verified, and what was not

Every command in this section was run once from a fresh clone in an empty directory with an empty Gradle
cache, on macOS with an Apple M5, JDK 17 and Xcode 27.2. That pass was made on an earlier commit; since
then the checks repeated on every change are the test suite, the desktop and Android builds, and the iOS
compilation.

| Step | Status |
| --- | --- |
| `:shared:jvmTest` | Verified from the fresh clone: all tests pass, including the headless UI tests, which reach every screen and exercise both the wide and the narrow layout. The same task also passed in CI on `ubuntu-latest`, without a display. |
| Desktop | Verified from the fresh clone that `:desktopApp:run` starts the app and that it keeps running without errors. The window itself was not inspected; the shared UI is covered by the headless tests. |
| Desktop packaging | Not verified here. See the note under "Desktop". |
| Android | Verified from the fresh clone: `assembleDebug` builds the APK, `installDebug` installs it on a running emulator, and the app opens on the welcome screen. Nothing further was tapped on Android in this pass. |
| iOS simulator | Verified from the fresh clone on an iPhone 18 Pro Max simulator (iOS 27.0): the app builds, installs and launches, and the XCUITest target passes. It covers welcome, the demo case's findings and inspection, a new assessment through the profile to the inspection, the system photo picker, importing a library photo as "not reviewed", and the evidence viewer. The app icon was checked on the home screen. Not exercised on iOS: the camera (the simulator has none), settings and saving a key, the report, Spanish, and the wide layout. |
| Photo metadata on iOS | Verified once by hand: a simulator sample photo with camera make and model, a date, a GPS block, XMP and Photoshop/IPTC segments was imported through the picker; the copy StructLens stored contained only the image data and its colour profile, and the image data was byte-identical to the original. |
| iOS device | Not verified. No signing team is configured in the Xcode project. |
| Voice | Not verified on any device. The code compiles on all platforms. |
| Import and export, report export | Covered by shared tests of the file formats. Choosing and saving files through the platform dialogs was not exercised in this pass. |
| Live AI analysis | A few recorded runs against the real API; see "What works today" and [docs/AI_AGENT.md](docs/AI_AGENT.md#recorded-live-run). Not covered: photos of real buildings, the iOS network engine, live turns from the Desktop app. |
| Windows and Linux | Not verified, apart from the tests passing in CI on Linux. |

### Try the demo case without an AI key

On the welcome screen choose **See examples**. It leads to the example assessments on the list of
assessments. The first one is a synthetic two-storey home with an unassessed added storey, a wall crack
and an unclear column photo. You can walk through its steps (the photos still needed and a recorded
interview), open its evidence, and read the findings and the report the rule engine produces. Every
example is read-only and labelled as synthetic data on every screen that shows it; none describes a real
building or a live AI analysis.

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
cat iosApp/iosApp/*.swift | wc -l          # the iOS launcher
cat iosApp/iosAppUITests/*.swift | wc -l   # the iOS UI tests
```

Result at commit `985c89e` (lines include blank lines and comments):

| Source set | Kotlin lines | Files | What it contains |
| --- | ---: | ---: | --- |
| `shared/src/commonMain` | 33,389 | 177 | Domain, rule engine, agent, provider client, storage, evidence, all UI |
| `shared/src/androidMain` | 260 | 5 | Camera launcher, locale switch, key storage in the Android Keystore, voice |
| `shared/src/jvmMain` | 125 | 5 | Camera launcher (none on desktop), locale switch, key storage in a user-only file, voice (unavailable) |
| `shared/src/iosMain` | 144 | 6 | Camera launcher, locale switch, in-memory key storage, read-aloud, `MainViewController` |
| `androidApp` | 33 | 1 | `MainActivity` |
| `desktopApp` | 92 | 2 | `main()`, the window and its icon |
| **Production Kotlin** | **34,043** | **196** | |
| `shared/src/commonTest` | 18,950 | 85 | Shared tests, including the UI tests |
| `shared/src/jvmTest` | 1,024 | 10 | JVM-only tests |

`commonMain` holds 33,389 of the 34,043 production Kotlin lines: **98.1%**. The iOS launcher adds 30 lines
of Swift, and its UI tests 134 more. Of the 19,974 lines of Kotlin tests, 18,950 (94.9%) are in `commonTest`
and run against the same shared code.

The code was also scanned for the Kotlin coding conventions (public declarations without KDoc, constant
naming, wildcard imports, non-null assertions, over-long lines, leftover TODOs, files over 450 lines):
at the last full scan, across 176 Kotlin files, it reported nothing. The code has grown to 291 files since
then and the scan has not been repeated in full; by line count alone, seven production files are now over
450 lines (`AnnotatedPhoto.kt`, `InspectionScreen.kt`, `PeruDepartmentMap.kt`, `LocationPicker.kt`,
`FindingsScreen.kt`, `ReportScreen.kt` and `PathUi.kt`). Formatting is enforced by ktlint through Spotless.

## Project layout

- `shared/` — Kotlin Multiplatform module for android, jvm, iosArm64 and iosSimulatorArm64.
  - `core/domain` — immutable, serializable model.
  - `core/assessment` — rule engine, rules, inspection plan, context questions, report, contradiction
    detection and the regional strategy seam.
  - `core/knowledge` — published references, cited by title and publisher only.
  - `core/location` — the divisions of Peru as names, and the outline of its departments for the map.
  - `core/storage` — JSON file per assessment and the observable app state.
  - `core/evidence` — photo import and metadata stripping.
  - `core/agent` — AI agent port, turn loop, validated tools, the OpenRouter client and key settings.
  - `core/bundle` — one-file export and import of an assessment with its photos.
  - `core/voice` — ports for dictation and read-aloud, with per-platform implementations.
  - `core/demo` — the labelled synthetic cases.
  - `designsystem`, `features/*` — shared Compose Multiplatform UI: the path and its summary
    (`features/path`), the place picker (`features/location`), the building's drawings
    (`features/drawings`), the plan editor (`features/plan`) and the screens of each step. `App.kt` is
    the entry point, `AppScaffold.kt` and the `*Destinations.kt` files compose the screens,
    `Navigation.kt` holds the back stack and `AppServices.kt` builds the long-lived objects.
- `androidApp/`, `desktopApp/`, `iosApp/` — launchers that call the shared `App()`.
- `docs/` — architecture, methodology, the AI agent, location and context, and the screencast script.

## Development

```
./gradlew spotlessApply    # format with ktlint, official Kotlin style
./gradlew spotlessCheck    # check formatting
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
