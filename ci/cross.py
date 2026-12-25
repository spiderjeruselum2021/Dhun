src=open('ci/tour.py').read().split("sh('am start -W")[0]; exec(src)
go=lambda x,w=3:(sh('am start -n com.sharad.dhun/.MainActivity '+x),time.sleep(w))
def log(): return sp.run(['adb','logcat','-d','-s','DhunCross','DhunPlay'],capture_output=True,text=True).stdout
def mark(s): sh(f'log -t DhunCross "=== {s}"'); print('==',s,flush=True)
def dur():
    m=re.findall(r'wait dur=(\d+)',log()); return int(m[-1])//1000
def sess(): 
    x=sh('dumpsys media_session'); i=x.find('com.sharad.dhun'); x=x[i:]
    print('SESSION',re.findall(r'state=PlaybackState \{state=\w+\(?\d*\)?, position=\d+',x)[:1],re.findall(r'description=[^\n]*',x)[:1],flush=True)
sh('am start -W -n com.sharad.dhun/.MainActivity'); time.sleep(8)
for _ in range(4):
    if find("isn't responding"): tap('Wait',wait=8)
    else: break
mark('natural blend'); go('--ei cross 6 --es play "Hill Road" --ez player true',5); d=dur(); shot('before')
go(f'--ei seek {d-12}',2); sess(); time.sleep(6.5); shot('during'); sess(); time.sleep(5); shot('after'); sess()
mark('second blend, back to the first deck'); go(f'--ei seek {dur()-11}',7); sess(); time.sleep(7); sess()
mark('pause during the blend'); go(f'--ei seek {dur()-10}',5.5); sh('input keyevent 127'); time.sleep(3); sess(); mark('resume'); sh('input keyevent 126'); time.sleep(6); sess()
mark('next during the blend'); go(f'--ei seek {dur()-10}',5.5); sh('input keyevent 87'); time.sleep(4); sess()
mark('seek during the blend'); go(f'--ei seek {dur()-10}',5.5); go('--ei seek 20',3); sess()
mark('queue changed after getting ready'); go(f'--ei seek {dur()-16}',3); tap('Turn shuffle on',wait=1); time.sleep(16); sess(); tap('Turn shuffle off',wait=1)
mark('different sample rate'); go('--es play "Orchid"',4); go(f'--ei seek {dur()-11}',12); sess()
mark('visual and floating player after a blend'); go('--es viz Bars --es colours Neon --ez full false',4); shot('visual'); go('--ez float true',5); shot('floating'); 
b=find('Next song'); 
if b: tap('Next song',wait=3); shot('floating_next'); sess()
go('',3)
mark('crossfade off'); go('--ei cross 0',2); go(f'--ei seek {70-0-65}',2); go('--es play "Hill Road"',4); print('dur',dur()); go(f'--ei seek {dur()-5}',9); sess()
mark('repeat one'); go('--ei cross 6',1); go('--es play "Lantern" --ez player true',4); tap('Repeat is off',wait=1); tap('Repeating the queue',wait=1); go(f'--ei seek {dur()-9}',13); sess(); tap('Repeating this song',wait=1)
mark('lyrics'); go('--es play "Words Inside" --ez player true',3); tap('Show lyrics',wait=3); shot('lyrics'); go('--ei seek 30',3); shot('lyrics_30')
tap('Sample line number 10',wait=2); sess(); shot('lyrics_tapped')
tap('Lyrics options'); shot('lyrics_options'); tap('Later',wait=1); tap('Later',wait=1); shot('lyrics_later'); tap('Edit or paste'); shot('lyrics_edit'); back(); back()
if find('Edit or paste'): back()
go('--es play "Pine Rain"',7); shot('lyrics_none'); tap('Search',wait=6); shot('lyrics_search'); back()
sh('cmd uimode night yes'); time.sleep(3); go('--es play "Words Inside" --ei seek 14',4); shot('lyrics_dark'); sh('cmd uimode night no'); time.sleep(3)
sh('svc wifi disable; svc data disable'); time.sleep(3); go('--es play "Glass Lake"',18); shot('lyrics_offline'); sh('svc wifi enable; svc data enable')
tap('Hide lyrics'); shot('cover_again'); go('--es screen settings',3); shot('settings')
