exec(open('ci/tools.py').read())
start()
go('--es viz City --es colours Neon',8); tap('Got it',wait=8); shot('up1'); time.sleep(6); shot('up2'); time.sleep(6); shot('up3')
turn(1); time.sleep(10); shot('side1'); time.sleep(6); shot('side2'); turn(0); time.sleep(3)
