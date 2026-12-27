#!/usr/bin/env python3
"""v1.3 design previews (NOT device screenshots): ornamental animated popup
border, single-ayah tracking box, dua scheduling + opacity + Ramadan settings, Ramadan countdown, animation GIF."""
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

def bg(t=0.0):
    small = Image.new('RGB', (128, 128)); px = small.load()
    for y in range(128):
        for x in range(128):
            f = (x + y) / 254
            px[x, y] = tuple(int(a + (b - a) * f) for a, b in zip((22, 19, 13), (0, 0, 0)))
    img = small.resize((W, H), Image.BICUBIC).convert('RGBA')
    d = ImageDraw.Draw(img, 'RGBA'); sp = 230
    for i in range(-6, 16):
        d.line([i * sp, 0, i * sp + H, H], fill=(217, 180, 91, 14), width=1)
        d.line([i * sp + H, 0, i * sp, H], fill=(217, 180, 91, 14), width=1)
    for row in range(-1, 7):
        for col in range(-1, 10):
            cx = col * sp + (sp // 2 if row % 2 else 0) + math.sin(t * 0.22) * 18
            cy = row * sp + math.cos(t * 0.18) * 14
            r = sp * 0.34; phase = col * 1.7 + row * 2.3
            alpha = int(34 + 20 * (0.5 + 0.5 * math.sin(t * 1.35 + phase)))
            rr = t * 6 * (1 if (col + row) % 2 == 0 else -1) + phase * 8
            for sq in range(2):
                pts = [(cx + r * math.cos(math.radians(rr + sq * 45 + i * 90)),
                        cy + r * math.sin(math.radians(rr + sq * 45 + i * 90))) for i in range(4)]
                d.polygon(pts, outline=(217, 180, 91, alpha), width=2)
            d.ellipse([cx - r * .42, cy - r * .42, cx + r * .42, cy + r * .42],
                      outline=(217, 180, 91, alpha - 6), width=2)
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
    if text: ar(d, ((x0 + x1) / 2, (y0 + y1) / 2), text, size, (23, 17, 6) if focused else IVORY)

def star(d, cx, cy, r, rot, alpha, width=2):
    for sq in range(2):
        pts = [(cx + r * math.cos(math.radians(rot + sq * 45 + i * 90)),
                cy + r * math.sin(math.radians(rot + sq * 45 + i * 90))) for i in range(4)]
        d.polygon(pts, outline=(217, 180, 91, alpha), width=width)
    d.ellipse([cx - r * .4, cy - r * .4, cx + r * .4, cy + r * .4],
              outline=(217, 180, 91, alpha), width=width)

def ornate_border(d, box, t=0.0):
    x0, y0, x1, y1 = box
    d.rounded_rectangle(box, radius=26, outline=(217, 180, 91, 240), width=4)
    d.rounded_rectangle([x0 + 10, y0 + 10, x1 - 10, y1 - 10], radius=20,
                        outline=(217, 180, 91, 120), width=2)
    # travelling shimmer
    sweep = ((t * 0.16) % 1.35) - 0.18
    for edge, y in enumerate([y0, y1]):
        cx = (sweep if edge == 0 else 1.17 - sweep - 0.18) * W
        seg = W * 0.20
        for i in range(24):
            f = i / 23
            a = int(220 * math.sin(math.pi * f))
            if a > 4:
                d.line([max(x0, cx - seg / 2 + seg * f), y,
                        min(x1, cx - seg / 2 + seg * (f + 1 / 23)), y],
                       fill=(255, 214, 64, a), width=6)
    count = 30
    for edge, y in enumerate([y0, y1]):
        for i in range(count + 1):
            x = x0 + (x1 - x0) * i / count
            alpha = int(140 + 105 * (0.5 + 0.5 * math.sin(t * 2.4 - x / 130 + i * 0.85 + edge * 2.1)))
            if i % 2 == 0:
                star(d, x, y, 15, t * 28 + i * 18 + edge * 45, alpha)
            else:
                r = 12
                d.polygon([(x, y - r), (x + r, y), (x, y + r), (x - r, y)],
                          outline=(217, 180, 91, alpha), width=2)
                d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=(255, 196, 0, alpha))
            if i < count:
                mx = x + (x1 - x0) / count / 2; ar_r = 19
                d.arc([mx - ar_r, y - ar_r, mx + ar_r, y + ar_r],
                      0 if edge == 0 else 180, 180 if edge == 0 else 360,
                      fill=(217, 180, 91, 95), width=2)
    for i, (cx, cy) in enumerate([(x0, y0), (x1, y0), (x0, y1), (x1, y1)]):
        pulse = 27 + 4 * math.sin(t * 2.2 + i * 1.57)
        star(d, cx, cy, pulse, t * 34 + i * 45, 225, 3)
        d.ellipse([cx - pulse * 1.45, cy - pulse * 1.45, cx + pulse * 1.45, cy + pulse * 1.45],
                  outline=(217, 180, 91, 135), width=2)
        d.ellipse([cx - 4, cy - 4, cx + 4, cy + 4], fill=YEL + (235,))

