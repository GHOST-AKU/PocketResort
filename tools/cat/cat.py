"""Original Pocket Resort pixel puppets. Run with Python 3 + Pillow.
Art is keyed to the surface under the front paws, not to the centre of the bitmap.
"""
from math import sin, cos, pi, floor
from pathlib import Path
from PIL import Image,ImageDraw,ImageFilter,ImageFont
import sys
OUT=Path(sys.argv[1]) if len(sys.argv)>1 else Path('proofs')
OUT.mkdir(exist_ok=True,parents=True)
SIZE=88
X,Y=44,60
TAU=pi*2
def col(s):return tuple(bytes.fromhex(s))+(255,)
base=dict(o='321f38',k='251c32',u='a65748',p='fa8780',r='c13949',b='de654f',c='fff7de',w='fffeee',s='eed2b7',h='ffc885',t='569d87',a='9ff2c7',m='a06f71',q='ffc339',z='fff698',v='ffffff',j='674454',d='46ada3')
variants=[
 dict(f='ed8840',g='ffb958',l='ffdf93',e='b74925',i='8f3325',y='713630',n='f7aa62'),
 dict(f='51517b',g='79799a',l='ababc5',e='343054',i='291f41',y='2a2037',n='414060',a='ffec95',t='d99743'),
 dict(f='ffd599',g='ffefd1',l='ffffff',e='df7939',i='884132',y='4f3845',n='c78966',a='84ddea',t='438aab')]
def palette(idx):
 global C,breed
 breed=idx
 C={k:col(v) for k,v in (base|variants[idx]).items()}
palette(0)
def R(x):return floor(x+.5)
def pt(x,y):return X+R(x),Y+R(y)
def begin():
 global im,draw
 im=Image.new('RGBA',(SIZE,SIZE))
 draw=ImageDraw.Draw(im)
def poly(color,*xy):
 draw.polygon([pt(x,y) for x,y in zip(xy[::2],xy[1::2])],C[color])
def line(color,*xy,width=1):
 draw.line([pt(x,y) for x,y in zip(xy[::2],xy[1::2])],C[color],width=width)
def dot(color,x,y):draw.point(pt(x,y),C[color])
def box(color,x,y,x2,y2):draw.rectangle((pt(x,y),pt(x2,y2)),C[color])
def oval(color,x,y,rx,ry=None):
 ry=rx if ry is None else ry
 draw.ellipse((pt(x-rx,y-ry),pt(x+rx,y+ry)),C[color])
def outlined():
 mask=im.getchannel("A")
 ink=Image.new("RGBA",im.size,C['o'])
 expand=mask.filter(ImageFilter.MaxFilter(3))
 ink.putalpha(expand)
 return Image.alpha_composite(ink,im)
def ear(x,y,sg,twitch,back):
 def P(color,*xy):
  p=[]
  for i,j in zip(xy[::2],xy[1::2]):p.extend([x+sg*i-twitch*sg*max(0,-j)/11,y+j+abs(twitch)*max(0,-j)/18])
  poly(color,*p)
 P('y',-7,-2,3,-12,5,-12,6,-8,6,2,4,6,-5,4)
 P('g',-5,-2,3,-11,5,-10,5,1,2,4)
 P('f',-4,-1,4,-9,4,2,-1,4)
 if not back:
  P('i',-3,0,3,-8,4,-1,3,3)
  P('p',-2,0,3,-6,2,3)
  P('c',-1,1,2,-2,2,1,4,0,1,4)
 if breed==1:P('k',0,-8,5,-16,4,-9)
def eye(x,y,sg,mood,look,narrow=False):
 if mood in ('joy','content'):
  line('k',x-3,y,x-2,y-1,x,y-2,x+2,y-1,x+3,y,width=2)
 elif mood in ('blink','dream','yawn','clean','sleep','left') or (mood=='wink' and sg<0):
  line('k',x-3,y,x-1,y+1,x+1,y+1,x+3,y)
  line('k',x-1,y+2,x+1,y+2)
 elif mood=='squint':
  line('k',x-3,y,x+3,y)
  box('k',x-2,y,x+2,y+1)
  line('a',x-1,y+2,x+1,y+2)
 else:
  w=2 if narrow else 3
  h=3 if mood=='alert' else 2
  oval('k',x,y,w,h+1)
  box('k',x-w,y-1,x+w,y+1)
  line('t',x-w+1,y+h,x+w-1,y+h)
  line('a',x-1,y+h+1,x+1,y+h+1)
  dot('t',x+w,y+1)
  box('v',x-1+look,y-h,x+look,y-h+1)
  dot('v',x+1+look,y+1)
