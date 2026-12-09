#!/bin/bash
# Build APK Smart TV Launcher — pipeline manual (tanpa Gradle daemon).
#
# Alasan: Gradle daemon tidak bisa jalan di VM ini ("Could not receive a
# message from the daemon", sudah dites sampai proyek Gradle kosong).
# Pipeline ini memakai tool resmi gratis: kotlinc + aapt2 + javac + d8 +
# zipalign + apksigner. Hasil setara `assembleDebug` untuk proyek tanpa
# dependensi eksternal.
#
# Jalankan HANYA saat tidak ada render Blender/Remotion berjalan.
#   ./build.sh
set -e
cd "$(dirname "$0")"

PROJ="$PWD"
SDK=~/android-sdk
JDKDIR=$(ls -d ~/tools/jdk-17.0.21.1+2/ | head -n1)
KOTLINC=~/tools/kotlin-compiler-1.9.24/kotlinc/bin/kotlinc
export JAVA_HOME="$JDKDIR"
export PATH="$JDKDIR/bin:$SDK/build-tools/34.0.0:$SDK/platform-tools:$PATH"

OUT="$PROJ/build"
rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

# Wallpaper disimpan di repo sebagai base64 (folder wallpapers-b64/) karena
# push GitHub via CLI hanya membawa file teks — decode ke .webp bila belum ada.
for b64 in "$PROJ/wallpapers-b64"/*.webp.b64; do
  base=$(basename "$b64" .b64)
  webp="$PROJ/app/src/main/assets/wallpapers/$base"
  if [ ! -f "$webp" ]; then
    echo "decode wallpaper: $base"
    base64 -d "$b64" > "$webp"
  fi
done

AAPT2="$SDK/build-tools/34.0.0/aapt2"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
KOTLIN_STDLIB=~/tools/kotlin-compiler-1.9.24/kotlinc/lib/kotlin-stdlib.jar

echo "== 1. aapt2 compile resources =="
"$AAPT2" compile --dir "$PROJ/app/src/main/res" -o "$OUT/compiled.zip"

echo "== 2. aapt2 link + R.java =="
"$AAPT2" link -o "$OUT/app.unaligned.apk" \
  --manifest "$PROJ/app/src/main/AndroidManifest.xml" \
  -I "$ANDROID_JAR" \
  -A "$PROJ/app/src/main/assets" \
  --java "$OUT/gen" \
  --min-sdk-version 28 --target-sdk-version 34 \
  "$OUT/compiled.zip"

echo "== 3. javac (R.java dulu, supaya kotlinc melihat R) =="
find "$OUT/gen" -name '*.java' > "$OUT/r-sources.txt"
javac -source 8 -target 8 -cp "$ANDROID_JAR" -d "$OUT/classes" @"$OUT/r-sources.txt"

echo "== 4. kotlinc =="
find "$PROJ/app/src/main/java" -name '*.kt' > "$OUT/sources.txt"
"$KOTLINC" -cp "$ANDROID_JAR:$OUT/classes" -d "$OUT/classes" @"$OUT/sources.txt"

echo "== 5. d8 (dex) =="
# d8 di build-tools ini menolak direktori sebagai input program —
# kemas classes jadi jar dulu (terbukti diterima).
rm -rf "$OUT/classes/META-INF"
jar cf "$OUT/classes.jar" -C "$OUT/classes" .
"$SDK/build-tools/34.0.0/d8" --min-api 28 \
  --lib "$ANDROID_JAR" \
  --output "$OUT/dex" "$OUT/classes.jar" "$KOTLIN_STDLIB"

echo "== 6. tambah classes.dex ke APK =="
(cd "$OUT/dex" && zip -q -r "$OUT/app.unaligned.apk" classes.dex)

echo "== 7. zipalign =="
"$SDK/build-tools/34.0.0/zipalign" -f 4 "$OUT/app.unaligned.apk" "$OUT/app.apk"

echo "== 8. keystore debug (sekali) + apksigner =="
KEYSTORE="$OUT/debug.keystore"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass android -keypass android -dname "CN=Smart TV Launcher,O=SmartTV,C=ID"
fi
"$SDK/build-tools/34.0.0/apksigner" sign --ks "$KEYSTORE" \
  --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias androiddebugkey --out "$OUT/SmartTVLauncher-v1.1.0.apk" "$OUT/app.apk"

echo "== 9. verifikasi =="
"$SDK/build-tools/34.0.0/apksigner" verify "$OUT/SmartTVLauncher-v1.1.0.apk"
"$AAPT2" dump badging "$OUT/SmartTVLauncher-v1.1.0.apk" | head -20
ls -la "$OUT/SmartTVLauncher-v1.1.0.apk"
echo "BUILD OK: $OUT/SmartTVLauncher-v1.1.0.apk"
