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
sh('am force-stop com.sharad.dhun'); go('--es screen settings',8); sh('input swipe 500 1600 500 900 300'); time.sleep(1); shot('shape_settings')
back(); tap('Home'); tap('Play',wait=3)
for q,z in (('Cat','Falling'),('Splat','Pools'),('Star','Fire'),('Robot','Glitch'),('Bunny','Plasma'),('Classic','Bars'),('Disc','Swirl')):
    go(f'--es shape {q} --es viz {z} --es colours Neon --ez full false --ez float true',6); shot('shape_'+q.lower())
D=2.625
def press(dx,dy,w=1.5,r=104,x0=40,y0=260):   # the Disc's middle is known, so its buttons are too
    c=(r*1.06+4)*D; sh(f'input tap {int(x0+c+dx*D)} {int(y0+c+dy*D)}'); time.sleep(w)
press(-17,47); press(51,47); shot('shape_repeat_and_panel'); press(51,47); press(0,1); shot('shape_paused'); press(0,1)
press(16,82); shot('shape_small'); press(0,34,r=48); shot('shape_large_again')
c=(104*1.06+4)*D; sh(f'input swipe {int(40+c)} {int(260+c-46*D)} {int(40+c)+200} {int(260+c-46*D)+900} 700'); time.sleep(1); shot('shape_dragged')
press(-16,82,x0=240,y0=1160); shot('shape_rolled')
go('',3); go('--es shape Disc --ez float true',6); shot('shape_reopened'); press(0,-83,x0=240,y0=1160); shot('shape_closed')
for i in range(3): go('--es shape Cloud --es viz Aurora --es colours Neon --ez full false --ez float true',12); shot('shape_cloud')
print('GPU',sh('dumpsys gfxinfo com.sharad.dhun | grep -iE "Total GPU|GPU Cache|percentile" | head -8'),flush=True)
go('--es viz Aurora',8); shot('shape_full_aurora'); back()
go('--es screen home',3)
tap('Settings',wait=2); shot('settings'); back()
b=[n for n in nodes() if n[1]=='Next song']
if b: a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3); shot('player_dark')
