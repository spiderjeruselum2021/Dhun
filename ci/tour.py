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
sh('am start -W -n com.sharad.dhun/.MainActivity'); time.sleep(8); shot('home')
tap('Play',wait=4); shot('home_playing')
print('SESSION',re.findall(r'state=PlaybackState \{[^}]*',sh('dumpsys media_session'))[:2],flush=True)
tap('River Morning') if False else None
b=[n for n in nodes() if n[1]=='Next song']
a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3); shot('player')
tap('Enhance',last=True); shot('enh_off'); n=[q for q in nodes() if q[0]=='Enhance']
if n: sh('input tap 950 %d'%((n[-1][2][1]+n[-1][2][3])//2)); time.sleep(6); shot('enh_on')
n=find('Hold to hear')
if n: x,y=(n[2][0]+n[2][2])//2,(n[2][1]+n[2][3])//2; p=sp.Popen(['adb','shell',f'input swipe {x} {y} {x} {y} 4000']); time.sleep(1.5); shot('enh_hold'); p.wait()
back(); time.sleep(3); shot('enh_player')
tap('Equaliser',last=True); shot('eq_sheet'); tap('Rock'); shot('eq_rock'); back()
print('LEVEL before float',flush=True); tap('Float over other apps',wait=4); shot('float_home'); W='--windows'
print('FLOATNODES',[n[1] for n in nodes() if n[1]][:40],flush=True)
tap('Repeat is off'); tap('Show equaliser'); shot('float_eq'); tap('Bass boost'); tap('Change visual style'); shot('float_eq2'); tap('Hide equaliser'); 
n=[q for q in nodes() if q[1]=='Previous song']
t=[q for q in nodes() if 'Artist' in q[0] or 'Zubeen' in q[0]]
if t: x=(t[0][2][0]+t[0][2][2])//2; y=(t[0][2][1]+t[0][2][3])//2; sh(f'input swipe {x} {y} {x} {y+900} 700'); time.sleep(1); shot('float_moved')
tap('Pause'); tap('Play'); tap('Smaller'); shot('float_small'); tap('Next song',wait=3); shot('float_small_next')
t=[q for q in nodes() if 'Artist' in q[0] or 'Zubeen' in q[0]]
if t: sh('input tap %d %d'%((t[0][2][0]+t[0][2][2])//2,(t[0][2][1]+t[0][2][3])//2)); time.sleep(4)
W=''; shot('float_back_in_app'); print('BACK',bool(find('Equaliser')),bool(find('Repeating the queue')),flush=True)
back(); tap('Home'); tap('Settings'); tap('Show a small player'); shot('float_setting'); sh('input keyevent 3'); time.sleep(3); shot('float_auto'); W='--windows'
print('BACK auto',bool(find('Close floating player')),flush=True); tap('Close floating player'); print('BACK closed',not find('Close floating player'),flush=True)
W=''; sh('am start -n com.sharad.dhun/.MainActivity'); time.sleep(2); tap('Pause'); sh('input keyevent 3'); time.sleep(3); W='--windows'; print('BACK hidden when paused',not find('Close floating player'),flush=True)
W=''; sh('am start -n com.sharad.dhun/.MainActivity'); time.sleep(2); tap('Play',last=True)
b=[n for n in nodes() if n[1]=='Next song']
a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3)
tap('Next song',last=True); tap('Queue',last=True); shot('queue')
m=[n for n in nodes() if n[1]=='Move']
if len(m)>3:
    x=(m[0][2][0]+m[0][2][2])//2; y0=(m[0][2][1]+m[0][2][3])//2; y1=(m[3][2][1]+m[3][2][3])//2
    sh(f'input draganddrop {x} {y0} {x} {y1} 1500'); time.sleep(2); shot('queue_moved')
back(); tap('Turn shuffle on'); shot('shuffled'); back()
tap('Library'); shot('songs')
for t in ('Playlists','Albums','Artists','Folders'): tap(t); shot(t.lower())
tap('Playlists'); tap('Evening drive'); shot('playlist'); tap('Arrange'); shot('arrange'); back(); back()
tap('Library'); tap('Songs'); tap('Glass Lake',hold=True); shot('selecting'); tap('Clear selection')
tap('Options for Glass Lake'); shot('menu'); tap('Edit details and cover',wait=3); shot('edit')
n=find('Glass Lake')
if n: sh('input tap %d %d'%((n[2][0]+n[2][2])//2,(n[2][1]+n[2][3])//2)); time.sleep(1); sh('input keyevent 123'); sh('input text X'); time.sleep(1)
back(); tap('Save',wait=5); shot('saved')
tap('Categories'); shot('categories'); tap('Mood'); shot('mood_before'); tap('by mood',wait=45); shot('mood_after'); tap('High energy'); shot('mood_open'); back(); tap('Style'); tap('Game soundtracks'); tap('Rename category'); tap('Name'); sh('input text X'); time.sleep(1); tap('Rename',last=True); shot('category_renamed'); back(); tap('Decade'); shot('decades'); tap('Style'); tap('Metal'); shot('category_one')
back(); tap('more song'); shot('sort'); tap('Look up online',wait=40); shot('sort_online')
tap('Accept 1'); shot('accepted'); tap('Choose'); shot('picker'); sh('input swipe 500 1900 500 900 400'); time.sleep(1); shot('picker2'); sh('input swipe 500 900 500 1900 300'); time.sleep(1); tap('New category'); tap('Name') ; sh('input text Party'); time.sleep(1); tap('Create category'); shot('sorted_own'); tap('Library'); tap('Categories'); shot('categories_after')
tap('Home'); sh('input swipe 900 1150 100 1150 300'); sh('input swipe 900 1150 100 1150 300'); time.sleep(1); shot('mood_mixes'); tap('Stats',wait=3); shot('stats'); sh('input swipe 500 1700 500 500 400'); time.sleep(1); shot('stats2')
tap('Discover',wait=15); shot('discover')
f=[n for n in nodes() if n[1] in('Preview',)]
if f: tap('Preview',wait=7); shot('preview'); print('PREVIEW',bool(find('Stop preview')),flush=True); tap('Stop preview')
tap('Home'); tap('Fix missing details',wait=12)
if not find('still to look up') and not find('looked up'): sh('input swipe 500 1500 500 900 300'); time.sleep(1); tap('Fix missing details',wait=12)
shot('fix'); back(); tap('Settings',wait=2); shot('settings'); tap('Dark'); back(); shot('home_dark')
b=[n for n in nodes() if n[1]=='Next song']
if b: a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3); shot('player_dark')
