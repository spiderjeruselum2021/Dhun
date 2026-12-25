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
W=''
sh('am force-stop com.sharad.dhun'); go('--es screen settings',8); sh('input swipe 500 1600 500 900 300'); time.sleep(1); shot('shape_settings')
back(); tap('Home'); tap('Play',wait=3)
def float_():
    go('--ez player true',3); sh('input tap 910 193'); time.sleep(4)
go('--ez player true',3); shot('shape_player')
for k,z in (('Cat','Falling'),('Splat','Pools'),('Star','Fire'),('Robot','Glitch'),('Bunny','Plasma'),('Cloud','Aurora'),('Classic','Bars')):
    go(f'--es shape {k} --es viz {z} --es colours Neon',2); sh('input keyevent 4'); time.sleep(1); float_(); shot('shape_'+k.lower())
W='--windows'
tap('Random shape'); shot('shape_rolled'); tap('Random shape'); tap('Show equaliser'); shot('shape_eq'); tap('Hide equaliser'); tap('Repeat is off')
n=find('Next song'); x,y=(n[2][0]+n[2][2])//2,(n[2][1]+n[2][3])//2
tap('Smaller'); shot('shape_small'); print('BACK small',bool(find('Larger')),flush=True); tap('Larger'); print('BACK large',bool(find('Smaller')),bool(find('Repeating the queue')),flush=True)
n=find('Previous song'); x,y=n[2][0]+20,n[2][1]-30; sh(f'input swipe {x} {y} {x} {y+700} 600'); time.sleep(1); shot('shape_dragged')
tap('Close floating player'); print('BACK closed',not find('Close floating player'),flush=True); W=''
go('',3); back(); tap('Home'); tap('Settings',wait=2); shot('settings'); back()
b=[n for n in nodes() if n[1]=='Next song']
if b: a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3); shot('player_dark')
