#!/usr/bin/env python3
"""CI-safe brand asset generation (no original logo binary, no numpy).

The public GitHub repo holds text sources only, so the PNG icons/banner/
logo lockup are regenerated in GitHub Actions from this script: XCONN is
redrawn in extra-bold italic with a yellow swoosh, plus «نور القرآن» in
Noto Kufi Arabic when available (installed by the workflow), on the same
black/gold identity as tools/generate_brand_assets.py (which remains the
reference version using Ali's original logo file locally).
Requires: Pillow (with libraqm for Arabic shaping) only.
"""
from PIL import Image, ImageDraw, ImageFilter, ImageFont
import glob, math, os

ROOT = os.path.join(os.path.dirname(__file__), '..')
RES = os.path.join(ROOT, 'app/src/main/res')
GOLD = (217, 180, 91); GOLD_L = (243, 210, 122)
IVORY = (245, 239, 224); IVORY_D = (233, 221, 192)


def find_font(*patterns):
    for pat in patterns:
        hits = sorted(glob.glob(pat, recursive=True))
        if hits:
            return hits[0]
    return None


KUFI = find_font('/usr/share/fonts/**/NotoKufiArabic-ExtraBold.ttf',
                 '/usr/share/fonts/**/NotoKufiArabic-Bold.ttf',
                 '/usr/share/fonts/**/NotoSansArabic-Bold.ttf',
                 '/usr/share/fonts/**/DejaVuSans-Bold.ttf')
ITALIC = find_font('/usr/share/fonts/**/NotoSans-ExtraBoldItalic.ttf',
                   '/usr/share/fonts/**/DejaVuSans-BoldOblique.ttf',
                   '/usr/share/fonts/**/DejaVuSans-Bold.ttf')


def font(path, size):
    return ImageFont.truetype(path, int(size)) if path else ImageFont.load_default()


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def gradient(w, h, c1=(28, 25, 19), c2=(0, 0, 0)):
    small = Image.new('RGB', (128, 128)); px = small.load()
    for y in range(128):
        for x in range(128):
            px[x, y] = lerp(c1, c2, (x + y) / 254)
    return small.resize((w, h), Image.BICUBIC).convert('RGBA')


