# Aaher — Implementation Plan

Companion to [SPEC.md](SPEC.md), which holds the problem statement and the locked product
decisions. This document covers **how** we build it.

Status: M0–M4 done; M5 done except what needs a real phone · Date: 2026-12-06

---

## 1. Build environment (verified on this Mac, 2026-12-06)

Checked before planning, so the plan matches reality rather than assuming a setup.

| Component | Found | Notes |
|---|---|---|
| JDK | Temurin **21.0.10** (and 17.0.20) via sdkman | `JAVA_HOME=~/.sdkman/candidates/java/current` |
| Gradle | **9.8.2** via Homebrew | We will still commit a Gradle **wrapper** so the build is reproducible |
| Android SDK | `/opt/homebrew/share/android-commandlinetools` | Homebrew `android-commandlinetools` |
| Platforms | `android-34`, `android-37.2` | **No android-35/36** |
| Build-tools | 34.0.0, 36.0.0, 37.0.0 | |
| platform-tools | `adb` present | Not on `PATH` — we invoke it by full path |
| Emulator | system image `android-34/google_apis`, existing AVD `retouvia` | Usable for testing |
| Android Studio | **not installed** | Not required — we build with Gradle + the SDK directly |

**Consequence:** we can build, install and run an APK entirely from the command line. No IDE
install needed. `ANDROID_HOME` is unset, so the project gets a `local.properties` pointing at
the SDK path (git-ignored).

**Resolved, 2026-12-06.** An earlier draft of this section flagged the missing `android-35`
platform as the likeliest thing to break M0, and planned for `compileSdk 34`. That is no longer
the plan: the repository is set up like the author's `nudge` project, which builds on
`compileSdk 37` (minor 2) with AGP 9.5.0 and Kotlin 2.4.21, and `android-37.2` **is** installed
here and is what CI provisions. The dependency versions in `gradle/libs.versions.toml` are
copied from that project for the same reason — the combination is already known to build.

M0 has since been built and run here: `./gradlew testDebugUnitTest assembleDebug` succeeds and
produces an 11 MB debug APK.

---

## 2. Stack

| Layer | Choice | Why |
|---|---|---|
| Language | Kotlin | Default for Android; nothing here argues for Java |
| UI | Jetpack Compose + Material 3 | Less boilerplate than XML views; the UI is small and custom |
| Camera | **CameraX** | Handles device quirks, gives a fast `ImageCapture` path and a lifecycle-aware preview |
| Database | **Room** (SQLite) | Local, transactional, survives process death. No ORM-shopping needed |
| Async | Coroutines + Flow | Standard; keeps capture off the main thread |
| DI | **None** — manual construction | 5 screens and 2 tables. A DI framework would be pure ceremony here |
| Navigation | Compose Navigation | Five destinations, no deep links |
| Min / target SDK | `minSdk 24`, `targetSdk 36`, `compileSdk 37` | 24 is not a preference: CameraX and navigation-compose both declare it and the merger refuses less. `java.time` below 26 comes from core library desugaring. Lollipop is a fork, not a setting — [compatibility.md](compatibility.md) |

**Deliberately not used:** Hilt, Retrofit, any network library, any analytics, any crash
reporter, any auth. The app requests **no `INTERNET` permission at all** — that is the
cleanest possible guarantee of the "fully offline" requirement, and it is verifiable by
anyone reading the manifest.

---

## 3. Project structure

The repository follows the layout and conventions of the author's `nudge` project, so that
anything learned there — the CI shape, the VERSION-driven build, the signing story — carries
over rather than being reinvented. `✓` marks what exists today.

