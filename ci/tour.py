exec(open('ci/tools.py').read())
t0=time.time(); mark=lambda n:print('AT',n,int(time.time()-t0),'s',flush=True)
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
b=[n for n in nodes() if n[1]=='Next song']
a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3)
go('--es viz Tree --es colours Cyber'); sh('input tap 925 636'); time.sleep(6)
for p in 'Einstein Spotlights Tesseract Mobius Fifths Tala Print Indraloka Samurai Collision Panda'.split(): go(f'--es viz {p} --es colours Cyber',6); shot('m_'+p); frames(p)
mark('visuals')
# One visual melting into the next
for a,b in (('Hopf','Mandelbrot'),('Fire','Warp'),('Bars','Indraloka')):
    go(f'--es viz {a} --es colours Neon',5); sh(f'am start -n com.sharad.dhun/.MainActivity --es viz {b} --es colours Neon --es auto Journey')
    for i in range(3): shot(f'melt_{b}_{i}')
mark('melt')
time.sleep(50); shot('journey_1'); time.sleep(47); shot('journey_2'); frames('journey'); mark('journey')
go('--es viz Bars --es colours Classic --ez full false --es auto Journey',4)
if tap('Visuals',wait=3):
    shot('sheet_1')
    for i in range(4): sh('input swipe 500 1900 500 900 400'); time.sleep(1.5); shot(f'sheet_{i+2}')
    back()
turn(1); go('--es viz Indraloka --es colours Cyber',5); shot('side_indraloka'); go('--es viz Fifths --es colours Cyber',5); shot('side_fifths'); go('--es viz Spotlights --es colours Rainbow',5); shot('side_spot'); turn(0)
go('--es screen home',2); go('--es shape Star --ez float true',5); shot('float'); go('--es screen home',3); stress(15); go('--es screen home',3); shot('end_alive'); mark('end')
