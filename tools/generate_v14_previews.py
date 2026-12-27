#!/usr/bin/env python3
"""v1.4 design previews (NOT device screenshots): Hisn al-Muslim section and
settings with Ramadan frequency control + Hisn popup toggle."""
import os
ROOT = os.path.join(os.path.dirname(__file__), '..')
src = open(os.path.join(ROOT, 'tools', 'generate_v13_previews.py')).read()
exec(src.split('# 1) popup border preview')[0])  # bg/header/card/plaque/ar/strip helpers

# 1) Hisn al-Muslim chapters
img = bg(t=0.8); d = header(img, ImageDraw.Draw(img, 'RGBA'), focused=4)
ar(d, (W - 44, 222), 'حصن المسلم، 132 بابا، 267 ذكرا ودعاء', 36, GOLD, anchor='rm')
ar(d, (W - 44, 272), 'نص وصوت من الموقع الرسمي، بحث برقم الباب أو عنوانه', 25, MUT, SANSAR, anchor='rm')
plaque(d, [180, 300, W - 180, 362], 'ابحث برقم الباب أو كلمة من عنوانه', 26, focused=True)
chapters = [('الباب 27', 'أذكار الصباح والمساء'), ('الباب 28', 'أذكار النوم'),
            ('الباب 1', 'أذكار الاستيقاظ من النوم'), ('الباب 25', 'الأذكار بعد السلام من الصلاة'),
            ('الباب 34', 'دعاء الهم والحزن'), ('الباب 35', 'دعاء الكرب'),
            ('الباب 129', 'الاستغفار والتوبة'), ('الباب 130', 'فضل التسبيح والتحميد'),
            ('الباب 132', 'من أنواع الخير والآداب الجامعة')]
y = 392
for i in range(0, 9, 3):
    for j in range(3):
        title, sub = chapters[i + j]
        x1 = W - 180 - j * 540
        card(d, [x1 - 510, y, x1, y + 128], r=20)
        ar(d, ((x1 - 510 + x1) / 2, y + 38), title, 28, GOLD)
        ar(d, ((x1 - 510 + x1) / 2, y + 88), sub, 25, IVORY, SANSAR)
    y += 152
ar(d, (W / 2, y + 30), 'داخل كل باب، النص وعدد التكرار والصوت لكل ذكر، وتشغيل الكل', 26, MUT, SANSAR)
ar(d, (44, 1042), 'معاينة تصميم، ليست لقطة جهاز', 20, MUT, SANSAR, anchor='lm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-hisn-preview.png'))

# 2) Settings: Ramadan frequency + Hisn rotation
img = bg(t=1.0); d = header(img, ImageDraw.Draw(img, 'RGBA'), focused=7)
ar(d, (W - 44, 222), 'الإعدادات، تكرار رمضان وحصن المسلم', 36, GOLD, anchor='rm')
rows = [
    ('تكرار نافذة العد التنازلي لرمضان، تلقائي', True),
    ('الخيارات، كل يوم، أو كل 10 أو 15 أو 30 دقيقة أو كل ساعة، أو إيقاف', False),
    ('وقت نافذة رمضان اليومية، 8 مساء', False),
    ('أدعية حصن المسلم في النافذة المنبثقة، مفعّلة', False),
    ('ذكر مختلف من حصن المسلم في كل ظهور، بترتيب الكتاب', False),
    ('طريقة ظهور الأدعية، ساعة محددة 7 مساء، أو كل فترة', False),
    ('صوت النافذة المنبثقة، مفعّل، قوة الصوت متوسطة 65 بالمئة', False),
    ('مدة ظهور النافذة، 20 ثانية، والشفافية 92 بالمئة', False),
]
y = 262
for label, foc in rows:
    plaque(d, [140, y, W - 140, y + 66], label, 26, focused=foc)
    y += 82
ar(d, (W / 2, y + 36), 'الافتراضي تلقائي لرمضان، وحصن المسلم مفعّل في نافذة الدعاء', 27, MUT, SANSAR)
ar(d, (44, 1042), 'معاينة تصميم، ليست لقطة جهاز', 20, MUT, SANSAR, anchor='lm')
img.convert('RGB').save(os.path.join(OUT, 'XconnNoorQuranTV-settings-preview.png'))
print('v1.4 previews done')
