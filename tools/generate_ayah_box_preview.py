#!/usr/bin/env python3
"""Design preview of the one fixed player page (v1.10.40).

Ali: restore the OLD design as in his photo before the
v1.10.36/37 shape changes (corner mandala circles, zigzag
bands, surah/ayah name and writing in their old places),
keeping only his explicit requests: tajweed colours on the
LETTERS only (not whole words), the tiny colour+name legend
inside the bottom of the tracking rectangle, lit player
buttons. NOT a device screenshot.

Letter ranges come from the bundled ayah 2:38 markup mapped
onto the King Fahd Complex text and trimmed to the one
letter of each rule, exactly as Tajweed.letterSpan does.
"""
from PIL import Image, ImageDraw, ImageFont
import math
import os
import re
import unicodedata

ROOT = os.path.join(os.path.dirname(__file__), '..')
OUT = os.path.expanduser(
    '~/workspace/your_files/XconnNoorQuranTV-ayah-box-preview.png')
SANS = '/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf'
SANSB = '/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf'
QURAN = os.path.join(ROOT, 'app/src/main/assets/fonts/KFGQPC-Hafs-v30.ttf')

W, H = 1920, 1080
GOLD = (232, 201, 122)
IVORY = (245, 239, 224)
MUT = (201, 194, 180)
YELLOW = (255, 214, 0)
ORN = (201, 162, 75)

COLORS = {
    'ham_wasl': (207, 216, 220), 'slnt': (207, 216, 220),
    'laam_shamsiyah': (144, 164, 174),
    'madda_normal': (144, 202, 249), 'madda_arid': (66, 165, 245),
    'madda_permissible': (121, 134, 203),
    'madda_obligatory': (149, 117, 205),
    'madda_necessary': (240, 98, 146),
    'ghunnah': (255, 138, 101),
    'idgham_ghunnah': (129, 199, 132),
    'idgham_wo_ghunnah': (129, 199, 132),
    'idgham_mutajanisayn': (129, 199, 132),
    'idgham_mutaqaribayn': (129, 199, 132),
    'idgham_shafawi': (77, 182, 172),
    'ikhafa': (186, 104, 200), 'ikhafa_shafawi': (206, 147, 216),
    'iqlab': (38, 198, 218), 'qalaqah': (255, 82, 82),
}

# --- letter ranges for 2:38, same logic as Tajweed.java ---
def is_mark(c):
    return (unicodedata.category(c) in ('Mn', 'Mc')
            or '\u064b' <= c <= '\u065f'
            or '\u06d6' <= c <= '\u06ed'
            or '\u08d3' <= c <= '\u08ff')

def is_letter(c):
    if c in '\u0670\u06e5\u06e6':
        return True
    if '\u0621' <= c <= '\u064a' and c != '\u0640':
        return True
    return '\u066e' <= c <= '\u06d3' and not is_mark(c)

def letter_span(text, start, end, cls):
    noon = cls.startswith('idgham') or cls.startswith('ikhafa') \
        or cls == 'iqlab'
    i = start
    while i < end and (text[i] in ' \u200c\u0640'
                       or '\u06d6' <= text[i] <= '\u06dc'
                       or text[i] in '\u06de\u06e9'):
        i += 1
    if i >= end:
        return start, end
    first = text[i]
    if is_mark(first) and not is_letter(first):
        if noon and ('\u064b' <= first <= '\u064d' or first == '\u0651'):
            j = i + 1
            while j < end and is_mark(text[j]):
                j += 1
            return i, j
        while i < end and is_mark(text[i]) and not is_letter(text[i]):
            i += 1
        if i >= end:
            return start, end
    if not is_letter(text[i]):
        j = i
        while j < end and text[j] != ' ':
            j += 1
        return i, max(i + 1, j)
    j = i + 1
    while j < end and is_mark(text[j]):
        j += 1
    return i, j

