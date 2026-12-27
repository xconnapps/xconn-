#!/usr/bin/env python3
"""Design previews for v1.8 (not device screenshots)."""
from PIL import Image, ImageDraw, ImageFont
import os

OUT = os.path.expanduser("~/workspace/your_files")
FB = "/usr/share/fonts/truetype/noto/NotoNaskhArabic-Bold.ttf"
FR = "/usr/share/fonts/truetype/noto/NotoNaskhArabic-Regular.ttf"
BG, PANEL, GOLD, TEXT, MUTED = "#050505", "#14120E", "#E8C97A", "#F5EFE0", "#C9C2B4"
W, H = 1280, 720

def font(sz, bold=False):
    return ImageFont.truetype(FB if bold else FR, sz)

def txt(d, xy, s, sz, color=TEXT, bold=False, anchor="ra"):
    d.text(xy, s, font=font(sz, bold), fill=color, anchor=anchor, direction="rtl", language="ar")

def box(d, xy, fill=PANEL, outline="#5A4A22", wdt=2, r=10):
    d.rounded_rectangle(xy, radius=r, fill=fill, outline=outline, width=wdt)

def nav(d):
    items = ["الرئيسية","السور","القرّاء","البحث","الأذكار والأدعية","مواقيت الصلاة","بث مباشر","المصادر","الإعدادات"]
    txt(d, (1240, 18), "نور القرآن", 26, GOLD, True)
    x = 1240
    bw = 132
    for i, it in enumerate(items):
        x1 = x - bw
        box(d, (x1, 58, x, 94), fill="#3A2C10" if i == 1 else PANEL,
            outline=GOLD if i == 1 else "#5A4A22")
        txt(d, ((x1 + x) / 2, 66), it, 17, GOLD if i == 1 else TEXT, True, anchor="ma")
        x = x1 - 6

def surahs():
    img = Image.new("RGB", (W, H), BG); d = ImageDraw.Draw(img)
    nav(d)
    txt(d, (1240, 112), "سور القرآن الكريم — شبكة مدمجة 8 أعمدة", 24, GOLD, True)
    names = ["الفاتحة","البقرة","آل عمران","النساء","المائدة","الأنعام","الأعراف","الأنفال",
             "التوبة","يونس","هود","يوسف","الرعد","إبراهيم","الحجر","النحل",
             "الإسراء","الكهف","مريم","طه","الأنبياء","الحج","المؤمنون","النور",
             "الفرقان","الشعراء","النمل","القصص","العنكبوت","الروم","لقمان","السجدة",
             "الأحزاب","سبأ","فاطر","يس","الصافات","ص","الزمر","غافر"]
    cols, bw, bh, gap, x0, y0 = 8, 146, 62, 8, 1240, 158
    for i, n in enumerate(names):
        c, r = i % cols, i // cols
        x1 = x0 - (c + 1) * bw - c * gap; y1 = y0 + r * (bh + gap)
        box(d, (x1, y1, x1 + bw, y1 + bh), outline=GOLD if i == 1 else "#5A4A22")
        txt(d, (x1 + bw / 2, y1 + 6), f"{i+1}. {n}", 18, TEXT, True, anchor="ma")
        txt(d, (x1 + bw / 2, y1 + 34), "آيات - مكية/مدنية", 13, MUTED, False, anchor="ma")
    txt(d, (1240, 540), "القرّاء: 303 تلاوة / 247 قارئًا — بلا حدّ 150، حتى حرف الياء", 20, GOLD, True)
    rec = ["مشاري العفاسي","ماهر المعيقلي","عبد الرحمن السديس","سعد الغامدي","ياسر الدوسري","ناصر القطامي","هاني الرفاعي","يحيى حوا","يوسف الشويعي","وليد النائحي"]
    cols, bw, bh = 5, 238, 58
    for i, n in enumerate(rec):
        c, r = i % cols, i // cols
        x1 = x0 - (c + 1) * bw - c * gap; y1 = 580 + r * (bh + gap)
        box(d, (x1, y1, x1 + bw, y1 + bh))
        txt(d, (x1 + bw / 2, y1 + 5), n, 17, TEXT, True, anchor="ma")
        txt(d, (x1 + bw / 2, y1 + 32), "حفص - مرتل - مصحف كامل", 12, MUTED, False, anchor="ma")
    img.save(f"{OUT}/XconnNoorQuranTV-v18-compact-preview.png")

