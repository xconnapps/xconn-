#!/usr/bin/env python3
"""v1.2 design previews (NOT device screenshots): compact UI, top-strip popup,
word-tracking player, animated ornament GIF."""
from PIL import Image, ImageDraw, ImageFont
import math, os
ROOT = os.path.join(os.path.dirname(__file__), '..')
OUT = os.path.expanduser('~/workspace/your_files')
lock = Image.open(os.path.join(ROOT, 'brand', 'xconn_noor_lockup_transparent.png'))
mark = Image.open(os.path.join(ROOT, 'app/src/main/res/drawable-xhdpi/logo_mark.png'))
KUFIB = '/usr/share/fonts/truetype/noto/NotoKufiArabic-Bold.ttf'
SANSAR = '/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf'
W, H = 1920, 1080
GOLD = (243, 210, 122); IVORY = (245, 239, 224); MUT = (201, 194, 180); YEL = (255, 196, 0)

def bg(rot=0.0, t=0.0):
    small = Image.new('RGB', (128, 128)); px = small.load()
    for y in range(128):
        for x in range(128):
            f = (x + y) / 254
            px[x, y] = tuple(int(a + (b - a) * f) for a, b in zip((22, 19, 13), (0, 0, 0)))
    img = small.resize((W, H), Image.BICUBIC).convert('RGBA')
    d = ImageDraw.Draw(img, 'RGBA')
    sp = 230
    # diagonal lattice
    for i in range(-6, 16):
        d.line([i * sp, 0, i * sp + H, H], fill=(217, 180, 91, 14), width=1)
        d.line([i * sp + H, 0, i * sp, H], fill=(217, 180, 91, 14), width=1)
    for row in range(-1, 7):
        for col in range(-1, 10):
            cx = col * sp + (sp // 2 if row % 2 else 0) + math.sin(t * 0.22) * 18
            cy = row * sp + math.cos(t * 0.18) * 14
            r = sp * 0.34
            phase = col * 1.7 + row * 2.3
            alpha = int(34 + 20 * (0.5 + 0.5 * math.sin(t * 1.35 + phase)))
            rr = rot * (1 if (col + row) % 2 == 0 else -1) + phase * 8
            for sq in range(2):
                pts = [(cx + r * math.cos(math.radians(rr + sq * 45 + i * 90)),
                        cy + r * math.sin(math.radians(rr + sq * 45 + i * 90))) for i in range(4)]
                d.polygon(pts, outline=(217, 180, 91, alpha), width=2)
            d.ellipse([cx - r * .42, cy - r * .42, cx + r * .42, cy + r * .42],
                      outline=(217, 180, 91, alpha - 6), width=2)
            # diamond + arcs at midpoint
            mx, my, dr = cx + sp / 2, cy + sp / 2, 14
            d.polygon([(mx, my - dr), (mx + dr, my), (mx, my + dr), (mx - dr, my)],
                      outline=(217, 180, 91, 40), width=2)
            if (col + row) % 2 == 0:
                a0 = (t * 40 + phase * 30) % 360
                d.arc([mx - 70, my - 70, mx + 70, my + 70], a0, a0 + 110, fill=(217, 180, 91, 36), width=2)
                d.arc([mx - 70, my - 70, mx + 70, my + 70], a0 + 180, a0 + 290, fill=(217, 180, 91, 36), width=2)
    return img

def ar(d, xy, text, size, fill=IVORY, font=KUFIB, anchor='mm'):
    d.text(xy, text, font=ImageFont.truetype(font, size), fill=fill + (255,),
           anchor=anchor, direction='rtl', language='ar')

def card(d, box, fill=(20, 18, 13, 238), outline=(107, 87, 38, 255), width=2, r=20):
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)

def plaque(d, box, text, size=27, focused=False):
    x0, y0, x1, y1 = box; h = y1 - y0; pt = min(34, h * 0.42)
    pts = [(x0 + pt, y0), (x1 - pt, y0), (x1, (y0 + y1) / 2), (x1 - pt, y1), (x0 + pt, y1), (x0, (y0 + y1) / 2)]
    d.polygon(pts, fill=(255, 213, 74, 255) if focused else (24, 21, 15, 245),
              outline=(255, 232, 154, 255) if focused else (138, 109, 43, 255), width=3 if focused else 2)
    m = 9; pt2 = min(28, (h - 2 * m) * 0.42)
    pts2 = [(x0 + m + pt2, y0 + m), (x1 - m - pt2, y0 + m), (x1 - m, (y0 + y1) / 2),
            (x1 - m - pt2, y1 - m), (x0 + m + pt2, y1 - m), (x0 + m, (y0 + y1) / 2)]
    d.polygon(pts2, outline=(122, 90, 8, 200) if focused else (87, 71, 31, 230), width=1)
    ar(d, ((x0 + x1) / 2, (y0 + y1) / 2), text, size, (23, 17, 6) if focused else IVORY)

