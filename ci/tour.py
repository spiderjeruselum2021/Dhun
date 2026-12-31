import os
exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
def one(v,n,c='Neon',w=9):
    go(f'--es viz {v} --es colours {c}',w); shot(n); print('ALIVE',n,sh('getprop sys.boot_completed'),flush=True)
one('Plato','Plato'); time.sleep(14); shot('Plato2')
for v in 'Tree Greek Swirl Pools Koch Cantor Hilbert Sierpinski Gauss Newton Pillars Hologram Knots Schrodinger'.split(): one(v,v,'Cyber',7)
one('Plato','Plato3')
