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
def mem(tag):
    m=sh('dumpsys meminfo com.sharad.dhun'); g=lambda k:(re.findall(k+r':?\s+([\d,]+)',m) or ['?'])[0]
    q=sp.run("ps -eo rss,comm | grep -E 'qemu' | sort -n | tail -1; free -m | awk 'NR==2{print $3,$7}'",shell=True,capture_output=True,text=True).stdout.split()
    print('MEM',tag,'pss',g('TOTAL PSS'),'graphics',g('Graphics'),'native',g('Native Heap'),'java',g('Java Heap'),'host',q,flush=True)
go('--es screen home',2); tap('Play',wait=3); mem('start')
for q in ('Metal','Cassette','Terminal','HiFi','Glass','Ticker','Vinyl','Accent','Hud','Handheld','Paper','Invisible'):
    go(f'--es shape {q} --ez float true',6); mem(q+' 6s'); time.sleep(25); mem(q+' 31s')
for i in range(4):
    go('--es screen settings',3); sh('input swipe 500 1900 500 900 400'); time.sleep(1); sh('input swipe 500 1900 500 700 400'); time.sleep(4); mem(f'settings {i}'); go('--es screen look',4); mem(f'look {i}')
go('--es viz Pools --es colours Neon --ez full false',10); mem('pools'); go('--es viz Swirl --es colours Neon',10); mem('swirl'); shot('end_alive')
