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
back()
tap('Home'); sh('input swipe 900 1150 100 1150 300'); sh('input swipe 900 1150 100 1150 300'); time.sleep(1); shot('mood_mixes'); tap('Stats',wait=3); shot('stats'); sh('input swipe 500 1700 500 500 400'); time.sleep(1); shot('stats2')
tap('Discover',wait=15); shot('discover')
f=[n for n in nodes() if n[1] in('Preview',)]
if f: tap('Preview',wait=7); shot('preview'); print('PREVIEW',bool(find('Stop preview')),flush=True); tap('Stop preview')
tap('Home'); tap('Fix missing details',wait=12)
if not find('still to look up') and not find('looked up'): sh('input swipe 500 1500 500 900 300'); time.sleep(1); tap('Fix missing details',wait=12)
time.sleep(12); shot('fix'); tap('Search these songs'); sh('input text coldplay'); time.sleep(1); sh('input keyevent 4'); time.sleep(1); shot('fix_search')
tap('Select all'); shot('fix_selected'); tap('Add selected to playlist'); tap('New playlist'); tap('Name'); sh('input text Fixlist'); time.sleep(1); tap('Create playlist'); 
tap('Clear search'); tap('Search these songs'); sh('input text nonsense'); time.sleep(1); sh('input keyevent 4'); time.sleep(1)
tap('Select all'); tap('Delete selected',wait=4); shot('fix_delete'); tap('Allow',wait=5); tap('Clear search'); print('BACK deleted',not find('Nonsense'),flush=True); shot('fix_after_delete')
tap('Save all'); shot('fix_saveall'); tap('Save all',last=True,wait=25); shot('fix_saving'); time.sleep(15); shot('fix_saved'); back()
tap('Library'); tap('Playlists'); tap('Fixlist'); shot('fix_playlist'); print('BACK tagged',bool(find('Yellow')),bool(find('Coldplay')),flush=True); back(); tap('Home'); tap('Settings',wait=2); shot('settings'); tap('Dark'); back(); shot('home_dark')
b=[n for n in nodes() if n[1]=='Next song']
if b: a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3); shot('player_dark')
