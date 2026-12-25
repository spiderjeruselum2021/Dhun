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
go('--es screen settings',3); sh('input swipe 500 1900 500 900 400'); time.sleep(2); shot('skin_choose'); sh('input swipe 500 1900 500 700 400'); time.sleep(2); shot('skin_choose2')
go('--es screen home',2); tap('Play',wait=3)
for q in ('Metal','Cassette','Terminal','HiFi','Glass','Ticker','Vinyl','Accent','Hud','Handheld','Paper','Invisible'):
    go(f'--es shape {q} --ez float true',5); shot('skin_'+q.lower())
    if q in ('Metal','Ticker','Paper'):
        if tap('More controls',wait=2): shot('skin_'+q.lower()+'_more'); tap('Show equaliser',wait=2); shot('skin_'+q.lower()+'_eq'); tap('Fewer controls',wait=1)
    if q=='Ticker': sh('input swipe 300 180 300 1900 600'); time.sleep(2); shot('skin_ticker_bottom'); tap('More controls',wait=2); shot('skin_ticker_bottom_more'); tap('Fewer controls',wait=1); sh('input swipe 300 2260 300 400 600'); time.sleep(1)
    if q=='Invisible': time.sleep(4); shot('skin_invisible_hidden'); n=find('Orchid'); tap('Orchid',wait=1) if n else None; shot('skin_invisible_shown')
go('--es shape Vinyl --ez float true',5); tap('Pause',wait=3); shot('skin_vinyl_paused'); tap('More controls',wait=2); tap('Smaller',wait=2); shot('skin_vinyl_small'); tap('Larger',wait=1); tap('Random skin',wait=2); shot('skin_random'); 
turn=lambda r:(sh(f'wm user-rotation lock {r}'),time.sleep(4))
def round_(tag,full=True):
    go('--es screen home',3); shot(tag+'_home')
    go('--es screen library',3); shot(tag+'_library')
    if tap('Categories',wait=2): shot(tag+'_categories')
    go('--es screen stats',3); shot(tag+'_stats')
    go('--es screen discover',4); shot(tag+'_discover')
    go('--es screen settings',3); shot(tag+'_settings')
    go('--es screen look',3); shot(tag+'_look')
    go('--es viz Pools --es colours Neon --ez full false',4); shot(tag+'_player')
    if tap('Equaliser',wait=2): shot(tag+'_eq'); back()
    go('--es viz Swirl --es colours Neon',4); shot(tag+'_full'); back(); time.sleep(1); back()
turn(1); round_('side')
go('--es screen home --ez quiz true',3); tap('Start',wait=3); shot('side_quiz')
turn(0); shot('up_quiz_turned')        # the game must carry on
turn(1); shot('side_quiz_back'); go('--es shape Star --ez full false --ez float true',5); shot('side_float')
turn(0); shot('up_float'); round_('up')
sh('wm size 924x1480; wm density 140'); time.sleep(8); turn(1); turn(0)
round_('tabup'); go('--es screen home --ez quiz true',3); tap('Start',wait=3); shot('tabup_quiz'); back(); back()
turn(1); round_('tabside'); go('--es screen home --ez quiz true',3); shot('tabside_quiz_menu'); tap('Start',wait=3); shot('tabside_quiz'); back(); back()
go('--es screen fix',3); shot('tabside_fix')
sh('wm size 800x1280; wm density 213'); time.sleep(6); go('--es screen home',3); shot('small_side_home'); go('--es viz Bars --es colours Neon --ez full false',4); shot('small_side_player')
turn(0); sh('wm size reset; wm density reset')