def player():
    img = Image.new("RGB", (W, H), BG); d = ImageDraw.Draw(img)
    nav(d)
    box(d, (60, 120, 1220, 650), fill="#100E08", outline=GOLD, wdt=3, r=18)
    txt(d, (640, 140), "مشاري راشد العفاسي  -  حفص عن عاصم - مرتل - مصحف كامل", 22, GOLD, True, anchor="ma")
    txt(d, (640, 182), "سورة الكهف", 28, TEXT, True, anchor="ma")
    # light progress toward mushaf (left)
    y = 285
    d.line([(180, y), (1160, y)], fill="#3A2F18", width=5)
    for wdt, col in [(16, "#4A3A12"), (9, "#A8822E"), (4, "#FFF3C4")]:
        d.line([(520, y), (1160, y)], fill=col, width=wdt)
    d.ellipse([492, y - 26, 548, y + 26], fill="#6B5416")
    d.ellipse([510, y - 11, 532, y + 11], fill="#FFF6D8")
    # mushaf
    d.ellipse([70, y - 62, 190, y + 62], fill="#3A2C10")
    d.polygon([(92, y - 38), (130, y - 48), (168, y - 38), (168, y + 38), (130, y + 26), (92, y + 38)], fill="#14532D", outline=GOLD)
    d.polygon([(100, y - 30), (130, y - 38), (160, y - 30), (160, y + 30), (130, y + 20), (100, y + 30)], fill="#F7EFD8")
    d.line([(130, y - 38), (130, y + 20)], fill="#B08A2E", width=3)
    for i in range(3):
        ly = y - 16 + i * 16
        d.line([(106, ly), (124, ly - 4)], fill="#C9B37E", width=2)
        d.line([(136, ly - 4), (154, ly)], fill="#C9B37E", width=2)
    txt(d, (640, 322), "18:24 / 31:07", 18, MUTED, False, anchor="ma")
    for i, b in enumerate(["السورة السابقة", "إيقاف مؤقت", "السورة التالية", "قراءة السورة", "مفضلة"]):
        x1 = 1220 - (i + 1) * 220 - i * 10
        box(d, (x1, 360, x1 + 220, 408), outline=GOLD if i == 1 else "#5A4A22")
        txt(d, (x1 + 110, 370), b, 18, TEXT, True, anchor="ma")
    box(d, (100, 432, 1180, 622), fill=PANEL, outline=GOLD, wdt=2, r=14)
    txt(d, (640, 444), "سورة الكهف - الآية 10", 19, GOLD, True, anchor="ma")
    txt(d, (640, 486), "إِذْ أَوَى الْفِتْيَةُ إِلَى الْكَهْفِ فَقَالُوا رَبَّنَا آتِنَا مِن لَّدُنكَ رَحْمَةً", 30, TEXT, False, anchor="ma")
    txt(d, (640, 548), "وَهَيِّئْ لَنَا مِنْ أَمْرِنَا رَشَدًا ﴿10﴾", 30, TEXT, False, anchor="ma")
    img.save(f"{OUT}/XconnNoorQuranTV-v18-player-preview.png")

def side_popup_live():
    img = Image.new("RGB", (W, H), "#0A1410"); d = ImageDraw.Draw(img)
    # fake viewing background
    d.rectangle([0, 0, W, H], fill="#0A1410")
    d.ellipse([430, 90, 850, 510], outline="#1E4634", width=6)
    txt(d, (640, 270), "المشاهدة مستمرة", 30, "#7FB89B", True, anchor="ma")
    txt(d, (1240, 18), "بث مباشر — الحرم المكي", 24, GOLD, True)
    # side popup right, translucent look
    overlay = Image.new("RGBA", (W, H), (0, 0, 0, 0)); od = ImageDraw.Draw(overlay)
    od.rounded_rectangle([850, 180, 1246, 470], radius=16, fill=(16, 14, 8, 215), outline=(232, 201, 122, 255), width=3)
    img.paste(Image.alpha_composite(img.convert("RGBA"), overlay).convert("RGB"), (0, 0))
    d = ImageDraw.Draw(img)
    txt(d, (1226, 196), "حان وقت صلاة المغرب في مكة المكرمة", 20, GOLD, True)
    txt(d, (1226, 244), "صلاة المغرب - 18:12 بتوقيت مكة المكرمة", 18, TEXT)
    txt(d, (1226, 292), "رَبِّ اجْعَلْنِي مُقِيمَ الصَّلَاةِ وَمِن ذُرِّيَّتِي", 19, TEXT)
    box(d, (1030, 392, 1226, 446), outline=GOLD)
    txt(d, (1128, 404), "مشاهدة الصلاة", 19, GOLD, True, anchor="ma")
    box(d, (866, 392, 1014, 446))
    txt(d, (940, 404), "إغلاق", 19, TEXT, True, anchor="ma")
    txt(d, (40, 660), "بطاقة جانبية صغيرة شفافة (يمين/يسار) — إغلاق فقط، بلا تأجيل", 20, MUTED, False, anchor="la")
    img.save(f"{OUT}/XconnNoorQuranTV-v18-popup-live-preview.png")

if __name__ == "__main__":
    surahs(); player(); side_popup_live()
    print("previews done")
