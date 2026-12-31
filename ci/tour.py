exec(open('ci/tools.py').read())
t0=time.time(); mark=lambda n:print('AT',n,int(time.time()-t0),'s',flush=True)
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
b=[n for n in nodes() if n[1]=='Next song']
a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3); shot('player')
go('--es viz Edges --es colours Neon'); sh('input tap 925 636'); time.sleep(3); shot('full_edges'); sh('input keyevent 4'); time.sleep(1); back()

# Skins standing still: the pictures for Settings, then other scripts and long names
pic=lambda n,x,w=2:(sh(f'am start -n com.sharad.dhun/.SkinPictures {x}'),time.sleep(w),shot(n))
for q in ALL: pic('pic_'+q.lower(),f"--ez tile true --es skins {q}"+(" --es artist ''" if q in ('Metal','Handheld') else ''),1.6)
G=('Metal,Cassette,Terminal,HiFi','Glass,Vinyl,Accent,Ticker,Invisible','Hud,Handheld,Paper')
for g,l in zip('abc',G):
    pic(f'gal_plain_{g}',f'--es back light --es skins {l}')
    pic(f'gal_indic_{g}',f"--es back light --es skins {l} --es title 'মায়াবিনী ৰাতিৰ বুকুত' --es artist 'জুবিন গাৰ্গ' --ez playing false")
    pic(f'gal_long_{g}',f"--es back dark --es skins {l} --es title 'A Really Very Long Song Title (From the Original Motion Picture)' --es artist 'First Singer, Second Singer and the Third Singer' --ef at 1.0 --ez playing false")
sh('input keyevent 4'); mark('pictures')

# The floating player itself
go('--es screen home',2); tap('Play',wait=3)
W='--windows'
for q in ALL:
    go(f'--es shape {q} --ez float true',4.5); shot('skin_'+q.lower())
    if q in ('Metal','HiFi','Glass','Vinyl','Paper','Hud'): frames(q+' playing')
    if q=='Metal': sh('input tap 653 668'); time.sleep(1); shot('skin_metal_seek')
    if q=='Invisible': time.sleep(1); sh('input tap 200 460'); time.sleep(1)
    if q!='Ticker' and tap('More controls',wait=1.5): shot('skin_'+q.lower()+'_more')
    if q=='Metal':
        tap('Amber display',wait=1); shot('skin_metal_amber'); tap('Green display',wait=1); tap('Show equaliser',wait=1.5); shot('skin_metal_eq')
    if q=='Ticker':
        sh('input swipe 300 180 300 1900 600'); time.sleep(2); shot('skin_ticker_bottom'); tap('More controls',wait=1.5); shot('skin_ticker_bottom_more'); tap('Fewer controls',wait=1); sh('input swipe 300 2300 300 400 600'); time.sleep(1); shot('skin_ticker_top')
    if q=='Invisible': tap('Fewer controls',wait=5); shot('skin_invisible_hidden'); frames('Invisible hidden')
mark('skins')
# Low on the screen: the tray pushes it up, and closing the tray lets it back down
go('--es shape Cassette --ez float true',4.5); sh('input swipe 300 800 500 2300 700'); time.sleep(1); shot('low_closed')
tap('More controls',wait=1.5); shot('low_tray'); tap('Fewer controls',wait=1.5); shot('low_closed_again')
sh('input swipe 500 1800 300 700 700'); time.sleep(1)
tap('Pause',wait=5); shot('paused_cassette'); frames('Cassette paused')
for q in ('Vinyl','HiFi','Metal','Glass'): go(f'--es shape {q} --ez float true',5); shot('paused_'+q.lower()); frames(q+' paused')
go('--es shape Vinyl --ez float true',4.5); tap('Play',wait=3); shot('vinyl_started'); print('FRAMES VINYL PLAYS WHEN ITS LABEL IS TOUCHED',bool(find('Pause')),flush=True)
go('--es shape HiFi --ez float true',4.5); sh('input keyevent 223'); time.sleep(2); frames('HiFi playing, screen off'); sh('input keyevent 224; wm dismiss-keyguard'); time.sleep(3); shot('screen_on_again'); frames('HiFi playing, screen on again')
go('--es shape Vinyl --ez float true',4.5); tap('More controls',wait=1.5); tap('Smaller',wait=1.5); shot('small_vinyl')
for q in ('Metal','HiFi','Cassette','Handheld'): go(f'--es shape {q} --ez float true',4.5); shot('small_'+q.lower())
tap('More controls',wait=1.5); tap('Larger',wait=1.5); tap('Random skin',wait=2); shot('skin_random'); tap('Close floating player',wait=2); shot('skin_closed')
W=''; mark('floating')

