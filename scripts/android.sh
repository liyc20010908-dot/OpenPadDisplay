#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="${JAVA_HOME:?}/bin:${BUILD_TOOLS:?}:$PATH"
: "${ANDROID_JAR:?}"
umask 077
mkdir -p .build dist
b=$(mktemp -d .build/android.XXXXXX)
mkdir "$b/classes" "$b/dex"
jar=.build/zxing-core-3.5.3.jar
if [[ ! -f $jar ]];then
 curl -fLsS https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar -o "$jar"
fi
echo "8d8064c1636fdaef7189dd9055c7d59950a8940a12f2293956446ec3c109fd82  $jar" | shasum -a 256 -c -
aapt2 compile --dir android/res -o "$b/res.zip"
aapt2 link -I "$ANDROID_JAR" --manifest android/AndroidManifest.xml -o "$b/base.apk" "$b/res.zip"
javac -encoding UTF-8 --release 8 -cp "$ANDROID_JAR:$jar" -d "$b/classes" android/{Desk,Pair,Pairing,Route5}.java
d8 --min-api 26 --lib "$ANDROID_JAR" --output "$b/dex" "$b"/classes/org/openpaddisplay/client/*.class "$jar"
zip -qj "$b/base.apk" "$b/dex/classes.dex"
zip -q "$b/base.apk" LICENSES/ZXing-Apache-2.0.txt
zipalign -f 4 "$b/base.apk" "$b/signed-input.apk"
keys="${OPD_KEYS:-$HOME/.openpaddisplay-signing}"
mkdir -p "$keys"
if [[ ! -e "$keys/android.jks" ]];then
 [[ ! -e "$keys/password" ]] || exit 1
 openssl rand -hex 32 > "$keys/password"
 keytool -genkeypair -alias opd -keystore "$keys/android.jks" -storepass:file "$keys/password" -keyalg RSA -keysize 3072 -validity 10000 -dname CN=OpenPadDisplay
fi
apksigner sign --ks "$keys/android.jks" --ks-pass "file:$keys/password" --out dist/OpenPadDisplay.apk "$b/signed-input.apk"
apksigner verify dist/OpenPadDisplay.apk
aapt2 dump badging dist/OpenPadDisplay.apk |sed -n '1p'
