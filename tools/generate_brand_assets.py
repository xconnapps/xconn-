#!/usr/bin/env python3
"""Generate xconn Noor Quran brand assets from Ali's exact xconn logo
(brand/xconn_original_source.jpg: white italic XCONN + yellow swoosh flattened on white).
Letters are cleanly recreated in matching italic block style guided by the faint
outlines; the yellow swoosh is extracted from the original pixels. A small
crescent/open-book motif is used only as a secondary accent in the icon."""
from PIL import Image, ImageDraw, ImageFilter, ImageFont
import math, os
import numpy as np

ROOT = os.path.join(os.path.dirname(__file__), '..')
RES = os.path.join(ROOT, 'app/src/main/res')
YOUR = os.path.expanduser('~/workspace/your_files')
GOLD=(217,180,91); GOLD_L=(243,210,122); IVORY=(245,239,224); IVORY_D=(233,221,192)
EMERALD=(6,52,38)
KUFIB='/usr/share/fonts/truetype/noto/NotoKufiArabic-Bold.ttf'
KUFIX='/usr/share/fonts/truetype/noto/NotoKufiArabic-ExtraBold.ttf'
SANSB='/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf'
SANS='/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf'
SANSAR='/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf'

def lerp(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))
def gradient(w,h,c1=(28,25,19),c2=(0,0,0)):
    small=Image.new('RGB',(128,128)); px=small.load()
    for y in range(128):
        for x in range(128): px[x,y]=lerp(c1,c2,(x+y)/254)
    return small.resize((w,h),Image.BICUBIC).convert('RGBA')
