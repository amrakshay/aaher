# Changelog

All notable changes are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses
[semantic versioning](https://semver.org/).

The version lives in one place, the [`VERSION`](VERSION) file, which the Android build reads at
configure time, so the APK and the repository cannot ship disagreeing numbers.

## [Unreleased]

The repository is set up and builds; the app itself is a placeholder screen. Milestones are in
[docs/PLAN.md](docs/PLAN.md) §7.

### Added

- **The data layer (M1).** Room schema with a unique index on `(function, serial)`;
  `SerialAllocator`, which allocates and inserts in one transaction and retries a lost race
  rather than surfacing it; `Money`, which keeps amounts as integer paise and formats them in
  Indian grouping. 20 unit tests, including 50 concurrent allocations asserting that 1..50 are
  each used exactly once.
- Decisions 9-12: the launcher label is **आहेर**; the screen stays on during capture; the number
  is not spoken aloud; one phone per function.
- The product decisions, with the reasoning behind each ([docs/SPEC.md](docs/SPEC.md)):
  per-function numbering with a prefix written on the envelope, a "Cash — no envelope" entry that
  still takes a number, amounts entered in the app, no names typed during capture, local-only
  storage with CSV + ZIP export, and a **Keep / Retake / Cancel** review step after every shot.
- The engineering plan ([docs/PLAN.md](docs/PLAN.md)): Kotlin, Compose, CameraX and Room; amounts
  as integer paise; a unique index on `(function, serial)` so a double tap cannot produce two
  envelopes with the same number; the capture loop timing budget; milestones M0–M5.
- The screen designs as one HTML page ([docs/mocks/](docs/mocks/index.html)), with the capture
  loop clickable.
- A Gradle build that produces a debug APK, a first unit test, CI, and a tag-driven release
  workflow.
- CI asserts the APK requests **no** `INTERNET`, `ACCESS_NETWORK_STATE` or storage permission, so
  "fully offline" is checked on every build rather than stated in the README.
