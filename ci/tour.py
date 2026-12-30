exec(open('ci/tools.py').read())
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
sh('settings put secure immersive_mode_confirmations confirmed')
for p in 'Apsaras Petals Samurai Panda Blossom Jellyfish Moons Palace Cathedral Prisms Reactor Drum Pillars Hologram Worldtree Strands Comets Golden Bubbles Street Lake Symphony Plates Ledtunnel Mirrors Horizon'.split():
    go(f'--es viz {p}',8); shot('v_'+p); print('ALIVE',p,alive(),flush=True)
turn(1)
for p in 'Petals Samurai Palace'.split(): go(f'--es viz {p}',8); shot('w_'+p)
turn(0); go('--es screen home',3); shot('end_alive')
