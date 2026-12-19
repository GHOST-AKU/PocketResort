# Run from repository root with Python 3 and Pillow. Coordinates are 1000 times the normalized positions in BayChart.kt.
from PIL import Image,ImageDraw
from math import *
import random as R
R.seed(731)
scale=4
im=Image.new('RGBA',(1000*scale,1000*scale))
d=ImageDraw.Draw(im)
def pt(v):return tuple(round(x*scale) for x in v)
def line(points,c,w=1):d.line([pt(p) for p in points],c,round(w*scale),joint='curve')
def poly(points,c,b=None,w=1):
 d.polygon([pt(p) for p in points],c)
 if b:line(points+[points[0]],b,w)
def circle(x,y,r,c=None,b=None,w=1):
 d.ellipse(pt((x-r,y-r,x+r,y+r)),fill=c,outline=b,width=round(w*scale))
def offset(x,y,a,u,v):return (x+u*cos(a)-v*sin(a),y+u*sin(a)+v*cos(a))
def rect(x,y,w,h,a,c,b=None,s=1):
 poly([offset(x,y,a,u*w/2,v*h/2) for u,v in [(-1,-1),(-1,1),(1,1),(1,-1)]],c,b,s)
def loop(x,y,r,a=0,b=360,n=72):return [offset(x,y,radians(a+i*(b-a)/n),r,0) for i in range(n+1)]
ink='#122734'; pewter='#47606a';teal='#428c8f';surf='#86d4cb';chalk='#e7e6d9';white='#fffef0';dark='#233e47';fog='#a0b3b1';sage='#729d94';gold='#ffbd35';ochre='#a67638'
main=[(196,301),(229,279),(252,246),(277,236),(304,199),(312,172),(355,120),(407,106),(454,115),(483,146),(501,151),(554,121),(595,122),(653,144),(690,175),(702,208),(698,234),(671,261),(644,307),(674,362),(664,387),(699,427),(732,431),(782,458),(805,500),(790,573),(741,607),(693,617),(630,601),(598,566),(571,565),(547,600),(482,602),(427,573),(397,521),(367,505),(361,475),(312,439),(264,446),(215,426),(177,375),(177,343)]
east=[(756,263),(821,235),(882,269),(914,312),(904,385),(842,427),(760,410),(721,338)]
west=[(81,503),(116,459),(171,453),(211,471),(262,537),(265,608),(235,650),(182,673),(119,653),(81,610),(67,560)]
south=[(286,601),(365,563),(416,593),(476,621),(518,611),(565,626),(594,657),(661,667),(713,710),(711,776),(673,847),(600,862),(534,841),(502,792),(489,732),(452,716),(431,752),(369,766),(313,744),(285,704)]
land=[main,east,west,south]
def rock(x,y,r):
 return [offset(x,y,j*pi/14,R.uniform(.64,1)*r,0) for j in range(28)]
rocks=[rock(x,y,r) for x,y,r in [(763,724,20),(748,785,10),(788,739,8),(265,148,26),(292,132,13),(240,182,8),(454,801,16),(419,837,9),(221,720,12),(158,226,18),(138,237,7),(846,491,11)]]
for n,c in [(62,'#559a9f65'),(50,'#29576588'),(33,'#54b6b690'),(22,'#367e84aa'),(12,'#79c9c8ca'),(8,ink)]:
 for island in land+rocks:line(island+[island[0]],c,n)
for island in rocks:poly(island,sage,white,1.8)
for island in land:poly(island,fog,white,4)
def forest(x,y,r):
 for i in range(int(r*r*.08)):
  a=R.random()*2*pi;s=R.random()**.5*r
  u=x+cos(a)*s;v=y+sin(a)*s
  circle(u,v,R.uniform(2,6),R.choice([sage,'#629686','#46827c','#346c71']))
for x,y,r in [(349,194,39),(286,272,29),(549,208,47),(621,309,24),(408,346,67),(238,382,34),(421,477,32),(676,481,42),(752,528,29),(460,230,29),(552,406,58),(347,408,34),(501,562,22),(597,537,21)]:forest(x,y,r)
def road(ps,w=13):
 for color,z in [(pewter,w+4),(white,w),(fog,1.4)]:line(ps,color,z)
road([(181,578),(289,342),(399,187),(517,257),(610,204),(821,334)],11)
road([(611,205),(567,322),(624,414),(711,529),(602,540),(500,546),(417,398),(289,342)],17)
road([(144,565),(383,669),(600,758),(711,529)])
road([(400,188),(407,315),(417,398),(567,322)])
road([(263,410),(329,398),(420,447),(509,385),(621,455),(714,557)],7)
road([(376,672),(500,546),(437,437),(505,399),(572,324),(516,249)],9)
def blocks(x,y,w,h,a,n,m):
 rect(x,y,w,h,a,chalk,pewter,1.3)
 for i in range(n):
  for j in range(m):
   u,v=offset(x,y,a,((i+.5)/n-.5)*w,((j+.5)/m-.5)*h)
   rect(u,v,w/n-5,h/m-5,a,R.choice([dark,pewter,white,teal]),pewter,.7)
