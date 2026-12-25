exec(open('ci/tools.py').read())
start()
# The dancer, and a video of the owner's own
F='file:///sdcard/Movies/clip.mp4'
go('--es viz Neon --es colours Cyber --ez full false',4); shot('viz_neon'); go('--es viz Neon --es colours Cyber',4); sh('input tap 925 636'); time.sleep(2); shot('viz_neon_full'); frames('neon full screen')
back(); go('--es viz Video --es colours Cyber --ez full false',4); shot('viz_video_none')
if tap('Visuals',wait=3):
    sh('input swipe 500 1500 500 1100 300'); time.sleep(1)
    if tap('Choose a video',wait=5): (tap('clip.mp4',wait=4) or back()); shot('viz_video_picked')
    back()
go(f'--es clip {F} --ez full false --es viz Video --es colours Cyber',5); shot('viz_video_changed')
go('--es viz Video --es colours Cyber',4); shot('viz_video_full'); back()
go('--es viz Bars --es shape Star --ez full false --ez float true',5); go('--es screen home',2)
stress(4); go('--es viz Neon --es colours Cyber --ez full false',6); shot('end_alive')
