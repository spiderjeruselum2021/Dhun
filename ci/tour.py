import os
exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
def one(v,n,c='Cover',w=10,x=''):
    go(f'--es viz {v} --es colours {c} {x}',w); shot(n); print('ALIVE',n,sh('getprop sys.boot_completed'),flush=True)
side=lambda:(sh('settings put system accelerometer_rotation 0'),sh('settings put system user_rotation 1'),time.sleep(4))
R='android.resource://com.sharad.dhun/raw/neon_rain'
one('Video','Video',x=f"--es clip '{R}|content://media/external/video/media/999999|{R}#2'"); time.sleep(25); shot('Video2')
sh('input keyevent 4'); time.sleep(1); go('--ez full false',2); go('--ez player true',4)
if tap('Visuals',wait=5):
    for i in range(6): sh('input swipe 900 1060 300 1060 300') if i<1 else None
    time.sleep(1); tap('Space',wait=4); shot('shelf_Space')
sh('input keyevent 4'); side()
for v in 'Planets Cloudsea Video Planets Cloudsea'.split(): one(v,'side_'+v)
