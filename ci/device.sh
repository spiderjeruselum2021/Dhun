P=com.sharad.dhun; mkdir -p out
adb install -r -g app/build/outputs/apk/debug/app-debug.apk; adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow
for f in music/TagTest/tone.*; do ffmpeg -loglevel error -i $f -map 0:a -c copy -f md5 - | sed "s#^#$(basename $f) #"; done > out/audio_before.txt
for i in $(seq 1 30); do adb shell 'mkdir -p /sdcard/Music/TagTest && touch /sdcard/Music/.ok && ls /sdcard/Music/.ok' && break; sleep 4; done; sleep 10; adb shell mkdir -p /sdcard/Music/TagTest /sdcard/Music/Demo; adb push music/TagTest/. /sdcard/Music/TagTest/; adb push music/Demo/. /sdcard/Music/Demo/; adb push music/Movies/. /sdcard/Movies/; adb shell ls /sdcard/Music/TagTest /sdcard/Movies
adb shell content call --uri content://media --method scan_volume --arg external_primary; sleep 12
adb logcat -c
adb shell am instrument -w $P.test/androidx.test.runner.AndroidJUnitRunner | tee out/instrument.txt; adb logcat -d -s System.out > out/online.txt
mkdir -p back; adb pull /sdcard/Music/TagTest back/
for f in back/TagTest/tone.*; do ffmpeg -loglevel error -i $f -map 0:a -c copy -f md5 - | sed "s#^#$(basename $f) #"; done > out/audio_after.txt
adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow
adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb shell settings put global hide_error_dialogs 1
timeout 1500 python3 ci/tour.py
timeout 30 adb logcat -d -b crash > out/crash.txt; timeout 30 adb logcat -d | grep -E "AndroidRuntime|dhun|ExoPlayer|MediaSession|clip:|visual:|TextureView|MediaCodec" | grep -v onSessionPlayback | tail -300 > out/log.txt
true
