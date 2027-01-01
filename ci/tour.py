import os
exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
def one(v,n,c='Cover',w=10,x=''):
    go(f'--es viz {v} --es colours {c} {x}',w); shot(n); print('ALIVE',n,sh('getprop sys.boot_completed'),flush=True)
one('Planets','Planets'); one('Cloudsea','Cloudsea'); time.sleep(16); shot('Cloudsea2'); one('Stairs','Stairs')
R='android.resource://com.sharad.dhun/raw/neon_rain'
one('Video','Video',x=f"--es clip '{R}|content://media/external/video/media/999999|{R}#2'"); time.sleep(20); shot('Video2')
one('Neon','Neon')
sh('input keyevent 4'); time.sleep(1); go('--es viz Video --ez full false',3); go('--ez player true',4)
if tap('Visuals',wait=5):
    shot('sheet_top')
    for i in range(3): sh('input swipe 540 1900 540 900 400'); time.sleep(2); shot(f'sheet{i}')
    for i in range(4): sh('input swipe 540 900 540 1900 200')
    time.sleep(1); tap('Space',wait=4); shot('shelf_Space')
sh('input keyevent 4')
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1'); time.sleep(3)
for v in 'Planets Cloudsea Video'.split(): one(v,'side_'+v)
