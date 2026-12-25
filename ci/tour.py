import subprocess as sp, time, re, html
def sh(c):
    try: return sp.run(['adb','shell',c],capture_output=True,text=True,timeout=60).stdout
    except sp.TimeoutExpired: print('TIMED OUT',c,flush=True); return ''
W=''
def nodes():
    for _ in range(4):
        sh('rm -f /sdcard/u.xml; uiautomator dump '+W+' /sdcard/u.xml'); x=sh('cat /sdcard/u.xml')
        r=[(html.unescape(t),html.unescape(d),tuple(map(int,b))) for t,d,*b in re.findall(r'<node[^>]*? text="([^"]*)"[^>]*?content-desc="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)]
        if r: return r
        time.sleep(1)
    return []
def find(s,last=False):
    m=[n for n in nodes() if n[0].strip()==s or n[1]==s] or [n for n in nodes() if s in n[0] or s in n[1]]
    return m[-1 if last else 0] if m else None
def tap(s,last=False,wait=2,hold=False):
    n=find(s,last)
    if not n: print('NOT FOUND',s,flush=True); return False
    a,b,c,d=n[2]; x,y=(a+c)//2,(b+d)//2
    sh(f'input swipe {x} {y} {x} {y} 900' if hold else f'input tap {x} {y}'); time.sleep(wait); return True
k=0
def shot(n):
    global k; k+=1
    open(f'out/{k:02d}_{n}.png','wb').write(sp.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout); print('shot',n,flush=True)
back=lambda:(sh('input keyevent 4'),time.sleep(1.5))
sh('am start -W -n com.sharad.dhun/.MainActivity'); time.sleep(8)
for _ in range(4):
    if find("isn't responding"): tap('Wait',wait=8)
    else: break
shot('home')
tap('Play',wait=4); shot('home_playing')
print('SESSION',re.findall(r'state=PlaybackState \{[^}]*',sh('dumpsys media_session'))[:2],flush=True)
tap('River Morning') if False else None
b=[n for n in nodes() if n[1]=='Next song']
a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3); shot('player')
go=lambda x,w=6:(sh('am start -n com.sharad.dhun/.MainActivity '+x),time.sleep(w))
W=0
go('--es viz Edges --es colours Neon'); sh('input tap 925 636'); time.sleep(3); shot('full_edges')
W=''
sh('input keyevent 4'); time.sleep(1); back()
sh('input swipe 500 1600 500 700 300'); time.sleep(1.5); shot('quiz_home')
if not tap('Guess the song',wait=3): go('--ez quiz true',3)
shot('quiz_menu')
def xy(s):
    n=find(s); a,b,c,d=n[2]; return (a+c)//2,(b+d)//2,(c-a)//2
wx,wy,wr=xy('Wheel'); print('WHEEL',wx,wy,wr,flush=True)
r=int(wr*0.72)
def tapat(dx,dy,w=1): sh(f'input tap {int(wx+dx)} {int(wy+dy)}'); time.sleep(w)
def turn(): sh(f'input swipe {wx-int(r*.35)} {wy-int(r*.9)} {wx+int(r*.9)} {wy+int(r*.1)} 500'); time.sleep(.4)
sh(f'input swipe {wx-int(r*.3)} {wy-r} {wx+int(r*.3)} {wy-r+40} 400'); time.sleep(.5); shot('quiz_wheel_menu')
go('--ez quiz true',1); tap('Start',wait=4); shot('quiz_ask')
turn(); shot('quiz_turned'); time.sleep(4); shot('quiz_dropping')
tapat(0,wr*.8); shot('quiz_paused'); tapat(0,0,2); shot('quiz_carry_on')
time.sleep(5); shot('quiz_time_up'); time.sleep(5); shot('quiz_next')
tapat(0,0,.8); shot('quiz_answer'); print('SESSION',re.findall(r'state=PlaybackState \{state=\w+',sh('dumpsys media_session'))[:3],flush=True)
sh('settings put system accelerometer_rotation 0; settings put system user_rotation 1'); time.sleep(3); shot('quiz_turned_phone'); sh('settings put system user_rotation 0'); time.sleep(2)
for i in range(30): tapat(wr*.8,0,.9)
shot('quiz_over'); tap('Listen to',wait=4); shot('quiz_listen')
go('--ez quiz true',3); tap('Leave the game',wait=4); shot('quiz_music_back')
go('--es look "Night city" --ez quiz true',3); tap('Start',wait=3); shot('quiz_look')
sh('cmd uimode night yes'); time.sleep(4); shot('quiz_dark'); back(); time.sleep(1); back(); shot('quiz_left')
sh('cmd uimode night no'); go('--es screen home',3)
tap('Settings',wait=2); shot('settings'); back()
b=[n for n in nodes() if n[1]=='Next song']
if b: a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3); shot('player_dark')
