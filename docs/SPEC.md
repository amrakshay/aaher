# Wedding Envelope Tracker — Spec v0.1

Status: decided, not yet built · Date: 2026-12-06

## Problem

At Maharashtrian wedding functions (haldi, mehendi, engagement, wedding), guests hand the
bride/groom envelopes of cash (aaher), and sometimes loose cash with no envelope. Today one
person sits with a notebook and, for every envelope:

1. writes a serial number (1, 2, 3 …),
2. writes the giver's name beside it,
3. writes the same number on the envelope itself.

Later the couple opens the envelopes and writes each amount against its number in the same
notebook. The numbering is also the loss-detection mechanism: if envelope 47 never turns up,
they know whose it was.

### Why it breaks

- The queue moves fast; the writer is still spelling a name while the next envelope arrives.
- Names get misspelled, numbers skipped or duplicated, handwriting unreadable weeks later.
- One notebook is a single point of failure.
- Loose cash has no clean place in the system.

## The app, in one line

Per function, the operator taps once per envelope: a photo is captured and saved, and a big
serial number appears on screen for them to write on the envelope. Nothing is typed during
capture.

## Decisions (locked)

| # | Question | Decision |
|---|---|---|
| 1 | Numbering across functions | **Per-function series with a prefix.** Each function restarts at 1; the operator writes `H-12`, `M-12`, `E-12`, `W-12` on the envelope. The app shows the full prefixed number on screen — nothing for the operator to compose in their head. |
| 2 | Loose cash, no envelope | Separate **"Cash — no envelope"** button. Still takes a photo, still consumes a serial number, so the sequence has no holes. Optional name typed there, since these are rare. |
| 3 | Amount entry | **In the app.** A second screen lists the entries with thumbnails; tap a row, view the photo, type the amount. Running total for free. |
| 4 | Names | **Never typed during capture** — that is the bottleneck being removed. The name is on the envelope and therefore in the photo. Name is an optional field on the later amount-entry screen. |
| 5 | Devices & backup | **One phone, local-only, no accounts, no network.** One-tap export to CSV + a ZIP of the photos. |
| 6 | Platform | **Native Android app.** Fully offline, fast, no hangs. Not a web app. |
| 7 | After each shot | **An explicit review step: Keep / Retake / Cancel.** Nothing is committed until the operator chooses. See below — this is free in wall-clock terms and removes a whole class of errors. |
| 8 | Blurry photos | Flagged automatically at capture (sharpness score) and surfaced on the review screen, plus a "Check photos" filter on the entries list as a backstop. A retake keeps the same number; the replaced photo is kept until export. |
| 9 | Name on the home screen | **आहेर**, in Devanagari — the launcher label only. The package, repository and docs stay `aaher`. |
| 10 | Screen timeout during capture | **Keep the screen on** while the capture screen is on top, and nowhere else. The phone must not lock between two guests. |
| 11 | Speaking the number aloud | **No**, dropped for v1. A wedding hall is too loud for it to be reliable, and its failure mode is a misheard number written on an envelope. |
| 12 | Several phones at once | **No.** One phone per function. A shared number sequence would need a network. If one queue is not enough, run a second function with its own prefix. |

## The review step

After the shutter, the captured photo fills the screen with the number over it and three choices:

| Choice | Number | Photo | Used when |
|---|---|---|---|
| **Keep** | committed | saved | normal path |
| **Retake** | unchanged, not yet committed | discarded, shoot again | blurry, framed badly, thumb over lens |
| **Cancel** | released — the next envelope gets this number | discarded | accidental tap, guest walked off, photographed the wrong thing |

**Why this does not slow anything down.** The capture loop is not limited by the phone — it is
limited by the operator writing the number on the envelope by hand, which takes a few seconds.
The phone is idle during exactly that time. The review step costs no wall-clock because it
happens while the human is already busy.

**Consequence — the number is written *after* Keep, not before.** The viewfinder shows the
upcoming number only as a small hint; the big "write this" number lives on the review screen.
This makes Cancel completely safe: a cancelled entry can never leave an envelope marked with a
number the app does not have.

The review screen has no timeout. It waits until the operator chooses, because silently
auto-keeping a photo they were about to retake is worse than a screen that waits.

## Function prefixes

Default set, editable: `H` haldi, `M` mehendi, `E` engagement, `W` wedding, `R` reception.
A custom function gets a user-supplied one- or two-letter prefix.

## Data model (first cut)

- **Function** — id, name, prefix, date, created_at
- **Entry** — id, function_id, serial (int), kind (`envelope` | `cash`), photo_path,
  captured_at, amount (nullable), giver_name (nullable), note (nullable)

Display number = `<prefix>-<serial>`, e.g. `W-128`.

## Storage layout

```
<app folder>/
  <YYYY-MM-DD>_<function-name>/
    W-001.jpg
    W-002.jpg
    ...
  export/
    <function>-YYYYMMDD.csv
```

## Screens

1. **Home** — list of functions, "New function" button. Tap a function to resume capture.
2. **Capture** — full-screen viewfinder, the upcoming number as a small hint, one big shutter
   button, a smaller "Cash — no envelope" button, a running count, and an undo for the last
   *committed* capture.
2b. **Review** — the shot just taken, the number large over it, and Keep / Retake / Cancel.
   Keep sits exactly where the shutter was, so the common path is two taps in one place.
   After a tap: the captured number fills the screen for ~1.5 s, then it is ready again.
3. **Entries** — list of entries with thumbnails, number, amount. Tap to open detail.
4. **Entry detail** — full photo, amount field, optional name, optional note, delete.
5. **Summary / export** — per-function totals, count of unfilled amounts, export CSV + ZIP.

## Non-functional requirements

- Capture-to-ready under ~1 second; no blocking work on the UI thread.
- Everything written to local storage immediately — no "save at the end".
- Survives the app being killed mid-function; nothing is lost.
- Works in airplane mode. No login, no analytics, no network permission at all.
- Readable in bright outdoor light (haldi is usually daytime, outdoors).

## Explicitly out of scope for v1

- Multiple phones capturing into one shared series.
- Cloud sync or accounts.
- OCR of names from envelope photos.
- iOS.
