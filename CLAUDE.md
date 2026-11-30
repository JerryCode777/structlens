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

## Contest scoring drives priorities

40% novelty, 40% KMP usage / shared Kotlin, 20% Kotlin coding conventions. So:

- Put everything possible in `shared/src/commonMain`. Platform code only for camera, microphone,
  file access and secure storage, behind interfaces.
- All project text, code and docs in English.
- Run `./gradlew spotlessApply` before committing (ktlint official style).

## Layout

- `shared/` — KMP module (android, jvm, iosArm64, iosSimulatorArm64). Package root
  `io.github.jerrycode777.structlens`.
  - `core/domain` — immutable, serializable model.
  - `core/assessment` — deterministic rule engine and rules.
  - `core/storage` — one JSON file per assessment (`AssessmentCodec`, `FileAssessmentRepository`),
    plus `AssessmentStore`, the app state every screen observes.
  - `core/demo` — labelled synthetic cases.
  - `designsystem`, `features/*` — shared Compose UI. `App.kt` owns navigation (a sealed `Screen`).
- `androidApp/`, `desktopApp/`, `iosApp/` (Xcode) — thin launchers that call `App()`.
- `docs/ARCHITECTURE.md` — architecture, decision log and plan.

## Commands

- Tests: `./gradlew :shared:jvmTest`
- Desktop: `./gradlew :desktopApp:run`
- Android: `./gradlew :androidApp:installDebug`
- Format: `./gradlew spotlessApply` · Check: `./gradlew spotlessCheck`

## Working rules

- Small verifiable increments; run tests and builds before claiming something works.
- Add a rule only together with its unit test in `commonTest`.
- No new dependency without a concrete need. No new Gradle module unless a boundary really requires it.
- Never push, publish or deploy without the owner's explicit approval.
- Commits carry the owner's git identity only. No co-author trailers or tool attribution.
