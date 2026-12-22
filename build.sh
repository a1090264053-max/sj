set -e
export PATH=$PWD/android-15:$PATH
J=android-35/android.jar
mkdir -p classes dex
java -jar ecj.jar -1.8 -proc:none -bootclasspath $J:android-15/core-lambda-stubs.jar -d classes app/src/main/java/pocket/pad/Main.java
d8 --lib $J --min-api 28 --output dex classes/pocket/pad/*.class
aapt2 link -I $J --manifest app/src/main/AndroidManifest.xml -o base.apk
zip -jq base.apk dex/classes.dex
zipalign -f 4 base.apk aligned.apk
apksigner sign --ks test.p12 --ks-pass pass:android --out ../output/Pad.apk aligned.apk
apksigner verify --verbose ../output/Pad.apk
aapt dump badging ../output/Pad.apk | head
