exec(open('ci/tools.py').read())
start()
at=lambda n:((n[2][0]+n[2][2])//2,(n[2][1]+n[2][3])//2)
press=lambda n,w=2:(sh('input tap %d %d'%at(n)),time.sleep(w)) if n else print('NOT FOUND',flush=True)
# Android shows its own notice the first time anything fills the screen
go('--es viz Video --es colours Cyber',9); sh('input tap 925 636'); time.sleep(3); shot('full_first'); back()
go('--es viz Video --es colours Cyber --ez full false',4); shot('player')
if tap('Visuals',wait=3):
    shot('sheet_classic'); n=nodes(); f=lambda s:next((x for x in n if x[0].strip()==s),None)
    press(f('Physics')); shot('sheet_physics'); press(f('Mathematics')); shot('sheet_maths'); m=[x for x in nodes() if x[0].strip()=='Penrose tiles']
    press(m[0] if m else None); shot('sheet_penrose'); back()
go('--es viz Newton --es colours Cover --ez full false',5); shot('player_newton'); frames('playing'); sh('input keyevent 127'); time.sleep(6); frames('paused'); shot('paused'); sh('input keyevent 126')
for p in 'Penrose Voronoi Raphson Fresnel Dragon Tables Doppler Tesseract Lorenz Pendulum Hopf'.split():
    go(f'--es viz {p} --es colours Cyber --ez sharp true',3)
    shot('full_'+p)
time.sleep(5); shot('full_rested'); sh('input swipe 900 1500 200 1500 200'); time.sleep(1.5); shot('full_swiped'); turn(1); time.sleep(1); sh('input tap 1200 540'); time.sleep(1.5); shot('side_full'); turn(0)
go('--es screen home',3)
sh('wm size 924x1480; wm density 140'); time.sleep(8); turn(1); go('--es viz Bodies --es colours Cyber',3); shot('tablet_full'); go('--es screen library',3); shot('tablet_library')
turn(0); sh('wm size reset; wm density reset'); time.sleep(5)
stress(4); go('--es screen home',3); shot('end_alive')
