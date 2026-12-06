# Contributing

Thanks for looking. This is a small project with a narrow job, so the most useful thing to read
first is what it is not trying to be.

## The scope, so you do not waste your time

Aaher **replaces the notebook at a wedding gift table**: one tap per envelope, a number to write
on it, and the amounts afterwards.

Out of scope, and likely to be declined however well built:

- **Anything that needs a network.** Sync, accounts, cloud backup, a web dashboard, multiple
  phones sharing one number sequence. The missing `INTERNET` permission is a design constraint,
  not an oversight — see [SECURITY.md](SECURITY.md) and docs/PLAN.md §2 — and CI fails the build
  if one appears.
- **OCR of the names on the envelopes.** A human reads the photo when they type the amount. An
  OCR guess that is wrong 5% of the time on handwritten Marathi is worse than no guess.
- **Removing the step where a human writes the number on the envelope.** That is the physical
  link between the pile and the data.
- **Anything that adds a tap to the capture loop** without removing two elsewhere.

In scope and welcome: speed and reliability of the capture loop, readability in bright sunlight,
larger tap targets, Marathi and Hindi translations, accessibility, better export formats, and
anything that makes a lost or blurry photo easier to notice while the envelopes are still in the
tray.

## Getting set up

No Android Studio required; the Gradle wrapper is checked in.

```bash
# JDK 17 or newer, and the Android SDK:
sdkmanager "platform-tools" "platforms;android-37.2" "build-tools;37.0.0"
echo "sdk.dir=$ANDROID_SDK_ROOT" > local.properties

./gradlew testDebugUnitTest      # no device, a few seconds
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## How the code is laid out

| Path | What |
|---|---|
| `app/src/main/kotlin/…/domain` | the rules: numbering, prefixes, money formatting. Pure functions, tested |
| `app/src/main/kotlin/…/data` | Room entities and DAOs, where photos go, CSV and ZIP export |
| `app/src/main/kotlin/…/ui` | one package per screen, each with its Compose screen and its view model |
| `app/src/test/` | unit tests for `domain` |
| `docs/SPEC.md` | the product decisions and why |
| `docs/PLAN.md` | the engineering record, including the milestones |
| `docs/mocks/` | the screen designs; `docs/screenshots/` is rendered from them |

### Rules that keep it working

- **The decisions are pure functions in `domain`, and tested.** Numbering, validation and money
  formatting take plain values and return answers. Keep Android out of them so the tests stay a
  few seconds with no device.
- **A serial number is allocated and its row inserted in one transaction**, behind a unique index
  on `(functionId, serial)`. Two taps racing must produce two numbers or one failure, never two
  rows claiming `W-57`. There is a test for this; keep it passing.
- **Money is `Long` paise.** Never `Double`, never a formatted string in the database.
- **Nothing is committed until Keep.** The shutter writes a staging file and allocates nothing,
  so Cancel can never consume a number. Changing this breaks the guarantee that the app's
  numbering and the physical envelopes cannot drift apart.
- **No new permission without a paragraph saying why**, in the PR and in docs/PLAN.md. A new
  `INTERNET` permission will not be accepted at all.

### Screenshots

The README's screenshots are rendered from the mocks, one screen each:

```bash
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new \
  --force-device-scale-factor=2 --window-size=360,740 \
  --screenshot=docs/screenshots/aaher-capture.png "file://$PWD/docs/mocks/index.html"
```

Change the mock and the screenshot together.

## Pull requests

- Say what is different for the person using the app, not only what changed in the code.
- Say how it was tested. The things that go wrong here are speed under pressure, sunlight, a
  phone that sleeps, and a process killed mid-function — none of which a unit test can see.
- Update `CHANGELOG.md` if behaviour changed, and `docs/PLAN.md` if the plan or what is verified
  changed.
