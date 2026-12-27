#!/usr/bin/env python3
"""Animated GIF preview of gold ornament motion + popup card (design preview)."""
from PIL import Image, ImageDraw, ImageFont
import math, os
ROOT=os.path.join(os.path.dirname(__file__),'..')
lock=Image.open(os.path.join(ROOT,'brand','xconn_noor_lockup_transparent.png'))
KUFIB='/usr/share/fonts/truetype/noto/NotoKufiArabic-Bold.ttf'
SANSAR='/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf'
W,H=960,540; frames=[]
def star(d,cx,cy,r,rot,alpha):
    for sq in range(2):
        pts=[(cx+r*math.cos(math.radians(rot+sq*45+i*90)),cy+r*math.sin(math.radians(rot+sq*45+i*90))) for i in range(4)]
        d.polygon(pts,outline=(217,180,91,alpha),width=1)
    d.ellipse([cx-r*.42,cy-r*.42,cx+r*.42,cy+r*.42],outline=(217,180,91,alpha),width=1)
for f in range(36):
    t=f/36*2*math.pi
    img=Image.new('RGBA',(W,H),(5,5,5,255)); d=ImageDraw.Draw(img,'RGBA')
    spacing=118; dx=math.sin(t)*8; dy=math.cos(t)*6
    for row in range(-1,7):
        for col in range(-1,10):
            cx=col*spacing+(spacing//2 if row%2 else 0)+dx; cy=row*spacing+dy
            alpha=int(34+20*(0.5+0.5*math.sin(t*2+col*1.7+row*2.3)))
            star(d,cx,cy,spacing*0.34,math.degrees(t)*0.12*((col+row)%2*2-1),alpha)
    for (cx,cy) in [(0,0),(W,0),(0,H),(W,H)]:
        star(d,cx,cy,86,math.degrees(t)*0.08,80)
    # popup card center
    d.rounded_rectangle([230,120,730,430],radius=28,fill=(16,14,10,242),outline=(217,180,91,255),width=3)
    lw=330; lh=int(lw*lock.size[1]/lock.size[0])
    img.alpha_composite(lock.resize((lw,lh),Image.LANCZOS),(480-lw//2,138)); d=ImageDraw.Draw(img,'RGBA')
    d.text((480,330),'حان وقت صلاة العصر',font=ImageFont.truetype(KUFIB,40),fill=(243,210,122,255),anchor='mm',direction='rtl',language='ar')
    d.text((480,385),'معاينة متحركة للزخارف الذهبية',font=ImageFont.truetype(SANSAR,24),fill=(220,214,200,255),anchor='mm',direction='rtl',language='ar')
    frames.append(img.convert('P',palette=Image.ADAPTIVE,colors=128))
out=os.path.expanduser('~/workspace/your_files/XconnNoorQuranTV-animation-preview.gif')
frames[0].save(out,save_all=True,append_images=frames[1:],duration=90,loop=0,optimize=True)
print(out,os.path.getsize(out))