def equivalent(a, b):
    if a == b:
        return True
    groups = ['\u0670\u0672', '\u06df\u0652\u06e1', '\u0649\u066e',
              '\u064b\u064c\u064d\u064e\u064f\u0650\u08f0\u08f1\u08f2',
              '\u0623\u0625\u0671\u0627\u0640\u0654']
    return any(a in g and b in g for g in groups)

def map_markup(plain, mp):
    n, m = len(mp), len(plain)
    mp_map = [-1] * n
    def run(i, j):
        c = 0
        while c < 3 and i + c < n and j + c < m \
                and equivalent(mp[i + c], plain[j + c]):
            c += 1
        return c
    i = j = 0
    while i < n and j < m:
        if mp[i] == '\u200c':
            i += 1
            continue
        if equivalent(mp[i], plain[j]):
            mp_map[i] = j
            i += 1
            j += 1
            continue
        skip_m = skip_p = 0
        for skip in range(1, 5):
            if skip_m or skip_p:
                break
            if run(i + skip, j) >= 2:
                skip_m = skip
            elif run(i, j + skip) >= 2:
                skip_p = skip
        if skip_m:
            i += skip_m
        elif skip_p:
            j += skip_p
        else:
            mp_map[i] = j
            i += 1
            j += 1
    return mp_map

row = open(os.path.join(ROOT, 'app/src/main/assets/quran/002.tsv'),
           encoding='utf-8').readlines()[37].rstrip('\n').split('\t')
plain, markup = row[1], re.sub(r'\s*<span class=end>.*?</span>', '', row[2])
segments = []  # (text, cls)
pos = 0
for m in re.finditer(r'<tajweed class=([a-z_]+)>(.*?)</tajweed>', markup):
    if m.start() > pos:
        segments.append((markup[pos:m.start()], ''))
    segments.append((re.sub(r'<[^>]+>', '', m.group(2)), m.group(1)))
    pos = m.end()
if pos < len(markup):
    segments.append((markup[pos:], ''))
mp_plain = ''.join(t for t, _ in segments)
mp_map = map_markup(plain, mp_plain)
ranges = []  # (start, end, colour) in plain text
pos = 0
for text, cls in segments:
    if cls and text:
        idx = [mp_map[k] for k in range(pos, pos + len(text))
               if mp_map[k] >= 0]
        if idx:
            s, e = letter_span(plain, min(idx), max(idx) + 1, cls)
            if cls == 'madda_normal' and e < len(plain):
                pass
            ranges.append((s, e, COLORS[cls]))
    pos += len(text)

img = Image.new('RGB', (W, H), (5, 5, 5))
d = ImageDraw.Draw(img, 'RGBA')

def ar(xy, text, size, fill=IVORY, font=SANSB, anchor='mm'):
    d.text(xy, text, font=ImageFont.truetype(font, size),
           fill=fill + (255,), anchor=anchor,
           direction='rtl', language='ar')

def width(text, size, font=SANSB):
    return d.textlength(text, font=ImageFont.truetype(font, size),
                        direction='rtl', language='ar')

ar((70, 34), 'معاينة تصميم - ليست لقطة جهاز - صفحة واحدة ثابتة لا نزول لأسفل', 24, MUT, SANS, anchor='lm')

# Top nav tabs (old design, fixed at the top of the one page)
tabs = ['الرئيسية', 'السور', 'القرّاء', 'البحث', 'الأذكار والأدعية',
        'مواقيت الصلاة', 'بث مباشر', 'المصادر', 'الإعدادات']
tw, gap, x = 192, 10, W - 70
for i, label in enumerate(tabs):
    x -= tw
    focused = i == 1
    d.rounded_rectangle([x, 52, x + tw, 108], radius=14,
                        fill=(245, 179, 1, 255) if focused else (42, 32, 16, 255),
                        outline=(255, 239, 168, 255) if focused else GOLD + (255,),
                        width=3 if focused else 2)
    ar((x + tw / 2, 80), label, 25, (0, 0, 0) if focused else IVORY)
    x -= gap

