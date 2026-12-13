"""An evening on the bay. Scenery for the large windowsill at the Rewards Club."""
from PIL import Image,ImageDraw
from random import Random
from pathlib import Path
from math import pi,sin,cos
out=Path(__file__).resolve().parents[2]/'app/src/main/res/drawable-nodpi'
def harbour():
 r=Random(42)
 im=Image.new('RGB',(840,192))
 d=ImageDraw.Draw(im)
 def rect(x,y,w,h,c):d.rectangle((x,y,x+w-1,y+h-1),'#'+c)
 def stroke(c,*pts,w=1):d.line(pts,'#'+c,width=w)
 def poly(c,*pts):d.polygon(pts,'#'+c)
 def orb(x,y,h,c):d.ellipse((x-h,y-h,x+h,y+h),'#'+c)
 for y,c in [(0,'5c527d'),(9,'795b87'),(22,'9f6892'),(35,'bc7294'),(45,'d97d92'),(56,'f79286'),(68,'ffa57f'),(75,'ffbd82'),(85,'ffce8e'),(93,'ffe6a2')]:rect(0,y,840,192,c)
 for i in range(100):
  x,y=r.randrange(840),r.randrange(40)
  rect(x,y,1,1,'ffdebe')
  if not i%12:
   rect(x-1,y,3,1,'ffdebe');rect(x,y-2,1,5,'ffdebe')
 for size,c in [(27,'ffbc81'),(23,'ffd994'),(21,'fff5bd')]:orb(456,78,size,c)
 for i in range(35):
  x,y=r.randrange(840),r.randrange(34,85)
  if 411<x<490:continue
  w=r.randrange(8,48)
  c='ea8992' if y>55 else 'b76f91'
  rect(x-6,y+2,w+12,2,c);rect(x,y+1,w,2,c);rect(x+w//3,y-1,w//3,2,c)
  rect(x+5,y+4,w,1,'ffc08e' if y>55 else 'fe9898')
 rect(423,87,39,2,'ffbe84');rect(450,91,44,1,'ffbe84')
 for x,y in ((409,59),(402,55),(472,50),(478,46)):
  stroke('673e65',x-3,y-1,x,y+1,x+2,y-1)
 for rad,col in [(34,'cb7884'),(26,'a36482'),(18,'7d5376')]:
  for i in range(23):
   x=r.randrange(840)
   if 417<x<506:continue
   poly(col,x-50,106,x-16,100-rad*.4,x,100-rad*r.random(),x+48,107)
 for x in range(12,832,8):
  if 414<x<502:continue
  y=99-r.randrange(6,19 if 334<x<525 else 32)
  if x in (380,396,540,292):
   y-=16
   rect(x+3,y-12,1,18,'754971');rect(x+2,y-5,4,12,'754971')
   rect(x+3,y-13,1,1,'ffdd8f')
  c=r.choice(['734a70','74466a','654265'])
  rect(x,y,8,104-y,c);rect(x,y,8,1,'d97d80');rect(x,y,2,104-y,'a45c77')
  for j in range(y+2,99,4):
   for k in (1,5):
    if r.random()<.52:rect(x+k,j,2,2,r.choice(['ffbd79','ffc48d','df907e']))
 for y,c in [(102,'e98b8b'),(106,'c27c8b'),(113,'a56d8d'),(125,'866289'),(134,'695680'),(146,'4f466a')]:rect(0,y,840,190-y,c)
 for i in range(1200):
  x,y=r.randrange(840),r.randrange(103,152)
  rect(x,y,r.randrange(2,14),1,r.choice(['e38d91','ea9993','813c67','ffc383']) if y<126 else r.choice(['ae6e88','6a436c','705883']))
 for j in range(102,146,2):
  length=r.randrange(5,24)+(146-j)//6
  rect(456-length//2+r.randrange(-5,6),j,length,1,'ffedac' if j<126 else 'ffb98b')
 for x,y,w in [(415,113,7),(483,121,11),(316,124,14),(547,110,6)]:
  rect(x,y-w*2,1,w*2,'593f66')
  poly('ffe1a4',x+2,y-w*2+1,x+2,y-3,x+w-2,y-3)
  poly('ffb980',x-2,y-w-4,x-2,y-3,x-w+1,y-3)
  poly('50364f',x-w,y,x+w,y,x+w-4,y+3,x-w+3,y+3)
  rect(x-w//2,y+5,w,1,'f7a890')
 # painted iron balcony and twisted brass rails
 for x in range(0,840,24):
  for s in [-1,1]:
   stroke('442645',x,130,x+s*10,140,x,150,w=2)
   stroke('a95854',x,132,x+s*8,140,x,148)
  rect(x-2,129,4,25,'422944')
  rect(x,129,1,25,'bb6556')
 rect(0,127,840,4,'3d2944');rect(0,127,840,1,'ffbe75')
 for x in [250,332,508,590]:
  rect(x-3,116,7,42,'37233f')
  orb(x,115,5,'422544');orb(x,114,3,'af5957');orb(x+1,112,2,'ffb269')
  rect(x-4,120,9,2,'bc6a50')
 # palms framed by brocade curtains
 for a,b,sg in [(324,40,1),(510,31,-1),(242,23,1),(624,39,-1)]:
  stroke('36243e',a,b,a-9*sg,96,a+6*sg,162,w=8)
  stroke('b55860',a+sg*4,b,a-5*sg,96,a+10*sg,162,w=2)
  for i in range(11):
   angle=(i-5)*.53
   length=r.randrange(30,69)
   for j in range(length):
    v=j/length
    x=a+cos(angle)*j
    y=b+sin(angle)*j*.68+18*v*v
    band=int(7*sin(pi*v))
    stroke('3a2647',x,y,x-2,y+band-(3 if j%5==0 else 0),w=2)
    if j%7:rect(int(x),int(y),1,1,'68405d')
 for sg in [-1,1]:
  for x in range(0,246,48):
   u=420+sg*(143+x)
   rect(u-6,0,13,157,'35223e')
   rect(u-4,0,1,157,'b86b56')
   rect(u+4,0,1,157,'b86b56')
  for j in range(8):
   u=420+sg*(115+j*8)
   poly(['6f2f4a','a53e4c','43213f'][j%3],u,0,u+sg*46,84,u+sg*12,157,u+sg*86,157,u+sg*86,0)
   stroke('f08a5b',u,0,u+sg*46,84,u+sg*12,157)
  rect(420+(151 if sg>0 else -221),82,70,3,'ef9c54')
 for y,c in [(150,'36203a'),(152,'c66a53'),(153,'fc9b61'),(155,'d66b4d'),(159,'c1614b'),(164,'974153'),(166,'ffc57d'),(168,'63324a'),(171,'362339'),(176,'5c2c42'),(178,'8d434e'),(179,'44223b'),(188,'251e36')]:rect(0,y,840,192-y,c)
 for _ in range(75):rect(r.randrange(840),r.randrange(154,166),r.randrange(5,23),1,r.choice(['ae5044','ed9060']))
 for x in range(0,840,56):
  poly('a65a49',x,178,x+5,183,x,188,x-5,183)
  orb(x,183,1,'ffbd6e')
 im.save(out/'cat_harbour.png')
 im.crop((235,0,605,192)).resize((1110,576),0).save('/tmp/living/bay.png') if Path('/tmp/living').exists() else None
if __name__=='__main__':harbour()
