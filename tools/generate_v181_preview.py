#!/usr/bin/env python3
"""Design preview v1.8.1: faint top news-ticker popup over a TV scene."""
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os, math

OUT = os.path.expanduser("~/workspace/your_files")
FB = "/usr/share/fonts/truetype/noto/NotoNaskhArabic-Bold.ttf"
FR = "/usr/share/fonts/truetype/noto/NotoNaskhArabic-Regular.ttf"
GOLD, TEXT = "#E8C97A", "#F5EFE0"
W, H = 1280, 720

def font(sz, bold=False):
    return ImageFont.truetype(FB if bold else FR, sz)

def txt(d, xy, s, sz, color=TEXT, bold=False, anchor="ra"):
    d.text(xy, s, font=font(sz, bold), fill=color, anchor=anchor, direction="rtl", language="ar")

# TV-like background: night sky gradient, mosque silhouette, moon.
img = Image.new("RGB", (W, H))
d = ImageDraw.Draw(img)
for y in range(H):
    t = y / H
    d.line([(0, y), (W, y)], fill=(int(8 + 30 * t), int(18 + 34 * t), int(38 + 40 * t)))
for i in range(140):
    x, y = (i * 173) % W, (i * 97) % 380
    d.ellipse([x, y, x + 2, y + 2], fill=(200, 210, 230))
d.ellipse([1060, 90, 1140, 170], fill=(240, 235, 210))
d.ellipse([1090, 78, 1162, 162], fill=(14, 26, 52))
# skyline / mosque
base = 720
for x, w, h in [(0,180,150),(170,140,210),(300,200,120),(490,150,240),(630,220,140),
                (840,160,200),(990,190,130),(1170,140,190)]:
    d.rectangle([x, base - h, x + w, base], fill=(6, 10, 18))
    for wy in range(base - h + 18, base - 24, 34):
        for wx in range(x + 16, x + w - 14, 30):
            if (wx * wy) % 3:
                d.rectangle([wx, wy, wx + 9, wy + 13], fill=(232, 201, 122))
# dome + minarets
d.pieslice([520, 330, 760, 560], 180, 360, fill=(8, 14, 24))
d.rectangle([520, 445, 760, 720], fill=(8, 14, 24))
for mx in (470, 790):
    d.rectangle([mx, 300, mx + 22, 720], fill=(8, 14, 24))
    d.polygon([(mx - 6, 300), (mx + 28, 300), (mx + 11, 252)], fill=(8, 14, 24))
txt(d, (640, 620), "مشاهدة تلفزيونية - الشريط لا يحجب الصورة", 20, "#9FB4CC", False, anchor="ma")

# Ticker bar at very top: very faint (55% black), gold lines.
bar_h = 64
overlay = Image.new("RGBA", (W, bar_h), (4, 4, 4, int(255 * 0.55)))
img.paste(Image.alpha_composite(img.crop((0, 0, W, bar_h)).convert("RGBA"), overlay).convert("RGB"), (0, 0))
d = ImageDraw.Draw(img)
d.line([(0, 1), (W, 1)], fill=GOLD, width=2)
d.line([(0, bar_h - 2), (W, bar_h - 2)], fill=GOLD, width=2)
# chip right: logo text + category
d.rounded_rectangle([W - 300, 10, W - 12, bar_h - 10], radius=8, fill=(36, 28, 14))
d.text((W - 28, 18), "xconn", font=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 20), fill="#FFD21F", anchor="ra")
txt(d, (W - 120, 20), "حصن المسلم", 19, GOLD, True)
# scrolling dua text (mid-scroll, clipped by chip/buttons)
dua = "اللهم إني أسألك علمًا نافعًا ورزقًا طيبًا وعملًا متقبلًا   -   سبحان الله وبحمده عدد خلقه ورضا نفسه وزنة عرشه ومداد كلماته   -   لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير"
d.text((930, 17), dua, font=font(21, True), fill=TEXT, anchor="ra", direction="rtl", language="ar")
# buttons left
for x1, label in [(12, "إغلاق"), (112, "فتح حصن المسلم")]:
    wdt = 92 if label == "إغلاق" else 168
    d.rounded_rectangle([x1, 12, x1 + wdt, bar_h - 12], radius=8, fill=(20, 16, 10), outline="#5A4A22", width=2)
    txt(d, (x1 + wdt / 2, 19), label, 17, TEXT, True, anchor="ma")
# motion arrows hint
txt(d, (640, bar_h + 14), "النص يمر متحركًا كشريط الأخبار", 17, GOLD, True, anchor="ma")

img.save(f"{OUT}/XconnNoorQuranTV-v181-ticker-preview.png")
print("saved")
