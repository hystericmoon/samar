#!/usr/bin/env bash
# Installs the minified release APK (signed with a throwaway key) on a running emulator,
# opens Home and Settings, shares a made-up picture to samar and checks that nothing crashed.
# Run by .github/workflows/release-smoke.yml after :app:assembleRelease.
set -euo pipefail

apk=app/build/outputs/apk/release/app-release-unsigned.apk
apksigner="$ANDROID_HOME/build-tools/37.0.0/apksigner"
work=$(mktemp -d)

alive() {
    adb logcat -d > "$work/logcat.txt"
    # grep reads to the end on purpose: with pipefail, grep -q could hide a match.
    if grep -A3 'FATAL EXCEPTION' "$work/logcat.txt" | grep 'Process: app\.samar' > /dev/null ||
        grep 'Process app\.samar .*has died' "$work/logcat.txt" > /dev/null; then
        echo "::error::samar crashed or died"
        grep -A40 'FATAL EXCEPTION' "$work/logcat.txt" || tail -n 100 "$work/logcat.txt"
        exit 1
    fi
    if ! adb shell pidof app.samar > /dev/null; then
        echo "::error::samar is not running"
        tail -n 100 "$work/logcat.txt"
        exit 1
    fi
}

# Waits until the text is on the screen; leaves the screen's description in $ui.
wait_for() {
    for _ in $(seq 1 30); do
        alive
        adb shell rm -f /sdcard/ui.xml
        adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
        ui=$(adb shell cat /sdcard/ui.xml 2> /dev/null || true)
        if [[ "$ui" == *"\"$1\""* ]]; then
            echo "On screen: $1"
            return 0
        fi
        sleep 2
    done
    echo "::error::Never saw '$1' on the screen"
    echo "$ui"
    exit 1
}

tap() {
    local bounds
    local -a n
    bounds=$(grep -o "content-desc=\"$1\"[^>]*" <<< "$ui" | grep -o 'bounds="[^"]*"')
    mapfile -t n < <(grep -o '[0-9]\+' <<< "$bounds")
    adb shell input tap $(((n[0] + n[2]) / 2)) $(((n[1] + n[3]) / 2))
}

keytool -genkeypair -keystore "$work/smoke.keystore" -alias smoke -keyalg RSA -keysize 2048 \
    -validity 1 -storepass android -keypass android -dname "CN=Smoke"
"$apksigner" sign --ks "$work/smoke.keystore" --ks-pass pass:android --key-pass pass:android \
    --out "$work/samar-smoke.apk" "$apk"
adb install -r "$work/samar-smoke.apk"
adb logcat -c

# Home, then Settings.
adb shell am start -W -n app.samar/.MainActivity
wait_for "Choose photo"
tap "Settings"
wait_for "Appearance"

# A small made-up picture (a colour ramp, no person), put into the phone's gallery.
python3 - "$work/smoke.png" <<'PY'
import struct, sys, zlib

size = 320
rows = b"".join(b"\0" + b"".join(bytes((x % 256, y % 256, 160)) for x in range(size)) for y in range(size))

def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

with open(sys.argv[1], "wb") as out:
    out.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0))
              + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b""))
PY
images=content://media/external/images/media
adb shell "content insert --uri $images --bind _display_name:s:samar_smoke.png --bind mime_type:s:image/png --bind relative_path:s:Pictures/"
id=$(adb shell "content query --uri $images --projection _id --where \"_display_name='samar_smoke.png'\"" |
    sed -n 's/.*_id=\([0-9][0-9]*\).*/\1/p' | head -n1)
[[ -n "$id" ]] || { echo "::error::The test picture is not in the gallery"; exit 1; }
adb shell "content write --uri $images/$id" < "$work/smoke.png"
adb exec-out "content read --uri $images/$id" | cmp - "$work/smoke.png"

# Share it to samar from a cold start, as a gallery app would. The read permission is granted
# on the intent's data; samar reads the same address from EXTRA_STREAM.
adb shell am force-stop app.samar
adb shell am start -W -n app.samar/.MainActivity -a android.intent.action.SEND -t image/png \
    -d "$images/$id" --eu android.intent.extra.STREAM "$images/$id" --grant-read-uri-permission
# This button text only appears once Quick share has read the picture and looked for faces.
wait_for "Send without hiding"
sleep 3
alive
echo "Release smoke test passed"
