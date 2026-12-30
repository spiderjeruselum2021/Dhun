exec(open('ci/tools.py').read())
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
sh('settings put secure immersive_mode_confirmations confirmed')
for p in 'Bars Mirror Blocks Ridges Newton Gauss Fourier Lorenz Huygens Hopf Tables Rose Fresnel Collision Nebula Crowd Vinyl Mandelbrot Mobius Print Euler Gielis Pythagoras Bodies Pendulum Tesseract Knots Panda Drum Petals'.split():
    go(f'--es viz {p} --es colours Neon',8); shot('v_'+p); print('ALIVE',p,alive(),flush=True)
turn(1)
for p in 'Bars Gauss Newton Huygens'.split(): go(f'--es viz {p} --es colours Cyber',8); shot('w_'+p)
turn(0); go('--es screen home',3); shot('end_alive')
