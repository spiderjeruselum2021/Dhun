exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
for v in 'Wave Ring Edges Mirror Blocks Glitch Swirl Pools Rainy Nebula Tree Plato Petals Greek Mandelbrot Prisms Mobius Drum Fibonacci Conway'.split():
    go(f'--es viz {v} --es colours Neon',9); shot(v)
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1'); time.sleep(3)
for v in 'Wave Edges Mirror Ring Tree Glitch'.split():
    go(f'--es viz {v} --es colours Cyber',9); shot('side_'+v)