def header(img, d, focused=0):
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
        plaque(d, [x + 4, 122, x + w - 4, 176], it, 24, focused=(i == focused))
    return d

def strip(img, title, body, t=0.0, open_label='فتح الأذكار'):
    d = ImageDraw.Draw(img, 'RGBA')
    card(d, [36, 26, W - 36, 158], fill=(16, 14, 10, 250), outline=(60, 48, 20, 255), width=2, r=26)
    img.alpha_composite(mark.resize((96, 96), Image.LANCZOS), (W - 146, 44))
    d = ImageDraw.Draw(img, 'RGBA')
    ar(d, (W - 166, 64), title, 33, GOLD, anchor='rm')
    ar(d, (W - 166, 116), body, 27, IVORY, SANSAR, anchor='rm')
    plaque(d, [560, 56, 830, 128], open_label, 26, focused=True)
    plaque(d, [300, 56, 545, 128], 'بعد 10 دقائق', 26)
    plaque(d, [70, 56, 285, 128], 'إغلاق', 26)
    ornate_border(d, [36, 26, W - 36, 158], t)
    return d

# 1) popup border preview
img = bg(t=1.2); d = strip(img, 'أذكار الصباح',
    'حان وقت أذكار الصباح - افتح قسم الأذكار والأدعية للقراءة والاستماع', t=1.2)
ar(d, (W / 2, 540), 'حدود زخرفة إسلامية متحركة، يختفي الشريط بعد 20 ثانية', 36, GOLD, SANSAR)
ar(d, (W / 2, 610), 'المشاهدة مستمرة أسفل الشريط العلوي الصغير', 30, MUT, SANSAR)
ar(d, (44, 1042), 'معاينة تصميم، ليست لقطة جهاز', 20, MUT, SANSAR, anchor='lm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-popup-preview.png'))

# 2) single-ayah tracking player
img = bg(t=0.6); d = header(img, ImageDraw.Draw(img, 'RGBA'), focused=2)
card(d, [44, 196, W - 44, 372], fill=(26, 22, 14, 245), outline=(217, 180, 91, 255), width=3, r=26)
lw = 260; lh = int(lw * lock.size[1] / lock.size[0])
img.alpha_composite(lock.resize((lw, lh), Image.LANCZOS), (W - 80 - lw, 210)); d = ImageDraw.Draw(img, 'RGBA')
ar(d, (W - 110 - lw, 258), 'سورة الإخلاص', 42, GOLD, SANSAR, anchor='rm')
ar(d, (W - 110 - lw, 318), 'محمود خليل الحصري - حفص عن عاصم - مرتل', 26, IVORY, SANSAR, anchor='rm')
for i, (label, foc) in enumerate([('السورة السابقة', False), ('إيقاف مؤقت', True), ('السورة التالية', False)]):
    x1 = W - 44 - i * 400
    plaque(d, [x1 - 380, 392, x1, 460], label, 27, focused=foc)
d.rounded_rectangle([700, 492, W - 44, 508], radius=8, fill=(60, 50, 26, 255))
d.rounded_rectangle([700, 492, 1180, 508], radius=8, fill=YEL + (255,))
ar(d, (640, 500), '0:11 / 0:31', 24, MUT, SANSAR)
ar(d, (W - 44, 548), 'الآية الحالية فقط، الكلمة المضيئة بالذهبي هي ما يُقرأ الآن', 25, MUT, SANSAR, anchor='rm')
card(d, [44, 580, W - 44, 980], r=22)
ar(d, (W - 80, 632), 'سورة الإخلاص، الآية 1', 30, GOLD, anchor='rm')
words = ['قُلْ', 'هُوَ', 'ٱللَّهُ', 'أَحَدٌ']
x = W - 160; y = 790
for wi, word in enumerate(words):
    f = ImageFont.truetype(SANSAR, 92)
    tw = d.textlength(word, font=f, direction='rtl', language='ar')
    if wi == 2:
        d.rounded_rectangle([x - tw - 20, y - 72, x + 20, y + 72], radius=20, fill=YEL + (255,))
        ar(d, (x - tw / 2, y), word, 92, (23, 17, 6), SANSAR)
    else:
        ar(d, (x - tw / 2, y), word, 92, IVORY, SANSAR)
    x -= tw + 52
