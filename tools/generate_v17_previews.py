#!/usr/bin/env python3
"""v1.7 design preview (NOT a device screenshot): device-lock block screen."""
import os
from PIL import Image, ImageDraw, ImageFont
ROOT = os.path.join(os.path.dirname(__file__), '..')
src = open(os.path.join(ROOT, 'tools', 'generate_v13_previews.py')).read()
exec(src.split('# 1) popup border preview')[0])  # bg/header/card/plaque/ar helpers

img = bg(t=0.9)
d = ImageDraw.Draw(img, 'RGBA')
box = [W // 2 - 640, 130, W // 2 + 640, 950]
card(d, box, fill=(16, 14, 10, 252), outline=(232, 201, 122, 255), width=3, r=28)
ornate_border(d, box, t=1.3)

lw = 320
lh = int(lw * lock.size[1] / lock.size[0])
img.alpha_composite(lock.resize((lw, lh), Image.LANCZOS), (W // 2 - lw // 2, 175))
d = ImageDraw.Draw(img, 'RGBA')
LAT = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
def mixed(y, arabic, latin, size, fill, font=SANSAR):
    fa = ImageFont.truetype(font, size); fl = ImageFont.truetype(LAT, size)
    wa = d.textlength(arabic, font=fa); wl = d.textlength(latin, font=fl)
    x = W / 2 + (wa + wl + 14) / 2
    d.text((x, y), arabic, font=fa, fill=fill + (255,), anchor='rm', direction='rtl', language='ar')
    d.text((x - wa - 14, y), latin, font=fl, fill=fill + (255,), anchor='rm')
mixed(405, 'هذا التطبيق خاص برسيفر', 'xconn xcyber', 46, GOLD, KUFIB)
mixed(480, 'هذا الجهاز غير مدعوم. التطبيق مخصص حصريًا لرسيفر', 'xconn xcyber', 29, IVORY)
ar(d, (W / 2, 525), 'ولا يعمل على أجهزة أخرى.', 29, IVORY, SANSAR)
lines = ['الشركة المصنّعة: -', 'الموديل: -', 'الجهاز: -', 'المنتج: -', 'الحالة: غير مدعوم']
y = 600
for ln in lines:
    ar(d, (W / 2, y), ln, 27, MUT, SANSAR)
    y += 42
plaque(d, [W // 2 - 150, 828, W // 2 + 150, 898], 'خروج', 34, focused=True)
ar(d, (44, 1042), 'معاينة تصميم، ليست لقطة جهاز', 20, MUT, SANSAR, anchor='rm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-lock-preview.png'))
print('v1.7 preview done')
