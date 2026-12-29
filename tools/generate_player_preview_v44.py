#!/usr/bin/env python3
"""v1.10.44 player preview at REAL TV scale, worst case density
2.5 (1920x1080 = 768x432dp, like Ali's receiver photo): the ayah
rectangle is fitted to the measured panel so its bottom border
and the whole tajweed legend stay inside the one page, and the
yellow highlight hugs the word. Design preview, NOT a screenshot."""
from PIL import Image, ImageDraw, ImageFont
import math, os
ROOT=os.path.join(os.path.dirname(__file__),'..')
OUT=os.path.expanduser('~/workspace/your_files/XconnNoorQuranTV-ayah-box-preview.png')
SANS='/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf'
SANSB='/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf'
QURAN=os.path.join(ROOT,'app/src/main/assets/fonts/AmiriQuran-Regular.ttf')
W,H,D=1920,1080,2.5
def dp(v): return v*D
GOLD=(232,201,122);IVORY=(245,239,224);MUT=(201,194,180);YEL=(255,214,0);ORN=(201,162,75)
img=Image.new('RGB',(W,H),(5,5,5));d=ImageDraw.Draw(img,'RGBA')
def ar(xy,t,size,fill=IVORY,font=SANSB,anchor='mm'):
    d.text(xy,t,font=ImageFont.truetype(font,int(size)),fill=fill+(255,),anchor=anchor,direction='rtl',language='ar')
def wid(t,size,font=SANSB):
    return d.textlength(t,font=ImageFont.truetype(font,int(size)),direction='rtl',language='ar')
ar((W-24,20),'معاينة تصميم بمقاس تلفاز حقيقي وكثافة عالية - ليست لقطة جهاز',20,MUT,SANS,anchor='rm')
ar((W-36,58),'نور القرآن',36,GOLD,anchor='rm')
tabs=['الرئيسية','السور','القرّاء','البحث','الأذكار والأدعية','مواقيت الصلاة','بث مباشر','المصادر','الإعدادات']
tw=(W-72-8*10)/9;x=W-36
for i,label in enumerate(tabs):
    x-=tw; foc=i==1
    d.rounded_rectangle([x,84,x+tw,84+dp(36)],radius=14,fill=(245,179,1,255) if foc else (42,32,16,255),outline=(255,239,168,255) if foc else GOLD+(255,),width=3 if foc else 2)
    ar((x+tw/2,84+dp(18)),label,23,(0,0,0) if foc else IVORY);x-=10
px0,py0,px1,py1=24,196,W-24,H-18
d.rounded_rectangle([px0,py0,px1,py1],radius=26,fill=(16,14,10,255),outline=ORN+(255,),width=2)
for i in range(37):
    cx=px0+30+i*(px1-px0-60)/36
    d.ellipse([cx-4,py0-4,cx+4,py0+4],outline=ORN+(220,),width=2)
ar((W/2,py0+dp(20)),'أحمد محمد الجبالي - حفص عن عاصم - مرتل - السبيل - مصحف كامل - سورة البقرة',25,GOLD)
gy=py0+dp(36)
d.rounded_rectangle([px0+dp(40),gy,px1-dp(40),gy+6],radius=3,fill=(90,72,34,255))
d.rounded_rectangle([px1-dp(40)-220,gy,px1-dp(40),gy+6],radius=3,fill=YEL+(255,))
d.ellipse([px1-dp(40)-232,gy-6,px1-dp(40)-208,gy+12],fill=IVORY+(255,))
ar((W/2,gy+dp(14)),'139:08 / 0:38',21,MUT,SANS)
BOX_X0,BOX_X1=px0+dp(36),px1-dp(36)
buttons=[('السورة السابقة',False),('إيقاف مؤقت',True),('السورة التالية',False),('قراءة السورة',False),('ملء الشاشة: مفعّل',False),('ألوان التجويد: مفعّل',False),('المفضلة',False)]
gap=dp(4);bw=(BOX_X1-BOX_X0-gap*6)/7;by=gy+dp(24);bh=dp(34);x=BOX_X1
for label,foc in buttons:
    x-=bw
    d.rounded_rectangle([x,by,x+bw,by+bh],radius=12,fill=(255,239,168,255) if foc else (46,34,18,255),outline=(255,239,168,255) if foc else GOLD+(255,),width=3 if foc else 2)
    ar((x+bw/2,by+bh/2),label,21,(0,0,0) if foc else IVORY);x-=gap
