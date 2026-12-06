<p align="center">
  <img src="docs/logo.svg" alt="Aaher" width="112">
</p>

<p align="center">
  <strong>Aaher</strong><br>
  An Android app that replaces the notebook at an Indian wedding's gift table. One tap per
  envelope: it photographs the envelope, gives it a number to write on it, and keeps the amounts
  and the total afterwards. No typing while the queue is moving, and no network at all.
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT licence"></a>
  <a href="../../actions/workflows/ci.yml"><img src="../../actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <img src="https://img.shields.io/badge/app-Android%208%2B-blue" alt="Android 8+">
  <img src="https://img.shields.io/badge/network-none-brightgreen" alt="no network permission">
  <img src="https://img.shields.io/badge/accounts-none-brightgreen" alt="no accounts">
</p>

---

## What it is

At a Maharashtrian wedding — haldi, mehendi, engagement, the wedding itself — guests hand over
envelopes of cash. Someone sits beside the couple with a notebook and, for every envelope, writes
a serial number, the giver's name, **and the same number on the envelope**. Weeks later the
couple opens them all and writes each amount against its number.

That numbering is what makes a missing envelope traceable. It is also handwriting, done fast,
while people wait — so names get misspelled, numbers get skipped, and the whole record is one
notebook that can be lost.

Aaher keeps the numbering and throws away the writing:

| | The notebook | Aaher |
|---|---|---|
| Per envelope | write a number, write the name | **one tap** |
| The name | handwritten, under time pressure | it is already on the envelope, and now in a photo |
| Amounts | a second pass in the same notebook | typed calmly later, with a running total |
| If it is lost | everything is gone | it is on the phone, in a backup, and in an exported CSV |

The operator still writes the number on the envelope. That part is the point, and no app can do
it for them.

## Screens

See [`docs/mocks/index.html`](docs/mocks/index.html) — all six screens as one page, with the
capture loop clickable. Screenshots from a real build land here at the first release.

| | |
|---|---|
| **Home** | every function, and where each one is up to |
| **New function** | name, date, and the prefix that goes on the envelope |
| **Capture** | viewfinder, one big shutter, "Cash — no envelope", undo |
| **Review** | the shot just taken, the number large, **Keep / Retake / Cancel** |
| **Entries** | the list, with pending amounts surfaced |
| **Entry detail** | the photo big enough to read, amount, optional name |
| **Summary** | totals per function, what is missing, export |

## How it works

**The capture loop.** Point at the envelope, tap. The photo is taken and the review screen
appears with the number on it — `W-128` — and three choices. **Keep** commits it. **Retake**
shoots again on the same number. **Cancel** drops it and the number goes back in the queue. The
operator writes the number on the envelope while the review screen is up.

**Why a review step costs nothing.** The loop is not limited by the phone, it is limited by a
human writing a number on an envelope by hand. The phone is idle during exactly that time. Keep
sits where the shutter was, so the normal path is two taps in one place.

**The number is written after Keep, not before.** That is what makes Cancel safe: a dropped shot
can never leave an envelope marked with a number the app does not have.

**Blurry photos.** A sharpness check runs as the review screen opens and says *"Looks blurry —
retake?"* while the envelope is still in hand. Anything that slips through is listed under a
"Check photos" filter, and because the envelope is physically numbered it can be re-shot at any
time — a retake keeps the same number.

**Numbering.** Each function has its own series and its own prefix: `H-1` for haldi, `W-1` for
the wedding. The prefix is chosen when the function is created and shown back explicitly, so
there is nothing to compose in the operator's head.

**Cash with no envelope** still takes a number, so the sequence never has holes.

**Amounts, later.** When the envelopes are opened, each entry gets an amount. Amounts are stored
in paise as integers — never floating point — and shown in Indian grouping (₹ 4,86,500).

```
at the function                          later, calmly                     afterwards
┌──────────────────────┐                ┌──────────────────────┐          ┌──────────────────┐
│ tap → photo + number │ ─ local DB ──► │ open envelope        │ ───────► │ CSV + photos.zip │
│ write it on envelope │                │ type the amount      │          │ off the phone    │
│ Keep / Retake/Cancel │                │ name, if you want it │          │ totals per event │
└──────────────────────┘                └──────────────────────┘          └──────────────────┘
        no network                             no network                      no network
```

