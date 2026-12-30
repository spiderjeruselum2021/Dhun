exec(open('ci/tools.py').read())
t0=time.time(); mark=lambda n:print('AT',n,int(time.time()-t0),'s',flush=True)
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
go('--es viz Fibonacci --es colours Rainbow --ez full false',4)
if tap('Visuals',wait=3):
    for i in range(6):
        if find('Tap along to set it'): break
        sh('input swipe 540 1900 540 1300 400'); time.sleep(1.2)
    if tap('Tap along to set it',wait=1.5):
        shot('tapping'); n=find('Tap here with the beat')
        x=(n[2][0]+n[2][2])//2; y=(n[2][1]+n[2][3])//2
        for i in range(5): sh(f'input tap {x} {y}'); time.sleep(0.4)
        shot('five_taps')
        sh('for i in 1 2 3 4 5 6 7 8; do input tap %d %d; sleep 0.4; done'%(x,y)); time.sleep(1); shot('after_taps')
        tap('Cancel',wait=1)
    for i in range(3): sh('input swipe 540 1900 540 900 400'); time.sleep(1)
    tap('Softer flashes',wait=1); shot('soft'); tap('Reset to standard settings',wait=1); shot('reset'); back()
shot('end_alive'); print('END OF CHECK',flush=True)
