## What does this change?

<!-- What is different for the person using the app, not only what changed in the code. -->

## Why?

<!-- Link an issue if there is one. -->

## How was it tested?

<!--
What goes wrong in this app is speed under pressure, sunlight on a screen, a phone that sleeps,
and a process killed mid-function. Unit tests cannot see any of that, so this section matters
more than the CI badge.

For example: "Installed on a Pixel 6 (Android 14), created a Haldi function, captured 60
envelopes in a row outdoors at midday, killed the app from recents at #31, reopened and the next
number was still 32 with 31 photos on disk."
-->

- [ ] `./gradlew testDebugUnitTest` passes
- [ ] `./gradlew assembleDebug` passes
- [ ] Tried on a real phone

## Checklist

- [ ] New rules (numbering, validation, money) are pure functions in `domain` with tests
- [ ] Serial allocation still happens in one transaction, on Keep and not on the shutter
- [ ] Amounts are still integer paise everywhere
- [ ] No new permission, or a paragraph here and in `docs/PLAN.md` saying why (`INTERNET` will
      not be accepted)
- [ ] `CHANGELOG.md` updated if behaviour changed; `docs/PLAN.md` if the plan changed
- [ ] Screen changed → the mock in `docs/mocks/` and its screenshot updated too
