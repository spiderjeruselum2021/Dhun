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
go('--ei cross 5 --es viz Bars --es colours Neon --ez full false',2)
mark('three blends in a row with Enhance and equaliser on'); go('--es play "Lantern" --ez player true',3); tap('Enhance',wait=1); tap('Hold to hear') if False else tap('Enhance',last=True,wait=1); shot('enhance'); back(); tap('Equaliser',wait=1); shot('eq'); back()
for i in range(3): go(f'--ei seek {dur()-8}',11); sess()
shot('visual_after')
mark('close and open again mid-blend'); go(f'--ei seek {dur()-7}',3.5); sh('input keyevent 3'); time.sleep(5); sess(); go('--ez player true',2); shot('reopened')
mark('lyrics'); go('--es play "Words Inside" --ez player true',3); tap('Show lyrics',wait=3); shot('lyrics'); go('--ei seek 30',3); shot('lyrics_30')
tap('Sample line number 10',wait=2); sess(); shot('lyrics_tapped')
tap('Lyrics options'); shot('lyrics_options'); tap('Later',wait=1); tap('Later',wait=1); shot('lyrics_later'); tap('Edit or paste'); shot('lyrics_edit'); tap('Cancel'); go('--ez player true',2)
go('--es play "Pine Rain"',9); shot('lyrics_none'); tap('Search',wait=6); sh('input keyevent 4'); time.sleep(1); shot('lyrics_search'); go('--ez player true',1); go('--es play "Lantern"',9); shot('lyrics_other'); go('--ez player true',1)
sh('cmd uimode night yes'); time.sleep(3); go('--es play "Words Inside" --ei seek 14',4); shot('lyrics_dark'); sh('cmd uimode night no'); time.sleep(3)
sh('svc wifi disable; svc data disable'); time.sleep(3); go('--es play "Glass Lake"',18); shot('lyrics_offline'); sh('svc wifi enable; svc data enable')
tap('Hide lyrics'); shot('cover_again'); go('--es screen settings',3); shot('settings')
