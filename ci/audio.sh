set -e
mkdir -p music/TagTest music/Demo
g() { ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=$1:duration=$2" "${@:3}" </dev/null; }
g 440 40 -b:a 128k music/TagTest/tone.mp3; g 440 40 -c:a aac music/TagTest/tone.m4a; g 440 40 music/TagTest/tone.flac
g 440 40 -c:a libvorbis music/TagTest/tone.ogg; g 440 40 -c:a libopus music/TagTest/tone.opus
g 300 40 music/TagTest/interrupted.mp3; echo "not music" > music/TagTest/broken.mp3
i=0
while IFS='|' read -r t a l ge y; do i=$((i+1)); c="#$(printf %06x $((i*1234567%16777215)))"
  if [ $((i%3)) = 0 ]; then g $((200+i*40)) $((60+i*7)) -metadata title="$t" -metadata artist="$a" -metadata album="$l" -metadata genre="$ge" -metadata date=$y "music/Demo/$i.mp3"
  else ffmpeg -loglevel error -y -f lavfi -i "color=$c:s=500x500:d=1" -frames:v 1 c.jpg </dev/null
    ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=$((200+i*40)):duration=$((60+i*7))" -i c.jpg -map 0 -map 1 -c:v copy -disposition:v attached_pic -metadata title="$t" -metadata artist="$a" -metadata album="$l" -metadata genre="$ge" -metadata date=$y "music/Demo/$i.mp3" </dev/null; fi
done <<'L'
River Morning|Test Artist One|Water Songs|Folk|2019
Hill Road|Test Artist One|Water Songs|Folk|2019
Paper Boats|Test Artist Two|Monsoon|Pop|2021
Lantern|Test Artist Two|Monsoon|Pop|2021
Slow Train|Test Artist Three|Platforms|Rock|2015
Night Market|Test Artist Three|Platforms|Rock|2015
Pine Rain|Test Artist One|Cloud Atlas Road|Folk|2022
Glass Lake|Test Artist Four|Still|Ambient|2020
Loud Room|Test Artist Five|Noise|Metal|2018
Orchid|Test Artist Four|Still|Ambient|2020
L
g 350 70 "music/Demo/01 - Arijit Singh - Tum Hi Ho (320 kbps).mp3"
