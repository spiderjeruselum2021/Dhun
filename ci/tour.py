exec(open('ci/tools.py').read())
start()
go('--es viz City --es colours Neon',8); tap('Got it',wait=8); shot('City')
for v in 'Crowd Mirrorball Tesla Lasers Creation Knots Mobius'.split():
    go(f'--es viz {v} --es colours Neon',14); shot(v)
turn(1); time.sleep(6)
for v in 'Crowd Lasers'.split(): go(f'--es viz {v} --es colours Neon',14); shot('side_'+v)
turn(0)
