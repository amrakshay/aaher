# Which phones this runs on

The app is handed to whoever is sitting at the gift table. That is not reliably
a new phone, so the floor is set to the lowest Android the dependencies allow
rather than to a comfortable number — and then actually run there.

## The floor: Android 7.0, API 24

| | |
|---|---|
| `minSdk` | 24 — Android 7.0 Nougat, August 2016 |
| `targetSdk` | 36 |
| `compileSdk` | 37 |

**24 is not a preference, it is a ceiling imposed from below.** Two dependencies
declare it and the manifest merger refuses anything lower:

```
uses-sdk:minSdkVersion 21 cannot be smaller than version 24 declared in library
[androidx.navigation:navigation-runtime-android:2.10.2]
```

`androidx.camera:*` 1.7.0 declares 24 as well. The rest of the stack — Compose,
Room, lifecycle, activity, core — floors at 23.

`java.time` is used throughout and only enters the platform at API 26, so
[core library desugaring](https://developer.android.com/studio/write/java8-support)
is enabled. That is what makes 24 and 25 reachable without a second date API in
the code for the sake of two API levels.

## Android 5.0 Lollipop: not reachable, and here is the exact wall

Lollipop is API 21–22. Reaching it needs the whole stack rolled back to its last
21-compatible releases. That was tried, on 2026-12-06:

| Dependency | Rolled back to | Result |
|---|---|---|
| navigation-compose | 2.8.9 | manifest merges |
| CameraX | 1.4.2 | manifest merges |
| Compose BOM | 2024.09.03 | manifest merges |
| lifecycle / activity / core | 2.8.7 / 1.9.3 / 1.13.1 | manifest merges |
| **Room** | **2.6.1** | **build fails** |

```
e: [ksp] java.lang.IllegalStateException: unexpected jvm signature V
```

Room 2.8.5 declares `minSdk 23`, so at 21 the newest Room the merger accepts is
2.6.x — and 2.6.1's processor does not work under this project's KSP 2.3.15 and
Kotlin 2.4.21. Getting past it means rolling Kotlin, KSP and AGP back too: not a
dependency change but a different project, on a 2024 toolchain, giving up every
fix since.

And that is only the first wall. Behind it: the Compose compiler plugin for
Kotlin 2.4 against a 2024 Compose runtime, and CameraX 1.4 on the `LEGACY`
camera hardware level that Lollipop-era phones report — the configuration
CameraX is least able to promise anything about.

**So: supporting Lollipop is not a setting, it is a fork.** It is not recommended
and it has not been done. If it is ever genuinely needed, the cost is a second
build on an old toolchain, maintained in parallel — and that decision should be
made against real numbers about who is actually on those phones.

## What was verified on Android 7.0

A `512 MB` AVD was asked for; the emulator clamps this image to 1 GB, so that is
what the run below used. The number that governs OOM is the per-app heap cap, and
that was representative: `dalvik.vm.heapgrowthlimit = 48m`, the same order as a
2015 budget phone.

Run on **2026-12-06**, API 24 arm64 emulator, 41 envelopes:

| | |
|---|---|
| Launch, capture, keep | works; no crash |
| CameraX bind | binds on the emulated `LEGACY` camera |
| Runtime camera permission | asked and granted correctly (API 23+ behaviour) |
| 40 captures back to back | 70 s — **1.75 s per envelope**, against 1.64 s on API 36 |
| Serials afterwards | 41 rows, 41 distinct, 1–41 with no gap |
| Photos / staging | 41 files; `staging/` empty |
| Dalvik heap, after 40 captures | 13 MB of a 48 MB limit |
| After scrolling all 41 thumbnails | 14.5 MB — no leak |
| `OutOfMemoryError` / `FATAL EXCEPTION` | none |
| Export | 646 KB ZIP written, FileProvider share sheet opens |
| `java.time` dates | render correctly — desugaring works |

**Two defects were found by running it there, and both are fixed:**

1. **The launcher icon did not exist below API 26.** The only icon resources
   were in `mipmap-anydpi-v26`, which 24 and 25 never look at. A `layer-list`
   fallback now sits in `mipmap-anydpi`, reusing the same vector foreground.
2. **The export button drew a tofu box.** Its label began with U+2913 (`⤓`),
   which Android 7's system font does not have. It is now U+2193 (`↓`), and
   `GlyphsTest` fails the build on any non-ASCII character not on a list of
   glyphs that have been seen rendering on API 24.

A third, unrelated to API level, was found at the same time: chips were painted
Material's default lavender because the theme never named `secondaryContainer`.
They are marigold now, with the contrast asserted like the rest of the palette.

## What still needs a real phone

Unchanged by any of the above, and listed in [dry-run.md](dry-run.md) §3: sun
readability, battery across a whole function, and the blur threshold. An
emulator cannot answer those at any API level.