# status lines reserved
ar((W/2,by+bh+dp(11)),'تتبّع تقريبي',19,MUT,SANS)
# ayah box FITTED: bottom inside panel with clear margin, legend inside
box_y=by+bh+dp(22); box_bot=py1-dp(10); box=[BOX_X0,box_y,BOX_X1,box_bot]; box_h=box_bot-box_y
d.rounded_rectangle(box,radius=22,fill=(20,18,14,255),outline=(107,87,38,255),width=2)
def zig(y):
    pts=[];xx=box[0]+dp(32);up=True
    while xx<box[2]-dp(32):
        pts.append((xx,y-5 if up else y+5));xx+=22;up=not up
    d.line(pts,fill=ORN+(200,),width=2)
def mandala(cx,cy,r=dp(18)):
    for rr in (r,r*.7,r*.42): d.ellipse([cx-rr,cy-rr,cx+rr,cy+rr],outline=ORN+(220,),width=2)
    for k in range(12):
        a=math.radians(k*30);d.line([cx+r*.42*math.cos(a),cy+r*.42*math.sin(a),cx+r*math.cos(a),cy+r*math.sin(a)],fill=ORN+(180,),width=2)
zig(box[1]+dp(14));zig(box[3]-dp(14))
for cx,cy in [(box[0]+dp(24),box[1]+dp(24)),(box[2]-dp(24),box[1]+dp(24)),(box[0]+dp(24),box[3]-dp(24)),(box[2]-dp(24),box[3]-dp(24))]:mandala(cx,cy)
ar((W/2,box[1]+dp(26)),'سورة البقرة - الآية 4',23,GOLD)
words=[('وَٱلَّذِينَ',None),('يُؤۡمِنُونَ',None),('بِمَآ',(179,157,219)),('أُنزِلَ',(234,128,252)),('إِلَيۡكَ',None),('وَمَآ',(179,157,219)),('أُنزِلَ',(234,128,252)),('مِن',None),('قَبۡلِكَ',(255,82,82)),('وَبِٱلۡأٓخِرَةِ','hl'),('هُمۡ',None),('يُوقِنُونَ',None),('﴿٤﴾',None)]
size=58;space=wid(' ',size,QURAN)
total=sum(wid(w,size,QURAN) for w,_ in words)+space*(len(words)-1)
x=W/2+total/2;y=box[1]+box_h/2-dp(18)
for w,c in words:
    ww=wid(w,size,QURAN)
    if c=='hl':
        # tight highlight: word height only, not a tall square
        d.rounded_rectangle([x-ww-6,y-34,x+6,y+38],radius=8,fill=YEL+(255,));ar((x,y),w,size,(0,0,0),QURAN,anchor='rm')
    elif c:
        ar((x,y),w,size,IVORY,QURAN,anchor='rm')
        layer=Image.new('RGBA',(W,H),(0,0,0,0));ld=ImageDraw.Draw(layer)
        ld.text((x,y),w,font=ImageFont.truetype(QURAN,size),fill=c+(255,),anchor='rm',direction='rtl',language='ar')
        mask=Image.new('L',(W,H),0);md=ImageDraw.Draw(mask)
        md.rectangle([x-ww*0.72,y-44,x-ww*0.28,y+48],fill=255)
        img.paste(layer,(0,0),Image.composite(layer.split()[3],Image.new('L',(W,H),0),mask));d=ImageDraw.Draw(img,'RGBA')
    else: ar((x,y),w,size,IVORY,QURAN,anchor='rm')
    x-=ww+space
LEG=[('همزة وصل',(207,216,220)),('لام شمسية',(176,190,197)),('حرف لا يُنطق',(207,216,220)),('مدّ طبيعي',(144,202,249)),('مدّ عارض للسكون',(100,181,246)),('مدّ جائز منفصل',(159,168,218)),('مدّ واجب متصل',(179,157,219)),('مدّ لازم',(240,98,146)),('غنّة',(255,171,64)),('إدغام بغنّة',(105,240,174)),('إدغام بلا غنّة',(105,240,174)),('إدغام شفوي',(77,208,225)),('إخفاء حقيقي',(234,128,252)),('إخفاء شفوي',(244,143,177)),('إقلاب',(38,198,218)),('قلقلة',(255,82,82))]
cols=8;inner=BOX_X1-BOX_X0-dp(92);cw=inner/cols;top=box[3]-dp(46)
for i,(name,col) in enumerate(LEG):
    right=BOX_X1-dp(46)-(i%cols)*cw;cy=top+(i//cols)*dp(20)
    d.rectangle([right-15,cy-7,right-2,cy+7],fill=col+(255,))
    ar((right-22,cy),name,22,IVORY,SANSB,anchor='rm')
img.save(OUT);print(OUT,img.size)
