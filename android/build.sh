#!/usr/bin/env bash
# Bina docs/balas-komen.apk pada Ubuntu 24.04. Pasang dahulu:
#   sudo apt install aapt apksigner zipalign libandroid-23-java dalvik-exchange libandroid-json-org-java default-jdk
# Kunci tandatangan: letak di android/balas-komen.jks dan kata laluannya dalam KEY_PASS.
# Fail kunci itu JANGAN dimuat naik ke GitHub.
set -euo pipefail
cd "$(dirname "$0")"
: "${KEY_PASS:?Tetapkan KEY_PASS dahulu}"
export KEY_PASS
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf build; mkdir -p build/gen build/classes build/test build/assets
cp ../docs/index.html ../docs/default.js ../docs/youtube.js ../docs/app.js ../docs/figtree.woff2 build/assets/

javac -encoding UTF-8 -cp /usr/share/java/json-android.jar -d build/test src/my/balaskomen/Replies.java test/RepliesTest.java
java -cp build/test:/usr/share/java/json-android.jar my.balaskomen.RepliesTest ../docs/default.js

# Nombor versi pada skrip hanya untuk cache browser; dalam app ia tidak diperlukan.
sed -i -E 's/\.js\?v=[0-9]+/.js/' build/assets/index.html
cp ../docs/channel.js build/assets/

aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -A build/assets -I "$JAR" -0 arsc -F build/raw.apk
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$JAR" -d build/classes $(find src build/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=23 --output=build/classes.dex build/classes
(cd build && aapt add raw.apk classes.dex >/dev/null)
zipalign -f 4 build/raw.apk build/aligned.apk
apksigner sign --ks balas-komen.jks --ks-pass env:KEY_PASS --out ../docs/balas-komen.apk build/aligned.apk
rm -f ../docs/balas-komen.apk.idsig
apksigner verify --verbose ../docs/balas-komen.apk | head -5
