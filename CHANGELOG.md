# Changelog

All notable changes are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses
[semantic versioning](https://semver.org/).

The version lives in one place, the [`VERSION`](VERSION) file, which the Android build reads at
configure time, so the APK and the repository cannot ship disagreeing numbers.

## [Unreleased]

Nothing yet.

## [0.1.0] — 2026-12-06

First release. The app does the whole job and has been run at the scale of a real function —
205 envelopes on a modern emulator, 41 on an Android 7 one — and the minified release build
has been walked end to end. It has **not** been used at a real function on a real phone, which
is why this is 0.1.0 and not 1.0.0: sun readability, battery across an evening, and the blur
threshold against real envelopes are all still untested ([docs/dry-run.md](docs/dry-run.md) §3).

Take it to a function with a notebook as backup. Milestones are in
[docs/PLAN.md](docs/PLAN.md) §7.

### Added

- **Android 7.0 support, and proof of it.** `minSdk` drops from 26 to 24 — the lowest the
  dependencies allow, not a round number: CameraX and navigation-compose both declare 24 and
  the manifest merger refuses less. `java.time` below API 26 now comes from core library
  desugaring. The whole flow was run on an API 24 emulator: 41 envelopes at 1.75s each, 41
  distinct serials with no gap, 13 MB of a 48 MB heap, no OOM, export and share sheet working
  ([docs/compatibility.md](docs/compatibility.md)). Android 5 Lollipop was tried and is not
  reachable — the document records exactly where it stops and why it would be a fork rather
  than a setting.
- **`GlyphsTest`.** Every non-ASCII character the UI draws must be on a list of glyphs seen
  rendering on API 24. Written because the export button's `⤓` drew an empty box there while
  looking perfect on a modern emulator.
- **Android lint in CI.** It found three real defects the first time it ran.

- **Field-readiness, the part a desk can answer (M5).** A 200-envelope dry run against the real
  camera stack — median 1.64s per envelope, 205 rows with 205 distinct serials and no gap, no
  crash, nothing left in staging ([docs/dry-run.md](docs/dry-run.md)). The app killed mid-review
  with an unkept photo came back with no row written, no number burned and staging cleared,
  which is the whole reason the serial is taken on Keep rather than on the shutter.
- Contrast is now asserted on every push (`ContrastTest`), over a palette kept as plain numbers
  so the maths needs no Android runtime. It immediately caught the viewfinder's scrim at 2.7:1
  against a white envelope in bright light — unreadable at arm's length — and the scrim is 55%
  black rather than 35% because of it.
- Tap targets that were under 48dp — the capture screen's back pill and the entries filters —
  are not any more.

### Fixed

- **The launcher icon did not exist below API 26.** The only icon resources lived in
  `mipmap-anydpi-v26`, which Android 7 never looks at; a `layer-list` fallback now covers 24
  and 25, reusing the same vector.
- **The export button drew a tofu box on Android 7** (U+2913 → U+2193).
- **Auto-backup rules silently did nothing.** `<exclude domain="external" path="." />` is not
  valid — `"."` is not inside an included path — so lint rejected it. An `<include>` already
  excludes everything else, so the line was removed rather than repaired.
- **Chips were Material's default lavender**, because the theme never named
  `secondaryContainer`. They are marigold now, contrast asserted like the rest of the palette.
- **A literal U+FEFF sat in `Csv.kt`'s source** where the escape `\uFEFF` was meant. Same
  bytes out, no invisible character in the file.

### Changed

- A row flagged for a blurry photo keeps showing the giver's name; the warning marks the row
  instead of replacing the thing you were scanning the list for.

- **Export (M4).** A summary screen with the grand total, the average over the envelopes that
  have been opened, and a per-function breakdown; from there, one ZIP through the share sheet
  containing `aaher.csv`, the photo folders (replaced versions included, since they were kept
  precisely so a worse retake could be undone) and a plain README for whoever opens the archive
  in a year. The CSV carries both `amount_paise`, the exact integer the app stored, and
  `amount_rupees` for reading, so a total computed from the file can be checked against the one
  the app showed; a pending amount is blank in both, never zero. It is written with a byte-order
  mark so a spreadsheet reads Devanagari names as UTF-8. The export copies and never deletes, so
  it can be run halfway through a function, or twice. The file is handed over through a
  `FileProvider` scoped to one cache folder — the photos and the database are not shared.

- **Entries and amounts (M3).** The entries screen lists what was collected with thumbnails, a
  running total and filters for **Pending**, **Cash** and **Check photos**; the total counts only
  envelopes that have been opened, and says how many it is leaving out, because a total that
  looks complete and is not is the one number here that can mislead. The detail screen shows the
  photo large enough to read a name off, with the app's own digit keypad for the amount — large
  keys, always in the same place, and nothing but digits can reach a money field. A committed
  entry can be re-photographed without moving its number, and the photo it replaces is kept until
  export. Deleting an entry asks first and explains that the number is not given back: an
  envelope with that number written on it may still exist, and two envelopes carrying the same
  number cannot be untangled afterwards.

- **The capture loop (M2).** Home → New function → Capture. One tap photographs an envelope, the
  review step shows the number large with **Keep / Retake / Cancel**, and only Keep takes a
  number and writes the row — so a cancelled shot leaves no hole in the series and no marked
  envelope without a record. Blurry shots are flagged at capture from the Laplacian variance of a
  thumbnail. "Cash — no envelope" photographs the notes down the same path and takes a number the
  same way; only the row's kind differs. Undo removes the last entry and its photo. The screen
  stays on while capture is on top, and the shutter is dead until CameraX has bound, so an early
  tap cannot lose an envelope.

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
