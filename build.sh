#!/usr/bin/env bash
# Builds FolderSorter.apk with the Debian/Ubuntu Android tools:
#   apt install aapt dalvik-exchange apksigner zipalign android-sdk-platform-23
set -euo pipefail
cd "$(dirname "$0")"
ANDROID_JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
OUT=build
rm -rf "$OUT" && mkdir -p "$OUT/gen" "$OUT/classes"

# 1. Resources + manifest -> R.java and a resource-only APK
aapt package -f -m -J "$OUT/gen" -M AndroidManifest.xml -S res -I "$ANDROID_JAR" \
    -F "$OUT/unsigned.apk"

# 2. Java -> .class (Java 8 bytecode, no lambdas so dx can read it)
javac -nowarn -Xlint:-options --release 8 -classpath "$ANDROID_JAR" -d "$OUT/classes" \
    $(find src "$OUT/gen" -name '*.java')

# 3. .class -> classes.dex, then add it to the APK
dalvik-exchange --dex --min-sdk-version=24 --output="$OUT/classes.dex" "$OUT/classes"
(cd "$OUT" && aapt add unsigned.apk classes.dex >/dev/null)

# 4. Align and sign
zipalign -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
# Signing key: from CI secrets if given, else a local keystore.jks (created on first run).
KS_PASS=${KEYSTORE_PASSWORD:-foldersorter}
if [ -n "${KEYSTORE_BASE64:-}" ]; then
    # Strip spaces/line breaks that sneak in when pasting (e.g. Windows CRLF).
    if ! printf '%s' "$KEYSTORE_BASE64" | tr -d ' \r\n\t' | base64 -d > "$OUT/release.jks" 2>/dev/null; then
        echo "ERROR: KEYSTORE_BASE64 isn't valid base64. Re-copy it from keystore.jks." >&2
        exit 1
    fi
    KS="$OUT/release.jks"
else
    KS=keystore.jks
    if [ ! -f "$KS" ]; then
        echo "No keystore found: creating $KS (keep it safe and out of git)."
        keytool -genkeypair -keystore "$KS" -storepass "$KS_PASS" -keypass "$KS_PASS" \
            -alias app -keyalg RSA -keysize 2048 -validity 10000 \
            -dname "CN=Folder Sorter" >/dev/null 2>&1
    fi
fi
if ! keytool -list -keystore "$KS" -storepass "$KS_PASS" >/dev/null 2>&1; then
    echo "ERROR: the keystore password is wrong, or the file isn't a keystore." >&2
    exit 1
fi
apksigner sign --ks "$KS" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
    --ks-key-alias app --out FolderSorter.apk "$OUT/aligned.apk"
apksigner verify --verbose --print-certs FolderSorter.apk | grep -E "^Verifie|SHA-256"
echo "Built $(pwd)/FolderSorter.apk"
