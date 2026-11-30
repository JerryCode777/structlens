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

Three Gradle modules plus an Xcode project; boundaries inside `shared` are packages, not modules.

| Module | Role |
| --- | --- |
| `shared` | Domain, rule engine, agent orchestration, persistence, shared Compose UI |
| `androidApp` | Launcher, camera and permissions |
| `desktopApp` | Launcher, file picker |
| `iosApp` | Xcode project that hosts the shared `App()` through `MainViewController` |

Targets of `shared`: android, jvm, iosArm64, iosSimulatorArm64. The iOS targets produce the
`Shared` framework used by `iosApp`, which also proves that shared code has no JVM-only dependency.

## Packages in `shared`

- `core/domain` — `BuildingAssessment` aggregate, profile, evidence, observations, findings.
- `core/assessment` — `AssessmentRule`, `StructuralRuleEngine` and the preliminary rules, plus three
  pure functions built on them: `inspectionPlanFor` (which photos are still needed),
  `buildAssessmentReport` (counts, ordered actions, unknowns, limitations) and the
  `RegionalAssessmentStrategy` seam for region-specific rules.
- `core/knowledge` — small catalogue of published references, cited by title and publisher only.
- `core/storage` — one JSON file per assessment, plus `AssessmentStore`, the observable app state.
- `core/evidence` — photo import next to the assessment file, metadata stripping in pure Kotlin, and
  the photo picker port (the only part with platform code).
- `core/agent` — provider-agnostic `VisionAgent` port, the `InspectionAssistant` turn loop, and a
  validated tool set. Tool calls that set a priority or declare the building safe are rejected.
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

## SOLID in this codebase

| Principle | Where it shows | Known gap |
| --- | --- | --- |
| Single responsibility | Each rule is one object with one concern; `AssessmentCodec` only maps to and from JSON; `FileAssessmentRepository` only does file I/O | `AssessmentStore` holds state, creates ids and runs the engine; split if it grows |
| Open/closed | A new rule is a new `AssessmentRule` object; `StructuralRuleEngine` is not edited | The rule list in `PreliminaryRules.all` is edited by hand |
| Liskov substitution | Any `AssessmentRule` or `AssessmentRepository` can replace another; tests rely on it | None known |
| Interface segregation | Ports are small: `AssessmentRule` has one function, `AssessmentRepository` three | None known |
| Dependency inversion | `AssessmentStore` depends on the `AssessmentRepository` interface; platforms pass in only a directory path | `App.kt` is both the composition root and the navigation host |

Dependencies point inwards: `features` → `core/storage` → `core/assessment` → `core/domain`. Nothing in
`core/domain` imports Compose, I/O or networking.

## Phases

| Phase | Scope | Status |
| --- | --- | --- |
| 1. Requirements | Contest rules, product specification, MVP scope | Done |
| 2. Design | Architecture, domain model, visual design | Done |
| 3. Construction | Core rules, shared UI, AI agent and platform ports, built in parallel | In progress |
| 4. Integration | Merge the parallel work, wire inspection with photos and the agent | Pending |
| 5. Verification | Acceptance cases, cross-platform testing, convention review | Pending |
| 6. Delivery | README, essay, screencast, public repository, submission | Pending |
