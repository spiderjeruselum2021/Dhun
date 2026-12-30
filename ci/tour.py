exec(open('ci/tools.py').read())
t0=time.time(); mark=lambda n:print('AT',n,int(time.time()-t0),'s',flush=True)
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
b=[n for n in nodes() if n[1]=='Next song']
a=b[0][2]; sh(f'input tap 300 {(a[1]+a[3])//2}'); time.sleep(3)
go('--es viz Tree --es colours Cyber'); sh('input tap 925 636'); time.sleep(6)
mem=lambda n:print('MEM',n,re.findall(r'(TOTAL PSS|Graphics|GL mtrack|Native Heap):\s+(\d+)',sh('dumpsys meminfo com.sharad.dhun')),re.findall(r'MemAvailable:\s+(\d+)',sh('cat /proc/meminfo')),flush=True)
def stage(n):
    go('--es screen home',3); print('STAGE',n,alive(),flush=True); stress(3)
N='--ez nomelt true'
for p in ('Hopf','Mandelbrot'): go(f'--es viz {p} --es colours Neon {N}',5)
stage('1 plain mandelbrot')
for p in ('Fire','Warp'): go(f'--es viz {p} --es colours Neon {N}',5)
stage('2 plain warp')
N='--ez nomelt false'
for p in ('Tree','Hopf'): go(f'--es viz {p} --es colours Neon {N}',5)
stage('3 light melt')
for p in ('Fire','Warp'): go(f'--es viz {p} --es colours Neon {N}',5)
stage('4 warp melt')
go(f'--es viz Hopf --es colours Neon --es auto Journey {N}',50); stage('5 journey')
mark('end')
