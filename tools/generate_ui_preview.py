#!/usr/bin/env python3
"""Design preview mock of home screen (NOT a device screenshot)."""
from PIL import Image, ImageDraw, ImageFont
import os
ROOT=os.path.join(os.path.dirname(__file__),'..')
lock=Image.open(os.path.join(ROOT,'brand','xconn_noor_lockup_transparent.png'))
KUFIB='/usr/share/fonts/truetype/noto/NotoKufiArabic-Bold.ttf'
KUFIX='/usr/share/fonts/truetype/noto/NotoKufiArabic-ExtraBold.ttf'
SANSAR='/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf'
W,H=1920,1080
def lerp(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))
small=Image.new('RGB',(128,128)); px=small.load()
for y in range(128):
 for x in range(128): px[x,y]=lerp((28,25,19),(0,0,0),(x+y)/254)
img=small.resize((W,H),Image.BICUBIC).convert('RGBA'); d=ImageDraw.Draw(img,'RGBA')
# ornament lattice (static frame of the animated pattern)
import math as _m
_sp=250
for _row in range(-1,7):
 for _col in range(-1,10):
  _cx=_col*_sp+(_sp//2 if _row%2 else 0); _cy=_row*_sp; _r=_sp*0.34
  for _sq in range(2):
   _pts=[(_cx+_r*_m.cos(_m.radians(_sq*45+_i*90+12)),_cy+_r*_m.sin(_m.radians(_sq*45+_i*90+12))) for _i in range(4)]
   d.polygon(_pts,outline=(217,180,91,40),width=2)
  d.ellipse([_cx-_r*.42,_cy-_r*.42,_cx+_r*.42,_cy+_r*.42],outline=(217,180,91,34),width=2)
GOLD=(243,210,122); IVORY=(245,239,224); MUT=(201,194,180)
def ar(xy,text,size,fill=IVORY,font=KUFIB,anchor='mm'):
    d.text(xy,text,font=ImageFont.truetype(font,size),fill=fill+(255,),anchor=anchor,direction='rtl',language='ar')
def card(box,fill=(20,18,13,235),outline=(107,87,38,255),width=2,r=26):
    d.rounded_rectangle(box,radius=r,fill=fill,outline=outline,width=width)
# header: logo right, prayer chip left
lw=330; lh=int(lw*lock.size[1]/lock.size[0])
img.alpha_composite(lock.resize((lw,lh),Image.LANCZOS),(W-70-lw,18)); d=ImageDraw.Draw(img,'RGBA')
ar((W-70-lw-30,95),'قراءة، استماع، بحث، مواقيت الصلاة',30,MUT,anchor='rm')
card([70,42,700,138]); ar((385,90),'الرياض، العصر بعد ساعتين و15 دقيقة',30,IVORY,SANSAR)
# nav pills (RTL right to left), first focused gold
items=['الرئيسية','السور','القرّاء','البحث','مواقيت الصلاة','المصادر','الإعدادات']
x=W-70
for i,it in enumerate(items):
    w=238; x-=w
    if i==0: card([x,205,x+w-14,285],fill=(232,201,122,255),outline=(247,227,161,255),r=40); ar((x+(w-14)/2,245),it,34,(7,35,26))
    else: card([x,205,x+w-14,285],r=40); ar((x+(w-14)/2,245),it,34,IVORY)
    x-=6
# hero
card([70,320,W-70,545],fill=(26,22,14,245),outline=(217,180,91,255),width=3,r=34)
lw=420; lh=int(lw*lock.size[1]/lock.size[0])
img.alpha_composite(lock.resize((lw,lh),Image.LANCZOS),(W-120-lw,335)); d=ImageDraw.Draw(img,'RGBA')
ar((W-170-lw,405),'الصلاة القادمة: العصر 3:18 م',50,GOLD,SANSAR,anchor='rm')
ar((W-170-lw,485),'بعد ساعتين و15 دقيقة، الرياض - أم القرى',32,IVORY,SANSAR,anchor='rm')
# prayer cards
names=[('الفجر','5:12 ص'),('الشروق','6:31 ص'),('الظهر','12:04 م'),('العصر','3:18 م'),('المغرب','5:42 م'),('العشاء','7:12 م')]
x=W-70
for i,(n,t) in enumerate(names):
    w=292; x-=w
    foc=(i==3)
    card([x,575,x+w-16,725],fill=(74,56,18,255) if foc else (20,18,13,235),
         outline=(255,196,0,255) if foc else (107,87,38,255),width=4 if foc else 2)
    ar((x+(w-16)/2,625),n,38,GOLD if foc else IVORY)
    ar((x+(w-16)/2,680),t,34,IVORY,SANSAR)
    x-=8
# verse panel
card([70,755,W-70,985])
ar((W-120,805),'آية اليوم',36,GOLD,anchor='rm')
ar((W-120,885),'«إِنَّ مَعَ الْعُسْرِ يُسْرًا»',52,IVORY,SANSAR,anchor='rm')
ar((W-120,950),'سورة الشرح، الآية 6',28,MUT,SANSAR,anchor='rm')
ar((90,H-28),'معاينة تصميم',24,(150,170,155),anchor='lm')
out=os.path.expanduser('~/workspace/your_files/XconnNoorQuranTV-ui-preview.png')
img.convert('RGB').save(out,optimize=True); print(out)
