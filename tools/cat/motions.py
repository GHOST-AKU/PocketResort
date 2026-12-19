"""Xiaoman / 小满. Animation keys are in source pixels. No interpolated bitmap scaling."""
from cat import *
import cat
def tag(x,y):
 # enamel chip, with the resort's diamond in the middle
 oval('o',x,y,6)
 oval('i',x,y,5)
 oval('q',x,y-1,5)
 for dx,dy in [(0,4),(0,-4),(4,0),(-4,0)]:box('z',x+dx-1,y+dy-2,x+dx,y+dy)
 oval('r',x,y-1,3)
 poly('z',x,y-3,x+2,y-1,x,y+1,x-2,y-1)
def floatpaw(x,y):
 oval('o',x,y,5,5)
 oval('w',x,y,4,4)
 for dx,dy in [(-2,-1),(0,-2),(2,-1)]:dot('b',x+dx,y+dy)
 oval('p',x,y+1,2,1)
def foot(a,b,c,d,far=False):
 x,y=d
 path=(*a,*b,*c,x,y-1)
 line('y',*path,width=8)
 line('e' if far else 'f',*path,width=6)
 if not far:line('g',a[0],a[1],b[0],b[1],c[0],c[1]-1,width=3)
 paw(x+1,y,far)
def trunk(x,y,u,v,w=10):
 # sloping spine and white belly
 for color,size,k in [('y',w,1),('f',w-1,1),('g',w-2,-1)]:
  line(color,x,y+k,u,v+k,width=size*2)
  oval(color,x,y+k,size)
  oval(color,u,v+k,size)
 poly('s',x,y+7,u-4,v+5,u+2,v+9,x+4,y+10)
 for i in (0,.35,.6):
  a,b=x+(u-x)*i,y+(v-y)*i
  poly('e',a-2,b-w+2,a+1,b-w+1,a+3,b-2,a,b-4)
 line('l',x-4,y-w+2,x+2,y-w+1)
def stride(t,run=False,loot=False):
 a=t*TAU
 z=cos(2*a)*(2 if run else .9)
 hip=-10,-17+z
 neck=9,-18+z
 def step(hind,far):
  p=a+(pi if far else 0)+(1.10 if hind else 0)
  dx=sin(p)*(8 if run else 5)
  dy=max(0,cos(p))*(7 if run else 4)
  x,y=hip if hind else neck
  u=x+dx+(2 if far else -1)
  foot((x,y),(x+dx*.35+(3 if hind else -2),y+6),(u+(-2 if hind else 1),-6-dy),(u,-2-dy-(1 if far else 0)),far)
 tail([(-13,-17+z),(-22,-21+z),(-27,-29+sin(a)*3),(-33,-34+cos(a)*4),(-36,-29+cos(a-.6)*4)])
 step(True,True);step(False,True)
 trunk(*hip,*neck)
 step(True,False)
 oval('f',-11+sin(a+1),-14+z,7,6)
 line('e',-17,-17+z,-12,-15+z,-16,-14+z)
 step(False,False)
 bib(13,-24+z)
 collar(14,-18+z)
 dy=R(cos(2*a-.7)*(2 if run else 1))
 head(17,-29+dy,1 if loot else 2,'watch',1,-1 if z>0 else 0)
 if loot:tag(22,-17+dy)
def spring(n):
 # press, coil, push, reach, float, extend front paws for ground, cushion, settle
 x,y,u,v,h,k,f,g,r,s,b=(
 (-9,-15,8,-18,14,-30,11,-2,-9,-2,0),
 (-10,-13,8,-14,13,-25,12,-2,-12,-2,2),
 (-12,-11,6,-12,12,-22,13,-2,-14,-2,4),
 (-10,-12,8,-19,14,-31,16,-6,-13,-2,0),
 (-9,-15,8,-24,16,-36,21,-13,-19,-2,-5),
 (-9,-16,9,-21,18,-32,26,-14,-21,-7,-6),
 (-8,-17,10,-17,18,-30,24,-10,-14,-10,-2),
 (-7,-20,11,-15,18,-27,22,-5,-6,-9,3),
 (-9,-21,9,-14,17,-25,19,-2,-7,-10,5),
 (-10,-16,8,-12,15,-23,16,-2,-11,-5,5),
 (-10,-11,7,-11,13,-21,14,-2,-11,-2,4),
 (-10,-14,8,-15,14,-27,11,-2,-11,-2,1),
 (-10,-17,9,-18,16,-30,10,-2,-10,-2,0))[n]
 tail([(x,y),(-20,y-2-b),(-29,-20-b*2),(-36,-21-b*3)])
 for far in (True,False):
  d=5 if far else 0
  foot((x,y),(x+3,y+5),(r-d-2,s-5),(r-d,s),far)
  foot((u,v),(u+1,v+6),(f+d-2,g-3),(f+d,g),far)
  if far:trunk(x,y,u,v)
 oval('f',x,y+2,7,7)
 line('e',x-5,y-1,x,y,x-4,y+1)
 collar(h-4,k+12)
 head(h,k,1,'blink' if n in (2,10) else 'watch',1,-4 if 4<=n<=6 else 0)
