exec(open('ci/tools.py').read())
t0=time.time(); mark=lambda n:print('AT',n,int(time.time()-t0),'s',flush=True)
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
t1=time.time(); go('--es viz Tree --es colours Marigold',6); sh('input tap 925 636'); time.sleep(2)
for n,p in enumerate(['Nebula','Ocean','Collision','Fifths','Tala','Print']):
    go(f"--es viz {p} --es colours {('Neon','Ocean','Galaxy','Rainbow')[n%4]}",9); shot(p); frames(p); back()
go('--es screen home',4); shot('end_alive'); print('END OF CHECK',flush=True)