def glow(img,cx,cy,r,alpha=64):
    g=Image.new('RGBA',img.size,(0,0,0,0)); d=ImageDraw.Draw(g)
    d.ellipse([cx-r,cy-r,cx+r,cy+r],fill=(255,196,0,alpha))
    img.alpha_composite(g.filter(ImageFilter.GaussianBlur(max(8,r//3))))
def star4(d,cx,cy,r,color):
    d.polygon([(cx,cy-r),(cx+r*.34,cy-r*.34),(cx+r,cy),(cx+r*.34,cy+r*.34),
               (cx,cy+r),(cx-r*.34,cy+r*.34),(cx-r,cy),(cx-r*.34,cy-r*.34)],fill=color)
def ornament_pattern(img):
    """Faint gold eight-point-star lattice (static version of in-app animation)."""
    W,H=img.size; d=ImageDraw.Draw(img,'RGBA'); spacing=max(90,W//7)
    for row in range(-1,H//spacing+2):
        for col in range(-1,W//spacing+2):
            cx=col*spacing+(spacing//2 if row%2 else 0); cy=row*spacing; r=spacing*0.34
            for sq in range(2):
                pts=[]
                for i in range(4):
                    a=math.radians(sq*45+i*90+12)
                    pts.append((cx+r*math.cos(a),cy+r*math.sin(a)))
                d.polygon(pts,outline=(217,180,91,42),width=max(1,W//900))
            d.ellipse([cx-r*0.42,cy-r*0.42,cx+r*0.42,cy+r*0.42],outline=(217,180,91,36),width=max(1,W//900))
    return img

def crescent(img,cx,cy,cr,color=GOLD_L):
    mask=Image.new('L',(cr*2,cr*2),0); md=ImageDraw.Draw(mask)
    md.ellipse([0,0,cr*2,cr*2],fill=255)
    md.ellipse([int(cr*.55),int(-cr*.25),int(cr*2.45),int(cr*1.65)],fill=0)
    img.paste(Image.new('RGBA',(cr*2,cr*2),color+(255,)),(cx-cr,cy-cr),mask)

def reconstruct_xconn():
    """Transparent XCONN logo reconstructed from Ali's flattened-on-white file."""
    src=os.path.join(ROOT,'brand','xconn_original_source.jpg')
    if not os.path.exists(src):
        src=os.path.expanduser('~/workspace/user/files/1000487413_0_qmku.png')
    im=Image.open(src).convert('RGB'); a=np.asarray(im).astype(int)
    R,G,B=a[:,:,0],a[:,:,1],a[:,:,2]
    strength=np.clip(((R-B)-40)/140.0,0,1)*np.clip((255-B)/160.0,0,1)
    alpha=(strength*255).astype('uint8')
    box=(85,102,548,264)  # letter+swoosh bounds in original
    amask=Image.fromarray(alpha).crop(box)
    SS=4; W,H=amask.size[0]*SS,amask.size[1]*SS
    amask=amask.resize((W,H),Image.BICUBIC).filter(ImageFilter.GaussianBlur(2))
    amask=amask.point(lambda v:255 if v>190 else (0 if v<35 else v))
    # letters: matching extra-bold italic, fitted to outline bbox x92-538 y112-192
    tmp=Image.new('RGBA',(W,H),(0,0,0,0)); d=ImageDraw.Draw(tmp); size=100
    while True:
        f=ImageFont.truetype('/usr/share/fonts/truetype/noto/NotoSans-ExtraBoldItalic.ttf',size)
        bb=d.textbbox((0,0),'XCONN',font=f)
        if bb[2]-bb[0]>=W*0.985: break
        size+=10
    letters=Image.new('RGBA',(bb[2]-bb[0]+40,bb[3]-bb[1]+40),(0,0,0,0))
    ImageDraw.Draw(letters).text((20-bb[0],20-bb[1]),'XCONN',font=f,fill=IVORY+(255,))
    tx0,ty0,tx1,ty1=(92-85)*SS,(112-102)*SS,(538-85)*SS,(192-102)*SS
    letters=letters.resize((tx1-tx0,ty1-ty0),Image.LANCZOS)
    logo=Image.new('RGBA',(W,H),(0,0,0,0)); logo.alpha_composite(letters,(tx0,ty0))
    gp=np.zeros((H,W,4),dtype='uint8')
    for x in range(W):
        t=x/W; gp[:,x]=[255,int(198-42*t),int(10*t),255]
    logo.paste(Image.fromarray(gp),(0,0),amask)
    # tapered swoosh tail to original tip (536,253), joined under extracted swoosh
    d=ImageDraw.Draw(logo)
    pts=[((400-85)*SS,(241-102)*SS),((495-85)*SS,(249-102)*SS),((536-85)*SS,(253-102)*SS),
         ((495-85)*SS,(254-102)*SS),((400-85)*SS,(256-102)*SS)]
    # draw tail first would be better; redraw swoosh over join is unnecessary as colors match
    d.polygon(pts,fill=(252,172,2,255))
    return logo

XCONN=None
def xconn_logo():
    global XCONN
    if XCONN is None: XCONN=reconstruct_xconn()
    return XCONN

def draw_mark(img, x0,y0,x1,y1, mono=None):
    """Draw mark inside box on RGBA img. mono=(r,g,b) for silhouette."""
    w,h=x1-x0,y1-y0; s=min(w,h); ox=x0+(w-s)/2; oy=y0+(h-s)/2
    def P(x,y): return (ox+x*s, oy+y*s)
    gold = mono or GOLD; goldl = mono or GOLD_L; ivory = mono or IVORY; ivoryd = mono or IVORY_D
    d=ImageDraw.Draw(img,'RGBA')
    # mihrab arch
    pts=[]
    for i in range(49):
        t=i/48; ang=math.pi*(1-t)
        pts.append(P(0.5+0.30*math.cos(ang), 0.40-0.285*math.sin(ang)**0.85))
    d.line([P(0.20,0.845),P(0.20,0.40)]+pts+[P(0.80,0.40),P(0.80,0.845)],
           fill=gold+(150,),width=max(2,int(0.009*s)),joint='curve')
    crescent(img,int(P(0.485,0)[0]),int(P(0,0.245)[1]),int(0.072*s),goldl)
    d=ImageDraw.Draw(img,'RGBA')
    star4(d,P(0.605,0)[0],P(0,0.205)[1],0.027*s,ivory+(255,))
    def bar(p1,p2,width,color):
        d.line([p1,p2],fill=color+(255,),width=int(width))
        for p in (p1,p2): d.ellipse([p[0]-width/2,p[1]-width/2,p[0]+width/2,p[1]+width/2],fill=color+(255,))
    bw=0.098*s
    bar(P(0.335,0.375),P(0.665,0.655),bw,gold)
    bar(P(0.665,0.375),P(0.548,0.478),bw,ivory)
    bar(P(0.452,0.552),P(0.335,0.655),bw,ivory)
    cx,cy,r=P(0.5,0.515)[0],P(0.5,0.515)[1],0.050*s
    d.polygon([(cx,cy-r),(cx+r,cy),(cx,cy+r),(cx-r,cy)],
              fill=(mono+(255,)) if mono else EMERALD+(255,),
              outline=goldl+(255,),width=max(2,int(0.010*s)))
    # open book with gold cover edge
    def page(sign,color,dy=0.0):
        pts=[]
        for i in range(25):
            t=i/24; pts.append(P(0.5+sign*0.245*t, 0.725+dy-0.042*math.sin(t*math.pi*0.62)))
        pts.append(P(0.5+sign*0.245,0.800+dy))
        for i in range(24,-1,-1):
            t=i/24; pts.append(P(0.5+sign*0.245*t, 0.812+dy-0.042*math.sin(t*math.pi*0.62)))
        d.polygon(pts,fill=color+(255,))
    if not mono:
        page(-1,(176,138,62),0.018); page(1,(176,138,62),0.018)
    page(-1,ivory); page(1,ivoryd)
    d.line([P(0.5,0.725),P(0.5,0.812)],fill=(170,132,55,255) if not mono else mono+(255,),
           width=max(2,int(0.009*s)))
    return img

def rounded(img,radius):
    mask=Image.new('L',img.size,0); d=ImageDraw.Draw(mask)
    d.rounded_rectangle([0,0,img.size[0]-1,img.size[1]-1],radius=radius,fill=255)
    out=Image.new('RGBA',img.size,(0,0,0,0)); out.paste(img,(0,0),mask); return out

def spaced(draw,xy,text,font,fill,spacing=0,anchor='mm'):
    if spacing==0:
        draw.text(xy,text,font=font,fill=fill,anchor=anchor); return
    widths=[draw.textlength(ch,font=font) for ch in text]
    total=sum(widths)+spacing*(len(text)-1)
    x=xy[0]-total/2; y=xy[1]
    for ch,wd in zip(text,widths):
        draw.text((x+wd/2,y),ch,font=font,fill=fill,anchor='mm'); x+=wd+spacing

def paste_logo(img,cx,cy,width):
    logo=xconn_logo(); h=int(width*logo.size[1]/logo.size[0])
    img.alpha_composite(logo.resize((int(width),h),Image.LANCZOS),(int(cx-width/2),int(cy-h/2)))
    return h

def icon(size,wordmark=True):
    SS=4; S=size*SS
    img=gradient(S,S); glow(img,S//2,int(S*0.42),int(S*0.44),40); ornament_pattern(img)
    # subtle crescent + star accent above the real logo
    crescent(img,S//2,int(S*0.185),int(S*0.062),GOLD_L)
    d=ImageDraw.Draw(img,'RGBA'); star4(d,S*0.615,S*0.145,S*0.024,IVORY+(255,))
    paste_logo(img,S/2,S*0.47,S*0.88)
    d=ImageDraw.Draw(img)
    d.text((S/2,S*0.795),'نور القرآن',font=ImageFont.truetype(KUFIX,int(S*0.145)),
           fill=GOLD_L+(255,),anchor='mm',direction='rtl',language='ar')
    d.line([(S*0.30,S*0.905),(S*0.70,S*0.905)],fill=GOLD+(190,),width=max(2,int(S*0.008)))
    img=rounded(img,int(S*0.20))
    return img.resize((size,size),Image.LANCZOS)

def mark_transparent(size,pad=0.04):
    # square transparent lockup-ish mark: logo + Arabic (notification large icon / adaptive fg)
    SS=4; S=size*SS; img=Image.new('RGBA',(S,S),(0,0,0,0))
    crescent(img,S//2,int(S*0.20),int(S*0.055),GOLD_L)
    paste_logo(img,S/2,S*0.47,S*(1-2*pad))
    d=ImageDraw.Draw(img)
    d.text((S/2,S*0.76),'نور القرآن',font=ImageFont.truetype(KUFIX,int(S*0.135)),
           fill=GOLD_L+(255,),anchor='mm',direction='rtl',language='ar')
    return img.resize((size,size),Image.LANCZOS)

def lockup(w,h):
    SS=3; W,H=w*SS,h*SS; img=Image.new('RGBA',(W,H),(0,0,0,0))
    paste_logo(img,W/2,H*0.34,W*0.96)
    d=ImageDraw.Draw(img)
    d.text((W/2,H*0.80),'نور القرآن',font=ImageFont.truetype(KUFIX,int(H*0.34)),
           fill=GOLD_L+(255,),anchor='mm',direction='rtl',language='ar')
    return img.resize((w,h),Image.LANCZOS)

def banner(w,h):
    SS=3; W,H=w*SS,h*SS
    img=gradient(W,H,(30,26,18),(0,0,0)); glow(img,int(W*0.50),int(H*0.42),int(H*0.66),40); ornament_pattern(img)
    d=ImageDraw.Draw(img,'RGBA')
    for (x,y,r,a) in [(0.05,0.16,0.032,90),(0.95,0.14,0.026,80),(0.06,0.86,0.024,70),(0.94,0.86,0.030,80)]:
        star4(d,W*x,H*y,H*r,GOLD_L+(a,))
    crescent(img,int(W*0.5),int(H*0.135),int(H*0.052),GOLD_L)
    paste_logo(img,W/2,H*0.40,W*0.62)
    d=ImageDraw.Draw(img)
    d.text((W/2,H*0.735),'نور القرآن',font=ImageFont.truetype(KUFIX,int(H*0.21)),
           fill=IVORY+(255,),anchor='mm',direction='rtl',language='ar')
    tag='قراءة، استماع، بحث، مواقيت الصلاة'
    d.text((W/2,H*0.905),tag,font=ImageFont.truetype(SANSAR,int(H*0.075)),
           fill=(201,216,199,255),anchor='mm',direction='rtl',language='ar')
    return img.resize((w,h),Image.LANCZOS).convert('RGB')

def save(img,path):
    os.makedirs(os.path.dirname(path),exist_ok=True); img.save(path,optimize=True); print(path,img.size)

# launcher icons
for folder,size in [('mipmap-mdpi',48),('mipmap-hdpi',72),('mipmap-xhdpi',96),
                    ('mipmap-xxhdpi',144),('mipmap-xxxhdpi',192)]:
    save(icon(size),os.path.join(RES,folder,'ic_launcher.png'))
    save(icon(size),os.path.join(RES,folder,'ic_launcher_round.png'))
# adaptive foreground (mark only, safe-zone padding) + background handled by drawable xml
save(mark_transparent(432,pad=0.20),os.path.join(RES,'mipmap-xxxhdpi','ic_launcher_foreground.png'))
# header / popup logo
save(mark_transparent(256),os.path.join(RES,'drawable-xhdpi','logo_mark.png'))
save(mark_transparent(128),os.path.join(RES,'drawable','logo_mark.png'))
save(lockup(900,420),os.path.join(RES,'drawable-xhdpi','logo_lockup.png'))
save(lockup(450,210),os.path.join(RES,'drawable','logo_lockup.png'))
# TV banner
save(banner(640,360),os.path.join(RES,'drawable-xhdpi','banner.png'))
save(banner(320,180),os.path.join(RES,'drawable','banner.png'))
# notification small icon: white silhouette
for folder,size in [('drawable',48),('drawable-xhdpi',96)]:
    SS=4; S=size*SS; img=Image.new('RGBA',(S,S),(0,0,0,0))
    lg=xconn_logo(); lw=int(S*0.94); lh=int(lw*lg.size[1]/lg.size[0])
    white=Image.new('RGBA',lg.size,(255,255,255,255)); white.putalpha(lg.split()[3])
    img.alpha_composite(white.resize((lw,lh),Image.LANCZOS),((S-lw)//2,(S-lh)//2))
    save(img.resize((size,size),Image.LANCZOS),os.path.join(RES,folder,'ic_stat_logo.png'))

save(xconn_logo(),os.path.join(ROOT,'brand','xconn_logo_transparent.png'))
save(lockup(1350,630),os.path.join(ROOT,'brand','xconn_noor_lockup_transparent.png'))
# ---- previews for Ali ----
os.makedirs(YOUR,exist_ok=True)
# logo preview: icon + lockup on clean deep background
W,H=1600,1000; img=gradient(W,H,(30,26,18),(0,0,0)); glow(img,400,500,430,40); ornament_pattern(img)
img.alpha_composite(icon(600),(100,200))
paste_logo(img,1130,360,760)
d=ImageDraw.Draw(img)
d.text((1130,610),'نور القرآن',font=ImageFont.truetype(KUFIX,150),fill=IVORY+(255,),
       anchor='mm',direction='rtl',language='ar')
d.line([(830,730),(1430,730)],fill=GOLD+(200,),width=4)
d.text((1130,815),'شعار وهوية التطبيق',font=ImageFont.truetype(KUFIB,60),
       fill=(201,216,199,255),anchor='mm',direction='rtl',language='ar')
save(img.convert('RGB'),os.path.join(YOUR,'XconnNoorQuranTV-logo-preview.png'))
save(banner(1280,720),os.path.join(YOUR,'XconnNoorQuranTV-banner-preview.png'))
print('done')