def header(img, d):
    lw = 250; lh = int(lw * lock.size[1] / lock.size[0])
    img.alpha_composite(lock.resize((lw, lh), Image.LANCZOS), (W - 44 - lw, 8))
    d = ImageDraw.Draw(img, 'RGBA')
    ar(d, (W - 90 - lw, 62), 'قراءة، استماع، بحث، أذكار، مواقيت الصلاة', 23, MUT, anchor='rm')
    card(d, [44, 22, 640, 104], r=18)
    ar(d, (342, 63), 'الرياض  -  العصر بعد ساعتين و15 دقيقة', 25, IVORY, SANSAR)
    items = ['الرئيسية', 'السور', 'القرّاء', 'البحث', 'الأذكار والأدعية', 'مواقيت الصلاة', 'المصادر', 'الإعدادات']
    x = W - 44; w = (W - 88) // 8
    for i, it in enumerate(items):
        x -= w
        plaque(d, [x + 4, 122, x + w - 4, 176], it, 24, focused=(i == 0))
    return d

# ---- 1) compact home ----
img = bg(rot=8); d = ImageDraw.Draw(img, 'RGBA'); d = header(img, d)
card(d, [44, 196, W - 44, 392], fill=(26, 22, 14, 245), outline=(217, 180, 91, 255), width=3, r=26)
lw = 300; lh = int(lw * lock.size[1] / lock.size[0])
img.alpha_composite(lock.resize((lw, lh), Image.LANCZOS), (W - 80 - lw, 214)); d = ImageDraw.Draw(img, 'RGBA')
ar(d, (W - 110 - lw, 268), 'الصلاة القادمة: العصر  3:18 م', 44, GOLD, SANSAR, anchor='rm')
ar(d, (W - 110 - lw, 332), 'بعد ساعتين و15 دقيقة  -  الرياض - أم القرى', 27, IVORY, SANSAR, anchor='rm')
names = [('الفجر', '5:12 ص'), ('الشروق', '6:31 ص'), ('الظهر', '12:04 م'), ('العصر', '3:18 م'), ('المغرب', '5:42 م'), ('العشاء', '7:12 م')]
x = W - 44; w = (W - 88) // 6
for i, (n, t) in enumerate(names):
    x -= w; foc = i == 3
    plaque(d, [x + 5, 412, x + w - 5, 522], '', focused=foc)
    ar(d, (x + w / 2, 450), n, 30, (23, 17, 6) if foc else GOLD)
    ar(d, (x + w / 2, 492), t, 27, (23, 17, 6) if foc else IVORY, SANSAR)
card(d, [44, 542, W - 44, 700], r=22)
ar(d, (W - 80, 582), 'آية اليوم', 28, GOLD, anchor='rm')
ar(d, (W - 80, 638), 'إِنَّ مَعَ الْعُسْرِ يُسْرًا', 40, IVORY, SANSAR, anchor='rm')
ar(d, (80, 638), 'سورة الشرح - الآية 6', 23, MUT, SANSAR, anchor='lm')
ar(d, (W - 44, 742), 'تصفح سريع', 30, GOLD, anchor='rm')
quick = ['سور القرآن', 'القرّاء والتلاوات', 'بحث موحّد', 'الأذكار والأدعية', 'مواقيت الصلاة']
x = W - 44; w = (W - 88) // 5
for it in quick:
    x -= w; plaque(d, [x + 5, 772, x + w - 5, 846], it, 26)
ar(d, (W - 44, 892), 'آخر ما استمعت إليه', 30, GOLD, anchor='rm')
plaque(d, [44, 922, W - 44, 990], 'سورة الكهف  -  مشاري راشد العفاسي', 26)
ar(d, (44, 1042), 'معاينة تصميم v1.2 - ليست لقطة جهاز', 20, MUT, SANSAR, anchor='lm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-ui-preview.png'))

# ---- 2) top strip popup ----
def strip(img, title, body, open_label='فتح الأذكار'):
    d = ImageDraw.Draw(img, 'RGBA')
    card(d, [36, 26, W - 36, 150], fill=(16, 14, 10, 248), outline=(217, 180, 91, 255), width=3, r=22)
    img.alpha_composite(mark.resize((92, 92), Image.LANCZOS), (W - 140, 42))
    d = ImageDraw.Draw(img, 'RGBA')
    ar(d, (W - 160, 62), title, 32, GOLD, anchor='rm')
    ar(d, (W - 160, 112), body, 27, IVORY, SANSAR, anchor='rm')
    plaque(d, [560, 52, 830, 124], open_label, 26, focused=True)
    plaque(d, [300, 52, 545, 124], 'بعد 10 دقائق', 26)
    plaque(d, [70, 52, 285, 124], 'إغلاق', 26)
    return d

