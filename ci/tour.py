exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Cyber',4); sh('input tap 925 636'); time.sleep(2); frames('Bars',3)
for p in 'Swirl Fire Plasma Mandelbrot Turing Poincare Raphson Einstein Schrodinger Chladni Hopf Pendulum Bodies Tesla'.split():
    go(f'--es viz {p} --es colours Cyber',10); frames(p,3); shot('n_'+p)
sh('input tap 500 1200'); time.sleep(1); shot('n_words')
back(); go('--es viz Pendulum --es colours Cyber --ez full false',6); shot('n_player')
if tap('Visuals',wait=3):
    for _ in range(4): sh('input swipe 500 1900 500 1100 300'); time.sleep(1)
    shot('n_sheet'); tap('Chladni',wait=6); shot('n_sheet2'); back()
shot('n_back'); stress(3); go('--es viz Young --es colours Cyber',5); shot('n_alive')
