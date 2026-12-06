# Security

## The threat model, stated plainly

**Everything is on the phone, and the phone is the whole security model.**

Aaher has no accounts, no server, no sync and **no network permission at all** — there is no
`INTERNET` line in its manifest, which CI checks on every build. Nothing it records can leak over
a network, because it cannot reach one.

What that leaves:

- **Whoever is holding the unlocked phone can see everything**: the photos, the names on them,
  every amount and the totals. At a wedding that phone is handed to a relative and sits on a
  table in a hall for hours.
- **The photos are in app-specific external storage.** That folder is not readable by other apps
  on modern Android, but it *is* visible over USB to a computer the phone is unlocked and trusted
  on — which is deliberate, because copying the folder to a laptop is how you back it up.
- **An exported CSV and ZIP leave the app's control entirely.** They go wherever the share sheet
  sends them. A CSV of who gave how much at a wedding is exactly the sort of thing people mind
  about.

What to actually do about it:

- **Put a screen lock on the phone**, and do not hand over an unlocked one.
- **Treat the export like a bank statement.** Mail it to yourself, do not drop it in a group chat.
- **Do not use a borrowed or shared phone** for the gift table.

## What is stored, and where

| Data | Where | Who can read it |
|---|---|---|
| Envelope photos | app-specific external storage on the phone | the app; a computer the phone is unlocked and trusted on |
| Numbers, amounts, names, notes | a local SQLite database in the app's private storage | the app only |
| Exported CSV and ZIP | wherever the share sheet puts them | whoever receives them |

Nothing is sent anywhere. There is no analytics, no crash reporting and no advertising SDK, and
the missing network permission means none can be added quietly.

## Backups

Android's cloud backup is enabled for the **database only**; the photos are excluded, because a
few hundred photos would blow the backup quota and they are already on the phone and in the
export. A device-to-device transfer carries both. See `app/src/main/res/xml/backup_rules.xml`.

If the amounts matter to you — and they are the reason the app exists — export after each
function and keep the ZIP somewhere else. One phone is one phone.

## The release signing key

There is deliberately no keystore and no password in this repository. It is public: a signing key
committed here would let anyone build an APK that Android accepts as an upgrade to Aaher, and a
published key cannot be taken back. CI signs releases from GitHub Actions secrets, and
[`tools/release-env.sh`](tools/release-env.sh) signs local builds from the macOS Keychain.

## Reporting a vulnerability

Please do not open a public issue. Use GitHub's
[private vulnerability reporting](../../security/advisories/new) on this repository instead.
