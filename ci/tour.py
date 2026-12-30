exec(open('ci/tools.py').read())
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
sh('settings put secure immersive_mode_confirmations confirmed')
for p in 'Pillars Hologram Drum Reactor Cathedral Moons Palace Apsaras Petals Blossom Worldtree Jellyfish Prisms Strands Comets'.split():
    go(f'--es viz {p}',7); shot('v_'+p); print('ALIVE',p,alive(),flush=True)
turn(1)
for p in 'Cathedral Apsaras Petals Moons Jellyfish Hologram'.split(): go(f'--es viz {p}',7); shot('w_'+p)
turn(0); go('--es viz Palace --ez full false',6); shot('player'); go('--es screen home',3); shot('end_alive')
