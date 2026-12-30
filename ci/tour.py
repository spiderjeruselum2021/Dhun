exec(open('ci/tools.py').read())
t0=time.time(); mark=lambda n:print('AT',n,int(time.time()-t0),'s',flush=True)
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
go('--es screen home',3); go('--es viz Bars --es colours Rainbow',5); shot('bars_player'); sh('settings put secure immersive_mode_confirmations confirmed'); tap('Got it'); back()
for p,c in (('Panda','Cyber'),('Ride','Rainbow'),('Doppler','Rainbow'),('Stars','Rainbow'),('Plasma','Rainbow'),('Spotlights','Rainbow'),('Aurora','Rainbow')):
    go(f'--es viz {p} --es colours {c}',9); shot(p); frames(p)
    if p in ('Panda','Ride'): time.sleep(5); shot(p+'2')
    back()
turn(1); go('--es viz Panda --es colours Rainbow',9); shot('panda_side'); back(); turn(0)
go('--es viz Fibonacci --es colours Rainbow --ez full false',4)
if tap('Visuals',wait=3):
    shot('sheet_top')
    for i in range(2): sh('input swipe 540 2000 540 900 400'); time.sleep(1.5); shot('sheet_%d'%i)
    if tap('Tap along to set it',wait=1):
        shot('tapping')
        n=find('Tap here with the beat you hear')
        if n:
            x=(n[2][0]+n[2][2])//2; y=(n[2][1]+n[2][3])//2
            for i in range(9): sh(f'input tap {x} {y}'); time.sleep(0.35)
        shot('tapped')
    for i in range(2): sh('input swipe 540 1900 540 700 400'); time.sleep(1.5); shot('sheet_b%d'%i)
    back()
go('--es viz Ride --es shape Star --ez full false --ez float true',10); shot('ride_float')
go('--es screen home',4); shot('end_alive'); go('--es viz Einstein --es colours Rainbow',12); shot('Einstein'); frames('Einstein'); time.sleep(4); shot('Einstein2'); print('END OF CHECK',flush=True)
