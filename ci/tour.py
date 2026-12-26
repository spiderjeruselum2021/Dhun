exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Cyber',4); sh('input tap 925 636'); time.sleep(2)
for sharp in ('true','false'):
    for p,w in (('Mandelbrot',3),('Raphson',5),('Julia',5),('Einstein',5),('Schrodinger',5)):
        go(f'--es viz {p} --es colours Cyber --ez sharp {sharp}',w); shot(f'n_{sharp}_{p}')
        if p=='Mandelbrot':
            for t in range(4): time.sleep(7); shot(f'n_{sharp}_{p}{t}')
print('ALIVE',alive(),flush=True)
