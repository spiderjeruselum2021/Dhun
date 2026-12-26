exec(open('ci/tools.py').read())
import os
def host(c): return sp.run(c,shell=True,capture_output=True,text=True).stdout
pid=host("pgrep -f qemu-system | sort -n | tail -1").strip()
print(host(f"sudo sysctl -w kernel.core_pattern=/mnt/core.%p; sudo chmod 777 /mnt; sudo prlimit --pid {pid} --core=unlimited; prlimit --pid {pid} --core; df -h /mnt | tail -1; readlink /proc/{pid}/exe"),flush=True)
exe=host(f"sudo readlink /proc/{pid}/exe").strip() or host('find /usr/local/lib/android/sdk/emulator/qemu -name "qemu-system-x86_64-headless"').strip(); print('EXE',exe,flush=True)
def check(tag):
    if alive(): return True
    print('DEAD AT',tag,flush=True); time.sleep(20)
    print(host("sudo dmesg | grep -iE 'segfault|trap|oom|general protection|qemu' | tail -5; ls -la /mnt/core* | head"),flush=True)
    host("sudo apt-get install -yq gdb"); c=host("ls -t /mnt/core* | head -1").strip()
    print('TRACE',host(f"sudo gdb -batch -ex 'info threads' -ex 'bt 30' {exe} {c} 2>&1 | grep -vE 'warning|^\\[New' | tail -90 | cut -c1-200"),flush=True); return False

start()
n=0
def cycle(label,extra,times,p='Pools'):
    global n
    for i in range(times):
        go(f'--es viz {p} --es colours Neon --ez full false '+extra,4); back(); time.sleep(1); go('--es screen look',1.5); n+=1
        if not check(f'{label} {p} {i}'): raise SystemExit
    print('SURVIVED',label,p,times,flush=True)
cycle('bars','',8,'Bars')
cycle('full sharpness','--ez sharp true',20)
cycle('automatic','--ez sharp false',25)
print('END',n,flush=True)
