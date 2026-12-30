# Helpers for the tours. Each tour starts with exec(open('ci/tools.py').read()).
import subprocess as sp, time, re, html
def sh(c):
    try: return sp.run(['adb','shell',c],capture_output=True,text=True,timeout=60).stdout
    except sp.TimeoutExpired: print('TIMED OUT',c,flush=True); return ''
W='' # set to '--windows' to read the floating player as well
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
go=lambda x,w=6:(sh('am start -n com.sharad.dhun/.MainActivity '+x),time.sleep(w))
turn=lambda r:(sh(f'wm user-rotation lock {r}'),time.sleep(4))
alive=lambda:'ok' in sh('echo ok')
ALL=('Metal','Cassette','Terminal','HiFi','Glass','Ticker','Vinyl','Accent','Hud','Handheld','Paper','Invisible')
def start():
    # The phone's own screens can hang on a slow test machine and cover everything; crashes still reach the log
    sh('settings put global hide_error_dialogs 1'); sh('am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS'); sh('am force-stop com.google.android.apps.nexuslauncher')
    sh('am start -W -n com.sharad.dhun/.MainActivity'); time.sleep(8)
    for _ in range(4):
        if find("isn't responding"): tap('Wait',wait=8)
        else: break
    shot('home'); tap('Play',wait=4); shot('home_playing')
    print('SESSION',re.findall(r'state=PlaybackState \{[^}]*',sh('dumpsys media_session'))[:2],flush=True)
def stress(n):
    """Settings, down past every skin, then Look, over and over. This used to bring the whole emulator down within three rounds."""
    for i in range(n):
        go('--es screen settings',2)
        for a,b in ((1900,900),(1900,700),(1900,700)): sh(f'input swipe 500 {a} 500 {b} 300'); time.sleep(1)
        go('--es screen look',2)
        if not alive(): print('STRESS DIED IN ROUND',i+1,flush=True); return False
    m=re.findall(r'TOTAL PSS:\s+(\d+)',sh('dumpsys meminfo com.sharad.dhun'))
    print('STRESS SURVIVED',n,'rounds, memory',m,flush=True); return True
def frames(tag,sec=6):
    """How often the floating window draws."""
    g=lambda:sum(map(int,re.findall(r'Total frames rendered: (\d+)',sh('dumpsys gfxinfo com.sharad.dhun'))))
    a=g(); time.sleep(sec); print('FRAMES',tag,round((g()-a)/sec,1),'a second',flush=True)