def head(x,y,turn=0,mood='watch',look=0,twitch=0,tilt=0):
 """0 straight, 1 three-quarter, 2 profile, 3 rear."""
 global X,Y
 old=X,Y
 X,Y=pt(x,y)
 rear=turn==3
 for sg in [1,-1]:
  ex=10*sg
  if turn==1: ex-=2 if sg==1 else 1
  if turn==2: ex=4 if sg==1 else -9
  ear(ex,-6+tilt*sg,sg,twitch if sg==-1 else 0,rear)
 poly('n',-15,-4,-10,-9,-4,-11,5,-11,11,-9,15,-4,16,2,18,5,15,5,16,8,12,8,9,11,-8,11,-12,9,-16,8,-15,6,-18,6,-16,3)
 oval('f',0,0,15,11)
 oval('g',0,-2,14,9)
 line('l',-10,-8,-5,-10,4,-10,10,-8)
 for sg in [1,-1]:
  if sg>0 and turn==2:continue
  line('e',sg*14,-3,sg*10,-2,sg*13,-2,width=2)
  line('e',sg*15,1,sg*11,1,sg*13,2)
 a=[0,4,9,0][turn]
 if breed==2:
  poly('y',-15,-6,-12,-11,-9,-8,-6,-9,-3,-6,-3,-1,-6,4,-11,6,-14,4)
  poly('e',4,-8,11,-7,15,-3,14,2,9,4,4,0)
 else:
  for k in range(-1,2):
   sx=a+k*5
   if sx>12:continue
   sy=-10+abs(sx)//5
   poly('e',sx-2,sy,sx+1,sy,sx-k,sy+(5 if k==0 else 4),sx-k-1,sy+3)
   dot('l',sx-2,sy)
 if rear:
  for sg in [-1,1]:
   poly('e',sg*9,7,sg*5,4,sg*4,4,sg*5,8,sg*9,8)
  line('e',-2,10,0,6,2,10)
  X,Y=old
  return
 # cream blaze with scalloped cheeks
 nose=[0,5,13][turn]
 if turn==2:
  poly('s',-3,5,4,3,13,2,18,3,17,7,12,10,0,11,-6,9)
  poly('w',1,4,10,3,11,-2,14,0,14,3,18,3,16,7,10,9,3,9,-2,7)
  oval('s',-11,1,1,2)
 else:
  poly('s',-16,5,-8,3,nose,-1,12,3,17,5,14,6,15,8,8,10,5,12,-6,12,-12,9,-16,8,-13,6)
  poly('w',-16,5,-10,3,nose-4,2,nose-1,-3,nose,-4,nose+2,-1,nose+4,2,12,3,16,5,13,6,13,7,8,9,3,10,-5,10,-12,7,-11,6)
  if breed==1:poly('w',nose-2,-3,nose,-7,nose+2,-3,nose,2)
  if breed==2:line('w',nose-1,-7,nose+1,-4,nose,0,width=3)
 for sg in (-1,1):
  if sg==1 and turn==2:continue
  ex=6 if turn==2 else (nose+sg*7 if sg<0 else nose+sg*(6 if turn else 7))
  ey=tilt*sg
  eye(ex,ey,sg,mood,look,sg==1 and turn==1)
  line('c',ex-1,ey-5,ex+1,ey-5)
  bx=ex+sg*2
  if bx<14:
   line('p',bx-1,ey+4,bx+2,ey+4)
   dot('p',bx,ey+5)
  if turn!=2 or sg==-1:
   line('y',sg*13,5,sg*19,4)
   line('y',sg*12,7,sg*17,9)
 ny=4
 if turn==2:
  box('y',15,3,17,4)
  line('y',15,6,13,7,11,6)
 else:
  line('i',nose-1,ny,nose+1,ny)
  dot('y',nose,ny+1)
  if mood in ('yawn','meow','alert'):
   oval('y',nose,8,3 if mood=='yawn' else 2,4 if mood=='yawn' else 2)
   oval('p',nose,10 if mood=='yawn' else 9,2 if mood=='yawn' else 1,1)
  else:
   line('y',nose-3,6,nose-2,7,nose-1,7,nose,6,nose+1,7,nose+2,7,nose+3,6)
   if mood in ('clean','joy'):box('p',nose-1,8,nose+1,9)
 X,Y=old