def loaf(t,mood='sleep',stretch=0,dy=0,curl=False):
 z=sin(TAU*t)
 back=-11-R(stretch*4)
 hip=-11-R(stretch*11)+dy
 tail([(back,hip),(-25,hip-1),(-32,hip-1+z*2),(-36,hip-5+z*4-stretch*10)])
 if stretch:
  foot((back,hip), (back+2,hip+7),(-20,-7),(-19,-2),True)
 paw(-18,-2,True); paw(15+R(stretch*13),-2,True)
 trunk(back,hip,8,-10)
 if stretch:
  line('y',7,-7,18+stretch*12,-4,width=7)
  line('f',7,-8,18+stretch*12,-5,width=5)
 paw(11+R(stretch*12),-2)
 oval('f',-13,hip+3,7,6)
 line('e',-18,hip-1,-12,hip,-16,hip+1,width=2)
 head(8,-16+dy,1 if stretch else 0,mood,0,2 if z>.8 else 0,1 if curl else 0)
 if curl:
  tail([(-21,-10),(-16,-5),(-8,-4),(1,-4),(8+z*2,-6)],4)
 elif not stretch:paw(0,-2)
def settle(t):
 s=(1-cos(pi*t))/2
 tail([(-8,-9),(-20,-5),(-28,-9),(-30,-19+s*10),(-34,-23+13*s)])
 trunk(-10,-13+2*s,4,-18+8*s)
 paw(-13,-2,True);paw(10+s*5,-2);paw(-3+s*3,-2)
 bib(4,-23+8*s)
 collar(5,-18+s*11)
 head(2+6*s,-31+15*s,0,'blink' if .4<s<.7 else 'watch',0,-1)
def peer(t,dy,mood='watch',look=0,loot=False):
 head(0,-13+dy,0,mood,look,3 if t>.7 else 0,1 if t>.45 else 0)
 for e in (-1,1):
  p=1 if e==1 and dy>1 else 0
  paw(e*13,-1+p)
 if loot:tag(0,-1+dy)
def lift(t):
 a=t*TAU
 tail([(-3,-14),(-15,-8),(-21,-3),(-25+sin(a)*6,6),(-20+sin(a)*7,12)])
 oval('y',0,-17,12,18);oval('g',0,-18,11,17)
 for sg in (1,-1):
  x=sg*6+sin(a)*3
  foot((sg*7,-9),(x,-5),(x,1),(x-sg,5+sin(a)*2))
 bib(0,-23)
 collar(0,-19)
 for sg in (-1,1):
  x=sg*13+sin(a+.8)*2
  foot((sg*8,-18),(sg*12,-14),(x,-11),(x,-7+sin(a)*2))
 head(0,-33,0,'alert',0,3,1)
def roll(t):
 s=sin(t*pi)
 z=sin(TAU*t)
 tail([(-7,-11),(-17,-7),(-29,-6),(-33,-10),(-32+z*4,-16)])
 for dx in (-15,3):foot((dx,-9),(dx,-15),(dx+2,-18),(dx+5,-23-s*2),True)
 trunk(-14,-11,9,-12)
 oval('w',-2,-13,14,8)
 for x in (-12,1):
  dx=sin(t*TAU*2+x)*3
  line('y',x,-9,x+dx,-17,width=8)
  line('f',x,-10,x+dx,-17,width=6)
  floatpaw(x+dx,-20-s*4)
 # a rolling head on a separate pivot; the spine and kicking feet remain articulated
 body=cat.im
 begin()
 head(0,-16,0,'joy',0,-1)
 face=cat.im.rotate(-R(s*105),resample=Image.Resampling.NEAREST,center=pt(0,-16))
 body.alpha_composite(face,(18,-R(s*3)))
 cat.im=body
 cat.draw=ImageDraw.Draw(body)
