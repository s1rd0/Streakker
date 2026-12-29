#!/usr/bin/env bash
# Only run on the disposable Linux runner. Never target a developer's connected phone.
set -euo pipefail
[[ "$GITHUB_ACTIONS" == true && "$RUNNER_OS" == Linux ]]
export ANDROID_SERIAL=emulator-5554
image='system-images;android-35;default;x86_64'
sdkmanager --install 'emulator' "$image" >/dev/null
sudo chown "$(id -u)" /dev/kvm
export ANDROID_AVD_HOME="$RUNNER_TEMP/avd"
mkdir -p "$ANDROID_AVD_HOME"
avd="$ANDROID_AVD_HOME/streakker.avd"
echo no | avdmanager create avd --name streakker --package "$image" --device pixel_6 --path "$avd"
test -f "$avd/config.ini"
sed -i -E '/^hw\.(lcd\.(width|height|density)|keyboard|vibrator)\s*=/d' "$avd/config.ini"
cat >> "$avd/config.ini" <<'EOF'
hw.lcd.width=840
hw.lcd.height=1824
hw.lcd.density=344
hw.keyboard=yes
hw.vibrator=yes
EOF
"$ANDROID_HOME/emulator/emulator" -avd streakker -no-window -no-boot-anim -no-audio -no-snapshot \
  -gpu swiftshader_indirect -cores 2 -memory 3072 -port 5554 > "$RUNNER_TEMP/emulator.log" 2>&1 &
emulator_pid=$!
trap 'kill "$emulator_pid" 2>/dev/null || true' EXIT
for _ in {1..100}; do
  if ! kill -0 "$emulator_pid" 2>/dev/null; then tail -60 "$RUNNER_TEMP/emulator.log"; exit 1; fi
  if [[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; then break; fi
  sleep 3
done
if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" != 1 ]]; then
  tail -60 "$RUNNER_TEMP/emulator.log"
  exit 1
fi
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put system screen_off_timeout 1800000
adb shell settings put system haptic_feedback_enabled 1
./gradlew --max-workers=3 :app:connectedDebugAndroidTest
