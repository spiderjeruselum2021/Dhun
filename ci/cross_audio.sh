L="[ti:Sample]"; for i in $(seq 1 14); do s=$((i*4)); L="$L
[00:$(printf %02d $s).00]Sample line number $i of this test song"; done
ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=500:duration=70" -metadata title="Words Inside" -metadata artist="Test Singer" -metadata LYRICS="$L" music/Demo/words.flac </dev/null
ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=620:duration=60:sample_rate=22050" -metadata title="Other Rate" -metadata artist="Test Singer" music/Demo/rate.mp3 </dev/null