```
aaher/
  README.md  CHANGELOG.md  CONTRIBUTING.md  SECURITY.md  CODE_OF_CONDUCT.md  LICENSE   ✓
  VERSION                       # the single source of the version number        ✓
  .github/workflows/ci.yml      # tests, build, and the no-network assertions    ✓
  .github/workflows/release.yml # a v* tag builds, signs and publishes the APK   ✓
  tools/release-env.sh          # local signing, from the macOS Keychain         ✓
  docs/
    SPEC.md  PLAN.md  USAGE.md  logo.svg                                         ✓
    mocks/index.html            # the screen designs, one page                   ✓
    screenshots/                # rendered from the mocks, at first release
  settings.gradle.kts  build.gradle.kts  gradle.properties                       ✓
  gradle/libs.versions.toml     # version catalog                                ✓
  gradlew  gradlew.bat  gradle/wrapper/                                          ✓
  app/
    build.gradle.kts  proguard-rules.pro                                         ✓
    src/main/
      AndroidManifest.xml       # CAMERA only; no INTERNET, ever                 ✓
      res/                      # strings, theme, adaptive icon, backup rules    ✓
      kotlin/dev/amrakshay/aaher/
        MainActivity.kt         # M0 placeholder screen                          ✓
        domain/
          DisplayNumber.kt      # prefix + serial -> "W-128"                     ✓
          Money.kt              # paise, Indian grouping                          ✓
        data/
          AaherDatabase.kt  Entities.kt  Daos.kt                                 ✓
          SerialAllocator.kt    # next number, atomically; the race test         ✓
          PhotoStore.kt         # where files go, naming, retakes    (M2)
          Exporter.kt           # CSV + ZIP                           ✓
        ui/
          theme/    Theme.kt                                                     ✓
          home/     HomeScreen.kt      HomeViewModel.kt              (M2)
          function/ NewFunctionScreen.kt                             (M2)
          capture/  CaptureScreen.kt   ReviewScreen.kt               (M2)
          entries/  EntriesScreen.kt   EntryDetailScreen.kt           ✓
          summary/  SummaryScreen.kt                                  ✓
    schemas/                    # exported Room schema, committed for migrations  ✓
    src/test/kotlin/dev/amrakshay/aaher/
      domain/DisplayNumberTest.kt  domain/MoneyTest.kt                           ✓
      data/SerialAllocatorTest.kt  # Robolectric; includes the 50-way race        ✓
```

Flat and boring on purpose. No `core/`, no feature modules, no abstraction layers that exist
only to be mocked in tests that will not be written.

### What CI enforces

Beyond "it compiles and the tests pass", CI asserts things about the **built APK** that are easy
to lose by accident later:

- no `INTERNET` and no `ACCESS_NETWORK_STATE` permission — the offline guarantee, checked by the
  OS rather than by intent;
- no `READ_`/`WRITE_EXTERNAL_STORAGE` — photos stay in app-specific storage;
- on release, that the APK is signed with the project's own key (matched on `CN=aaher`), because
  an unsigned build cannot upgrade an installed copy and that would be discovered at a wedding.

---

## 4. Data model

```kotlin
@Entity
data class FunctionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,          // "Haldi"
  val prefix: String,        // "H"
  val date: LocalDate,
  val createdAt: Instant,
)

@Entity(
  indices = [Index(value = ["functionId", "serial"], unique = true)],
  foreignKeys = [ForeignKey(FunctionEntity::class, ["id"], ["functionId"])]
)
data class EntryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val functionId: Long,
  val serial: Int,           // 1, 2, 3 … per function
  val kind: Kind,            // ENVELOPE | CASH
  val photoPath: String?,    // relative to the app's media dir
  val capturedAt: Instant,
  val amount: Long? = null,  // paise, to avoid floating point on money
  val giverName: String? = null,
  val note: String? = null,
  val sharpness: Float? = null,   // Laplacian variance; low = probably blurry
  val photoChecked: Boolean = false, // operator has confirmed it is readable
  val retakeCount: Int = 0,
)
```

Two decisions worth stating:

- **Amounts in paise as `Long`.** Never `Double`. Cash totals must be exact.
- **The unique index on `(functionId, serial)`** is what actually prevents duplicate numbers.
  Allocation happens inside a Room transaction: `max(serial) + 1` and the insert in one unit.
  If two taps race, one fails and retries rather than silently producing two `W-57`s.

Display number is derived, never stored: `"${function.prefix}-${entry.serial}"`.

---

## 5. Storage

```
Android/data/ai.aaher/files/
  2026-12-14_haldi/
    H-001.jpg
    H-002.jpg
  export/
    haldi-20261214.csv
    haldi-20261214.zip
```

App-specific external storage, so **no storage permission is needed** on any supported API
level, and the folder is visible over USB for the "copy it to the laptop" workflow. The only
runtime permission the app ever asks for is `CAMERA`.

JPEG at ~85% quality, longest edge capped around 1600px. A name on an envelope is legible far
below full sensor resolution, and 400 envelopes at full resolution is gigabytes for no gain.

---

## 6. The capture loop (the part that matters)

