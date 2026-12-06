# Usage

> **Status:** the app is a build skeleton. Sections 2 and onwards describe how it is meant to be
> used and are the contract the build is working towards; they are not a description of
> working software yet. [PLAN.md](PLAN.md) §7 says what exists.

## 1. Install

From a release:

```bash
adb install -r aaher-v0.1.0.apk
```

Or copy the APK to the phone and open it. Android will ask once whether to allow installing apps
from wherever you copied it.

From source — no Android Studio needed:

```bash
git clone git@github.com:amrakshay/aaher.git
cd aaher
echo "sdk.dir=$ANDROID_SDK_ROOT" > local.properties
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The app asks for the camera the first time it opens the capture screen. It asks for nothing else,
and it has no network permission at all, so it works in airplane mode and in a hall with no
signal.

## 2. Before the function

Ten minutes, the day before, not while guests are arriving:

1. **Charge the phone, and bring a power bank.** The screen stays on with the camera running for
   hours. This is the single most likely way the day goes wrong.
2. **Put a screen lock on the phone.** Anyone holding it unlocked can see every amount
   ([SECURITY.md](../SECURITY.md)).
3. **Create the function:** Home → **New function** → pick Haldi / Mehendi / Engagement / Wedding
   / Reception or type your own, set the date, and check the **prefix**. The screen spells out
   what the numbers will look like: `H-1, H-2, H-3 …`
4. **Decide who sits with it**, and show them §3. It takes about a minute to teach.
5. **Keep a pen and the old notebook on the table anyway.** If the phone dies, the notebook is
   the fallback, and the two can be merged later — the numbers do not overlap as long as the
   notebook continues from the last number on screen.

## 3. At the table — what the person needs to know

The whole job, in five lines:

1. Guest hands over an envelope.
2. **Point the phone at it and tap the big button.**
3. The screen shows a number, e.g. **`W-128`**. **Write that on the envelope.**
4. Tap the green **✓**.
5. Next guest.

The three buttons after each shot:

| Button | When |
|---|---|
| **✓ Keep** | normal. The number is now used. |
| **⟳ Retake** | the photo is blurry or the name is not in frame. Shoots again on the **same** number. |
| **✕ Cancel** | drop it entirely — a mis-tap, or the guest walked away. The number goes back and the next envelope gets it. |

Two things to say out loud when handing the phone over:

- **Write the number only after tapping ✓**, never before. That way a cancelled shot can never
  leave an envelope marked with a number that does not exist.
- **The name does not need to be typed.** It is on the envelope, and the photo has it.

For cash with no envelope, use **₹ Cash — no envelope**. It still takes a number, so the
sequence has no gaps. Write that number on a slip and put it with the cash, or hand the cash over
with the number noted.

**Undo** reverses the last kept entry. Use it for "I pressed ✓ twice", not for a bad photo — a
bad photo is a **Retake**, which keeps the number. Undo releases the number, and if it is already
written on an envelope the two have drifted apart.

## 4. After the function

Still at the venue, before the envelopes move:

- Open **Entries** and look at **Check photos**. Anything flagged as blurry can be re-shot right
  there — find the envelope by the number written on it and tap **Retake**. Once the pile is
  carried off and mixed, this gets much harder.
- Check the count on screen against the number of envelopes in the tray.

## 5. Entering the amounts

Whenever the envelopes are opened, days or weeks later:

1. Open the function → **Entries**.
2. Tap a row. The photo fills the screen — read the name off it.
3. Type the amount. Optionally type the name too, which makes it searchable later.
4. The total at the top updates as you go.

**Pending** on the entries list, and the warning on the Summary screen, show how many still have
no amount. A forgotten amount is the likeliest way to end up with a wrong total, so it is
surfaced rather than left as a blank cell.

## 6. Getting the data off the phone

**Summary → Export CSV + photos (.zip)**, then pick where it goes in the share sheet. Inside the
ZIP:

```
aaher.csv
photos/2026-12-14_wedding/W-1.jpg
photos/2026-12-14_wedding/W-1_prev1.jpg     <- a photo a retake replaced
README.txt
```

The CSV has one row per entry and opens in Excel or Google Sheets:

```
function,function_date,number,serial,kind,amount_rupees,amount_paise,giver_name,note,photo,captured_at,retakes,photo_flagged
Wedding,2026-12-14,W-128,128,envelope,5100,510000,Kulkarni kaka,,2026-12-14_wedding/W-128.jpg,2026-12-14 19:42:11,0,
```

Two amount columns on purpose: `amount_paise` is the exact integer the app stored, and
`amount_rupees` is the same number in a form you can read. If a total you compute from the CSV
disagrees with the one the app showed, the paise column is the one to trust. An envelope nobody
has opened is **blank** in both, never zero, so summing the column cannot quietly include it.

`photo` matches a path inside `photos/`, so a row and its picture always find each other.

**The export copies; it never deletes.** Nothing leaves the phone's own storage by exporting, so
you can run it halfway through a function, run it again an hour later, and run it once more at
the end.

You can also copy the folder straight off the phone over USB — the photos are in the app's own
folder under `Android/data/dev.amrakshay.aaher/files/`, one folder per function.

**Do this after every function, not once at the end.** One phone is one phone, and the export is
the only copy that is not on it. Treat the CSV like a bank statement: mail it to yourself, do not
drop it in a family group chat.
