exec(open('ci/tools.py').read())
start()
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6)
for v in 'Bars Mirror Wave Ring Swirl Fire Blocks Ridges Stars Tunnel Fountain Kaleido Ripples Plasma Edges Pools Glitch Chrome Rain Aurora Falling Neon'.split():
    go(f'--es viz {v} --es colours Neon',9); shot(v)