Everything else is a CRUD app. This is the only screen with a real performance requirement,
so it gets designed rather than discovered:

The loop is **Viewfinder → shot → Review (Keep / Retake / Cancel) → Viewfinder**.

1. CameraX `ImageCapture` is bound **once** when the screen opens and stays bound. No
   rebinding between shots, and **not** unbound during review — the preview must come back
   instantly on Retake.
2. Tap → `takePicture()` to a **staging file**, on an IO dispatcher. Nothing is written to the
   database yet.
3. As soon as the bitmap is available the app shows the **review screen**: the shot, the
   number large over it, three buttons. A sharpness score (Laplacian variance on a downscaled
   copy, a few milliseconds) runs in parallel and, if low, adds a "Looks blurry" banner
   nudging Retake.
4. The three outcomes:
   - **Keep** → serial allocated and row inserted in one transaction, staging file moved to
     `<prefix>-<serial>.jpg`. Back to the viewfinder.
   - **Retake** → staging file deleted, straight back to the viewfinder. No serial consumed,
     so the number is unchanged.
   - **Cancel** → same as Retake. The distinction is only in the operator's head — Retake
     means "I'll shoot it again now", Cancel means "that envelope isn't happening". Keeping
     them as separate buttons costs nothing and avoids making the operator reason about it.
5. **The serial is allocated on Keep, not on shutter.** This is what makes Cancel safe: an
   abandoned shot can never consume a number, so the app's numbering and the physical
   envelopes cannot drift apart.
6. **Undo** still exists, for "I pressed Keep and immediately realised". It reverses the last
   *committed* entry: deletes the row and the file and returns the serial. Only the last one,
   only within the same session, and it asks for confirmation if a later entry has been
   committed since — because by then an envelope is already physically marked.
7. The photo for a **retake of an already-committed entry** (from the entry detail screen)
   moves the previous file to `<prefix>-<serial>_prev<n>.jpg` rather than overwriting it.
   Export only includes the current one.

Timing target: shutter tap to review screen visible under ~400ms; Keep to live viewfinder
again under ~300ms. The two-tap path must feel like one gesture.

**Why a review step does not cost throughput:** the loop is gated by the operator hand-writing
the number on the envelope, not by the phone. The review screen is on screen during exactly
that time. Keep is placed where the shutter was, so the common path is two taps in the same
spot — closer to a double-tap than to a dialog.

---

## 7. Milestones

| # | Milestone | Deliverable | Why this order |
|---|---|---|---|
| **M0** ✓ | Build skeleton | Gradle project, `./gradlew testDebugUnitTest assembleDebug` green, debug APK produced, CI and release workflows in place | Proves the toolchain end to end before any logic exists. Highest-risk step, done first. **Done 2026-12-06**; not yet launched on the emulator |
| **M1** ✓ | Data layer | Room DB, DAOs, `SerialAllocator`, `Money`; 20 unit tests green | Everything depends on numbering being correct. **Done 2026-12-06** |
| **M2** ✓ | Capture | Home → New function → Capture → Review (Keep/Retake/Cancel); photos on disk, numbers on screen, undo | This is the app. Once this works it is already useful. **Done 2026-12-06**, walked through on an emulator |
| **M3** ✓ | Entries + amounts | List, detail, amount and name entry, running total, retake of a committed entry, blur flagging + "Check photos" filter | Makes the data worth having, and makes bad photos findable while the envelopes are still in the tray. **Done 2026-12-06**, walked through on an emulator |
| **M4** ✓ | Export | CSV + ZIP, share sheet | The "get it off the phone" escape hatch. **Done 2026-12-06**; the ZIP was pulled off an emulator and read |
| **M5** ◐ | Field-readiness | Bright-light contrast pass, large tap targets, keep-screen-on, process-death test, a 200-envelope dry run | A wedding is a single-shot event. It gets tested before it gets used. **2026-12-06**: contrast asserted in tests and the viewfinder scrim darkened because of it, tap targets at 48dp, process death and a 200-envelope run both clean ([docs/dry-run.md](dry-run.md)). **Not done: the parts that need a real phone** — sun, battery over a whole function, and the blur threshold against real envelopes |

M2 is the point at which you could, at a pinch, use it. M5 is the point at which I would
actually trust it with a real function.

---

## 8. Testing

Proportionate, not ceremonial:

- **Unit tests** for serial allocation (including concurrent taps), CSV generation and money
  formatting. These are where a bug is silent and expensive.
