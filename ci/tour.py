import os
exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
def one(v,n,c='Neon',w=8):
    go(f'--es viz {v} --es colours {c}',w); shot(n); print('ALIVE',n,sh('getprop sys.boot_completed'),flush=True)
for v in 'Plato Greek Gauss Rose Tables Hopf Golden Horizon Creation Mirrors Moons Wolfram Pendulum Fourier Mandelbrot Tree'.split(): one(v,v,'Cyber')
sh('input keyevent 4'); time.sleep(1); go('--ez player true',4)
if tap('Visuals',wait=5):
    for n in ('Stage','India','Worlds','Nature','Space','Flow','Patterns','Shapes','Science','Meters'): tap(n,wait=4); (n in ('Shapes','Meters')) and shot('shelf_'+n)
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1'); time.sleep(3)
for v in 'Plato Gauss Greek Petals'.split(): one(v,'side_'+v,'Cyber')
