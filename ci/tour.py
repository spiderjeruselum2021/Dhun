exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
go('--es viz Knots --es colours Neon',6); sh('input keyevent 4'); time.sleep(1)
go('--ez player true',4)
if tap('Visuals',wait=5):
    shot('for_you')
    for n in ('Stage','India','Worlds','Nature','Space','Flow','Patterns','Shapes','Science','Meters'):
        if tap(n,wait=5): shot('shelf_'+n)
        else: print('NOT FOUND TAB',n,flush=True)
        if n=='Worlds': tap('Star castle',wait=6); shot('picked_castle')
    if tap('Bars',wait=4): shot('picked_bars')
for v in 'Vinyl Dancefloor Holi City'.split(): go(f'--es viz {v} --es colours Neon',9); shot(v)