- **Room tests run on the JVM via Robolectric**, not on an emulator. The allocator's guarantee
  is only worth anything if CI checks it on every push, and an emulator in CI would be slow
  enough that it would eventually be switched off. The headline test fires 50 concurrent
  allocations across 8 threads and asserts 1..50 are each used exactly once — no duplicate and
  no hole.
- **Contrast assertions over the palette** (`ContrastTest`). The capture screen is read at
  arm's length outdoors; contrast is a functional requirement here, not a checkbox, and it is
  exactly the kind of thing that rots the next time someone tunes a colour. The maths is a pure
  function over `0xRRGGBB`, so every pairing the app draws — including white text over the
  viewfinder's scrim against a bright scene — is asserted on every push. It caught the
  viewfinder scrim at 2.7:1 and is the reason it is now 55% rather than 35% black.
  **These numbers are not a substitute for holding a phone outdoors**: they say a pairing is not
  obviously bad, not that it is readable in December sun.
- **Dry run** driven over `adb` (`docs/dry-run.md`): 200 captures in a row against the real
  camera stack, paced off the row count rather than fixed sleeps, then the app killed mid-review
  to confirm nothing is lost and the numbering is unbroken.

No UI unit tests for Compose layouts. They cost more than they catch at this size.

---

## 9. Open questions — all answered 2026-12-06

1. **Name on the home screen** → **आहेर**, in Devanagari. The launcher label only; the
   repository, the package and everything written down stay `aaher` / "Aaher", because a
   Devanagari identifier in a build file or a filename is a portability problem for no gain.
   Devanagari has been in Android's bundled fonts since well before API 26, so there is no
   tofu risk on any phone the app supports.
2. **Keep-screen-on during capture** → **yes**, whenever the capture screen is on top, and
   nowhere else. `FLAG_KEEP_SCREEN_ON` while that screen is composed, released when it leaves.
   The phone must never lock between two guests, and the operator's hands are full. The cost is
   battery, which is why [USAGE.md](USAGE.md) §2 opens by telling you to bring a power bank.
3. **Speaking the number aloud** → **no**, not in v1. Dropped rather than deferred: a wedding
   hall is loud enough that it would be unreliable, and it is a feature whose failure mode is
   the operator writing a number they misheard.
4. **One phone per function** → **confirmed.** Several phones sharing one sequence needs them
   to agree on the next number, which needs a network, which this app deliberately does not
   have. If one queue is not enough, run a second *function* ("Wedding — gate 2") with its own
   prefix rather than a second phone on the same series.

---

## 10. What happens next

1. ~~HTML mocks of all the screens, reviewed and corrected.~~ Done — `docs/mocks/index.html`.
2. ~~M0 build skeleton.~~ Done — builds, tests green, and since M2 the app has been installed
   and driven on an emulator.
3. ~~M1: the Room schema and `SerialAllocator`, with the concurrent-tap test.~~ Done — 20 tests
   green, schema exported to `app/schemas/` and committed.
4. ~~M2: the capture loop — CameraX, the review screen, photos on disk, undo.~~ Done — walked
   through on an emulator: create a function, capture, Keep, Retake, Cancel, Undo, and cash.
5. ~~M3: entries, amounts, retake of a committed entry, the "Check photos" filter.~~ Done —
   walked through on an emulator: amount typed on the app's own keypad and saved, the running
   total and filter counts following it, a retake replacing the photo while keeping the number.
6. ~~M4: the export — CSV + ZIP through the share sheet.~~ Done — the ZIP was pulled off an
   emulator and read: the CSV, the photos (replaced versions included) and a plain README.
7. ~~M5, the half that a desk can answer.~~ Done — 200 envelopes back to back at a median 1.64s
   each with no duplicate and no gap, the app killed mid-review with nothing lost, contrast
   asserted on every push, tap targets at 48dp.
8. **What is left needs the phone that will be used**, and an afternoon:
   - read the capture screen outdoors in sun, and darken the scrim again if it cannot be read;
   - run the 200 through the real camera, on the charge it will start at, and see where the
     battery lands;
   - photograph thirty real envelopes in hall light and tune `Sharpness.SUSPECT_BELOW` against
     them. Every shot on the emulator was flagged, which tells us nothing except that the
     threshold is still a guess;
   - hand it to whoever will sit at the table, with USAGE.md and nothing else, and watch.
