exec(open('ci/tools.py').read())
t0=time.time(); mark=lambda n:print('AT',n,int(time.time()-t0),'s',flush=True)
pic=lambda n,x,w=2:(sh(f'am start -n com.sharad.dhun/.SkinPictures {x}'),time.sleep(w),shot(n))
def round_(tag):
    go('--es screen home',3); shot(tag+'_home')
    go('--es screen library',3); shot(tag+'_library')
    if tap('Categories',wait=2): shot(tag+'_categories')
    go('--es screen stats',3); shot(tag+'_stats')
    go('--es screen settings',3); shot(tag+'_settings')
    go('--es screen look',3); shot(tag+'_look')
    go('--es viz Bars --es colours Neon --ez full false',4); shot(tag+'_player'); back()
def skins_page(tag,x,a,b,n):
    go('--es screen settings',3)
    for i in range(n): sh(f'input swipe {x} {a} {x} {b} 400'); time.sleep(1.5); shot(f'{tag}_skins{i+1}')
start()
lg=open('out/stream.txt','w'); sp.Popen(['adb','logcat','-v','time','*:E','dhun:I'],stdout=lg)
sh('input keyevent 127'); go('--es viz Neon --es colours Cyber --ez full false',6); shot('neon_paused'); sh('input keyevent 126')
# The dancer, and a video of the owner's own
F='file:///sdcard/Movies/clip.mp4'
go('--es viz Neon --es colours Cyber --ez full false',4); shot('viz_neon'); go('--es viz Neon --es colours Cyber',4); sh('input tap 925 636'); time.sleep(2); shot('viz_neon_full'); frames('neon full screen')
back(); go('--es viz Video --es colours Cyber --ez full false',4); shot('viz_video_none')
if tap('Visuals',wait=3):
    sh('input swipe 500 1500 500 1100 300'); time.sleep(1)
    if tap('Choose a video',wait=5): (tap('clip.mp4',wait=4) or back()); shot('viz_video_picked')
    back()
go(f'--es clip {F} --ez full false --es viz Video --es colours Cyber',5); shot('viz_video_changed')
go('--es viz Video --es colours Cyber',4); shot('viz_video_full'); time.sleep(2); shot('viz_video_full2'); back(); time.sleep(2); shot('viz_video_back')

if tap('Visuals',wait=3): shot('sheet_video'); back(); time.sleep(2); shot('sheet_closed')
sh('input keyevent 3'); time.sleep(3); go('',3); shot('after_home')
sh('input keyevent 127'); time.sleep(2); go('--es viz Neon --es colours Cyber',4); shot('neon_paused_full'); back(); time.sleep(2); shot('neon_paused_back'); sh('input keyevent 126'); time.sleep(2)
for n in range(6): go('--es viz Neon --es colours Cyber',2); back(); time.sleep(1)
shot('neon_after_six'); go('--es shape Star --es viz Neon --ez full false --ez float true',5); shot('neon_floating')
print('END OF VIDEO CHECK',flush=True)