def glow(img, cx, cy, r, alpha=40):
    g = Image.new('RGBA', img.size, (0, 0, 0, 0)); d = ImageDraw.Draw(g)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(255, 196, 0, alpha))
    img.alpha_composite(g.filter(ImageFilter.GaussianBlur(max(8, r // 3))))


def star4(d, cx, cy, r, color):
    d.polygon([(cx, cy - r), (cx + r * .34, cy - r * .34), (cx + r, cy),
               (cx + r * .34, cy + r * .34), (cx, cy + r), (cx - r * .34, cy + r * .34),
               (cx - r, cy), (cx - r * .34, cy - r * .34)], fill=color)


def ornament_pattern(img):
    W, H = img.size; d = ImageDraw.Draw(img, 'RGBA'); spacing = max(90, W // 7)
    for row in range(-1, H // spacing + 2):
        for col in range(-1, W // spacing + 2):
            cx = col * spacing + (spacing // 2 if row % 2 else 0)
            cy = row * spacing; r = spacing * 0.34
            for sq in range(2):
                pts = []
                for i in range(4):
                    a = math.radians(sq * 45 + i * 90 + 12)
                    pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
                d.polygon(pts, outline=(217, 180, 91, 42), width=max(1, W // 900))
            d.ellipse([cx - r * 0.42, cy - r * 0.42, cx + r * 0.42, cy + r * 0.42],
                      outline=(217, 180, 91, 36), width=max(1, W // 900))
    return img


def crescent(img, cx, cy, cr, color=GOLD_L):
    mask = Image.new('L', (cr * 2, cr * 2), 0); md = ImageDraw.Draw(mask)
    md.ellipse([0, 0, cr * 2, cr * 2], fill=255)
    md.ellipse([int(cr * .55), int(-cr * .25), int(cr * 2.45), int(cr * 1.65)], fill=0)
    img.paste(Image.new('RGBA', (cr * 2, cr * 2), color + (255,)), (cx - cr, cy - cr), mask)


def xconn_logo(width):
    """Redrawn XCONN wordmark + yellow swoosh, transparent, given width."""
    SS = 3; W = int(width * SS); H = int(W * 0.36)
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(img)
    size = 40
    while True:
        f = font(ITALIC, size)
        bb = d.textbbox((0, 0), 'XCONN', font=f)
        if bb[2] - bb[0] >= W * 0.94 or size > H:
            break
        size += 8
    d.text((W / 2, H * 0.36), 'XCONN', font=f, fill=IVORY + (255,), anchor='mm')
    # yellow swoosh under the letters, tapering to the right
    pts = [(W * 0.06, H * 0.78), (W * 0.55, H * 0.88), (W * 0.97, H * 0.80),
           (W * 0.99, H * 0.86), (W * 0.55, H * 0.97), (W * 0.08, H * 0.90)]
    d.polygon(pts, fill=(252, 172, 2, 255))
    return img.resize((int(width), int(width * 0.36)), Image.LANCZOS)


def paste_logo(img, cx, cy, width):
    logo = xconn_logo(width)
    img.alpha_composite(logo, (int(cx - width / 2), int(cy - logo.size[1] / 2)))
    return logo.size[1]


def arabic(d, xy, text, size, fill):
    try:
        d.text(xy, text, font=font(KUFI, size), fill=fill, anchor='mm',
               direction='rtl', language='ar')
    except Exception:
        # Pillow without libraqm (CI installs the pip wheel, which bundles
        # it); degrade gracefully instead of failing the whole build.
        d.text(xy, text, font=font(KUFI, size), fill=fill, anchor='mm')


def rounded(img, radius):
    mask = Image.new('L', img.size, 0); d = ImageDraw.Draw(mask)
    d.rounded_rectangle([0, 0, img.size[0] - 1, img.size[1] - 1], radius=radius, fill=255)
    out = Image.new('RGBA', img.size, (0, 0, 0, 0)); out.paste(img, (0, 0), mask)
    return out


def icon(size):
    SS = 4; S = size * SS
    img = gradient(S, S); glow(img, S // 2, int(S * 0.42), int(S * 0.44), 40)
    ornament_pattern(img)
    crescent(img, S // 2, int(S * 0.185), int(S * 0.062))
    d = ImageDraw.Draw(img, 'RGBA'); star4(d, S * 0.615, S * 0.145, S * 0.024, IVORY + (255,))
    paste_logo(img, S / 2, S * 0.47, S * 0.88)
    d = ImageDraw.Draw(img)
    arabic(d, (S / 2, S * 0.795), 'نور القرآن', S * 0.145, GOLD_L + (255,))
    d.line([(S * 0.30, S * 0.905), (S * 0.70, S * 0.905)], fill=GOLD + (190,),
           width=max(2, int(S * 0.008)))
    return rounded(img, int(S * 0.20)).resize((size, size), Image.LANCZOS)


def mark_transparent(size, pad=0.04):
    SS = 4; S = size * SS; img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    crescent(img, S // 2, int(S * 0.20), int(S * 0.055))
    paste_logo(img, S / 2, S * 0.47, S * (1 - 2 * pad))
    arabic(ImageDraw.Draw(img), (S / 2, S * 0.76), 'نور القرآن', S * 0.135, GOLD_L + (255,))
    return img.resize((size, size), Image.LANCZOS)


def lockup(w, h):
    SS = 3; W, H = w * SS, h * SS; img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    paste_logo(img, W / 2, H * 0.34, W * 0.96)
    arabic(ImageDraw.Draw(img), (W / 2, H * 0.80), 'نور القرآن', H * 0.34, GOLD_L + (255,))
    return img.resize((w, h), Image.LANCZOS)


def banner(w, h):
    SS = 3; W, H = w * SS, h * SS
    img = gradient(W, H, (30, 26, 18), (0, 0, 0))
    glow(img, int(W * 0.50), int(H * 0.42), int(H * 0.66), 40); ornament_pattern(img)
    d = ImageDraw.Draw(img, 'RGBA')
    for (x, y, r, a) in [(0.05, 0.16, 0.032, 90), (0.95, 0.14, 0.026, 80),
                         (0.06, 0.86, 0.024, 70), (0.94, 0.86, 0.030, 80)]:
        star4(d, W * x, H * y, H * r, GOLD_L + (a,))
    crescent(img, int(W * 0.5), int(H * 0.135), int(H * 0.052))
    paste_logo(img, W / 2, H * 0.40, W * 0.62)
    d = ImageDraw.Draw(img)
    arabic(d, (W / 2, H * 0.735), 'نور القرآن', H * 0.21, IVORY + (255,))
    arabic(d, (W / 2, H * 0.905), 'قراءة، استماع، بحث، مواقيت الصلاة', H * 0.075,
           (201, 216, 199, 255))
    return img.resize((w, h), Image.LANCZOS).convert('RGB')


def save(img, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path, optimize=True); print(path, img.size)


def main():
    for folder, size in [('mipmap-mdpi', 48), ('mipmap-hdpi', 72), ('mipmap-xhdpi', 96),
                         ('mipmap-xxhdpi', 144), ('mipmap-xxxhdpi', 192)]:
        save(icon(size), os.path.join(RES, folder, 'ic_launcher.png'))
        save(icon(size), os.path.join(RES, folder, 'ic_launcher_round.png'))
    save(mark_transparent(432, pad=0.20),
         os.path.join(RES, 'mipmap-xxxhdpi', 'ic_launcher_foreground.png'))
    save(mark_transparent(256), os.path.join(RES, 'drawable-xhdpi', 'logo_mark.png'))
    save(mark_transparent(128), os.path.join(RES, 'drawable', 'logo_mark.png'))
    save(lockup(900, 420), os.path.join(RES, 'drawable-xhdpi', 'logo_lockup.png'))
    save(lockup(450, 210), os.path.join(RES, 'drawable', 'logo_lockup.png'))
    save(banner(640, 360), os.path.join(RES, 'drawable-xhdpi', 'banner.png'))
    save(banner(320, 180), os.path.join(RES, 'drawable', 'banner.png'))
    for folder, size in [('drawable', 48), ('drawable-xhdpi', 96)]:
        SS = 4; S = size * SS; img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
        lg = xconn_logo(S * 0.94)
        white = Image.new('RGBA', lg.size, (255, 255, 255, 255))
        white.putalpha(lg.split()[3])
        img.alpha_composite(white, ((S - lg.size[0]) // 2, (S - lg.size[1]) // 2))
        save(img.resize((size, size), Image.LANCZOS),
             os.path.join(RES, folder, 'ic_stat_logo.png'))
    print('CI brand assets done; fonts:', KUFI, ITALIC)


if __name__ == '__main__':
    main()
