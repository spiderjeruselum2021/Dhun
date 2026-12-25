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
go=lambda x,w=6:(sh('am start -n com.sharad.dhun/.MainActivity '+x),time.sleep(w))
W=0
go('--es viz Edges --es colours Neon'); sh('input tap 925 636'); time.sleep(3); shot('full_edges')
for t,c in (('Pools','Marigold'),('Pools','Neon'),('City','Cyber'),('Glitch','Cyber'),('Chrome','Steel'),('Rain','Classic'),('Aurora','Polar'),('Lasers','Neon')):
    go(f'--es viz {t} --es colours {c}',7); shot('full_'+t.lower())
W=''
sh('am force-stop com.sharad.dhun'); go('--es screen look',8); shot('look_screen')
for n in ('Night city','Candy','Forest','Newsprint','Vinyl','Synthwave','roll1','roll2'):
    th='dark' if n in('Night city','Synthwave','roll2') else 'light'
    go(f"--es look '{n}' --es theme {th} --es screen home",4); shot('look_'+n.replace(' ','_')+'_home')
    go('--es screen library',3); shot('look_'+n.replace(' ','_')+'_lib')
go("--es look Dhun --es theme light --es screen look",4); tap('Surprise me'); shot('look_rolled'); tap('Save this look'); tap('Undo'); shot('look_undone'); print('BACK saved look',bool(find('Look 1')),flush=True)
sh('input swipe 500 1800 500 600 300'); time.sleep(1); shot('look_options'); back(); tap('Home')
tap('Settings',wait=2); shot('settings'); back()
b=[n for n in nodes() if n[1]=='Next song']
if b: a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3); shot('player_dark')
