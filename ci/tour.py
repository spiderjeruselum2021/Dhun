import subprocess as sp, time, re, html
def sh(c): return sp.run(['adb','shell',c],capture_output=True,text=True).stdout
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
def lastchip(t): return tap(t,last=True,wait=5)
tap('Visuals',last=True)
for t,col in (('Edge burst','Neon'),('Colour pools','Marigold'),('Neon city','Cyber'),('Glitch','Cyber'),('Liquid chrome','Chrome'),('Data rain','Classic'),('Aurora','Northern lights'),('Lasers','Neon')):
    if not find(col): sh('input swipe 500 2000 500 1300 400'); time.sleep(1)
    tap(col,wait=1)
    if not find(t): sh('input swipe 500 1300 500 2000 400'); time.sleep(1)
    lastchip(t); shot('viz_'+t.replace(' ','_').lower())
    tap('Full screen',wait=6)
    if t=='Edge burst': sh('input tap 925 636'); time.sleep(3)
    shot('full_'+t.replace(' ','_').lower()); time.sleep(4); sh('input tap 500 1300'); time.sleep(.5); sh('input tap 970 110'); time.sleep(2)
    if not find('Equaliser'): sh('input tap 500 1300'); time.sleep(.5); sh('input tap 970 110'); time.sleep(2)
    tap('Visuals',last=True)
back(); back(); sh('input keyevent 3'); time.sleep(2); sh('input swipe 500 1900 500 500 300'); time.sleep(3); shot('icon_drawer')
sh('am start -n com.sharad.dhun/.MainActivity'); time.sleep(3); tap('Home')
tap('Settings',wait=2); shot('settings'); tap('Dark'); back(); shot('home_dark')
b=[n for n in nodes() if n[1]=='Next song']
if b: a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3); shot('player_dark')
