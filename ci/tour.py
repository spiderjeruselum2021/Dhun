exec(open('ci/tools.py').read())
import threading
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:W','dhun:I'],stdout=lg)
def mem(tag):
    m=sh('dumpsys meminfo com.sharad.dhun'); g=lambda k:(re.findall(k+r':?\s+(\d+)',m) or ['?'])[0]
    q=sp.run("ps -eo rss,comm | grep -i qemu | sort -n | tail -1; free -m | awk 'NR==2{print $3,$7}'",shell=True,capture_output=True,text=True).stdout.split()
    print('MEM',tag,'total',g('TOTAL PSS'),'native',g('Native Heap'),'graphics',g('Graphics'),'gl',g('GL mtrack'),'egl',g('EGL mtrack'),'| host qemu',q,flush=True)
start()
go('--es viz Bars --es colours Cyber',4); sh('input tap 925 636'); time.sleep(2); mem('Bars')
for p in 'Mandelbrot Fire Turing Swirl Julia Einstein Chladni Schrodinger Poincare Raphson Plasma Hopf Pendulum Bodies Tesla'.split():
    go(f'--es viz {p} --es colours Cyber',4); mem(p+' 4s'); time.sleep(22 if p=='Mandelbrot' else 14); frames(p,3); mem(p+' 25s'); shot('n_'+p)
    if not alive(): print('DEAD AT',p,flush=True); break
print(sp.run("free -m; sudo dmesg | tail -15",shell=True,capture_output=True,text=True).stdout,flush=True)
sh('input tap 500 1200'); time.sleep(1); shot('n_words')
back(); go('--es viz Pendulum --es colours Cyber --ez full false',6); shot('n_player')
if tap('Visuals',wait=3):
    for _ in range(4): sh('input swipe 500 1900 500 1100 300'); time.sleep(1)
    shot('n_sheet'); tap('Chladni',wait=6); shot('n_sheet2'); back()
stress(3); go('--es viz Young --es colours Cyber',5); shot('n_alive')
