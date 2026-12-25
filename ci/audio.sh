set -e
mkdir -p music/TagTest music/Demo
g() { ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=$1:duration=$2" "${@:3}" </dev/null; }
g 440 40 -b:a 128k music/TagTest/tone.mp3; g 440 40 -c:a aac music/TagTest/tone.m4a; g 440 40 music/TagTest/tone.flac
g 440 40 -c:a libvorbis music/TagTest/tone.ogg; g 440 40 -c:a libopus music/TagTest/tone.opus
g 300 40 music/TagTest/interrupted.mp3; echo "not music" > music/TagTest/broken.mp3
i=0
while IFS='|' read -r t a l ge y; do i=$((i+1)); c="#$(printf %06x $((i*1234567%16777215)))"
  if [ $((i%3)) = 0 ]; then ffmpeg -loglevel error -y -f lavfi -i "aevalsrc='0.45*sin(2*PI*90*t)*exp(-5*mod(t,0.5))+0.22*sin(2*PI*220*pow(2,floor(23*abs(sin(floor(t*2.3)*(1.7+$i*0.61)+$i)))/12)*t)+0.15*sin(2*PI*130.8*pow(2,floor(11*abs(sin(floor(t*0.6)*(2.3+$i*0.37))))/12)*t)+0.1*sin(2*PI*1320*t)*exp(-6*mod(t,0.25))+0.5*(random(0)-0.5)*exp(-14*mod(t+0.25,0.5))':d=$((60+i*7))" -metadata title="$t" -metadata artist="$a" -metadata album="$l" -metadata genre="$ge" -metadata date=$y "music/Demo/$i.mp3" </dev/null
  else ffmpeg -loglevel error -y -f lavfi -i "color=$c:s=500x500:d=1" -frames:v 1 c.jpg </dev/null
    ffmpeg -loglevel error -y -f lavfi -i "aevalsrc='0.45*sin(2*PI*90*t)*exp(-5*mod(t,0.5))+0.22*sin(2*PI*220*pow(2,floor(23*abs(sin(floor(t*2.3)*(1.7+$i*0.61)+$i)))/12)*t)+0.15*sin(2*PI*130.8*pow(2,floor(11*abs(sin(floor(t*0.6)*(2.3+$i*0.37))))/12)*t)+0.1*sin(2*PI*1320*t)*exp(-6*mod(t,0.25))+0.5*(random(0)-0.5)*exp(-14*mod(t+0.25,0.5))':d=$((60+i*7))" -i c.jpg -map 0 -map 1 -c:v copy -disposition:v attached_pic -metadata title="$t" -metadata artist="$a" -metadata album="$l" -metadata genre="$ge" -metadata date=$y "music/Demo/$i.mp3" </dev/null; fi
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
mkdir -p "music/Demo/Old phone"; cp music/Demo/1.mp3 "music/Demo/Old phone/1 copy.mp3"
ffmpeg -loglevel error -y -i music/Demo/2.mp3 -map 0:a -map_metadata 0 -b:a 192k "music/Demo/Old phone/Hill Road hq.mp3" </dev/null
n=0
while IFS='|' read -r t a l ge; do n=$((n+1))
ffmpeg -loglevel error -y -i music/Demo/$n.mp3 -map 0:a -metadata title="$t" -metadata artist="$a" -metadata album="$l" -metadata genre="$ge" -af "volume=0.$((n+3)),lowpass=f=$((n*1500))" "music/Demo/screen$n.mp3" </dev/null
done <<'L'
Test Voyage|Test Composer|Space Story (Original Motion Picture Soundtrack)|Soundtrack
Test Quest|Test Composer|Pixel Quest (Original Game Soundtrack)|Electronic
Test Opening|Test Singer|Sky Academy Anime OST|
Test Title Theme|Test Composer|Harbour: Season 2 (Original Soundtrack)|
L
ffmpeg -loglevel error -y -f lavfi -i "anoisesrc=color=pink:amplitude=0.5:duration=40" -b:a 64k -ac 2 -metadata title="Old Rip" -metadata artist="Test Ripper" music/TagTest/low64.mp3 </dev/null
ffmpeg -loglevel error -y -f lavfi -i "anoisesrc=color=pink:amplitude=0.5:duration=40" -c:a aac -b:a 128k -cutoff 16000 -ac 2 -metadata title="Tube Rip" -metadata artist="Test Ripper" music/TagTest/yt128.m4a </dev/null
while IFS='|' read -r n d; do ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=330:duration=$d" -b:a 64k "music/Demo/$n.mp3" </dev/null; done <<'L'
Coldplay - Yellow (Official Video)|266
02 - Coldplay - Fix You [320kbps]|295
Arijit Singh - Channa Mereya|289
Zzqx Nonsense Recording Vvk|70
L
mkdir -p music/Demo/Downloads
ffmpeg -loglevel error -y -i music/Demo/3.mp3 -map 0:a -map_metadata -1 -af "adelay=8000:all=1,volume=0.5,lowpass=f=6000" -ar 48000 -b:a 96k music/Demo/Downloads/zxqv.m4a </dev/null
ffmpeg -loglevel error -y -i music/Demo/5.mp3 -map 0:a -map_metadata -1 -t 80 "music/Demo/Downloads/Lantern (1).mp3" </dev/null
ffmpeg -loglevel error -y -i music/Demo/6.mp3 -map 0:a -map_metadata -1 -b:a 96k "music/Demo/Downloads/Night Market.mp3" </dev/null
ls -R music/Demo
# A made-up video for the "Your video" visual, tall, with a sound track that must not be heard
mkdir -p music/Movies
ffmpeg -loglevel error -y -f lavfi -i "gradients=s=360x640:r=30:d=8:speed=0.05:c0=0x201040:c1=0xe04080:c2=0x20c0d0:n=3,drawgrid=w=60:h=60:c=white@0.4,drawbox=x=0:y=0:w=20:h=20:c=yellow:t=fill,drawbox=x=340:y=620:w=20:h=20:c=yellow:t=fill" -f lavfi -i "sine=1000:d=8" -c:v libx264 -pix_fmt yuv420p -c:a aac -shortest music/Movies/clip.mp4 </dev/null
