#!/usr/bin/env python3
"""v1.10.41 player preview at REAL TV scale: 1920x1080 with
density 2.0 (960x540dp), the scale Ali's receiver photo
shows — not 1px=1dp as the old preview wrongly assumed.
Design preview, NOT a device screenshot."""
from PIL import Image, ImageDraw, ImageFont
import math, os
ROOT=os.path.join(os.path.dirname(__file__),'..')
OUT=os.path.expanduser('~/workspace/your_files/XconnNoorQuranTV-ayah-box-preview.png')
SANS='/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf'
SANSB='/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf'
QURAN=os.path.join(ROOT,'app/src/main/assets/fonts/AmiriQuran-Regular.ttf')
W,H,D=1920,1080,2.0
def dp(v): return v*D
GOLD=(232,201,122);IVORY=(245,239,224);MUT=(201,194,180);YEL=(255,214,0);ORN=(201,162,75)
img=Image.new('RGB',(W,H),(5,5,5));d=ImageDraw.Draw(img,'RGBA')
def ar(xy,t,size,fill=IVORY,font=SANSB,anchor='mm'):
    d.text(xy,t,font=ImageFont.truetype(font,int(size)),fill=fill+(255,),anchor=anchor,direction='rtl',language='ar')
def wid(t,size,font=SANSB):
    return d.textlength(t,font=ImageFont.truetype(font,int(size)),direction='rtl',language='ar')
ar((W-30,26),'معاينة تصميم بمقاس شاشة تلفاز حقيقي - ليست لقطة جهاز',22,MUT,SANS,anchor='rm')
# header + nav (dp sizes x2)
ar((W-40,74),'نور القرآن',40,GOLD,anchor='rm')
tabs=['الرئيسية','السور','القرّاء','البحث','الأذكار والأدعية','مواقيت الصلاة','بث مباشر','المصادر','الإعدادات']
tw=(W-80-8*12)/9;x=W-40
for i,label in enumerate(tabs):
    x-=tw; foc=i==1
    d.rounded_rectangle([x,104,x+tw,104+dp(44)],radius=16,fill=(245,179,1,255) if foc else (42,32,16,255),outline=(255,239,168,255) if foc else GOLD+(255,),width=3 if foc else 2)
    ar((x+tw/2,104+dp(22)),label,26,(0,0,0) if foc else IVORY);x-=12
# panel
px0,py0,px1,py1=28,214,W-28,H-22
d.rounded_rectangle([px0,py0,px1,py1],radius=30,fill=(16,14,10,255),outline=ORN+(255,),width=2)
# top ornament band of panel (stars/diamonds on the edge)
for i in range(37):
    cx=px0+30+i*(px1-px0-60)/36
    d.ellipse([cx-4,py0-4,cx+4,py0+4],outline=ORN+(220,),width=2)
# reciter BELOW the band, clear
ar((W/2,py0+dp(26)),'أحمد عامر - حفص عن عاصم - مرتل - السبيل - مصحف كامل - سورة البقرة',27,GOLD)
# progress + time
gy=py0+dp(48)
d.rounded_rectangle([px0+dp(46),gy,px1-dp(46),gy+6],radius=3,fill=(90,72,34,255))
d.rounded_rectangle([px1-dp(46)-260,gy,px1-dp(46),gy+6],radius=3,fill=YEL+(255,))
d.ellipse([px1-dp(46)-272,gy-6,px1-dp(46)-248,gy+12],fill=IVORY+(255,))
ar((W/2,gy+dp(17)),'129:07 / 0:44',23,MUT,SANS)
# control row: equal rectangles, tajweed one line, same height/alignment
BOX_X0,BOX_X1=px0+dp(46),px1-dp(46)
buttons=[('السورة السابقة',False),('إيقاف مؤقت',True),('السورة التالية',False),('قراءة السورة',False),('ملء الشاشة: مفعّل',False),('ألوان التجويد: مفعّل',False),('المفضلة',False)]
gap=dp(4);bw=(BOX_X1-BOX_X0-gap*6)/7;by=gy+dp(30);bh=dp(40);x=BOX_X1
for label,foc in buttons:
    x-=bw
    d.rounded_rectangle([x,by,x+bw,by+bh],radius=14,fill=(255,239,168,255) if foc else (46,34,18,255),outline=(255,239,168,255) if foc else GOLD+(255,),width=3 if foc else 2)
    ar((x+bw/2,by+bh/2),label,23,(0,0,0) if foc else IVORY);x-=gap
