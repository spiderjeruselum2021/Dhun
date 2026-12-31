import os
exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
def one(v,n,c='Neon',w=8):
    go(f'--es viz {v} --es colours {c}',w); shot(n); print('ALIVE',n,sh('getprop sys.boot_completed'),flush=True)
for v in 'Mandelbrot Tree Mirrors Tree Horizon Rainy Nebula Tree Plato Tree Petals Greek Wave Fibonacci Blocks'.split(): one(v,v,'Cyber')
sh('input keyevent 4'); time.sleep(1); go('--es viz Bars --ez full false',3); go('--ez player true',4)
if tap('Visuals',wait=5):
    for n in ('Stage','India','Worlds','Nature','Space','Flow','Patterns','Shapes','Science','Meters'): (tap(n,wait=4), n in ('Shapes','Science','Meters') and shot('shelf_'+n))
sh('input keyevent 4')
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1'); time.sleep(3)
for v in 'Tree Plato Greek'.split(): one(v,'side_'+v,'Cyber')