## Quick start

Releases are on the [Releases page](../../releases) as `aaher-vX.Y.Z.apk`. Or build it:

```bash
git clone git@github.com:amrakshay/aaher.git
cd aaher
echo "sdk.dir=$ANDROID_SDK_ROOT" > local.properties
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

[docs/USAGE.md](docs/USAGE.md) covers running an actual function: what to set up beforehand, what
the person at the table needs to know, and how to get the data off afterwards.

## What it deliberately does not do

- **No network, at all.** There is no `INTERNET` permission in the manifest, so this is enforced
  by Android rather than promised by the README — and CI fails the build if one ever appears. No
  accounts, no sync, no cloud, no analytics, no crash reporting. A wedding hall's wifi is not
  something to depend on, and the amounts people gave are nobody else's business.
- **It does not read the names off the envelopes.** No OCR. The photo is the record; a human
  reads it when they type the amount.
- **It does not replace writing the number on the envelope.** That is the physical link between
  the pile and the data, and it is why a lost envelope is traceable at all.
- **One phone per function**, not several capturing into one series. Two phones would need a
  shared number sequence, which needs a network, which this app does not have.
- **No iPhone.**

## Tested on

| | |
|---|---|
| Builds | `./gradlew testDebugUnitTest assembleDebug` on macOS (JDK 21, SDK 37.2, build-tools 37.0.0) and on CI |
| Permissions | the built APK asks for `CAMERA` and nothing else — checked on every CI run |
| Tests | 92, including 50 concurrent serial allocations asserting no duplicate and no gap |
| Emulator | the whole flow, and a **200-envelope dry run**: median 1.64s per envelope, 205 rows with 205 distinct serials, no crash ([docs/dry-run.md](docs/dry-run.md)) |
| Killed mid-envelope | no row written, no number burned, staging cleared |
| Oldest Android | **Android 7.0 (API 24)**, the floor the dependencies allow: 41 envelopes at 1.75s each, 13 MB of a 48 MB heap, no OOM, export and share sheet working ([docs/compatibility.md](docs/compatibility.md)) |
| **Not yet** | **a real phone, at a real function.** Sun, battery over a whole evening, and the blur threshold against real envelopes are all untested — see [docs/dry-run.md](docs/dry-run.md) §3 |

Honest status: everything in "How it works" is implemented and has been exercised at the scale
of a real function — **on an emulator**. The blur threshold in particular is still a guess: every
shot the emulator took was flagged, which says nothing except that the number has not been tuned
against real envelopes in hall lighting.

## Documentation

| | |
|---|---|
| [docs/SPEC.md](docs/SPEC.md) | the problem, and the product decisions, with the reasoning |
| [docs/PLAN.md](docs/PLAN.md) | the engineering record: stack, data model, the capture loop, milestones |
| [docs/USAGE.md](docs/USAGE.md) | running a real function with it, and getting the data off |
| [docs/dry-run.md](docs/dry-run.md) | how it is tested before a function, and what the last run gave |
| [docs/compatibility.md](docs/compatibility.md) | which phones it runs on, what was checked on Android 7, and why Lollipop is a fork |
| [docs/releasing.md](docs/releasing.md) | cutting a release: the signing key, the tag, what the workflow verifies |
| [docs/mocks/](docs/mocks/index.html) | the screen designs, as one HTML page |
| [CONTRIBUTING.md](CONTRIBUTING.md) | how to work on it, and what is out of scope |
| [SECURITY.md](SECURITY.md) | where the data lives and what protects it |
| [CHANGELOG.md](CHANGELOG.md) | what changed in each release |

## Requirements

- **To build:** JDK 17+ (CI uses 21) and the Android SDK (`platforms;android-37.2`,
  `build-tools;37.0.0`). No Android Studio needed; the Gradle wrapper is checked in.
- **To run:** Android 8 (API 26) or newer, with a camera. No Google Play services, no network.

## Licence

[MIT](LICENSE).