ar(d, (x - 44, y), '﴿1﴾', 54, GOLD, SANSAR)
ar(d, (W / 2, 922), 'عند الانتقال لآية أخرى تُستبدل الآية في المربع', 26, MUT, SANSAR)
ar(d, (44, 1042), 'معاينة تصميم، ليست لقطة جهاز', 20, MUT, SANSAR, anchor='lm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-tracking-preview.png'))

# 3) settings scheduling preview
img = bg(t=0.9); d = header(img, ImageDraw.Draw(img, 'RGBA'), focused=7)
ar(d, (W - 44, 222), 'الإعدادات، النوافذ المنبثقة والأدعية والأذكار', 36, GOLD, anchor='rm')
rows = [
    ('نافذة الدعاء والذكر، مفعّلة', False),
    ('وقت الدعاء والذكر، الساعة 7 مساءً', False),
    ('طريقة ظهور الأدعية والأذكار، كل فترة زمنية، تكرار', True),
    ('تكرار الأدعية والأذكار، كل 30 دقيقة', False),
    ('مدة ظهور النافذة المنبثقة، 20 ثانية، افتراضي', False),
    ('نافذة أذكار الصباح، مفعّلة، 6 و45 دقيقة صباحًا', False),
    ('نافذة أذكار المساء، مفعّلة، 5 و45 دقيقة مساءً', False),
    ('شفافية النافذة المنبثقة، 92 بالمئة', False),
    ('نوافذ العد التنازلي لرمضان، مفعّلة', False),
]
y = 262
for label, foc in rows:
    plaque(d, [180, y, W - 180, y + 64], label, 27, focused=foc)
    y += 78
ar(d, (W / 2, y + 34), 'الخيارات، ساعة محددة، أو كل 10 أو 15 أو 30 دقيقة أو كل ساعة، وتختفي النافذة بعد 20 ثانية', 27, MUT, SANSAR)
ar(d, (44, 1042), 'معاينة تصميم، ليست لقطة جهاز', 20, MUT, SANSAR, anchor='lm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-settings-preview.png'))


# 3b) Ramadan countdown preview
img = bg(t=0.7); d = header(img, ImageDraw.Draw(img, 'RGBA'), focused=0)
ar(d, (W - 44, 222), 'العد التنازلي لرمضان', 38, GOLD, anchor='rm')
card(d, [180, 262, W - 180, 640], r=26)
ar(d, (W / 2, 330), 'المتبقي على رمضان', 32, GOLD)
ar(d, (W / 2, 430), '43 يوما و12 ساعة و30 دقيقة و10 ثواني', 52, IVORY, SANSAR)
ar(d, (W / 2, 515), 'الموعد المتوقع، الاثنين 8 فبراير 2027 م، 1 رمضان 1448 هجري', 30, GOLD, SANSAR)
ar(d, (W / 2, 575), 'قد يختلف بيوم حسب رؤية الهلال، ويمكن تعديله من الإعدادات', 25, MUT, SANSAR)
card(d, [180, 675, W - 180, 875], r=22)
ar(d, (W / 2, 725), 'دعاء وتشجيع اليوم', 30, GOLD)
ar(d, (W / 2, 800), 'اللهم بلّغنا رمضان وبارك لنا فيه، وأعنّا على صيامه وقيامه', 34, IVORY, SANSAR)
ar(d, (W / 2, 950), 'نوافذ، أسبوعيا مساء الجمعة، ويوميا قبل رمضان بثلاثين يوما، وتختفي بعد 20 ثانية', 26, MUT, SANSAR)
ar(d, (44, 1042), 'معاينة تصميم، ليست لقطة جهاز', 20, MUT, SANSAR, anchor='lm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-ramadan-preview.png'))

# 4) animated GIF: ornamental border shimmer + corner medallions
frames = []
for i in range(18):
    t = i * 0.16
    img = bg(t=t)
    strip(img, 'حان وقت صلاة العصر',
          'صلاة العصر - 3:18 م - الرياض  -  رَبِّ اجْعَلْنِي مُقِيمَ الصَّلَاةِ وَمِن ذُرِّيَّتِي',
          t=t, open_label='فتح الأذكار')
    frames.append(img.convert('RGB').resize((800, 450), Image.LANCZOS).quantize(colors=128))
frames[0].save(os.path.join(OUT, 'XconnNoorQuranTV-animation-preview.gif'),
               save_all=True, append_images=frames[1:], duration=120, loop=0)
print('v1.3 previews done')
