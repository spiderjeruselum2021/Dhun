import os
exec(open('ci/tools.py').read())
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:W','dhun:I'],stdout=lg)
def mem(n):
    h=sp.run("free -m | sed -n 2p; ps -eo rss,comm --sort=-rss | head -3 | tr '\n' ' '",shell=True,capture_output=True,text=True).stdout.replace('\n',' ')
    g=' '.join(l.strip() for l in sh('dumpsys meminfo com.sharad.dhun').split('\n') if 'TOTAL PSS' in l or 'Graphics:' in l); print('MEM',n,h,'|',g,'|',' '.join(sh('head -3 /proc/meminfo').split()),flush=True)
go('--es viz Bars --es colours Neon',8); tap('Got it',wait=6); mem('start')
sh('settings put system accelerometer_rotation 0'); sh('settings put system user_rotation 1'); time.sleep(4)
def one(v,n,c='Cover',w=10,x=''):
    go(f'--es viz {v} --es colours {c} {x}',w); shot(n); mem(n); print('ALIVE',n,sh('getprop sys.boot_completed'),flush=True)
one('Cloudsea','a_Cloudsea'); time.sleep(20); mem('later'); one('Planets','b_Planets'); time.sleep(20); mem('later'); one('Cloudsea','c_Cloudsea'); one('Planets','d_Planets')
R='android.resource://com.sharad.dhun/raw/neon_rain'
one('Video','e_Video',x=f"--es clip '{R}|content://media/external/video/media/999999|{R}#2'"); time.sleep(25); mem('later')
one('Planets','f_Planets'); time.sleep(15); mem('later'); one('Bars','g_Bars')
