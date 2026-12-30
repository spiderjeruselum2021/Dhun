exec(open('ci/tools.py').read())
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
sh('settings put secure immersive_mode_confirmations confirmed')
for p in ('Samurai','Panda'):
    go(f'--es viz {p} --es colours Cyber',8); shot('v_'+p); time.sleep(9); shot('v2_'+p)
turn(1)
for p in ('Panda','Samurai'): go(f'--es viz {p} --es colours Cyber',8); shot('w_'+p)
turn(0); go('--es screen home',3); shot('end_alive')
