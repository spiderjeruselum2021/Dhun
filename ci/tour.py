exec(open('ci/tools.py').read())
start()
go('--es screen library',3); shot('library'); tap('Options for',wait=2); tap('Add to queue',wait=1); shot('message'); time.sleep(6); shot('message_gone')
for p in 'Pools Penrose Raphson Newton Dragon Hopf Tables Doppler Tesseract Lorenz Einstein'.split():
    go(f'--es viz {p} --es colours Cyber --ez sharp true',4)
    if p=='Pools': sh('input tap 925 636'); time.sleep(2); sh('input tap 540 1200'); time.sleep(1)
    shot('full_'+p)
    if p in ('Penrose','Raphson'): sh('input tap 540 1200'); time.sleep(1); shot('full_tapped_'+p)
time.sleep(5); shot('full_rested'); turn(1); time.sleep(2); sh('input tap 1200 540'); time.sleep(1.5); shot('side_full'); turn(0); back()
go('--es viz Newton --es colours Cover --ez full false',4); shot('player_cover')
if tap('Visuals',wait=3):
    shot('sheet_maths'); tap('Physics',wait=2); shot('sheet_physics'); tap('Classic',wait=2); shot('sheet_classic'); tap('Aurora',wait=2); shot('sheet_aurora'); back()
frames('player playing'); tap('Pause',wait=6); frames('player paused'); shot('paused'); tap('Play',wait=2); back()
go('--es shape Star --ez float true',5); shot('float_star_cover'); go('--es screen home',3)
# A song the library hides must keep its small player
go('--es screen settings',3); tap('Under 2 min',wait=2); go('--es screen home',3); shot('hidden_song'); go('--es screen settings',3); tap('Show all',wait=2)
# A file that has gone missing is passed over
print('FILES',sh('ls /sdcard/Music/Demo'),flush=True)
go('--es screen library',3); tap('Shuffle all',wait=3); sh('input keyevent 85'); sh('mkdir -p /sdcard/away; mv /sdcard/Music/Demo/* /sdcard/away/'); time.sleep(1)
go('--es screen home',2); [tap('Next song',wait=1) for _ in range(4)]; shot('missing'); time.sleep(3); shot('missing_later')
sh('mv /sdcard/away/* /sdcard/Music/Demo/'); time.sleep(1); print('SESSION',re.findall(r'state=PlaybackState \{[^}]*',sh('dumpsys media_session'))[:2],flush=True)
# The game waits while Dhun is out of sight
go('--ez quiz true',3); tap('Start',wait=4); q=[n for n in nodes() if n[0] and n[2][1]>560 and n[2][3]<1420]
if q: x=q[1][2]; sh(f'input tap 400 {(x[1]+x[3])//2}'); time.sleep(1); shot('quiz_answer'); sh('input keyevent 3'); time.sleep(6); sh('am start -n com.sharad.dhun/.MainActivity'); time.sleep(3); shot('quiz_back')
go('--es screen home',3)
sh('wm size 924x1480; wm density 140'); time.sleep(8); turn(1); go('--es screen home',3)
go('--es viz Euler --es colours Cover --ez full false',3); back(); time.sleep(3); shot('tablet_panel')
go('--es viz Bodies --es colours Cyber',4); shot('tablet_full')
turn(0); sh('wm size reset; wm density reset'); time.sleep(5); go('--es screen home',3); shot('end_alive')
