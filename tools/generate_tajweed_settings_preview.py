#!/usr/bin/env python3
"""v1.10.42 Settings tajweed-explanation preview at REAL TV
scale: 1920x1080, density 2.0 (960x540dp). Compact two-column
grid of small cells (colour + Arabic rule name + example +
detailed meaning), like the tiny colour guide, instead of the
long paragraphs that filled the Settings page.
Design preview, NOT a device screenshot."""
from PIL import Image, ImageDraw, ImageFont
import os
OUT = os.path.expanduser(
    '~/workspace/your_files/XconnNoorQuranTV-tajweed-settings-preview.png')
SANS = os.path.join(os.path.dirname(__file__), '..', 'app/src/main/assets/fonts/Amiri-Regular.ttf')
SANSB = os.path.join(os.path.dirname(__file__), '..', 'app/src/main/assets/fonts/Amiri-Bold.ttf')
W, H, D = 1920, 1080, 2.0
def dp(v): return v * D
GOLD = (232, 201, 122); IVORY = (245, 239, 224); MUT = (201, 194, 180)
ORN = (201, 162, 75)
img = Image.new('RGB', (W, H), (5, 5, 5)); d = ImageDraw.Draw(img, 'RGBA')
def ar(xy, t, size, fill=IVORY, font=SANSB, anchor='mm'):
    d.text(xy, t, font=ImageFont.truetype(font, int(size)),
           fill=fill + (255,), anchor=anchor, direction='rtl', language='ar')
def wid(t, size, font=SANS):
    return d.textlength(t, font=ImageFont.truetype(font, int(size)),
                        direction='rtl', language='ar')
def wrap(t, size, maxw, font=SANS):
    lines, cur = [], ''
    for w in t.split():
        trial = (cur + ' ' + w).strip()
        if cur and wid(trial, size, font) > maxw:
            lines.append(cur); cur = w
        else:
            cur = trial
    if cur: lines.append(cur)
    return lines

ar((W - 30, 26), 'معاينة تصميم بمقاس شاشة تلفاز حقيقي - ليست لقطة جهاز',
   22, MUT, SANS, anchor='rm')
ar((W - 40, 70), 'الإعدادات', 38, GOLD, anchor='rm')
# panel
px0, py0, px1, py1 = 28, 104, W - 28, H - 20
d.rounded_rectangle([px0, py0, px1, py1], radius=30,
                    fill=(16, 14, 10, 255), outline=ORN + (255,), width=2)
inner0, inner1 = px0 + dp(18), px1 - dp(18)
# toggle button (40dp) full width, as in Settings
ty = py0 + dp(12)
d.rounded_rectangle([inner0, ty, inner1, ty + dp(40)], radius=16,
                    fill=(46, 34, 18, 255), outline=GOLD + (255,), width=2)
ar((W / 2, ty + dp(20)), 'تلوين أحكام التجويد في نص القرآن: مفعّل', 27, IVORY)
# title 10.5sp
yy = ty + dp(40) + dp(8)
ar((inner1 - dp(4), yy), 'شرح تفصيلي لكل لون وحكمه وماذا يعمل، من مصحف التجويد الملوّن في سورة قرآن:',
   23, GOLD, anchor='rm')
