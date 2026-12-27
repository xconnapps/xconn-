#!/usr/bin/env python3
"""v1.5 design preview (NOT a device screenshot): exit-confirmation dialog."""
import os
from PIL import Image, ImageDraw
ROOT = os.path.join(os.path.dirname(__file__), '..')
src = open(os.path.join(ROOT, 'tools', 'generate_v13_previews.py')).read()
exec(src.split('# 1) popup border preview')[0])  # bg/header/card/plaque/ar helpers

img = bg(t=0.9)
d = header(img, ImageDraw.Draw(img, 'RGBA'), focused=0)
# dim the app behind the dialog
dim = Image.new('RGBA', (W, H), (0, 0, 0, 175))
img.alpha_composite(dim)
d = ImageDraw.Draw(img, 'RGBA')

# dialog box
box = [W // 2 - 620, 300, W // 2 + 620, 800]
card(d, box, fill=(16, 14, 10, 252), outline=(107, 87, 38, 255), width=2, r=28)
ornate_border(d, box, t=1.1)

lw = 340
lh = int(lw * lock.size[1] / lock.size[0])
img.alpha_composite(lock.resize((lw, lh), Image.LANCZOS), (W // 2 - lw // 2, 348))
d = ImageDraw.Draw(img, 'RGBA')
ar(d, (W / 2, 540), 'هل تريد إغلاق التطبيق؟', 46, GOLD)
ar(d, (W / 2, 612), 'ستتوقف جميع الأصوات الحالية، وستستمر النوافذ المنبثقة', 30, IVORY, SANSAR)
ar(d, (W / 2, 656), 'في الظهور في مواعيدها مع صوتها إن كان مفعّلا', 30, IVORY, SANSAR)
# RTL: إلغاء right + focused by default, موافق left
plaque(d, [W // 2 + 24, 700, W // 2 + 404, 766], 'إلغاء', 32, focused=True)
plaque(d, [W // 2 - 404, 700, W // 2 - 24, 766], 'موافق', 32, focused=False)
ar(d, (44, 1042), 'معاينة تصميم، ليست لقطة جهاز', 20, MUT, SANSAR, anchor='lm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-exit-preview.png'))
print('v1.5 preview done')
