exec(open('ci/tools.py').read())
start()
go('--es viz City --es colours Neon',8); tap('Got it',wait=14); shot('City'); time.sleep(8); shot('City2')
go('--es viz Knots --es colours Neon',10); shot('Knots')