def tail(points, size=4):
 # piecewise cubic through animated tail guide points
 dots=[]
 pts=points[:1]+points+points[-1:]
 for a,b,c,d in zip(pts,pts[1:],pts[2:],pts[3:]):
  for i in range(11):
   t=i/11
   dots.append(tuple(R(.5*(2*q+(r-p)*t+(2*p-5*q+4*r-s)*t*t+(3*q-p-3*r+s)*t**3)) for p,q,r,s in zip(a,b,c,d)))
 for i,(x,y) in enumerate(dots):
  h=i/len(dots)
  oval('o',x,y,size+1)
 for i,(x,y) in enumerate(dots):
  h=i/len(dots)
  bright,dark=('w','s') if h>.79 else ('e','i') if .58<h<.70 or .30<h<.42 else ('g','f')
  oval(dark,x,y,size)
  oval(bright,x,y-1,size-1)
  if h>.97:line('w',x-2,y-3,x+2,y-3)
def paw(x,y,back=False):
 oval('y',x,y-1,4,3)
 oval('s',x,y-1,4,2)
 oval('w' if not back else 's',x,y-2,3,2)
 line('m',x+1,y-1,x+1,y)
def bib(x,y):
 poly('s',x-10,y,x+10,y,x+7,y+7,x+6,y+12,x+3,y+11,x,y+15,x-5,y+11,x-7,y+13)
 poly('w',x-8,y,x+8,y,x+6,y+8,x+3,y+7,x,y+11,x-3,y+8,x-5,y+9)
def collar(x,y):
 line('o',x-10,y-2,x-4,y,x+5,y,x+9,y-2,width=5)
 line('r',x-10,y-2,x-4,y,x+5,y,x+9,y-2,width=3)
 line('p',x-6,y-2,x-3,y-1)
 poly('o',x,y-2,x+4,y+2,x,y+6,x-4,y+2)
 poly('q',x,y-1,x+3,y+2,x,y+5,x-3,y+2)
 box('z',x-1,y,x,y+2)
 dot('i',x+1,y+3)
def seat(t=0,turn=0,mood='watch',look=0,twitch=0,tilt=0,dy=0,pawUp=0,hanging=False,dx=0):
 sway=sin(t*TAU)
 if not hanging and turn!=3:
  tail([(-6,-7),(-19,-5),(-26,-10),(-25+sway*3,-18),(-29+sway*4,-24),(-33+sway*4,-23+sway*4)])
 oval('i',-3,-12,14,13)
 oval('f',-3,-13,14,12)
 oval('g',-3,-19+dy,12,12)
 for sg in (-1,1):
  line('e',-3+sg*12,-14,-3+sg*8,-13,width=2)
 oval('f',-12,-9,7,7)
 line('e',-17,-12,-13,-11,-16,-10,width=2)
 paw(-13,-2,True)
 if turn!=3:
  bib(3,-22)
  for x in (10,-3):
   if x<0 and pawUp:continue
   line('y',x-2,-10,x-2,-3,width=6)
   line('n',x-1,-11,x,-5,width=5)
   paw(x,-2)
  collar(4,-18+dy)
 else:
  line('e',-9,-17,0,-14,6,-17,width=2)
  line('e',-10,-12,-2,-10,5,-12,width=2)
  line('r',-10,-19,9,-19,width=3)
  tail([(-4,-5),(-14,-2),(-26,-7),(-31+sway*2,-16),(-26+sway*3,-21)])
 head(2+dx,-31+dy,turn,mood,look,twitch,tilt)
 if pawUp:
  x=-6+pawUp//2
  line('y',-6,-6,x,-7-pawUp,width=9)
  line('g',-6,-6,x,-7-pawUp,width=7)
  paw(x,-6-pawUp)
 if hanging:tail([(-13,-7),(-20,-3),(-22,7),(-23+sway*2,15),(-19+sway*4,19)])
def render(pos=0):
 begin()
 if pos==0:seat()
 if pos==1:seat(.3,1,'joy',pawUp=10)
 if pos==2:seat(.5,2)
 if pos==3:seat(.6,3)
 return outlined()
def sheet(sprites,cols,tile=88,scale=3):
 pic=Image.new('RGB',(cols*tile,((len(sprites)+cols-1)//cols)*tile),'#faf3e8')
 for i,img in enumerate(sprites):
  a,b=i%cols*tile,i//cols*tile
  ImageDraw.Draw(pic).rectangle((a,b,a+tile-1,b+tile-1),['#ffeac7','#71b9ae','#dac1c0','#849abb'][i%4])
  pic.paste(img,(a,b),img)
 return pic.resize(tuple(k*scale for k in pic.size),Image.Resampling.NEAREST)
if __name__=='__main__':
 samples=[]
 for idx in range(3):
  palette(idx)
  samples.extend(render(n) for n in range(4))
 sheet(samples,4).save(OUT/'casting.png')
