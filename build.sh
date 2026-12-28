#!/bin/bash
# Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="${HALO_BUILD_TOOLS:-$SDK/build-tools/35.0.0}"
JAR="${HALO_ANDROID_JAR:-$SDK/platforms/android-36/android.jar}"
D=$(mktemp -d)
trap 'rm -rf "$D"' EXIT
mkdir -p "$D/gen" "$D/classes" "$D/dex"
R=app/src/main
"$BT/aapt2" compile --dir "$R/res" -o "$D/resources.zip"
"$BT/aapt2" link --manifest "$R/AndroidManifest.xml" -I "$JAR" --java "$D/gen" -o "$D/unsigned.apk" "$D/resources.zip"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -d "$D/classes" "$R"/java/in/namai/halolink/*.java "$D"/gen/in/namai/halolink/R.java
"$BT/d8" --release --min-api 31 --lib "$JAR" --output "$D/dex" "$D/classes"/in/namai/halolink/*.class
(cd "$D/dex" && zip -q -0 "$D/unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$D/unsigned.apk" "$D/aligned.apk"
KEY="${HALO_KEYSTORE:-$HOME/.android/halo-local.p12}"
mkdir -p "$(dirname "$KEY")"
if [[ ! -f "$KEY" ]]; then
  (umask 077; keytool -genkeypair -keystore "$KEY" -storetype PKCS12 -storepass:env HALO_STORE_PASS -alias halo -keyalg RSA -keysize 3072 -validity 5000 -dname 'CN=Halo Personal Build')
fi
"$BT/apksigner" sign --ks "$KEY" --ks-pass env:HALO_STORE_PASS --ks-key-alias halo --out SpaceDive.apk "$D/aligned.apk"
"$BT/apksigner" verify --verbose --print-certs SpaceDive.apk
"$BT/zipalign" -c 4 SpaceDive.apk
