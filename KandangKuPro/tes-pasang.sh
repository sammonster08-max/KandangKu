#!/bin/bash
# Pasang APK di emulator, buka aplikasinya, dan pastikan tidak tertutup sendiri.
set -e
PKG=id.kandangku.peternakan
adb install hasil/KandangKuPro.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb logcat -c
adb shell am start -W -n $PKG/id.kandangku.pro.MainActivity
sleep 20
adb logcat -d -b crash
adb shell pidof $PKG
adb shell uiautomator dump /sdcard/ui.xml
adb shell cat /sdcard/ui.xml | grep -o 'text="[^"]\+"' | tee ui.txt
grep -q "Sapi aktif" ui.txt
# Buka ulang untuk memastikan database terbaca kembali.
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/id.kandangku.pro.MainActivity
sleep 8
adb shell pidof $PKG
shot() {
  adb exec-out screencap -p > s.png
  echo "SHOT_$1 $(convert s.png -resize 360x -quality 65 jpg:- | base64 -w0)"
}
shot terang
adb shell cmd uimode night yes
sleep 6
shot gelap
adb shell input swipe 540 1600 540 500 300
sleep 3
shot gulir
echo "LULUS: APK terpasang dan terbuka"