def pose(key,i,n):
 t=i/n
 w=TAU*t
 dy=R(sin(w-.6)*.8)
 begin()
 if key in ('sit','sill','blink','back','observe','perk','smile','touch','nod','yawn','turn','wash','gift'):
  mood='watch'
  turn=3 if key=='back' else 0
  tilt=pawUp=dx=look=0
  twitch=2 if i==3 else -1 if i==4 else 0
  if key=='blink':mood=['watch','squint','blink','blink','squint','watch'][i]
  if key=='observe':
   turn=[0,0,1,1,1,1,1,0][i];look=1;dx=turn*2;tilt=turn
  if key=='perk':mood='alert';tilt=1;dy-=1;look=1
  if key=='turn':
   turn=[0,1,2,2,3,3][i];dy=[0,1,2,1,1,0][i]
  if key=='smile':mood='joy';dy+=1
  if key=='touch':
   tilt=[0,-1,-2,-2,-2,-1,0,0][i];dx=tilt;dy+=2 if i in (1,2,3) else 0
   twitch= -4 if i in (1,2) else 0
   mood=['squint','content','content','joy','joy','content','wink','watch'][i]
  if key=='nod':mood='wink' if i in (1,2,3,4,5) else 'sleep';dy+=2
  if key=='yawn':
   mood=['squint','blink','meow','yawn','yawn','yawn','yawn','blink','squint','watch'][i]
   dy=[2,2,1,-2,-3,-3,-2,3,3,1][i]
   twitch=-4 if 2<i<7 else 0
  if key=='wash':
   pawUp=[1,4,9,13,15,14,13,15,16,20,24,26,24,20,15,11,5,1][i]
   mood='clean' if i in (3,4,6,7) else 'blink' if i in range(8,15) else 'squint'
   tilt=-1 if i in range(8,15) else 1
   dy=2 if i in range(3,9) else -1
  seat(t,turn,mood,look,twitch,tilt,dy,pawUp,key=='sill',dx)
  if key=='gift':tag(2,-19+dy)
 elif key in ('walk','run','carry'):stride(t,key=='run',key=='carry')
 elif key=='jump':spring(i)
 elif key in ('loaf','sleep','stretch','wake'):
  sn=[0,.13,.38,.7,.95,1,1,1,1,.86,.64,.34,.12,0][i] if key=='stretch' else 0
  mood='watch' if key=='loaf' else 'wink' if key=='wake' else 'sleep'
  loaf(t,mood,sn,dy,key in ('sleep','wake'))
 elif key in ('peek','peekgift'):peer(t,dy,'blink' if i==6 else 'watch',1 if i<4 else 0,key=='peekgift')
 elif key=='settle':settle(i/(n-1))
 elif key=='lift':lift(t)
 elif key=='roll':roll(i/(n-1))
 else:raise ValueError(key)
 return outlined()
counts=dict(sit=12,sill=12,blink=6,observe=8,turn=6,back=10,perk=6,smile=8,touch=8,nod=7,yawn=10,wash=18,walk=12,run=12,jump=13,peek=10,loaf=10,sleep=12,wake=6,stretch=14,roll=14,lift=10,carry=12,gift=8,peekgift=10,settle=7)
if __name__=='__main__':
 atlas=Image.new('RGBA',(16*SIZE,((sum(counts.values())+15)//16)*SIZE))
 offset=0
 kt='''// Generated by tools/cat/motions.py. Art origin (44, 60) at the front paws.
package app.swiss.baccarat

internal enum class CatPose(val cell: Int, val count: Int) {
'''
 proofs=[]
 palette(0)
 for key,n in counts.items():
  kt+=f'    {key.upper()}({offset}, {n}),\n'
  for i in range(n):
   tile=pose(key,i,n)
   a,b,c,d=tile.getbbox()
   if a<1 or c>87 or b<1 or d>87:print('edge',key,i,a,b,c,d)
   atlas.paste(tile,(offset%16*SIZE,offset//16*SIZE))
   if i in [0,n//2]:proofs.append(tile)
   offset+=1
 src=Path(__file__).resolve().parents[2]/'app/src/main'
 dst=src/'res/drawable-nodpi'
 dst.mkdir(exist_ok=True,parents=True)
 atlas.save(dst/'living_cat.png',optimize=True)
 (src/'java/app/swiss/baccarat/CatPose.kt').write_text(kt+'}\n')
 sheet(proofs,8,scale=2).save(OUT/'poses.png')
 sheet([pose(k,i,counts[k]) for k in ['walk','jump','wash','roll'] for i in range(0,counts[k],2)],7,scale=2).save(OUT/'motion.png')
 # Keep each coat in its own atlas so only one needs to be decoded at runtime.
 for idx,name in [(1,'indigo'),(2,'cream')]:
  palette(idx)
  offset=0
  for key,n in counts.items():
   for i in range(n):
    atlas.paste(pose(key,i,n),(offset%16*SIZE,offset//16*SIZE))
    offset+=1
  atlas.save(dst/f'living_cat_{name}.png',optimize=True)