# ayah box 238dp, centred in leftover space
box_h=dp(238);avail_top=by+bh+dp(34);avail_bot=py1-dp(14)
box_y=avail_top+((avail_bot-avail_top)-box_h)/2
box=[BOX_X0,box_y,BOX_X1,box_y+box_h]
d.rounded_rectangle(box,radius=24,fill=(20,18,14,255),outline=(107,87,38,255),width=2)
def zig(y):
    pts=[];xx=box[0]+dp(36);up=True
    while xx<box[2]-dp(36):
        pts.append((xx,y-6 if up else y+6));xx+=24;up=not up
    d.line(pts,fill=ORN+(200,),width=2)
def mandala(cx,cy,r=dp(21)):
    for rr in (r,r*.7,r*.42): d.ellipse([cx-rr,cy-rr,cx+rr,cy+rr],outline=ORN+(220,),width=2)
    for k in range(12):
        a=math.radians(k*30);d.line([cx+r*.42*math.cos(a),cy+r*.42*math.sin(a),cx+r*math.cos(a),cy+r*math.sin(a)],fill=ORN+(180,),width=2)
zig(box[1]+dp(17));zig(box[3]-dp(17))
for cx,cy in [(box[0]+dp(27),box[1]+dp(27)),(box[2]-dp(27),box[1]+dp(27)),(box[0]+dp(27),box[3]-dp(27)),(box[2]-dp(27),box[3]-dp(27))]:mandala(cx,cy)
ar((W/2,box[1]+dp(30)),'سورة البقرة - الآية 4',25,GOLD)
# ayah centred vertically, Amiri Quran, letter colours visible
words=[('وَٱلَّذِينَ',None),('يُؤۡمِنُونَ',None),('بِمَآ',(179,157,219)),('أُنزِلَ',(234,128,252)),('إِلَيۡكَ',None),('وَمَآ',(179,157,219)),('أُنزِلَ',(234,128,252)),('مِن',None),('قَبۡلِكَ',(255,82,82)),('وَبِٱلۡأٓخِرَةِ',None),('هُمۡ',None),('يُوقِنُونَ','hl'),('﴿٤﴾',None)]
size=64;space=wid(' ',size,QURAN)
total=sum(wid(w,size,QURAN) for w,_ in words)+space*(len(words)-1)
x=W/2+total/2;y=box[1]+box_h/2-dp(16)
for w,c in words:
    ww=wid(w,size,QURAN)
    if c=='hl':
        d.rounded_rectangle([x-ww-8,y-44,x+8,y+48],radius=10,fill=YEL+(255,));ar((x,y),w,size,(0,0,0),QURAN,anchor='rm')
    elif c:
        ar((x,y),w,size,IVORY,QURAN,anchor='rm')
        # colour the rule letter slice (approx: middle third) over it
        layer=Image.new('RGBA',(W,H),(0,0,0,0));ld=ImageDraw.Draw(layer)
        ld.text((x,y),w,font=ImageFont.truetype(QURAN,size),fill=c+(255,),anchor='rm',direction='rtl',language='ar')
        mask=Image.new('L',(W,H),0);md=ImageDraw.Draw(mask)
        md.rectangle([x-ww*0.72,y-52,x-ww*0.28,y+56],fill=255)
        img.paste(layer,(0,0),Image.composite(layer.split()[3],Image.new('L',(W,H),0),mask));d=ImageDraw.Draw(img,'RGBA')
    else: ar((x,y),w,size,IVORY,QURAN,anchor='rm')
    x-=ww+space
# legend: ivory names, coloured squares, centred, clear of corners
LEG=[('همزة وصل',(207,216,220)),('لام شمسية',(176,190,197)),('حرف لا يُنطق',(207,216,220)),('مدّ طبيعي',(144,202,249)),('مدّ عارض للسكون',(100,181,246)),('مدّ جائز منفصل',(159,168,218)),('مدّ واجب متصل',(179,157,219)),('مدّ لازم',(240,98,146)),('غنّة',(255,171,64)),('إدغام بغنّة',(105,240,174)),('إدغام بلا غنّة',(105,240,174)),('إدغام شفوي',(77,208,225)),('إخفاء حقيقي',(234,128,252)),('إخفاء شفوي',(244,143,177)),('إقلاب',(38,198,218)),('قلقلة',(255,82,82))]
cols=8;inner=BOX_X1-BOX_X0-dp(116);cw=inner/cols;top=box[3]-dp(52)
for i,(name,col) in enumerate(LEG):
    right=BOX_X1-dp(58)-(i%cols)*cw;cy=top+(i//cols)*dp(17)
    d.rectangle([right-16,cy-7,right-2,cy+7],fill=col+(255,))
    ar((right-24,cy),name,20,IVORY,SANSB,anchor='rm')
img.save(OUT);print(OUT,img.size)
