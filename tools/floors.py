"""Render original walkable hotel interiors on a 384 x 352 pixel grid.
Run python3 tools/floors.py with Pillow. No source bitmaps or network needed.
"""
from pathlib import Path
from math import sin,cos,pi
from random import Random
from PIL import Image,ImageDraw

OUT=Path(__file__).resolve().parents[1]/'app/src/main/res/drawable-nodpi'
ink='#17162e'
night='#262444'
brass='#a25c35'
gold='#ffbe51'
light='#fff1ad'
cream='#fff4df'
rose='#e53550'
wine='#84264b'
teal='#168d94'
mint='#83fddb'
wood='#894032'
stone='#dca580'
violet='#643b83'
blue='#3761a0'
W,H=384,352

def box(x,y,w,h,c,b=None):
    d.rectangle((x,y,x+w-1,y+h-1),c,b)

def line(x,y,x1,y1,c,w=1):
    d.line((x,y,x1,y1),c,w)

def oval(x,y,a,b,c,o=None):
    d.ellipse((x-a,y-b,x+a,y+b),c,o)

def poly(p,c,b=None):
    d.polygon(p,c,b)

def shine(x,y,c=light,r=3):
    line(x-r,y,x+r,y,c)
    line(x,y-r,x,y+r,c)
    box(x-1,y-1,3,3,cream)

def shadow(x,y,a,b):
    oval(x+2,y+1,a,b,shade)

def slab(x,y,w,h,top=gold,body=wood,depth=6):
    box(x,y,w,h+depth,ink)
    box(x+1,y+h,w-2,depth-1,body)
    line(x+2,y+h,x+w-3,y+h,brass)
    box(x+1,y+1,w-2,h-2,top)
    line(x+2,y+1,x+w-3,y+1,light)
    line(x+1,y+1,x+1,y+h-3,cream)