ar((W / 2, 140), 'أحمد عامر - حفص عن عاصم - مرتل - السبيل - مصحف كامل - سورة البقرة', 27, GOLD)
# light progress + time
d.rounded_rectangle([220, 168, W - 220, 176], radius=4, fill=(90, 72, 34, 255))
d.rounded_rectangle([W - 220 - 180, 168, W - 220, 176], radius=4, fill=YELLOW + (255,))
d.ellipse([W - 412, 160, W - 388, 184], fill=IVORY + (255,))
d.text((W / 2, 204), '129:07 / 12:03', font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 24), fill=MUT + (255,), anchor='mm')

# Player control row (v1.10.40, Ali): consistent rectangles —
# all the same colour, shape, width and height, starting
# exactly where the ayah rectangle starts and ending exactly
# where it ends. No dim button. Pause lit gold = selection.
BOX_X0, BOX_X1 = 170, W - 170
buttons = [('السورة السابقة', False), ('إيقاف مؤقت', True),
           ('السورة التالية', False), ('قراءة السورة', False),
           ('ملء الشاشة: معطّل', False),
           ('ألوان التجويد\nمفعّل', False), ('المفضلة', False)]
gap = 10
bw = (BOX_X1 - BOX_X0 - gap * (len(buttons) - 1)) / len(buttons)
x = BOX_X1
for label, focused in buttons:
    x -= bw
    d.rounded_rectangle([x, 226, x + bw, 292], radius=14,
                        fill=(245, 179, 1, 255) if focused else (42, 32, 16, 255),
                        outline=(255, 239, 168, 255) if focused else GOLD + (255,),
                        width=3 if focused else 2)
    if '\n' in label:
        a, b = label.split('\n')
        ar((x + bw / 2, 245), a, 24, GOLD)
        ar((x + bw / 2, 272), b, 22, YELLOW)
    else:
        ar((x + bw / 2, 259), label, 24, (0, 0, 0) if focused else IVORY)
    x -= gap

# OLD ayah box design: ornate panel, corner mandala circles,
# zigzag bands top and bottom (shape-2 frame).
box = [BOX_X0, 312, BOX_X1, 884]
d.rounded_rectangle(box, radius=28, fill=(20, 18, 14, 255),
                    outline=(107, 87, 38, 255), width=2)

def zigzag(y, x0, x1):
    pts = []
    step = 26
    xx = x0
    up = True
    while xx < x1:
        pts.append((xx, y - 7 if up else y + 7))
        xx += step
        up = not up
    pts.append((x1, y))
    d.line(pts, fill=ORN + (200,), width=2)

def mandala(cx, cy, r=44):
    for rr in (r, r * 0.72, r * 0.42):
        d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr],
                  outline=ORN + (220,), width=2)
    for k in range(12):
        a = math.radians(k * 30)
        d.line([cx + r * 0.42 * math.cos(a), cy + r * 0.42 * math.sin(a),
                cx + r * math.cos(a), cy + r * math.sin(a)],
               fill=ORN + (180,), width=2)
    d.ellipse([cx - 6, cy - 6, cx + 6, cy + 6], fill=ORN + (255,))

zigzag(box[1] + 34, box[0] + 70, box[2] - 70)
zigzag(box[3] - 34, box[0] + 70, box[2] - 70)
for cx, cy in [(box[0] + 58, box[1] + 58), (box[2] - 58, box[1] + 58),
               (box[0] + 58, box[3] - 58), (box[2] - 58, box[3] - 58)]:
    mandala(cx, cy)

# Surah/ayah name in its old place under the top band.
ar((W / 2, 368), 'سورة البقرة - الآية 38', 34, GOLD)

