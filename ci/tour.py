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
_go=go
def go(x,w=6):
    _go(x,w)
    if not check(x): raise SystemExit
start()
go('--es viz Tesla --es colours Cyber',4); shot('q_first'); tap('Got it',wait=2); shot('q_got'); time.sleep(6)
for i in range(3): shot(f'q_tesla{i}'); time.sleep(1)
frames('Tesla',3)
sh('input tap 500 1500'); time.sleep(1); shot('q_words'); tap('Save this visual to favourites',wait=1); shot('q_heart')
for p,c in (('Koch','Ocean'),('Einstein','Marigold')): go(f'--es viz {p} --es colours {c}',2); find('Save this visual') or (sh('input tap 500 1500'),time.sleep(1)); tap('Save this visual to favourites',wait=1)
sh('input swipe 900 1300 200 1300 200'); time.sleep(2); shot('q_swiped')
back(); time.sleep(1); shot('q_after_full'); go('--es viz Tesla --es colours Neon --ez full false',5); shot('q_player')
if tap('Visuals',wait=3):
    shot('q_sheet_physics')
    for t in ('Maths','Club','Favourites'): tap(t,wait=2); shot('q_sheet_'+t)
    tap('Koch curves',wait=2); shot('q_fav_koch')
    if tap('Swipe and Random use only favourites',wait=1):
        tap('Random',wait=2); shot('q_fav_random'); tap('Random',wait=2); shot('q_fav_random2')
    tap('Remove Koch curves',wait=2); shot('q_fav_removed'); tap('Full screen',wait=3); sh('input swipe 900 1300 200 1300 200'); time.sleep(2); shot('q_fav_swipe'); back()
sh('am force-stop com.sharad.dhun'); go('--ez player true',7); tap('Visuals',wait=3); tap('Favourites',wait=2); shot('q_kept'); back()
for p in 'Neon Mirrorball Dancefloor Crowd Spotlights Vinyl Groove'.split(): go(f'--es viz {p} --es colours Cyber',9); shot('q_c_'+p); frames(p,3)
for p in ('Neon','Crowd'): go(f'--es viz {p} --es colours Cyber --ez full false',6); shot('q_cp_'+p)
go('--es viz Neon --es colours Cyber --es shape Splat --ez full false --ez float true',5); sh('input keyevent 3'); time.sleep(6); shot('q_c_float')
turn(1)
for p in ('Neon','Dancefloor'): go(f'--es viz {p} --es colours Cyber',6); shot('q_cs_'+p)
go('--es viz Tesla --es colours Cyber',5); sh('input tap 1200 500'); time.sleep(1); shot('q_side'); back(); turn(0)
go('--es viz Tesla --es shape Star --ez full false --ez float true',5); sh('input keyevent 3'); time.sleep(4); shot('q_float')
for p in 'Newton Doppler Tables Pendulum Swirl'.split(): go(f'--es viz {p} --es colours Cyber',7); shot('q_x_'+p)
sh('wm size 1848x2960; wm density 280'); time.sleep(6); turn(1); go('--es viz Tesla --es colours Cyber --ez full false --es screen home',6); shot('q_tablet'); turn(0); sh('wm size reset; wm density reset'); time.sleep(5)
stress(5); go('--es viz Tesla --es colours Cyber',5); shot('q_alive')
