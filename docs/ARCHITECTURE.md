# Architecture

## Principle: the AI proposes, the engine decides

```
Photos / answers ──► AI agent ──(typed tools)──► Domain state ──► Rule engine ──► Findings ──► Report
                        ▲                            │
                        └──── reads state, asks ─────┘
```

The model can only call typed tools that add evidence quality, observations and profile answers. Tool
input is validated by the domain. Findings and priorities are produced only by deterministic Kotlin rules,
so the same assessment always produces the same result and a model cannot declare a building safe.

## Modules

Three Gradle modules; boundaries inside `shared` are packages, not modules.

| Module | Role |
| --- | --- |
| `shared` | Domain, rule engine, agent orchestration, persistence, shared Compose UI |
| `androidApp` | Launcher, camera and permissions |
| `desktopApp` | Launcher, file picker |

Targets of `shared`: android, jvm, iosArm64, iosSimulatorArm64. The iOS targets are compiled to prove
that shared code has no JVM-only dependency.

## Packages in `shared`

- `core/domain` — `BuildingAssessment` aggregate, profile, evidence, observations, findings.
- `core/assessment` — `AssessmentRule`, `StructuralRuleEngine`, `PreliminaryRules`.
- `core/knowledge` (planned) — small curated catalogue of verified references.
- `core/agent` (planned) — provider-agnostic `VisionAgent` port, tool definitions, validation.
- `core/storage` (planned) — one JSON file per assessment.
- `features/*`, `designsystem` — shared UI.

Platform-specific code is limited to ports: photo capture/picking, audio, file locations, key storage.

## Decision log

1. **Few modules, clear packages.** Seven days and one developer; extra modules cost build time and
   give nothing a package boundary does not.
2. **Deterministic rule engine separate from the model.** Explainability, testability, safety.
3. **Ordered priorities with "no concerning indicators" last.** Missing information always outranks a
   favourable result.
4. **JSON file per assessment instead of a database.** The same file is the persistence format and the
   portable format to move an assessment from phone to desktop.
5. **User-supplied provider key plus labelled demo case.** No secret in the repo or the binaries, no
   hosted backend to keep alive, and judges can still run the full flow.
6. **AGP 9 KMP library plugin with separate app modules.** Follows the current official project shape.

## Plan

| Day | Goal |
| --- | --- |
| Nov 30 | Project, domain, rule engine, first shared screen on Android and Desktop |
| Dec 1 | Persistence, assessment list, profile form, navigation |
| Dec 2 | Photo capture/picking, evidence viewer, vision analysis into observations |
| Dec 3 | Adaptive interview with tool calling |
| Dec 4 | Report, building schematic, voice if the core flow is stable |
| Dec 5 | Cross-platform testing, error handling, polish |
| Dec 6 | README, essay, screencast |
| Dec 7 | Final checks and submission |
