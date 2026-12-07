#!/usr/bin/env python3
"""Draw the original 'Ocean Drive after dark' artwork. No stock or game art."""
from PIL import Image, ImageDraw
import math, random
from pathlib import Path

W,H=1080,648
rng=random.Random(61086)
im=Image.new("RGB",(W,H))
px=im.load()
stops=[(0,(20,10,47)),(.24,(61,17,82)),(.48,(150,35,88)),(.64,(220,63,104)),(.72,(31,17,56)),(1,(8,10,29))]
for y in range(H):
 p=y/H
 for i in range(len(stops)-1):
  a,c=stops[i]; b,d=stops[i+1]
  if p<=b:
   t=(p-a)/(b-a)
   base=tuple(round(u+(v-u)*t) for u,v in zip(c,d)); break
 for x in range(W):
  n=rng.choice((-2,-1,0,0,1,2))
  spotlight=math.exp(-(((x-774)/365)**2+((y-282)/182)**2))*.28
  px[x,y]=tuple(max(0,min(255,int(v+(col-v)*spotlight+n))) for v,col in zip(base,(255,109,107)))
d=ImageDraw.Draw(im, 'RGBA')
# Far shore and low clouds, cut with their own clear horizon silhouettes.
for i in range(10):
 y=92+i*24+rng.randint(-2,5)
 x=rng.randint(270,930)
 d.line((x,y,x+rng.randint(34,192),y),fill=(255,127,171,22),width=rng.randint(1,3))
sun=(604,99,977,473)
mask=Image.new('L',(W,H)); s=ImageDraw.Draw(mask); s.ellipse(sun,fill=255)
for y,ht in [(268,2),(288,4),(310,5),(329,7),(348,8),(368,11),(388,13),(411,14),(438,16)]:
 s.rectangle((0,y,W,y+ht),fill=0)
sunimg=Image.new("RGB",(W,H)); sd=ImageDraw.Draw(sunimg)
for y in range(99,474):
 t=(y-99)/375; sd.line((604,y,977,y),fill=(255,round(200-99*t),round(109+38*t)))
im.paste(sunimg,(0,0),mask)
d=ImageDraw.Draw(im,'RGBA')
d.polygon([(0,485),(105,455),(218,458),(309,435),(411,448),(525,424),(723,420),(824,421),(981,416),(1080,437),(1080,H),(0,H)],fill=(10,12,32))
# Skyline. Taller buildings break the sun curve, with sparse rows of windows.
for x in range(455,1003,15):
 w=rng.randint(12,30); h=rng.randint(20,86)
 if x%4==0:h+=22
 end=453+rng.randint(-9,6)
 d.rectangle((x,end-h,x+w,end),fill=(18,12,36))
 if rng.random()<.25:
  d.rectangle((x+3,end-h-6,x+w-6,end-h),fill=(18,12,36))
 for wy in range(end-h+7,end-6,8):
  for wx in range(x+3,x+w-2,6):
   if rng.random()<.42:d.line((wx,wy,wx+2,wy),fill=rng.choice([(255,167,132,165),(235,79,151,160),(109,231,223,143)]),width=2)
# Reflections across the bay and a foreground causeway.
for i in range(155):
 y=rng.randint(453,608); x=int(rng.gauss(791,166)); n=rng.randint(5,56)
 d.line((x-n,y,x+n,y),fill=rng.choice([(255,104,138,40),(117,227,229,34),(218,85,196,42),(246,158,138,25)]),width=1+(i%7==0))
d.polygon([(0,558),(591,459),(752,453),(132,648),(0,648)],fill=(16,16,39))
d.line([(0,559),(590,459),(750,453)],fill=(37,197,221,112),width=2)
d.line([(120,648),(749,454)],fill=(245,88,168,105),width=3)
for a in [0,.16,.34,.52,.68,.82,.93]:
 d.line((41+670*a,624-170*a,69+657*a,616-162*a),fill=(252,188,137,int(190-131*a)),width=max(2,int(5-4*a)))
# Palm stems and individually curved leaflets, not stock icons.
def palm(x,y,h,lean):
 top=(x+lean,y-h); pts=[]
 for n in range(31):
  f=n/30; pts.append((round(x+lean*(f**1.5)),round(y-h*f)))
 d.line(pts,fill=(8,9,27),width=max(8,int(h/31)))
 for degrees,reach in [(-153,.34),(-123,.29),(-85,.27),(-46,.29),(-22,.37),(8,.36),(36,.24),(156,.30)]:
  angle=math.radians(degrees); length=h*reach
  tx,ty=top; main=[]
  ca,sa=math.cos(angle),math.sin(angle)
  for n in range(20):
   f=n/19; main.append((tx+ca*length*f,ty+sa*length*f+length*.53*f*f))
  d.line(main,fill=(8,9,27),width=max(3,int(h/100)))
  for n in range(2,18):
   ax,ay=main[n]; f=n/19
   br=length*.22*math.sin(math.pi*f)**.7
   for sign in (-1,1):
    ex=ax+ca*br*.6-sa*br*sign
    ey=ay+sa*br*.6+ca*br*sign+br*.45
    d.line([(ax,ay),(ax+(ex-ax)*.61,ay+(ey-ay)*.36),(ex,ey)],fill=(8,9,27),width=max(2,int((1-f)*h/82)))
 d.ellipse((top[0]-6,top[1]-6,top[0]+6,top[1]+6),fill=(8,9,27))
palm(1060,625,479,-48)
palm(934,621,282,13)
palm(470,494,122,-17)
# Left window tint gives space to the native logotype, bottom fade seats the receiver.
t=Image.new('RGBA',(W,H))
ov=t.load()
for y in range(H):
 for x in range(W):
  left=(1-min(1,x/715))**1.7
  foot=max(0,(y/H-.76)/.24)
  ov[x,y]=(11,8,27,int(min(.89,left*.72+foot*.44)*255))
im=Image.alpha_composite(im.convert('RGBA'),t).convert("RGB")
out=Path(__file__).resolve().parents[1]/"app/src/main/res/drawable-nodpi/ocean_after_dark.webp"
im.save(out,"WEBP",quality=87,method=6)
