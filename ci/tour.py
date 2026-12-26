exec(open('ci/tools.py').read())
import os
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
start()
ok=True; n=0
for r in range(6):
    for p in ('Tesla','Koch','Einstein','Young','Mandelbrot','Crowd','Fire'):
        go(f'--es viz {p} --es colours Cyber',4 if r%2 else 7); n+=1
        if r%3==1: sh('input swipe 900 1300 200 1300 200'); time.sleep(1.5)
        if r%3==2: back()
        ok=check(f'round {r} {p} after {n}')
        if not ok: break
    if not ok: break
print('END',ok,n,flush=True)
