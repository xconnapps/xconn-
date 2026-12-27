#!/usr/bin/env python3
"""v1.6 design preview (NOT a device screenshot): in-app update dialog."""
import os
from PIL import Image, ImageDraw
ROOT = os.path.join(os.path.dirname(__file__), '..')
src = open(os.path.join(ROOT, 'tools', 'generate_v13_previews.py')).read()
exec(src.split('# 1) popup border preview')[0])  # bg/header/card/plaque/ar helpers

img = bg(t=0.9)
d = header(img, ImageDraw.Draw(img, 'RGBA'), focused=7)
img.alpha_composite(Image.new('RGBA', (W, H), (0, 0, 0, 175)))
d = ImageDraw.Draw(img, 'RGBA')

box = [W // 2 - 700, 150, W // 2 + 700, 970]
card(d, box, fill=(16, 14, 10, 252), outline=(107, 87, 38, 255), width=2, r=28)
ornate_border(d, box, t=1.3)

lw = 300
lh = int(lw * lock.size[1] / lock.size[0])
img.alpha_composite(lock.resize((lw, lh), Image.LANCZOS), (W // 2 - lw // 2, 185))
d = ImageDraw.Draw(img, 'RGBA')
ar(d, (W / 2, 385), 'يتوفر تحديث جديد', 48, GOLD)
ar(d, (W / 2, 445), 'إصدار 1.6 - إصدارك الحالي 1.5 - 2026-12-27', 30, IVORY, SANSAR)
ar(d, (W / 2 + 620, 505), 'جميع الإضافات والمميزات في هذا التحديث', 30, GOLD, anchor='rm')
items = [
    'خانة «التحديثات» في الإعدادات مع التحقق التلقائي واليدوي',
    'نافذة منبثقة مزخرفة تعرض جميع إضافات التحديث الجديد',
    'تنزيل التحديث من داخل التطبيق مع نسبة مئوية وإلغاء',
    'التحقق من سلامة الملف قبل التثبيت',
    'التثبيت من داخل التطبيق مباشرة عبر مثبّت أندرويد',
    'خيارا «لاحقًا» و«تخطي هذا الإصدار»',
]
y = 552
for it in items:
    ar(d, (W / 2 + 620, y), '- ' + it, 27, IVORY, SANSAR, anchor='rm')
    y += 46
# progress bar at 62%
bar = [W // 2 - 620, y + 6, W // 2 + 620, y + 26]
d.rounded_rectangle(bar, radius=10, fill=(40, 34, 22, 255), outline=(107, 87, 38, 255), width=1)
fill_w = int((bar[2] - bar[0]) * 0.62)
d.rounded_rectangle([bar[2] - fill_w, bar[1], bar[2], bar[3]], radius=10, fill=(232, 201, 122, 255))
ar(d, (W / 2, y + 58), 'جارٍ تنزيل التحديث... 62%', 28, GOLD, SANSAR)
# RTL buttons: تحديث الآن right + focused, لاحقًا, تخطي هذا الإصدار
by = 872
plaque(d, [W // 2 + 250, by, W // 2 + 640, by + 66], 'تحديث الآن', 32, focused=True)
plaque(d, [W // 2 - 60, by, W // 2 + 220, by + 66], 'لاحقًا', 32, focused=False)
plaque(d, [W // 2 - 640, by, W // 2 - 90, by + 66], 'تخطي هذا الإصدار', 30, focused=False)
ar(d, (44, 1042), 'معاينة تصميم، ليست لقطة جهاز', 20, MUT, SANSAR, anchor='rm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-update-preview.png'))
print('v1.6 preview done')