def carpet(x,y,w,h,color=wine,trim=gold,fill=rose):
    box(x,y,w,h,color,ink)
    box(x+2,y+2,w-4,h-4,None,trim)
    box(x+5,y+5,w-10,h-10,None,fill)
    for j in range(y+11,y+h-7,10):
        for i in range(x+10+(j//10%2)*5,x+w-8,10):
            line(i-1,j,i+1,j,fill)
            line(i,j-1,i,j+1,fill)
    for i in (x+4,x+w-5):
        for j in (y+4,y+h-5):
            poly([(i-3,j),(i,j-3),(i+3,j),(i,j+3)],trim)
            box(i,j,1,1,color)

def plant(x,y,large=False):
    shadow(x,y,11,4)
    for a,b,c in [(8,5,ink),(7,4,brass),(6,3,gold)]: oval(x,y-3,a,b,c)
    box(x-7,y-11,15,8,gold,ink)
    box(x-4,y-10,5,7,light)
    oval(x,y-11,8,4,wood,ink)
    if large:
        box(x-2,y-32,5,22,brass,ink)
        for j in range(y-32,y-10,4): line(x-1,j,x+1,j+1,gold)
    k=y-(32 if large else 14)
    r=19 if large else 11
    for dx,dy in [(0,-1),(-.65,-.8),(.75,-.78),(-1,-.28),(1,-.23),(-.85,.32),(.88,.4),(-.42,.57),(.28,.64)]:
        X=x+int(dx*r)
        Y=k+int(dy*r)
        m=(X+x)//2
        n=(Y+k)//2-5
        poly([(x,k),(m-4,n-1),(m+1,n-4),(X,Y-2),(X,Y+5),(m+3,n+3)],'#103b47',ink)
        line(x,k,m,n,'#16885e',4)
        line(m,n,X,Y,'#43c66c',3)
        line(x,k-2,m,n-2,'#93ea6d')
        line(m,n-2,X,Y-1,'#d9f774')

def wall(x,y,w):
    slab(x,y,w,5,cream,stone,10)
    line(x+1,y+9,x+w-2,y+9,brass)
    for i in range(x+3,x+w-3,10): box(i,y+6,3,7,light)
    line(x,y+15,x+w-1,y+15,shade,2)

def column(x,y):
    shadow(x,y,10,4)
    slab(x-9,y-8,19,7,cream,brass,3)
    box(x-6,y-32,13,27,stone,ink)
    box(x-4,y-32,6,26,cream)
    line(x-2,y-27,x-2,y-8,stone)
    slab(x-8,y-33,17,4,gold,brass,3)
    slab(x-10,y-37,21,6,cream,stone,3)

def lamp(x,y):
    shadow(x,y,5,2)
    oval(x,y-2,5,2,brass,ink)
    box(x-1,y-14,3,12,gold,ink)
    oval(x,y-18,5,6,gold,brass)
    oval(x-1,y-19,3,4,light,cream)
    shine(x,y-25,light,2)

def person(x,y,coat=rose,hair=wood):
    shadow(x,y,7,3)
    box(x-4,y-6,4,7,ink)
    box(x+1,y-6,4,7,ink)
    box(x-6,y-13,13,10,coat,ink)
    line(x,y-10,x,y-5,cream)
    box(x-6,y-7,2,3,stone)
    box(x+5,y-7,2,3,stone)
    oval(x,y-17,7,7,hair,ink)
    box(x-5,y-18,11,9,'#ffc589',ink)
    box(x-4,y-18,9,2,hair)
    box(x-3,y-15,1,3,ink)
    box(x+3,y-15,1,3,ink)
    box(x-4,y-12,2,1,'#ee8268')
    line(x-3,y-21,x,y-22,brass)
    if coat==rose:
        box(x-6,y-25,13,6,rose,ink)
        line(x-5,y-21,x+5,y-21,gold)
        box(x-1,y-24,3,3,light)

def seat(x,y,c=rose):
    shadow(x,y,9,4)
    oval(x,y-4,9,6,ink)
    oval(x,y-6,8,5,c)
    line(x-4,y-9,x+3,y-9,light)
    line(x-5,y-3,x+4,y-3,brass)

def sofa(x,y,n=3,c=rose):
    w=16*n
    slab(x,y,w,18,c,wine,5)
    for i in range(n):
        box(x+2+i*16,y+3,13,14,c,ink)
        line(x+3+i*16,y+6,x+13+i*16,y+6,light)
    for i in (x-2,x+w-3): slab(i,y+4,5,14,c,wood,4)

def desk(x,y,w):
    slab(x,y,w,15,brass,wood,11)
    box(x+2,y+2,w-4,9,'#cf7443')
    line(x+2,y+12,x+w-3,y+12,light,2)
    for i in range(x+5,x+w-6,7): box(i,y+16,3,7,gold)
    for i in [x+10,x+w-16]:
        box(i,y+1,10,6,cream,stone)
        line(i+2,y+3,i+6,y+3,blue)
    oval(x+w//2,y+5,5,3,ink)
    oval(x+w//2,y+3,4,4,gold,brass)
    shine(x+w//2,y-2,light,1)

def harbor(y,day=False):
    for j in range(y):
        color=(['#7264a0','#a581bf','#ff8a85','#ffae75','#ffd47b'] if not day else
               ['#388ace','#5badea','#7fcfff','#98f6ef','#a0f3fc'])[min(4,j*8//y)]
        line(0,j,383,j,color)
    oval(285,y//3,18,18,light)
    for i in range(19):
        x=rng.randrange(384)
        j=rng.randrange(y//2)
        line(x,j,x+rng.randint(4,22),j,cream if day else '#ffcf95')
    for x in range(0,384,8):
        h=rng.randint(3,17)
        box(x,y//2-h,9,h+1,'#785786' if not day else '#4485ad')
        for j in range(y//2-h+2,y//2,4): box(x+2,j,3,1,light)
    box(0,y//2+1,384,y//2,teal if day else '#545eaa')
    for i in range(220):
        x=rng.randrange(384)
        j=rng.randint(y//2+1,y)
        line(x,j,x+rng.randrange(2,15),j,light if abs(x-285)<15 else rng.choice([mint,blue,cream,teal]))
    for x in range(2,384,38):
        box(x,0,4,y,ink)
        box(x,0,1,y,gold)
    line(0,y-7,383,y-7,ink,3)
    line(0,y-8,383,y-8,gold)

def start(id,palette,sky=0):
    global im,d,rng,shade
    rng=Random(id)
    im=Image.new('RGB',(W,H),ink)
    d=ImageDraw.Draw(im)
    a,b,shade=palette
    if sky: harbor(sky,id in (1,8))
    for y in range(sky,338,12):
        for x in range(6,378,12):
            c=a if (x//12+y//12)%2 else b
            box(x,y,12,12,c)
            box(x,y,2,2,shade)
    for x in (0,373):
        slab(x,sky,11,334-sky,wood,brass,6)
        box(x+4,sky,2,334-sky,gold)
    wall(0,sky,384)
    for x in (15,360):
        for y in range(sky+16,333,33):
            box(x,y,9,24,shade,brass)
            box(x+2,y+3,5,18,gold)
            box(x+3,y+4,3,16,light)
    for x in (16,368):
        for y in (sky+46,190,321): column(x,y)

def finish(name):
    wall(0,329,155)
    wall(229,329,155)
    slab(151,305,82,35,wood,ink,10)
    box(156,308,72,33,ink,gold)
    for x in (161,193):
        box(x,311,30,28,'#c17c40',brass)
        box(x+3,311,15,28,gold)
        line(x+4,311,x+4,338,light,2)
        for j in (317,329): line(x+6,j,x+23,j,brass)
    for i in range(3): line(153,342+i*3,230,342+i*3,stone)
    for x in (148,236): lamp(x,332)
    im.save(OUT/('floor_'+name+'.png'),optimize=True)

def fountain(x,y):
    shadow(x,y,53,28)
    for a,b,off,c in [(52,27,0,ink),(51,27,-1,brass),(50,26,-4,cream),(46,23,-5,gold),(44,21,-6,blue),(42,19,-5,teal),(38,17,-5,'#2eccdf')]:
        oval(x,y+off,a,b,c)
    for i in range(90):
        t=rng.uniform(0,2*pi)
        r=rng.uniform(.52,.97)
        box(x+int(40*r*cos(t)),y-6+int(17*r*sin(t)),3,1,mint)
    for j in (0,1,2):
        a=26-j*8
        k=y-8-j*15
        box(x-5,k-15,11,15,gold,brass)
        oval(x,k,a,a//3,brass,ink)
        oval(x,k-3,a,a//3,light)
        oval(x,k-4,a-2,a//3-1,'#23cef0')
        for i in range(-a+2,a-1,5):
            v=k+int((1-(i/a)**2)**.5*a/3)
            line(x+i,v-4,x+i,v+6,mint,2)
            line(x+i,v-5,x+i,v+3,cream)
    for j in (-1,1):
        for i in range(30):
            box(x+j*i,y-47-int(18*sin(i/10))+i,2,2,cream if i%3 else mint)
    shine(x,y-57,cream,5)

def windows(x,y,w):
    slab(x,y,w,6,gold,wood,25)
    for i in range(x+4,x+w-11,12):
        box(i,y+7,11,21,teal,ink)
        box(i+1,y+8,8,10,mint)
        line(i+1,y+16,i+8,y+9,cream)
        line(i+1,y+21,i+8,y+21,gold)

def gift(x,y,c):
    slab(x-7,y-10,15,9,c,wine,5)
    box(x-1,y-10,3,13,gold)
    line(x-6,y-6,x+6,y-6,light)
    for s in (-1,1): oval(x+s*3,y-11,3,2,None,gold)

def lobby():
    start(1,('#ffdfad','#ffeabd','#d79775'),48)
    carpet(157,86,70,246,'#b22249',light,rose)
    carpet(24,163,336,45,'#ca3449',light,'#f95e55')
    for x in (26,254):
        windows(x,55,104)
        carpet(x,91,104,62,'#277480',gold,'#409995')
        carpet(x,221,104,94,'#bd5b4f',light,'#d06c55')
        wall(x,145,106)
        wall(x,213,106)
        for i in (x+7,x+97): lamp(i,149)
    for x in (141,243):
        for y in (113,260): column(x,y)
    for x in (41,111,274,343): plant(x,101,True)
    for x in (52,280):
        box(x,88,52,50,ink)
        for i in range(8):
            slab(x+2,89+i*6,48,5,stone,brass,2)
            box(x+11,90+i*6,30,5,rose)
            line(x+13,90+i*6,x+38,90+i*6,wine)
        for dx in (3,49):
            box(x+dx-2,86,4,51,gold,brass)
            lamp(x+dx,139)
    for x in (42,114,270,342): plant(x,301)
    for x in (69,303):
        person(x,260)
        desk(x-36,256,82)
    for x,c in [(56,rose),(77,teal),(96,violet)]: gift(x,258,c)
    for x in (158,192,226): person(x,97)
    desk(140,93,105)
    for x in (132,252):
        plant(x,145,True)
        plant(x,298,True)
    fountain(192,204)
    for x,y,c in [(98,191,blue),(300,184,teal),(65,181,violet),(157,235,blue)]:
        person(x,y,c)
    for x in (164,220):
        for y in (253,292): lamp(x,y)
    finish('lobby')

def oval_table(x,y,c,roulette=False):
    for i in range(6):
        a=pi*i/3
        seat(x+int(36*cos(a)),y+int(24*sin(a)),rose)
    shadow(x,y,36,18)
    for a,b,j,k in [(34,19,1,ink),(33,18,-1,wood),(33,18,-5,gold),(31,17,-5,ink),(29,16,-5,c)]:
        oval(x,y+j,a,b,k)
    oval(x,y-5,23,12,None,light)
    if roulette:
        for r,k in ((15,ink),(13,brass),(11,ink),(8,gold),(5,wood)):
            oval(x-7,y-6,r,int(r*.74),k)
        for i in range(7):
            a=2*pi*i/7
            box(x-8+int(10*cos(a)),y-7+int(7*sin(a)),3,3,rose)
        shine(x-7,y-6,light)
        for i in range(4):
            for j in range(4): box(x+9+i*3,y-12+j*4,2,3,cream if (i+j)%2 else rose)
    else:
        for i in (-1,0,1):
            box(x+7*i-3,y-9,6,9,cream,ink)
            box(x+7*i-1,y-7,2,3,rose if i else ink)
        for j in (14,19): oval(x+j,y-2,2,2,rose,light)

def cabinet(x,y,c):
    slab(x,y,22,8,c,night,28)
    box(x+1,y+4,20,15,c,ink)
    box(x+3,y+6,16,11,ink)
    for j in range(3):
        box(x+4+5*j,y+8,4,7,cream)
        box(x+5+5*j,y+10,2,3,rose)
    for j in range(4): box(x+3+4*j,y+2,2,2,light)
    slab(x-1,y+20,24,6,c,brass,4)
    for j in range(3): box(x+4+j*5,y+22,3,2,cream)
    seat(x+10,y+45,c)

def casino():
    start(2,('#5f244a','#692751','#39193b'))
    for x in (25,222):
        for y in (22,178):
            carpet(x,y,137,134,'#892043',gold,'#bc3850')
            for i in (x+6,x+130):
                lamp(i,y+28)
                lamp(i,y+124)
    carpet(166,17,52,299,'#173961',light,'#27597a')
    for x in (28,238): wall(x,160,115)
    for x in (35,154,230,349):
        for y in (61,199,312): column(x,y)
    for x in (192,):
        for y in (48,248):
            poly([(x-14,y),(x,y-14),(x+14,y),(x,y+14)],gold,light)
            poly([(x-9,y),(x,y-9),(x+9,y),(x,y+9)],wine)
    for x,y,c,roulette in [(96,66,'#0b966f',False),(287,66,'#087f86',True),(95,222,'#3266b4',False)]:
        oval_table(x,y,c,roulette)
    for i in range(4): cabinet(238+i*27,194,[rose,blue,'#a864e8',teal][i])
    for x in (56,124,256,318): plant(x,154)
    for x in (47,138,254,330): plant(x,305)
    for x,y,c in [(119,95,rose),(248,95,blue),(148,147,cream),(185,206,rose),(318,300,teal),(64,248,violet)]: person(x,y,c)
    for a,b,k in ((28,21,ink),(26,19,gold),(24,17,brass),(20,14,light),(18,12,wine)):
        oval(192,161,a,b,k)
    for i in range(12):
        a=pi*i/6
        box(191+int(22*cos(a)),160+int(16*sin(a)),3,3,cream)
    for j in (-1,1): oval(192+5*j,157,6,5,cream)
    poly([(182,159),(192,171),(202,159)],cream)
    finish('casino')

def kiosk(x,y,c):
    slab(x-13,y-23,27,7,c,night,19)
    box(x-11,y-18,23,12,ink)
    box(x-9,y-17,19,9,mint)
    for i in range(4): box(x-8+i*4,y-15,3,4,blue)
    slab(x-14,y-4,29,6,cream,brass,5)
    box(x-5,y-4,10,4,ink)
    box(x-4,y-3,8,7,cream)
    box(x-3,y,6,1,rose)

def tickets():
    start(10,('#638aa6','#769cb0','#3e536d'))
    carpet(28,24,328,80,'#183451',gold,blue)
    for x in range(42,350,29):
        box(x,30,18,64,night,gold)
        for j in range(3):
            for i in range(3): box(x+2+i*5,34+6*j,4,5,rng.choice([rose,gold,teal,blue,light]))
    for x in (33,293): windows(x,53,59)
    for x in (112,272): plant(x,91,True)
    for i in range(5):
        x=136+i*28
        oval(x,44,12,12,ink)
        oval(x,42,11,11,[rose,teal,blue,'#e67243',violet][i],light)
        oval(x,42,7,7,cream)
        oval(x,42,3,4,None,ink)
        shine(x-6,34)
    person(188,80)
    desk(138,78,108)
    for x in (27,222):
        carpet(x,139,135,151,night,gold,'#30486c')
        wall(x,135,135)
        wall(x,284,135)
        for i in (x+8,x+126): lamp(i,187)
    for i in range(3):
        kiosk(54+40*i,191,teal)
        kiosk(250+40*i,191,rose)
        for x in (44,239): seat(x+10+i*39,257,rose if x==239 else teal)
    for x in (42,238):
        desk(x,218,101)
        for i in range(8):
            box(x+5+i*12,220,8,9,cream,ink)
            box(x+6+i*12,222,6,3,rose if x>200 else blue)
    carpet(168,110,48,201,'#20797b',light,teal)
    for x in (175,209):
        for y in (181,278): lamp(x,y)
    for x,y,c in [(102,219,rose),(268,212,teal),(130,122,blue),(197,252,violet)]: person(x,y,c)
    for x in (47,135,249,337): plant(x,324)
    finish('tickets')

def bottles(x,y,w):
    slab(x,y,w,4,gold,wood,24)
    for k in range(2):
        for j in range((w-4)//7):
            i=x+3+j*7
            t=y+5+k*11
            c=rng.choice([teal,rose,blue,mint,gold,'#83df43'])
            box(i+1,t,2,4,c)
            box(i,t+3,5,7,c,ink)
            box(i+1,t+5,3,2,cream)
        line(x+2,y+15+k*11,x+w-3,y+15+k*11,gold)

def glass(x,y,c):
    line(x-3,y,x+3,y,ink,2)
    line(x,y-6,x,y,cream)
    poly([(x-6,y-11),(x+6,y-11),(x,y-4)],c,cream)
    line(x-7,y-16,x,y-9,ink)
    oval(x+5,y-12,3,3,gold,light)

def low_table(x,y):
    oval(x,y,20,10,wood,ink)
    oval(x,y-4,20,10,gold,ink)
    oval(x,y-4,17,8,light,brass)
    glass(x-6,y-3,rose)
    glass(x+6,y-4,teal)

def lounge():
    start(7,('#ae6251','#c97857','#893e43'),76)
    for y in range(94,329,6): line(24,y,359,y,'#975054')
    carpet(128,97,128,206,'#5a285e',gold,'#884379')
    bottles(139,83,107)
    for x in (112,272): plant(x,134,True)
    person(181,132,cream,ink)
    desk(127,124,130)
    for i in range(5):
        glass(143+24*i,132,[rose,teal,'#f78e29'][i%3])
        seat(143+24*i,158)
    for x in (28,238):
        carpet(x,186,118,128,'#472558',gold,'#853865')
        wall(x,183,118)
        for i in (x+9,x+108): lamp(i,236)
    bottles(54,196,67)
    desk(50,230,76)
    for x in (68,85,102): glass(x,239,rng.choice([teal,rose]))
    for x in (56,98): seat(x,269)
    sofa(262,204,4,'#bc4168')
    low_table(294,247)
    sofa(262,264,4,'#bc4168')
    for x in (42,342):
        plant(x,147,True)
        plant(x,304)
    for x in (155,229): lamp(x,275)
    person(198,259,blue)
    person(108,165,rose)
    person(306,124,violet)
    finish('lounge')

def bed(x,y,w,c):
    slab(x,y,w,62,cream,wood,10)
    slab(x-2,y-7,w+4,6,brass,wood,10)
    for j in (x+3,x+w//2+2):
        box(j,y+5,w//2-5,16,cream,stone)
        line(j+2,y+17,j+w//2-7,y+17,'#f6d5b4')
    box(x+1,y+23,w-2,39,c,ink)
    box(x+1,y+23,w-2,7,cream,stone)
    box(x+1,y+46,w-2,10,brass,gold)
    for j in range(x+4,x+w-3,6): box(j,y+50,3,2,light)
    for j in (x-11,x+w+10):
        slab(j-7,y+2,14,14,wood,brass,4)
        lamp(j,y+10)

def guest(suite):
    start(28 if suite else 8,('#e6aa6c','#f2ba76','#b47450'),65)
    if suite:
        for i in range(3):
            box(33+i*2,87+i*2,318-i*4,62-i*4,[ink,cream,teal][i])
        for i in range(250):
            box(rng.randint(40,331),rng.randint(95,143),rng.randint(2,9),1,rng.choice([mint,blue,'#33d9ee']))
        for x in (61,314): plant(x,132,True)
        wall(14,148,356)
        carpet(28,170,136,148,wine,gold,rose)
        bed(55,185,78,'#982750')
        carpet(228,170,128,148,violet,light,'#99498c')
        sofa(250,182,5,rose)
        low_table(292,231)
        sofa(250,245,5,rose)
        for x in (137,240): plant(x,310,True)
        carpet(169,166,46,141,'#82234d',gold,'#da3a53')
    else:
        for x in (26,138,250):
            carpet(x,88,108,115,blue,gold,'#5886ba')
            if x == 138:
                bed(x+26,102,56,teal)
            elif x == 26:
                bottles(48,94,64)
                desk(44,137,71)
                for i in (57,78,99): glass(i,145,rose)
            else:
                sofa(275,103,4,'#f67e58')
                low_table(302,145)
            for i in (x+5,x+99): plant(i,197)
        for i in (135,248): slab(i,82,5,119,cream,brass,8)
        for i in (16,100,210,324): wall(i,201,46)
        carpet(23,222,338,36,'#226a73',light,teal)
        for x in (26,247):
            wall(x,262,111)
            sofa(x+23,287,4,teal)
            for i in (x+7,x+102): plant(i,311)
        person(128,246,rose)
        person(283,248,blue)
        for i in (151,231): lamp(i,306)
    finish('suite' if suite else 'rooms')

if __name__=='__main__':
    start(0,('#e6aa6c','#f2ba76','#b47450'))
    im=Image.new("RGBA",(24,34))
    d=ImageDraw.Draw(im)
    shade=(0,0,0,55)
    person(11,31)
    im.save(OUT/"hotel_staff.png")
    im=Image.new("RGBA",(42,30))
    d=ImageDraw.Draw(im)
    box(2,3,38,24,wine,ink)
    box(3,4,36,20,rose)
    box(5,6,32,17,None,gold)
    poly([(9,12),(13,15),(17,12),(17,16),(13,19),(9,16)],cream)
    poly([(11,10),(13,8),(15,10),(13,12)],light)
    for j in (11,14,18): box(22,j,11 if j<18 else 7,1,light)
    shine(36,5)
    im.save(OUT/"hotel_card.png")
    im=Image.new("RGBA",(42,30))
    d=ImageDraw.Draw(im)
    box(14,12,25,7,gold,ink)
    for x in (29,34): box(x,18,4,5,gold,ink)
    line(18,14,37,14,light,2)
    oval(12,15,11,11,gold,ink)
    oval(12,14,9,9,light,brass)
    oval(12,14,5,5,(0,0,0,0),ink)
    shine(6,6,cream)
    im.save(OUT/"hotel_key.png")
    lobby()
    casino()
    tickets()
    lounge()
    guest(False)
    guest(True)
