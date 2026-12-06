#!/bin/bash
# Sets up the release signing environment from the macOS Keychain.
#
#   source tools/release-env.sh && ./gradlew assembleRelease
#
# There is deliberately no keystore and no password anywhere in this repository.
# It is public: a signing key committed here would let anyone build an APK that
# Android accepts as an upgrade to Aaher, and a published key cannot be taken
# back. CI signs releases from GitHub Actions secrets instead, and this script is
# for signing locally.
#
# The Keychain holds both items, so nothing has to be remembered or filed away:
#
#   aaher-keystore-password   the store and key password
#   aaher-keystore-base64     the keystore itself
#
# Both are under the account "aaher" in the login keychain, which syncs through
# iCloud Keychain if that is on, which is also the backup.
#
# To create them the first time:
#
#   keytool -genkeypair -v -keystore ~/.aaher/release.keystore -alias aaher \
#           -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=aaher"
#   security add-generic-password -a aaher -s aaher-keystore-password -w '<password>'
#   security add-generic-password -a aaher -s aaher-keystore-base64 \
#           -w "$(base64 < ~/.aaher/release.keystore)"
#
# The CN must stay "aaher": the release workflow checks the certificate's DN to
# be sure the published APK was signed with this key and not an accidental one.
set -euo pipefail

ACCOUNT=aaher
KEYSTORE_DIR="$HOME/.aaher"
KEYSTORE="$KEYSTORE_DIR/release.keystore"

keychain() {
    security find-generic-password -a "$ACCOUNT" -s "$1" -w 2>/dev/null || true
}

PASSWORD="$(keychain aaher-keystore-password)"
if [ -z "$PASSWORD" ]; then
    echo "No signing password in the Keychain." >&2
    echo "Expected account '$ACCOUNT', service 'aaher-keystore-password'." >&2
    return 1 2>/dev/null || exit 1
fi

# Rebuild the keystore from the Keychain when it is not on disk: a new machine,
# or a cleaned home directory. The file is a cache; the Keychain is the source.
if [ ! -f "$KEYSTORE" ]; then
    ENCODED="$(keychain aaher-keystore-base64)"
    if [ -z "$ENCODED" ]; then
        echo "No keystore in the Keychain either; it cannot be reconstructed." >&2
        return 1 2>/dev/null || exit 1
    fi
    mkdir -p "$KEYSTORE_DIR"
    chmod 700 "$KEYSTORE_DIR"
    printf '%s' "$ENCODED" | base64 --decode > "$KEYSTORE"
    chmod 600 "$KEYSTORE"
    echo "Restored $KEYSTORE from the Keychain."
fi

export AAHER_KEYSTORE="$KEYSTORE"
export AAHER_KEYSTORE_PASSWORD="$PASSWORD"
export AAHER_KEY_PASSWORD="$PASSWORD"
export AAHER_KEY_ALIAS="$ACCOUNT"

echo "Release signing ready (keystore: $AAHER_KEYSTORE)"
