# Cutting a release

Pushing a `v*` tag builds, signs and publishes the APK
([`.github/workflows/release.yml`](../.github/workflows/release.yml)). The tag is
checked against [`VERSION`](../VERSION) first, so a mistyped tag fails loudly
instead of shipping an APK labelled with the wrong number.

## One-time: the signing key

**This has to be done by a person, once, and the key must then never be lost.**
Android identifies an app by its signing key: an installed copy can only be
upgraded by a build signed with the same one. Lose it and the only way forward is
a new application id and every user uninstalling and reinstalling — losing their
data, which for this app means a wedding's envelopes.

The key is not in this repository and must never be. It lives in three places:
the macOS Keychain, which is the backup; the repository's GitHub secrets, which is
how CI signs; and `~/.aaher/release.keystore`, which is only a cache of the first.

### 1. Make the key

```bash
mkdir -p ~/.aaher && keytool -genkeypair -v -keystore ~/.aaher/release.keystore -alias aaher -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=aaher, O=aaher, C=IN"
```

`keytool` asks for a keystore password and then a key password — pressing Return
at the second makes it the same as the first, which is fine. The alias must be
`aaher` and the certificate must read `CN=aaher`: the workflow verifies both, so
a key made with different ones will fail the build rather than ship. It leaves
the file world-readable, so:

```bash
chmod 700 ~/.aaher && chmod 600 ~/.aaher/release.keystore
```

### 2. Put the key and its password in the Keychain

This is the backup — the login keychain syncs through iCloud Keychain — and it
is what lets everything after this step read the password instead of asking you
to retype it.

```bash
security add-generic-password -a aaher -s aaher-keystore-password -w
```

```bash
security add-generic-password -a aaher -s aaher-keystore-base64 -w "$(base64 < ~/.aaher/release.keystore)"
```

The first has `-w` last and no value, which `man security` calls the recommended
form: it prompts, so the password stays out of your shell history. Neither
command overwrites an existing item, so re-running one is safe — it just fails.

Both must be typed at a real shell prompt. Run through anything that has no
keyboard attached, the prompt reads EOF and stores an **empty** password without
saying so.

### 3. Hand the key to GitHub

Piped from the Keychain rather than retyped: no password in the history, and no
typo that would produce a secret which does not match the key — a mismatch only
shows up as a failed release build.

```bash
base64 -i ~/.aaher/release.keystore | gh secret set AAHER_KEYSTORE_BASE64 --repo amrakshay/aaher
```

```bash
security find-generic-password -a aaher -s aaher-keystore-password -w | gh secret set AAHER_KEYSTORE_PASSWORD --repo amrakshay/aaher
```

```bash
security find-generic-password -a aaher -s aaher-keystore-password -w | gh secret set AAHER_KEY_PASSWORD --repo amrakshay/aaher
```

Without the secrets the workflow refuses to publish rather than quietly producing
an unsigned APK — an unsigned build cannot upgrade an installed copy, and whoever
is running the gift table would find that out at the wedding.

### 4. Check it, before relying on it

```bash
source tools/release-env.sh && keytool -list -keystore "$AAHER_KEYSTORE" -storepass:env AAHER_KEYSTORE_PASSWORD -alias aaher
```

Sourcing the script succeeding means the Keychain password really does open the
keystore; `keytool` printing `Owner: CN=aaher` means the workflow's certificate
check will pass. `-storepass:env` keeps the password out of the command line.

That script is also how a local release build signs, rebuilding
`~/.aaher/release.keystore` from the Keychain first if the file is gone — a new
machine, or a cleaned home directory:

```bash
source tools/release-env.sh && ./gradlew assembleRelease
```

This is the same arrangement as the nudge app, deliberately: one habit, two
repositories, the account name and the `CN` being the only things that differ.

## Each release

1. **Decide the number.** Semantic versioning. Below 1.0.0 the app is saying it
   has not yet been through a real function on real hardware; that is currently
   true and the README says so.
2. **Write the changelog section.** Rename `## [Unreleased]` to
   `## [x.y.z] — YYYY-MM-DD`. The workflow lifts exactly this section into the
   release notes, so it is read by people installing the APK, not by developers.
3. **Set `VERSION`** to the same number. The Android build reads it at configure
   time and derives `versionCode` from it, so the APK and the repository cannot
   disagree.
4. **Commit and push to `main`**, and let CI go green first.
5. **Tag and push the tag:**

```bash
git tag -a v0.1.0 -m "aaher 0.1.0" && git push origin v0.1.0
```

6. **Watch it.** The workflow runs the tests again, refuses to continue without
   the signing secrets, verifies the APK is signed with `CN=aaher`, re-checks
   that the release build still requests no `INTERNET` permission, and publishes
   `aaher-vx.y.z.apk` with the changelog section as the notes.

A tag containing a hyphen (`v0.2.0-rc1`) is published as a pre-release.

## Before the first release, check by hand

The release build is minified and resource-shrunk, which the debug build is not.
R8 can remove something that is only reached reflectively, and the symptom is a
crash on a user's phone rather than a failed build. So the release APK gets run:

```bash
./gradlew assembleRelease
```

Sign the output with the local debug key purely to make it installable, then walk
the whole flow — create a function, capture, keep, open the entries list, export.
Done on **2026-12-06** against the API 34 emulator: the row was written, the
thumbnail decoded, the blur flag raised, and the export produced a ZIP and opened
the share sheet. R8 broke nothing.
