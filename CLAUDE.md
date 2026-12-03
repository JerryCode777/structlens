# StructLens

AI-assisted preliminary structural screening for homes. Kotlin Multiplatform + Compose Multiplatform.
Entry for the Kotlin Student Coding Competition (deadline: 7 Dec 2026, 23:59 CET). Individual entry.

## Non-negotiable product rules

- StructLens never certifies safety. No safety scores, collapse probabilities or capacity estimates.
- The AI proposes, the Kotlin rule engine decides. Models may only add observations and answers through
  typed tools; findings and priorities come exclusively from `core/assessment` rules.
- Unknown stays unknown. Never fill missing owner information with assumptions.
- Every finding keeps its sources (owner declared / AI visual analysis / AI inference / rule engine).
- Demo data is always labelled as synthetic. Never present canned output as live AI analysis.
- No retrofit dimensions, steel quantities or executable construction advice.
- Never commit secrets. Provider keys are supplied by the user at runtime, never bundled.
- Do not invent citations, formulas or code requirements. Do not copy copyrighted standards into the repo.
  The Peru seismic zone table stays empty until the owner supplies and sources it.

## Contest scoring drives priorities

40% novelty, 40% KMP usage / shared Kotlin, 20% Kotlin coding conventions. So:

- Put everything possible in `shared/src/commonMain`. Platform code only for camera, microphone,
  file access and secure storage, behind interfaces.
- All project text, code and docs in English.
- Run `./gradlew spotlessApply` before committing (ktlint official style).

## Layout

- `shared/` — KMP module (android, jvm, iosArm64, iosSimulatorArm64). Package root
  `io.github.jerrycode777.structlens`.
  - `core/domain` — immutable, serializable model, including the interview log.
  - `core/assessment` — deterministic rule engine and rules, inspection plan, report model,
    contradiction detection, regional strategy seam.
  - `core/knowledge` — published references, cited by title and publisher only.
  - `core/storage` — one JSON file per assessment (`AssessmentCodec`, `FileAssessmentRepository`),
    plus `AssessmentStore`, the app state every screen observes. Change stored assessments through
    `AssessmentStore.update(id) { ... }`, never by saving a whole copy captured earlier.
  - `core/evidence` — photo import, metadata stripping (allowlist), thumbnails, photo picker port.
  - `core/agent` — provider-agnostic agent port, turn loop, validated tools, OpenRouter adapter,
    key settings. See `docs/AI_AGENT.md`.
  - `core/bundle` — portable assessment file with photos; imports always get fresh ids.
  - `core/voice` — dictation and read-aloud ports.
  - `core/demo` — labelled synthetic cases, one per kind of building and story.
  - `core/location` — divisions of Peru and the map outline (Natural Earth, public domain), map
    viewport and hit-testing. No addresses or coordinates are ever stored. See `docs/LOCATION.md`.
  - `designsystem`, `features/*` — shared Compose UI. `Navigation.kt` owns the back stack,
    `AppServices.kt` builds the dependencies, `App.kt` hosts them. Every assessment is walked
    through `features/path` (summary, step bar: photos, details, floor plan and drawings, findings,
    report); a new screen belongs to one of those steps, not beside them.
- `androidApp/`, `desktopApp/`, `iosApp/` (Xcode) — thin launchers that call `App()`.
- `docs/` — `ARCHITECTURE.md` (decisions, phases), `METHODOLOGY_AND_SAFETY.md`, `AI_AGENT.md`,
  `LOCATION.md`, `DEMO_SCRIPT.md`.

## Commands

- Tests (unit and headless UI): `./gradlew :shared:jvmTest`
- Desktop: `./gradlew :desktopApp:run`
- Android: `./gradlew :androidApp:installDebug`
- iOS simulator tests: see the `xcodebuild test` command in `README.md`
- Format: `./gradlew spotlessApply` · Check: `./gradlew spotlessCheck`

## Working rules

- Small verifiable increments; run tests and builds before claiming something works.
- Add a rule only together with its unit test in `commonTest`.
- A bug fix comes with a test that fails without it.
- If a UI flow or its English copy changes, update `AppFlowUiTest` in the same commit.
- No new dependency without a concrete need. No new Gradle module unless a boundary really requires it.
- Never push, publish or deploy without the owner's explicit approval.
- Commits carry the owner's git identity only. No co-author trailers or tool attribution.
