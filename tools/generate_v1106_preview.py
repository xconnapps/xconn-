#!/usr/bin/env python3
"""v1.10.6 TV preview (generated, NOT a receiver screenshot).

Shows the app's animated gold background ornamentation (static frame)
behind the cleaned shape-1 selection/popup frames and shape-2
ayah/dua frame, mirroring OrnamentView + OrnamentFrames drawing.
"""
import math
from PIL import Image, ImageDraw, ImageFont

W, H = 1280, 720
GOLD = (217, 180, 91)
LIGHT = (255, 243, 196)
CREAM = (255, 248, 220)
BASE = "app/src/main/assets/fonts/"
img = Image.new("RGB", (W, H), (5, 4, 3))
d = ImageDraw.Draw(img, "RGBA")

def font(name, size):
    return ImageFont.truetype(BASE + name, size)

# --- background ornamentation (OrnamentView static frame) ---
def star8(cx, cy, r, rot, color, width=1):
    for sq in range(2):
        pts = []
        for i in range(4):
            a = math.radians(rot + sq * 45 + i * 90)
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
        d.polygon(pts, outline=color, width=width)
    d.ellipse([cx - r * .42, cy - r * .42, cx + r * .42, cy + r * .42],
              outline=color, width=width)

spacing = 150
for row in range(-1, H // spacing + 2):
    for col in range(-1, W // spacing + 2):
        cx = col * spacing + (spacing / 2 if row % 2 else 0)
        cy = row * spacing
        phase = col * 1.7 + row * 2.3
        alpha = int(34 + 20 * (0.5 + 0.5 * math.sin(phase)))
        star8(cx, cy, spacing * .34, phase * 8, GOLD + (alpha,))
        star8(cx, cy, spacing * .17, -phase * 12, GOLD + (max(14, alpha - 8),))
        d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=(255, 196, 0, alpha + 20))
        mx, my = cx + spacing / 2, cy + spacing / 2
        for i in range(8):
            a = math.radians(-phase * 8 + i * 45)
            d.line([mx, my, mx + spacing*.085*math.cos(a), my + spacing*.085*math.sin(a)],
                   fill=GOLD + (30,))
        d.ellipse([mx-spacing*.045, my-spacing*.045, mx+spacing*.045, my+spacing*.045],
                  outline=GOLD + (30,))
        d.polygon([(mx, my - 10), (mx + 10, my), (mx, my + 10), (mx - 10, my)],
                  outline=GOLD + (28,))
for i in range(-6, 16):
    d.line([i * spacing, 0, i * spacing + H, H], fill=GOLD + (14,))
    d.line([i * spacing + H, 0, i * spacing, H], fill=GOLD + (14,))
for cx, cy in [(0, 0), (W, 0), (0, H), (W, H)]:
    star8(cx, cy, 104, 12, GOLD + (66,), 2)
    d.ellipse([cx - 133, cy - 133, cx + 133, cy + 133], outline=GOLD + (42,))
    d.ellipse([cx - 64, cy - 64, cx + 64, cy + 64], outline=GOLD + (42,))

# --- cleaned ornament frames (OrnamentFrames) ---
def petal(cx, cy, r, ang, wr, color):
    a = math.radians(ang)
    tip = (cx + r * math.cos(a), cy + r * math.sin(a))
    bx, by = cx + r * .34 * math.cos(a), cy + r * .34 * math.sin(a)
    pa = a + math.pi / 2
    hw = r * wr
    pts = [tip]
    for t in [i / 12 for i in range(13)]:
        # quadratic tip -> side -> centre
        sx, sy = bx + hw * math.cos(pa), by + hw * math.sin(pa)
        x = (1-t)**2*tip[0] + 2*(1-t)*t*sx + t*t*cx
        y = (1-t)**2*tip[1] + 2*(1-t)*t*sy + t*t*cy
        pts.append((x, y))
    for t in [i / 12 for i in range(13)]:
        sx, sy = bx - hw * math.cos(pa), by - hw * math.sin(pa)
        x = (1-t)**2*cx + 2*(1-t)*t*sx + t*t*tip[0]
        y = (1-t)**2*cy + 2*(1-t)*t*sy + t*t*tip[1]
        pts.append((x, y))
    d.line(pts + [tip], fill=color, width=1)

def sun(cx, cy, r, ang, alpha=200):
    c = (232, 201, 122, alpha)
    for i in range(12):
        petal(cx, cy, r, ang + i * 30, .07, c)
    d.ellipse([cx-r*.80, cy-r*.80, cx+r*.80, cy+r*.80], outline=c, width=1)
    d.ellipse([cx-r*.70, cy-r*.70, cx+r*.70, cy+r*.70], outline=c, width=1)
    for i in range(8):
        petal(cx, cy, r * .66, -ang*.8 + i * 45, .11, c)
    for i in range(8):
        a = math.radians(-ang + i * 45 + 22.5)
        x, y = cx + r * .46 * math.cos(a), cy + r * .46 * math.sin(a)
        d.ellipse([x-1.5, y-1.5, x+1.5, y+1.5], fill=LIGHT + (alpha,))
    d.ellipse([cx-r*.30, cy-r*.30, cx+r*.30, cy+r*.30], outline=LIGHT + (alpha,))
    d.ellipse([cx-r*.13, cy-r*.13, cx+r*.13, cy+r*.13], fill=(255, 196, 0, alpha))

def mandala(cx, cy, r, ang, alpha=170):
    c = GOLD + (alpha,)
    for i in range(12):
        petal(cx, cy, r, ang + i * 30, .075, c)
    d.ellipse([cx-r*.82, cy-r*.82, cx+r*.82, cy+r*.82], outline=c, width=1)
    d.ellipse([cx-r*.74, cy-r*.74, cx+r*.74, cy+r*.74], outline=c, width=1)
    for i in range(8):
        petal(cx, cy, r * .70, -ang*.8 + i * 45, .12, c)
    for i in range(8):
        a = math.radians(-ang + i * 45 + 22.5)
        x, y = cx + r * .52 * math.cos(a), cy + r * .52 * math.sin(a)
        d.ellipse([x-1.5, y-1.5, x+1.5, y+1.5], fill=(232, 201, 122, alpha))
    d.ellipse([cx-r*.36, cy-r*.36, cx+r*.36, cy+r*.36], outline=LIGHT + (alpha,))
    star8(cx, cy, r * .28, -ang * .7, LIGHT + (alpha,))
    d.ellipse([cx-r*.08, cy-r*.08, cx+r*.08, cy+r*.08], fill=(255, 196, 0, alpha))

def lattice(x, y, w, h, alpha=175):
    c = GOLD + (alpha,)
    d.line([x, y, x + w, y], fill=c, width=1)
    d.line([x, y + h, x + w, y + h], fill=c, width=1)
    step = h * 2.4
    dx = step / 2
    while dx < w:
        cx, cy, rr = x + dx, y + h / 2, h * .34
        d.polygon([(cx, cy-rr), (cx+rr, cy), (cx, cy+rr), (cx-rr, cy)], outline=c)
        dx += step

def chevrons(x, y, w, h, alpha=160):
    c = (196, 154, 69, alpha)
    step = h * 3.0
    pts, up, dx = [], True, 0
    while dx <= w + step:
        pts.append((x + dx, y if up else y + h)); up = not up; dx += step / 2
    d.line(pts, fill=c, width=1)

def shape1(x, y, w, h, ang=18):
    r = min(24, h * .34)
    pad = r + 16
    lattice(x + pad, y + 3, w - 2 * pad, min(10, h * .11 + 4))
    lattice(x + pad, y + h - 3 - min(10, h * .11 + 4), w - 2 * pad, min(10, h * .11 + 4))
    sun(x + r + 8, y + h / 2, r, ang)
    sun(x + w - r - 8, y + h / 2, r, -ang)

def shape2(x, y, w, h, ang=14):
    r = min(46, min(w, h) * .20)
    pad = r * .9
    chevrons(x + pad, y + 4, w - 2 * pad, 12)
    chevrons(x + pad, y + h - 16, w - 2 * pad, 12)
    for cx, cy, a in [(x + r*.78, y + r*.78, ang), (x + w - r*.78, y + r*.78, -ang),
                      (x + r*.78, y + h - r*.78, -ang), (x + w - r*.78, y + h - r*.78, ang)]:
        mandala(cx, cy, r, a)

def text_center(cx, cy, s, fnt, fill):
    d.text((cx, cy), s, font=fnt, fill=fill, anchor="mm", direction="rtl")

# popup ticker strip (shape 1)
d.rectangle([0, 0, W, 58], fill=(8, 7, 5, 235))
shape1(0, 0, W, 58)
text_center(W/2, 29, "حصن المسلم  •  شريط النافذة المنبثقة", font("Amiri-Bold.ttf", 25), CREAM)

# nav tabs, second selected
tabs = ["الرئيسية", "السور", "القرّاء", "البحث", "الأذكار", "المواقيت", "البث", "المصادر", "الإعدادات"]
tw, th, gap, y0 = 128, 54, 8, 92
x0 = (W - (9 * tw + 8 * gap)) / 2
for i, t in enumerate(reversed(tabs)):
    x = x0 + i * (tw + gap)
    sel = (t == "السور")
    d.rounded_rectangle([x, y0, x + tw, y0 + th], 12,
                        fill=(150, 104, 10, 255) if sel else (24, 18, 9, 235),
                        outline=(255, 226, 122, 255) if sel else (196, 154, 69, 255), width=2)
    if sel:
        shape1(x, y0, tw, th)
    text_center(x + tw/2, y0 + th/2, t, font("Amiri-Bold.ttf", 21), CREAM)
text_center(W/2, 182, "إطار التحديد: الشكل الأول — دوائر الطرفين تلف في مكانها",
            font("Amiri-Bold.ttf", 22), (232, 201, 122))

# ayah panel (shape 2) over background ornament
px, py, pw, ph = 150, 215, W - 300, 330
d.rounded_rectangle([px, py, px + pw, py + ph], 24, fill=(16, 13, 8, 242),
                    outline=GOLD + (255,), width=2)
shape2(px, py, pw, ph)
text_center(W/2, py + 78, "آية اليوم", font("Amiri-Bold.ttf", 30), (232, 201, 122))
text_center(W/2, py + 168, "رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي",
            font("AmiriQuran-Regular.ttf", 44), CREAM)
text_center(W/2, py + 248, "إطار الآيات والأدعية: الشكل الثاني — ماندالا الزوايا تلف بهدوء",
            font("Amiri-Bold.ttf", 22), (232, 201, 122))
text_center(W/2, H - 34, "معاينة مولّدة — ليست لقطة رسيفر",
            font("Amiri-Regular.ttf", 19), (170, 170, 170))

img.save("/home/hatch/workspace/your_files/XconnNoorQuranTV-tv-preview.png")
print("saved preview")
