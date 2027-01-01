import os
exec(open('ci/tools.py').read())
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:W','dhun:I'],stdout=lg)
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1'); time.sleep(4)
go('--es viz Planets --es colours Cover',2)
for i in range(10): time.sleep(8); shot(f'p{i}'); print('ALIVE',i,sh('getprop sys.boot_completed'),flush=True)