for args in [(474,189,90,46,.55,4,2),(328,253,72,41,-.95,3,2),(586,478,84,48,.92,4,2),(396,404,74,50,.4,3,2),(655,515,66,33,.94,3,2),(538,274,45,40,.47,2,2),(360,333,58,40,.44,3,2),(435,548,48,40,1.02,3,2),(684,576,62,19,.25,4,1),(231,322,45,61,.5,2,3)]:blocks(*args)
# topographic gardens and reflecting pools
for x,y,r in [(458,299,53),(576,383,36)]:
 for i in range(7):
  pts=[offset(x,y,a*.1,(r-i*6)*(1+.18*sin(.3*a)),0) for a in range(64)]
  poly(pts,sage if i<5 else teal,'#c0dbc1',1.4)
# terraced circular theatre and roof ribs
def hub(x,y,r,accent):
 for s,c in [(1,pewter),(.95,white),(.84,ink),(.67,chalk),(.59,accent),(.4,dark),(.29,accent)]:circle(x,y,r*s,c)
 for i in range(36):
  a=i*pi/18;line([offset(x,y,a,r*.69,0),offset(x,y,a,r*.81,0)],accent,2.2)
 for i in range(4):line(loop(x,y,r*1.08,10+i*90,62+i*90),white,3)
hub(289,342,73,gold)
hub(610,204,55,surf)
# club pools
for i in [-1,1]:
 a=.33+i*.37;x=399+36*i;y=188+11*i
 rect(x,y,47,94,a,white,dark,2)
 rect(x,y,36,70,a,teal,dark,2)
 for j in range(5):rect(*offset(x,y,a,0,j*13-27),29,2,a,surf)
circle(399,187,25,white,dark,2);circle(399,187,17,dark)
# hotel plan with signature crossed wings
circle(500,453,83,chalk,pewter,3)
for i in [-1,1]:
 a=.41+i*.57;u,v=offset(500,453,.41,36*i,0)
 rect(u,v,52,103,a,dark,ink,3)
 rect(u,v,39,90,a,white)
 for j in range(9):rect(*offset(u,v,a,0,9*j-36),30,6,a,pewter)
rect(500,453,79,30,.41,dark)
rect(500,453,64,16,.41,white)
circle(500,546,17,chalk,ink,2)
# piers
for j in range(3):
 a=.25;u,v=offset(786,529,a,54,35*(j-1))
 rect(u,v,114,6,a,white,ink,1)
 for k in range(4):
  u2,v2=offset(u,v,a,22*k-31,12)
  rect(u2,v2,8,17,a,chalk,ink,1)
  rect(u2,v2,4,10,a,teal)
for i in range(6):
 rect(*offset(711,529,.37,0,i*18-45),111,19,.37,white,ink,1.8)
 rect(*offset(711,529,.37,0,i*18-42),85,6,.37,pewter)
# excluded zones, distinct plans
for x,y,w,h,a in [(820,334,128,113,.39),(180,578,138,125,.39),(390,664,138,119,.39),(601,758,166,129,.39)]:
 rect(x,y,w+12,h+12,a,dark,ink,1.8)
 rect(x,y,w,h,a,'#4d554f',gold,2.5)
 for j in range(0,w+h,11):
  u=min(j,w);v=j-u
  line([offset(x,y,a,u-w/2,v-h/2),offset(x,y,a,max(0,j-h)-w/2,min(h,j)-h/2)],ochre,2.4)
 if x==601:
  for z,c in [(33,gold),(24,ink),(21,ochre)]:
   p=[offset(x,y,a,u+z*cos(radians(v)),z*sin(radians(v))) for u,first in [(35,-90),(-35,90)] for v in range(first,first+181,10)]
   poly(p,dark,c,3)
 elif x==820:
  for r in [38,32,23]:circle(x,y,r,dark,gold,2)
 else:
  for j in range(4):
   rect(*offset(x,y,a,-42+27*j,0),19,76,a,dark,ochre,2)
 for v in [-1,1]:
  for j in range(9):rect(*offset(x,y,a,w*(j/9-.44),v*h/2),7,5,a,ink)
# navigation buoys and ferries
for x,y,a in [(170,295,-.95),(152,315,-.95),(753,641,.47),(747,661,.47),(277,828,-1.12),(809,168,.27),(401,86,.4)]:
 poly([offset(x,y,a,u,v) for u,v in [(-13,-4),(8,-4),(15,0),(8,4),(-13,4)]],chalk,ink,1)
 rect(x,y,13,5,a,pewter)
im.resize((2000,2000),Image.Resampling.LANCZOS).save('app/src/main/res/drawable-nodpi/bay_atlas.webp',quality=97)