yy += dp(14)
LEG = [
    ('همزة وصل', (207,216,220), 'بِسْمِ ٱللَّهِ', 'تُكتب ولا تُنطق عند وصل الكلام بما قبلها'),
    ('لام شمسية', (176,190,197), 'ٱلرَّحْمَٰنِ', 'لام «ال» لا تُنطق وتُدغم في الحرف الشمسي بعدها'),
    ('حرف لا يُنطق', (207,216,220), 'كَفَرُواْ', 'يُكتب في رسم المصحف ولا يُقرأ'),
    ('مدّ طبيعي', (144,202,249), 'مَٰلِكِ', 'يُمدّ بمقدار حركتين'),
    ('مدّ عارض للسكون', (100,181,246), 'نَسْتَعِينُ', 'عند الوقف يجوز مدّه حركتين أو أربعًا أو ستًّا'),
    ('مدّ جائز منفصل', (159,168,218), 'بِمَآ أُنزِلَ', 'حرف مدّ في آخر كلمة وهمزة في أول التالية، يُمدّ أربع أو خمس حركات'),
    ('مدّ واجب متصل', (179,157,219), 'سَوَآءٌ', 'حرف مدّ بعده همزة في الكلمة نفسها، يُمدّ أربع أو خمس حركات'),
    ('مدّ لازم', (240,98,146), 'وَلَا ٱلضَّآلِّينَ', 'يُمدّ ست حركات لزومًا'),
    ('غنّة', (255,171,64), 'إِنَّ', 'صوت من الخيشوم بمقدار حركتين في النون والميم المشدّدتين'),
    ('إدغام بغنّة', (105,240,174), 'مَن يَقُولُ', 'النون الساكنة أو التنوين قبل حروف «ينمو» تُدغم فيها مع غنّة'),
    ('إدغام بلا غنّة', (105,240,174), 'مِن رَّبِّهِمْ', 'النون الساكنة أو التنوين قبل اللام أو الراء تُدغم كاملة بلا غنّة'),
    ('إدغام شفوي', (77,208,225), 'قُلُوبِهِم مَّرَضٌ', 'الميم الساكنة قبل ميم مثلها تُدغم فيها مع غنّة'),
    ('إخفاء حقيقي', (234,128,252), 'مِن شَرِّ', 'النون الساكنة أو التنوين قبل أحد خمسة عشر حرفًا، بين الإظهار والإدغام مع غنّة'),
    ('إخفاء شفوي', (244,143,177), 'هُم بِمُؤْمِنِينَ', 'الميم الساكنة قبل الباء تُخفى مع غنّة'),
    ('إقلاب', (38,198,218), 'مِنۢ بَعْدِ', 'النون الساكنة أو التنوين قبل الباء تُقلب ميمًا مخفاة مع غنّة'),
    ('قلقلة', (255,82,82), 'أَحَدٌ', 'اضطراب في صوت الحرف الساكن من حروف «قطب جد»'),
]
cols = 2
gap = dp(4)
cw = (inner1 - inner0 - gap) / cols
# cell height from wrapped meaning (10sp -> ~22px) + name line
def cell_h(item):
    lines = wrap(item[3], 22, cw - dp(16))
    return dp(8) + 30 + len(lines) * 27 + dp(4)
for r in range(8):
    items = LEG[r * cols:(r + 1) * cols]
    rh = max(cell_h(i) for i in items)
    for c, (name, col, ex, mean) in enumerate(items):
        # RTL: first column on the right
        x1 = inner1 - c * (cw + gap); x0 = x1 - cw
        d.rounded_rectangle([x0, yy, x1, yy + rh], radius=16,
                            fill=(24, 21, 16, 255),
                            outline=(87, 71, 31, 255), width=2)
        # coloured square + name + example, one line, right-aligned
        sq = 15
        d.rectangle([x1 - dp(8) - sq, yy + dp(7), x1 - dp(8), yy + dp(7) + sq],
                    fill=col + (255,))
        ar((x1 - dp(8) - sq - 8, yy + dp(7) + sq / 2), name, 25, IVORY,
           anchor='rm')
        nw = wid(name, 25, SANSB)
        ar((x1 - dp(8) - sq - 8 - nw - 14, yy + dp(7) + sq / 2),
           '—  مثال: ' + ex, 22, GOLD, SANS, anchor='rm')
        ly = yy + dp(8) + 34
        for line in wrap(mean, 22, cw - dp(16)):
            ar((x1 - dp(8), ly), line, 22, MUT, SANS, anchor='rm')
            ly += 27
    yy += rh + gap
# source note, small
note = ('نص الآيات من مجمع الملك فهد لطباعة المصحف الشريف كما هو حرفًا بحرف، '
        'ويُرسم بخط أميري القرآني، وألوان التجويد ودليلها من مصحف التجويد '
        'الملوّن في سورة قرآن، وعلامات مواضع حروفها من Quran.com تُرسم فوق '
        'النص دون تغيير حرف منه.')
yy += dp(4)
for line in wrap(note, 22, inner1 - inner0 - dp(8)):
    ar((inner1 - dp(4), yy), line, 22, MUT, SANS, anchor='rm')
    yy += 27
img.save(OUT)
print(OUT, img.size, 'content ends y=', int(yy), 'panel bottom=', int(py1))
