import os
exec(open('ci/tools.py').read())
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:W','dhun:I'],stdout=lg)
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
def one(v,n,c='Cover',w=10,x=''):
    go(f'--es viz {v} --es colours {c} {x}',w); shot(n); print('ALIVE',n,sh('getprop sys.boot_completed'),flush=True)
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1'); time.sleep(4)
R='android.resource://com.sharad.dhun/raw/neon_rain'
one('Bars','side_Bars')
one('Video','side_Video',x=f"--es clip '{R}|content://media/external/video/media/999999|{R}#2'"); time.sleep(20); shot('side_Video2')
one('Cloudsea','side_Cloudsea'); time.sleep(25); shot('side_Cloudsea2')
one('Planets','side_Planets'); time.sleep(10); shot('side_Planets2')
one('Bars','side_Bars2')
