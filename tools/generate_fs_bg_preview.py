#!/usr/bin/env python3
"""v1.10.51 fullscreen nature-background preview: a Pexels
nature-only background (winter pine forest) full
1920x1080, ayahs in a transparent list over a soft dark veil,
yellow tracking word, tiny tajweed legend, fullscreen controls
including the background choice. Design preview, NOT a device
screenshot."""
from PIL import Image, ImageDraw, ImageFont
import os
ROOT=os.path.join(os.path.dirname(__file__),'..')
OUT=os.path.expanduser('~/workspace/your_files/XconnNoorQuranTV-fullscreen-bg-preview.png')
BG=os.path.join(ROOT,'tools/fs_bg_preview_bg.jpg')
SANS='/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf'
SANSB='/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf'
QURAN=os.path.join(ROOT,'app/src/main/assets/fonts/AmiriQuran-Regular.ttf')
W,H=1920,1080
GOLD=(232,201,122);IVORY=(245,239,224);MUT=(220,214,198);YEL=(255,214,0)
img=Image.open(BG).convert('RGB').resize((W,H))
veil=Image.new('RGBA',(W,H),(0,0,0,120)); img=Image.alpha_composite(img.convert('RGBA'),veil)
d=ImageDraw.Draw(img,'RGBA')
def ar(xy,t,size,fill=IVORY,font=SANSB,anchor='mm',shadow=True):
    f=ImageFont.truetype(font,int(size))
    if shadow: d.text((xy[0]+2,xy[1]+3),t,font=f,fill=(0,0,0,220),anchor=anchor,direction='rtl',language='ar')
    d.text(xy,t,font=f,fill=fill+(255,),anchor=anchor,direction='rtl',language='ar')
def wid(t,size,font=SANSB):
    return d.textlength(t,font=ImageFont.truetype(font,int(size)),direction='rtl',language='ar')
ar((W-28,30),'معاينة تصميم ملء الشاشة بالخلفية نفسها - ليست لقطة جهاز',21,MUT,SANS,anchor='rm')
ar((W/2,96),'سورة البقرة - الآية 4',30,GOLD)
words=[('وَٱلَّذِينَ',None),('يُؤۡمِنُونَ',None),('بِمَآ',(200,170,255)),('أُنزِلَ',(240,150,255)),('إِلَيۡكَ',None),('وَمَآ',(200,170,255)),('أُنزِلَ',(240,150,255)),('مِن',None),('قَبۡلِكَ',(255,100,100)),('وَبِٱلۡأٓخِرَةِ','hl'),('هُمۡ',None),('يُوقِنُونَ',None),('﴿٤﴾',None)]
size=66;space=wid(' ',size,QURAN)
total=sum(wid(w,size,QURAN) for w,_ in words)+space*(len(words)-1)
x=W/2+total/2;y=H/2-60
for w,c in words:
    ww=wid(w,size,QURAN)
    if c=='hl':
        d.rounded_rectangle([x-ww-8,y-50,x+8,y+56],radius=10,fill=YEL+(255,))
        ar((x,y),w,size,(0,0,0),QURAN,anchor='rm',shadow=False)
    elif c:
        ar((x,y),w,size,IVORY,QURAN,anchor='rm')
        layer=Image.new('RGBA',(W,H),(0,0,0,0));ld=ImageDraw.Draw(layer)
        ld.text((x,y),w,font=ImageFont.truetype(QURAN,size),fill=c+(255,),anchor='rm',direction='rtl',language='ar')
        mask=Image.new('L',(W,H),0);md=ImageDraw.Draw(mask)
        md.rectangle([x-ww*0.72,y-64,x-ww*0.28,y+70],fill=255)
        img.paste(layer,(0,0),Image.composite(layer.split()[3],Image.new('L',(W,H),0),mask));d=ImageDraw.Draw(img,'RGBA')
    else:
        ar((x,y),w,size,IVORY,QURAN,anchor='rm')
    x-=ww+space
# tiny legend: colour + name only, centred
legend=[('همزة وصل',(160,160,160)),('لام شمسية',(160,160,160)),('حرف لا يُنطق',(160,160,160)),('مدّ طبيعي',(90,160,255)),('مدّ عارض',(120,200,255)),('مدّ جائز',(140,140,255)),('مدّ واجب',(190,120,255)),('مدّ لازم',(255,120,180)),('غنّة',(255,165,60)),('إدغام بغنّة',(90,220,120)),('إدغام بلا غنّة',(90,220,120)),('إدغام شفوي',(90,220,120)),('إخفاء حقيقي',(200,140,255)),('إخفاء شفوي',(200,140,255)),('إقلاب',(80,220,230)),('قلقلة',(255,90,90))]
cols=8;cw=210;lx=W/2-cols*cw/2;ly=H-210
for i,(name,c) in enumerate(legend):
    cx=lx+(cols-1-(i%cols))*cw;cy=ly+(i//cols)*44
    d.rounded_rectangle([cx+cw-34,cy-10,cx+cw-12,cy+12],radius=4,fill=c+(255,))
    ar((cx+cw-42,cy),name,19,IVORY,SANS,anchor='rm')
# controls row
buttons=[('السورة السابقة',False),('إيقاف مؤقت',True),('السورة التالية',False),('ألوان التجويد: مفعّل',False),('خلفية: فيديو طبيعة',False),('الخروج من ملء الشاشة',False)]
gap=12;bw=(W-120-gap*5)/6;by=H-104;bh=72;x=W-60
for label,foc in buttons:
    x-=bw
    d.rounded_rectangle([x,by,x+bw,by+bh],radius=14,fill=(255,239,168,235) if foc else (20,16,10,200),outline=(255,239,168,255) if foc else GOLD+(255,),width=3 if foc else 2)
    ar((x+bw/2,by+bh/2),label,22,(0,0,0) if foc else IVORY)
    x-=gap
d.text((28,30),'Pexels nature only, no human - 6 videos + 6 photos rotating - 1920x1080 silent',font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',19),fill=MUT+(255,),anchor='lm')
img.convert('RGB').save(OUT)
print(OUT)