# Ayah writing, letter-only tajweed colours: each word is
# drawn whole (shaping intact) and the coloured letter's
# slice is composited over it by clipping.
words = plain.split(' ') + ['\ufd3f٣٨\ufd3e']
offsets = []
o = 0
for w in words:
    offsets.append(o)
    o += len(w) + 1
highlight = 7  # هُدًى
size = 62
space = width(' ', size, QURAN)
lines, line, lw = [], [], 0
for i, w in enumerate(words):
    ww = width(w, size, QURAN)
    if line and lw + space + ww > BOX_X1 - BOX_X0 - 220:
        lines.append(line)
        line, lw = [], 0
    line.append((i, w, ww))
    lw += (space if len(line) > 1 else 0) + ww
if line:
    lines.append(line)

def draw_word(x_right, y, i, w, ww):
    if i == highlight:
        d.rounded_rectangle([x_right - ww - 10, y - 46, x_right + 10, y + 52],
                            radius=12, fill=YELLOW + (255,))
        ar((x_right, y), w, size, (0, 0, 0), QURAN, anchor='rm')
        return
    ar((x_right, y), w, size, IVORY, QURAN, anchor='rm')
    base = offsets[i]
    for s, e, colour in ranges:
        ls, le = s - base, e - base
        if le <= 0 or ls >= len(w):
            continue
        ls, le = max(0, ls), min(len(w), le)
        # Visual slice of the letter inside the shaped word:
        # prefix widths measured with the same shaping.
        right_off = width(w[:ls], size, QURAN) if ls else 0
        left_off = width(w[:le], size, QURAN)
        layer = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        ld = ImageDraw.Draw(layer)
        ld.text((x_right, y), w,
                font=ImageFont.truetype(QURAN, size),
                fill=colour + (255,), anchor='rm',
                direction='rtl', language='ar')
        mask = Image.new('L', (W, H), 0)
        md = ImageDraw.Draw(mask)
        md.rectangle([x_right - left_off - 2, y - 58,
                      x_right - right_off + 2, y + 62], fill=255)
        img.paste(layer, (0, 0), Image.composite(
            layer.split()[3], Image.new('L', (W, H), 0), mask))

y = 512
for line in lines:
    total = sum(w for _, _, w in line) + space * (len(line) - 1)
    x = W / 2 + total / 2
    for i, w, ww in line:
        draw_word(x, y, i, w, ww)
        x -= ww + space
    y += 140

# Tiny legend inside the bottom of the rectangle:
# each colour and its name only, no explanation.
LEGEND = [
    ('همزة وصل', (207, 216, 220)), ('لام شمسية', (144, 164, 174)),
    ('حرف لا يُنطق', (207, 216, 220)), ('مدّ طبيعي', (144, 202, 249)),
    ('مدّ عارض للسكون', (66, 165, 245)),
    ('مدّ جائز منفصل', (121, 134, 203)),
    ('مدّ واجب متصل', (149, 117, 205)), ('مدّ لازم', (240, 98, 146)),
    ('غنّة', (255, 138, 101)), ('إدغام بغنّة', (129, 199, 132)),
    ('إدغام بلا غنّة', (129, 199, 132)),
    ('إدغام شفوي', (77, 182, 172)), ('إخفاء حقيقي', (186, 104, 200)),
    ('إخفاء شفوي', (206, 147, 216)), ('إقلاب', (38, 198, 218)),
    ('قلقلة', (255, 82, 82)),
]
cols, cell_w, cell_h, top = 8, (BOX_X1 - BOX_X0 - 300) / 8, 32, 788
for i, (name, colour) in enumerate(LEGEND):
    col, row_i = i % cols, i // cols
    right = BOX_X1 - 150 - col * cell_w
    cy = top + row_i * cell_h
    d.rectangle([right - 18, cy + 2, right - 4, cy + 16],
                fill=colour + (255,))
    ar((right - 26, cy + 10), name, 19, colour, SANSB, anchor='rm')

img.save(OUT)
print(OUT, img.size, 'letter ranges:', ranges)
