# The dry run

A wedding is a single-shot event. The app gets tested before it gets used, and this is how.

Everything here runs against a **real build on a real device** — an emulator for the repeatable
parts, a phone for the parts only a phone can answer. Nothing in this file is a unit test; the
unit tests already ran, and a green test suite has never once proved that a camera app survives
two hundred envelopes.

## 1. Two hundred envelopes, back to back

The script lives in the repository history rather than in `tools/`, because it is a few lines and
it hard-codes the shutter's position on one screen size:

```bash
DB=/data/data/dev.amrakshay.aaher/databases/aaher.db
count() { adb shell "run-as dev.amrakshay.aaher sqlite3 $DB 'select count(*) from entries'"; }

for i in $(seq 1 200); do
  before=$(count)
  adb shell input tap 538 1763      # shutter
  sleep 1.2
  adb shell input tap 538 1763      # Keep sits exactly where the shutter was
  until [ "$(count)" != "$before" ]; do sleep 0.5; done
done
```

**It waits on the row count, not on a sleep.** A run paced by fixed sleeps that quietly dropped
forty envelopes would look identical to a run that worked, which would make the whole exercise
worse than useless.

What to check afterwards:

- the row count went up by exactly 200;
- `select count(distinct serial)` equals `select count(*)` — no duplicate took a number;
- `max(serial) - min(serial) + 1` equals the count — no hole;
- there is one photo file per entry on disk;
- `staging/` is empty.

### What it gave, 2026-12-06 (emulator, Pixel-class AVD, API 36)

| | |
|---|---|
| Envelopes | 200, back to back |
| Per envelope, shutter to row on disk | median **1.64 s**, p90 1.80 s, worst 3.80 s |
| Whole run | 396 s |
| Rows afterwards | 205 total, 205 distinct serials, 1–205 with no gap |
| Photos on disk | 206 files (205 envelopes + one `_prev1` from a retake) |
| `staging/` | empty |
| Crashes | none |
| Memory after scrolling the whole list | ~25 MB native heap |
| Storage | 13 MB — **not representative**, see below |

The storage figure is the one not to trust: the emulator photographs a flat synthetic scene that
compresses far smaller than a real envelope. Budget a few MB each on a phone.

The number that matters is the median: **1.6 s of phone time per envelope**, against a queue
that moves at the speed of someone writing a number in pen. The phone is not the bottleneck, and
it was never meant to be.

One thing the emulator cannot tell us: **every one of those 200 shots was flagged as blurry**,
because the synthetic camera scene has almost no high-frequency detail. That is the blur
threshold being untuned, exactly as `Sharpness.SUSPECT_BELOW` says it is — it is a guess until
it has been checked against real envelope photos in hall lighting. Until then, treat a full
"Check photos" list as meaningless rather than alarming.

## 2. Killed mid-envelope

With the review screen up and a photo taken but **not** kept:

```bash
adb shell input keyevent KEYCODE_HOME
adb shell am kill dev.amrakshay.aaher
adb shell am start -n dev.amrakshay.aaher/.MainActivity
```

Run on 2026-12-06, mid-review with an unkept photo. The app came back with:

- **no new row** — the shot was never kept, so it never took a number;
- **`staging/` empty** — the orphaned file is cleared when the capture screen opens;
- **the same next number** as before the kill.

All three held.

This is the whole reason the serial is taken on Keep rather than on the shutter. A number
reserved at the shutter and then lost to a crash would leave a gap, or worse, a marked envelope
with no record.

## 3. What only a phone can answer

These are not automatable and they are not optional.

- **Daylight.** Take the phone outside, in sun, and read the number at arm's length. The palette
  is asserted in `ContrastTest`, but a contrast ratio is a number about a screenshot, not about
  glare on glass at noon. If it cannot be read, the scrim goes darker.
- **Two hundred envelopes of battery.** Capture keeps the screen on. Run the dry run on the
  phone that will be used, from the charge it will start at, and see where it ends up. Bring a
  power bank regardless.
- **Storage.** 200 photos at a few MB each is under a gigabyte, but check the phone has room
  before the function rather than discovering it at envelope 150.
- **The operator.** Hand it to the person who will actually sit at the table, with a stack of
  envelopes and no explanation beyond the five lines in `USAGE.md`. Watch where they hesitate.
  That is the only usability test that matters here.