img = bg(rot=14); d = strip(img, 'أذكار الصباح', 'حان وقت أذكار الصباح - افتح قسم الأذكار والأدعية للقراءة والاستماع')
ar(d, (W / 2, 560), 'المشاهدة مستمرة أسفل الشريط العلوي الصغير', 34, MUT, SANSAR)
ar(d, (44, 1042), 'معاينة تصميم v1.2 - ليست لقطة جهاز', 20, MUT, SANSAR, anchor='lm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-popup-preview.png'))

# ---- 3) word tracking player ----
img = bg(rot=5); d = ImageDraw.Draw(img, 'RGBA'); d = header(img, d)
card(d, [44, 196, W - 44, 372], fill=(26, 22, 14, 245), outline=(217, 180, 91, 255), width=3, r=26)
lw = 260; lh = int(lw * lock.size[1] / lock.size[0])
img.alpha_composite(lock.resize((lw, lh), Image.LANCZOS), (W - 80 - lw, 210)); d = ImageDraw.Draw(img, 'RGBA')
ar(d, (W - 110 - lw, 258), 'سورة الإخلاص', 42, GOLD, SANSAR, anchor='rm')
ar(d, (W - 110 - lw, 318), 'محمود خليل الحصري - حفص عن عاصم - مرتل', 26, IVORY, SANSAR, anchor='rm')
for i, (label, foc) in enumerate([('السورة السابقة', False), ('إيقاف مؤقت', True), ('السورة التالية', False)]):
    x1 = W - 44 - i * 400
    plaque(d, [x1 - 380, 392, x1, 460], label, 27, focused=foc)
# seek bar
d.rounded_rectangle([700, 492, W - 44, 508], radius=8, fill=(60, 50, 26, 255))
d.rounded_rectangle([700, 492, 1180, 508], radius=8, fill=YEL + (255,))
ar(d, (640, 500), '0:11 / 0:31', 24, MUT, SANSAR, anchor='mm')
ar(d, (W - 44, 548), 'تتبّع كلمة بكلمة: الكلمة المضيئة هي ما يُقرأ الآن', 25, MUT, SANSAR, anchor='rm')
card(d, [44, 580, W - 44, 980], r=22)
# ayahs RTL, highlight word الله in ayah 1 (position 3)
ayahs = [['قُلْ', 'هُوَ', 'ٱللَّهُ', 'أَحَدٌ'], ['ٱللَّهُ', 'ٱلصَّمَدُ'],
         ['لَمْ', 'يَلِدْ', 'وَلَمْ', 'يُولَدْ'], ['وَلَمْ', 'يَكُن', 'لَّهُۥ', 'كُفُوًا', 'أَحَدٌۢ']]
y = 648
for ai, words in enumerate(ayahs):
    if ai == 0:
        d.rounded_rectangle([420, y - 52, W - 80, y + 52], radius=18, fill=(46, 35, 12, 255))
    x = W - 110
    for wi, word in enumerate(words):
        f = ImageFont.truetype(SANSAR, 54)
        tw = d.textlength(word, font=f, direction='rtl', language='ar')
        if ai == 0 and wi == 2:
            d.rounded_rectangle([x - tw - 14, y - 44, x + 14, y + 44], radius=14, fill=YEL + (255,))
            ar(d, (x - tw / 2, y), word, 54, (23, 17, 6), SANSAR)
        else:
            ar(d, (x - tw / 2, y), word, 54, IVORY, SANSAR)
        x -= tw + 34
    ar(d, (x - 30, y), '﴿%d﴾' % (ai + 1), 36, GOLD, SANSAR)
    y += 96
ar(d, (44, 1042), 'معاينة تصميم v1.2 - ليست لقطة جهاز', 20, MUT, SANSAR, anchor='lm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-tracking-preview.png'))

# ---- 4) animated GIF: ornaments + top strip ----
frames = []
for i in range(16):
    t = i * 0.16
    img = bg(rot=t * 6, t=t)
    strip(img, 'حان وقت صلاة العصر', 'صلاة العصر - 3:18 م - الرياض  -  رَبِّ اجْعَلْنِي مُقِيمَ الصَّلَاةِ وَمِن ذُرِّيَّتِي', 'فتح الأذكار')
    frames.append(img.convert('RGB').resize((800, 450), Image.LANCZOS).quantize(colors=128))
frames[0].save(os.path.join(OUT, 'XconnNoorQuranTV-animation-preview.gif'),
               save_all=True, append_images=frames[1:], duration=130, loop=0)
print('previews done')
