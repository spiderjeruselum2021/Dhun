exec(open('ci/tools.py').read())
t0=time.time(); mark=lambda n:print('AT',n,int(time.time()-t0),'s',flush=True)
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
for n,p in enumerate(['Nebula', 'Ocean', 'Raga', 'Indraloka', 'Rainy', 'Samurai', 'Fifths', 'Tala', 'Print', 'Collision', 'Tree', 'Mobius', 'Klein', 'Knots', 'Plato', 'Harmonics', 'Rose', 'Spiro', 'Gielis', 'Wolfram']):
    go(f"--es viz {p} --es colours {('Neon','Marigold','Rainbow','Cyber')[n%4]}",7); shot(p); frames(p); back()
turn(1); go('--es viz Indraloka --es colours Marigold',8); shot('indra_side'); back(); turn(0)
go('--es viz Raga --es colours Rainbow --ez full false',4); shot('raga_player')
if tap('Visuals',wait=3):
    sh('input swipe 900 1330 200 1330 300'); time.sleep(1); shot('tabs')
    if tap('Worlds',wait=2): shot('worlds_tab')
    back()
go('--es screen home',4); shot('end_alive'); print('END OF CHECK',flush=True)
