exec(open('ci/tools.py').read())
start()
go('--es screen library',4); tap('Find duplicates',wait=6); shot('dup_names'); time.sleep(20); shot('dup_checked')
sh('input swipe 500 1500 500 600 400'); time.sleep(1); shot('dup_checked2'); sh('input swipe 500 600 500 1900 200'); time.sleep(1)
t0=time.time(); tap('Listen',wait=2); shot('dup_listening')
for i in range(30):
    if not find('Listening to compare'): break
    time.sleep(3)
print('LISTENED',round(time.time()-t0),flush=True); shot('dup_sound')
for i in range(4): sh('input swipe 500 1700 500 700 400'); time.sleep(1); shot(f'dup_sound{i+2}')
go('--es screen settings',3)
for i in range(6): sh('input swipe 500 1800 500 300 200'); time.sleep(.6)
shot('about')
