exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
for v in 'Fire Aurora Tunnel Kaleido Ripples Rain Rangoli Holi Boats Sitar Squares Hopf Huygens Print Knots'.split():
    go(f'--es viz {v} --es colours Neon',9); shot(v)
sh('input keyevent 4'); time.sleep(1)
go('--ez player true',4); shot('player')
if tap('Visuals',wait=5):
    shot('for_you')
    for n in ('India','Worlds','Nature','Space','Science'):
        if tap(n,wait=4): shot('shelf_'+n)
    tap('Rangoli and lamps',wait=3)
sh('input keyevent 4'); time.sleep(1)
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1'); time.sleep(3)
for v in 'Holi Rangoli Fire Boats Tunnel Sitar'.split():
    go(f'--es viz {v} --es colours Neon',9); shot('side_'+v)
