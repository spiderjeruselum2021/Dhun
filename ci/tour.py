exec(open('ci/tools.py').read())
import os
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
def host(c): return sp.run(c,shell=True,capture_output=True,text=True).stdout
pid=host("pgrep -f qemu-system | sort -n | tail -1").strip()
print(host(f"sudo sysctl -w kernel.core_pattern=/mnt/core.%p; sudo chmod 777 /mnt; sudo prlimit --pid {pid} --core=unlimited; prlimit --pid {pid} --core; df -h /mnt | tail -1; readlink /proc/{pid}/exe"),flush=True)
exe=host(f"readlink /proc/{pid}/exe").strip()
def check(tag):
    if alive(): return True
    print('DEAD AT',tag,flush=True); time.sleep(20)
    print(host("sudo dmesg | grep -iE 'segfault|trap|oom|general protection|qemu' | tail -5; ls -la /mnt/core* | head"),flush=True)
    host("sudo apt-get install -yq gdb"); c=host("ls -t /mnt/core* | head -1").strip()
    print('TRACE',host(f"sudo gdb -batch -ex 'info threads' -ex 'bt 30' {exe} {c} 2>&1 | grep -vE 'warning|^\\[New' | tail -90 | cut -c1-200"),flush=True); return False
_go=go
def go(x,w=6):
    _go(x,w)
    if not check(x): raise SystemExit
start()

sh('input keyevent 127'); go('--es viz Neon --es colours Cyber',7); shot('q_paused_Neon'); go('--es viz Dancefloor --es colours Cyber',5); shot('q_paused_floor')
sh('input keyevent 126'); time.sleep(2)
for p in 'Neon Mirrorball Dancefloor Crowd Spotlights Vinyl Groove'.split():
    go(f'--es viz {p} --es colours Cyber',9); shot('q_'+p); time.sleep(1); shot('q_'+p+'2'); frames(p,3)
go('--es viz Neon --es colours Cyber',3)
for i in range(6): time.sleep(3); shot(f'q_loop{i}')
print('PLAYING',re.findall(r'state=PLAYING[^,]*',sh('dumpsys media_session'))[:1],flush=True)
back(); go('--es viz Neon --es colours Cyber --ez full false',6); shot('q_player')
if tap('Visuals',wait=4): shot('q_sheet'); back()
sh('input keyevent 126'); go('--es viz Neon --es colours Cyber --es shape Splat --ez full false --ez float true',5); sh('input keyevent 3'); time.sleep(6); shot('q_float')
go('--es viz Mirrorball --es colours Cyber --es shape Circle --ez full false --ez float true',5); sh('input keyevent 3'); time.sleep(6); shot('q_float2')
turn(1)
for p in ('Neon','Mirrorball','Crowd'): go(f'--es viz {p} --es colours Cyber',7); shot('q_side_'+p)
turn(0); back()
stress(5); check('stress'); go('--es viz Groove --es colours Cyber',5); shot('q_alive'); print('END',flush=True)
