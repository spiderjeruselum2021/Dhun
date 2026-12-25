P=com.sharad.dhun; mkdir -p out
adb install -r -g app/build/outputs/apk/debug/app-debug.apk; adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow; adb shell appops set $P SYSTEM_ALERT_WINDOW allow
for i in $(seq 1 30); do adb shell 'mkdir -p /sdcard/Music/Demo && touch /sdcard/Music/.ok && ls /sdcard/Music/.ok' && break; sleep 4; done; sleep 8
adb shell mkdir -p /sdcard/Music/Demo /sdcard/Music/TagTest; adb push music/Demo/. /sdcard/Music/Demo/; adb push music/TagTest/. /sdcard/Music/TagTest/
adb shell content call --uri content://media --method scan_volume --arg external_primary; sleep 12
adb shell settings put global hide_error_dialogs 1; adb logcat -G 8M; adb logcat -c
adb shell am instrument -w -e class $P.LyricsTest $P.test/androidx.test.runner.AndroidJUnitRunner | tee out/instrument.txt; adb logcat -d -s System.out > out/online.txt
adb logcat -c
timeout 900 python3 ci/cross.py 2>&1 | tee out/tour.txt
adb logcat -d -b crash > out/crash.txt; adb logcat -d -s DhunCross DhunPlay > out/cross.txt; adb logcat -d | grep -E "AndroidRuntime|ExoPlayer|MediaSession|AudioFocus" | tail -200 > out/log.txt
true
