# Turns the screenshots "pic_*" that the tour takes with SkinPictures into the pictures of skins in Settings.
#   python3 ci/pictures.py <folder with the screenshots>
import sys, glob, os
from PIL import Image
to = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res/drawable-nodpi')
for f in sorted(glob.glob(sys.argv[1] + '/*_pic_*')):
    n = f.split('_pic_')[1].split('.')[0]
    # The picture is 320 by 180 dp, 64 dp from the top, and the test device has 2.625 pixels to a dp.
    Image.open(f).convert('RGB').crop((0, 168, 840, 640)).resize((560, 315), Image.LANCZOS).save(f'{to}/skin_{n}.webp', quality=84, method=6)
    print(n, os.path.getsize(f'{to}/skin_{n}.webp'))
