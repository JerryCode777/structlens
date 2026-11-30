# StructLens

**Structural Intelligence for Everyone.**

In many parts of the world, families build and expand their homes without access to structural
engineering expertise. StructLens is a Kotlin Multiplatform app that guides a homeowner through a
preliminary structural screening using photographs and a short interview, and explains what should be
verified by a professional.

> StructLens provides preliminary structural screening and educational guidance. It does not certify
> structural safety or replace an on-site assessment by a qualified structural engineer.

Status: early development. This README will be completed with full per-platform instructions before
the contest submission.

## How it works

1. The owner describes the building; unknown answers stay unknown.
2. A multimodal AI model turns photographs and answers into typed observations.
3. A deterministic rule engine written in shared Kotlin turns observations into traceable findings:
   what was seen, possible explanations, what is unknown, and what to verify.

The AI never decides priorities. All rules live in `shared/src/commonMain` and run identically on every
platform.

## Run

Requirements: JDK 17, Android SDK (for Android).

```
./gradlew :shared:jvmTest            # rule engine tests
./gradlew :desktopApp:run            # desktop app
./gradlew :androidApp:installDebug   # Android app on a connected device or emulator
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
