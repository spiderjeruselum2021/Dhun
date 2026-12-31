import os
exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
def one(v,n,c='Neon'):
    go(f'--es viz {v} --es colours {c}',9); shot(n); print('ALIVE',n,sh('getprop sys.boot_completed'),flush=True); os.system('free -m | sed -n 2p; ps -eo rss,comm --sort=-rss | head -4')
for v in 'Wave Glitch Petals Greek Mandelbrot Prisms Mobius Drum Fibonacci Conway'.split(): one(v,v)
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1'); time.sleep(3)
for v in 'Wave Edges Mirror Ring Glitch'.split(): one(v,'side_'+v,'Cyber')
sh('settings put system user_rotation 0'); time.sleep(3)
one('Tree','Tree'); one('Tree','Tree2'); one('Plato','Plato'); one('Plato','Plato2')
