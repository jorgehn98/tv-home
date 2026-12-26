#!/usr/bin/env bash
# Compiles and signs the app, and leaves it in out/home.apk. No Gradle and no libraries.
#   ANDROID_HOME   the Android SDK, with a platform and its build tools
#   JAVA_HOME      a JDK, if javac is not in the PATH
#   KEYSTORE       the signing key (~/.android/debug.keystore), and KEYSTORE_PASS its password (android)
set -euo pipefail
cd "$(dirname "$0")"

die() { printf '%s\n' "$*" >&2; exit 1; }
newest() { ls -d "$@" 2>/dev/null | sort -V | tail -n 1; }

sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[ -d "$sdk" ] || die "The Android SDK is missing: set ANDROID_HOME to its folder."
tools="$(newest "$sdk"/build-tools/[0-9]*)"
[ -x "$tools/aapt2" ] || die "There are no build tools in $sdk. Install them with: sdkmanager 'build-tools;36.0.0'"
platform="$(newest "$sdk"/platforms/android-[0-9]*)/android.jar"
[ -f "$platform" ] || die "There is no platform in $sdk. Install one with: sdkmanager 'platforms;android-36'"

if [ -n "${JAVA_HOME:-}" ]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
javac -version >/dev/null 2>&1 || die "The JDK is missing: install one or set JAVA_HOME to its folder."
command -v zip >/dev/null || die "The zip command is missing."

key="${KEYSTORE:-$HOME/.android/debug.keystore}"
export KEYSTORE_PASS="${KEYSTORE_PASS:-android}"
[ -f "$key" ] || die "There is no signing key in $key. Set KEYSTORE to yours, or make one with:
mkdir -p '$(dirname "$key")'
'$(command -v keytool || echo keytool)' -genkeypair -keystore '$key' -storepass android -alias androiddebugkey -dname CN=Debug -keyalg RSA -validity 10000"

rm -rf out && mkdir -p out/classes out/gen out/assets
cp assets/inter.ttf out/assets/
for file in apps.txt place.txt; do
    if [ -f "config/$file" ]; then cp "config/$file" out/assets/; else echo "Without config/$file"; fi
done
"$tools/aapt2" compile --dir res -o out/res.zip
"$tools/aapt2" link -I "$platform" --manifest AndroidManifest.xml -A out/assets --java out/gen \
    --min-sdk-version 29 --target-sdk-version 29 --version-code 2 --version-name 1.1 -o out/raw.apk out/res.zip
find src out/gen -name '*.java' >out/sources
javac -nowarn -source 11 -target 11 -Xlint:-options -cp "$platform" -d out/classes @out/sources
"$tools/d8" --release --min-api 29 --lib "$platform" --output out $(find out/classes -name '*.class')
(cd out && zip -q raw.apk classes.dex)
"$tools/zipalign" -f 4 out/raw.apk out/aligned.apk
"$tools/apksigner" sign --ks "$key" --ks-pass env:KEYSTORE_PASS --out out/home.apk out/aligned.apk
ls -l out/home.apk
