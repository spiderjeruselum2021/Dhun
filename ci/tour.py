exec(open('ci/tools.py').read())
start()
go('--es viz City --es colours Neon',8); tap('Got it',wait=14); shot('City')
time.sleep(8); shot('City2')
for v in 'Tesla Creation Crowd'.split():
    go(f'--es viz {v} --es colours Neon',26); shot(v)