# The game
go('--ez quiz true',3); shot('quiz_menu'); tap('Start',wait=4); shot('quiz_ask')
q=[n for n in nodes() if n[0] and n[2][1]>560 and n[2][3]<1420]
if q: x=q[1][2]; sh(f'input tap 400 {(x[1]+x[3])//2}'); time.sleep(1); shot('quiz_answer')
go('--es screen home',3)

def round_(tag):
    go('--es screen home',3); shot(tag+'_home')
    go('--es screen library',3); shot(tag+'_library')
    if tap('Categories',wait=2): shot(tag+'_categories')
    go('--es screen stats',3); shot(tag+'_stats')
    go('--es screen settings',3); shot(tag+'_settings')
    go('--es screen look',3); shot(tag+'_look')
    go('--es viz Pools --es colours Neon --ez full false',4); shot(tag+'_player'); back()
def skins_page(tag,x,a,b,n):
    go('--es screen settings',3)
    for i in range(n): sh(f'input swipe {x} {a} {x} {b} 400'); time.sleep(1.5); shot(f'{tag}_skins{i+1}')
round_('up'); skins_page('up',500,1900,700,2); mark('upright')
turn(1); round_('side'); skins_page('side',1200,900,300,2)
go('--ez quiz true',3); shot('side_quiz'); go('--es screen home',3)
go('--es shape Ticker --ez float true',4.5); shot('side_ticker'); go('--es shape HiFi --ez float true',4.5); shot('side_hifi')
go('--es screen home',3); turn(0); mark('sideways')
sh('wm size 924x1480; wm density 140'); time.sleep(8); turn(1); turn(0)
round_('tabup'); skins_page('tabup',400,1200,700,1)
for q in ('Ticker','HiFi','Vinyl'): go(f'--es shape {q} --ez float true',4.5); shot('tabup_'+q.lower())
go('--es screen home',3); turn(1); round_('tabside'); skins_page('tabside',700,750,250,1)
go('--ez quiz true',3); shot('tabside_quiz'); go('--es screen home',3)
go('--es shape Metal --ez float true',4.5); shot('tabside_metal')
go('--es screen home',3); turn(0); sh('wm size reset; wm density reset'); time.sleep(6); mark('tablet')
# Mathematics and physics
for p in 'Koch Mandelbrot Einstein Chladni Tesla Mirrorball Dancefloor Crowd Groove City Lasers Dna Panda Paint Well Warp Greek Ride Nebula Ocean Raga Indraloka Rainy Samurai Fifths Tala Print Collision Tree Mobius Knots Plato Rose Gielis Wolfram Tesseract Symphony Golden Bubbles River Horizon Web Creation Lake Skyline Street Squares Lightroom Mirrors Ledtunnel Plates Stardust Silk Plume Folds Threads Veils Glass Pillars Hologram Drum Reactor Cathedral Moons Palace Apsaras Petals Blossom Worldtree Jellyfish Prisms Strands Comets'.split(): go(f'--es viz {p} --es colours Cyber',5); shot('maths_'+p)
back()
sh('input keyevent 127'); go('--es viz Neon --es colours Cyber --ez full false',6); shot('neon_paused'); sh('input keyevent 126')
# The dancer, and a video of the owner's own
F='file:///sdcard/Movies/clip.mp4'
go('--es viz Neon --es colours Cyber --ez full false',4); shot('viz_neon'); go('--es viz Neon --es colours Cyber',4); sh('input tap 925 636'); time.sleep(2); shot('viz_neon_full'); frames('neon full screen')
back(); go('--es viz Video --es colours Cyber --ez full false',4); shot('viz_video_none')
if tap('Visuals',wait=3):
    sh('input swipe 500 1500 500 1100 300'); time.sleep(1)
    if tap('Choose a video',wait=5): (tap('clip.mp4',wait=4) or back()); shot('viz_video_picked')
    back()
go(f'--es clip {F} --ez full false --es viz Video --es colours Cyber',5); shot('viz_video_changed')
go('--es viz Video --es colours Cyber',4); shot('viz_video_full'); back()
go('--es viz Bars --es shape Star --ez full false --ez float true',5); go('--es screen home',2)
sh('wm size reset; wm density reset'); time.sleep(6); turn(0)
go('--es screen library',4); tap('Find duplicates',wait=25); shot('dup_names'); tap('Listen',wait=2)
for i in range(30):
    if not find('Listening to compare'): break
    time.sleep(3)
shot('dup_sound')
for i in range(3): sh('input swipe 500 1700 500 700 400'); time.sleep(1); shot(f'dup_sound{i+2}')
go('--es screen settings',3)
for i in range(6): sh('input swipe 500 1800 500 300 200'); time.sleep(.6)
shot('about')
go('--es screen home',3); stress(25); go('--es screen home',3); shot('end_alive'); mark('end')
