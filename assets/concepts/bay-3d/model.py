import bpy,math,random as R,sys
from math import sin,cos,pi,radians
from mathutils import Vector
if not bpy.app.background:
 raise RuntimeError("Use Blender in background mode")
R.seed(607)
bpy.ops.wm.read_factory_settings(use_empty=True)
scene=bpy.context.scene
scene.render.engine='CYCLES'
scene.cycles.samples=32
scene.cycles.use_denoising=False
scene.cycles.max_bounces=3
scene.render.film_transparent=True
scene.view_settings.view_transform='AgX'
scene.view_settings.look='AgX - Medium High Contrast'
scene.render.image_settings.file_format='WEBP'
scene.render.image_settings.quality=95
scene.render.image_settings.color_mode='RGBA'
scene.render.resolution_x=scene.render.resolution_y=int(sys.argv[-1])
scene.render.filepath='bay_model.webp'
scene.world=bpy.data.worlds.new('dawn')
scene.world.use_nodes=True
bg=scene.world.node_tree.nodes['Background']
bg.inputs[0].default_value=(.46,.64,.85,1)
bg.inputs[1].default_value=.86
bpy.ops.object.camera_add(location=(0,-34,34*math.tan(radians(53))))
cam=bpy.context.object
cam.rotation_euler=(radians(37),0,0)
cam.data.type='ORTHO';cam.data.ortho_scale=26
scene.camera=cam
bpy.ops.object.light_add(type='SUN',location=(-8,-4,11))
sun=bpy.context.object;sun.data.energy=5;sun.data.angle=.14;sun.data.color=(1,.89,.75)
sun.rotation_euler=Vector((8,4,-10)).to_track_quat('-Z','Y').to_euler()
V=[]; F=[]; C=[]; mats={}
white='f6f3df';base='abaeab';dim='637279';glass='214358';ink='202f39';teal='26b6bf';gold='ffb016';orange='ff5915';red='c43219';foam='96dbcf'
def mat(col):
 if col not in mats:
  m=bpy.data.materials.new(col);m.use_nodes=True
  b=m.node_tree.nodes.get('Principled BSDF')
  b.inputs['Base Color'].default_value=tuple((int(col[i:i+2],16)/255)**2.2 for i in range(0,6,2))+(1,)
  b.inputs['Roughness'].default_value=.34
  if col==glass:b.inputs['Metallic'].default_value=.38
  mats[col]=m
 return col
A=radians(-24)
def pos(x,y,z):return (cos(A)*x-sin(A)*y,sin(A)*x+cos(A)*y,z)
def slab(points,z,h,col,k=1,off=(0,0)):
 n=len(points);a=len(V)
 for u,v in points:V.append(pos(u,v,z))
 mx=sum(x for x,y in points)/n;my=sum(y for x,y in points)/n
 for u,v in points:V.append(pos(mx+(u-mx)*k+off[0],my+(v-my)*k+off[1],z+h))
 F.append(list(range(a+n-1,a-1,-1)));F.append(list(range(a+n,a+2*n)))
 for i in range(n):
  j=(i+1)%n;F.append([a+i,a+j,a+n+j,a+n+i])
 C.extend([mat(col)]*(n+2))
def pts(x,y,w,d,r=0,t=0):
 o=[]
 for i,(u,v) in enumerate([(1,1),(-1,1),(-1,-1),(1,-1)]):
  for j in range(5 if r else 1):
   a=i*pi/2+j*pi/8
   X=u*(w/2-r)+r*cos(a);Y=v*(d/2-r)+r*sin(a)
   o.append((x+X*cos(t)-Y*sin(t),y+X*sin(t)+Y*cos(t)))
 return o
def box(x,y,z,w,d,h,c,r=0,t=0,k=1,off=(0,0)):slab(pts(x,y,w,d,r,t),z,h,c,k,off)
def cyl(x,y,z,r,h,c,k=1,n=24):slab([(x+r*cos(i*2*pi/n),y+r*sin(i*2*pi/n)) for i in range(n)],z,h,c,k)
def tree(x,y,z=.47):
 h=R.uniform(.22,.55)
 cyl(x,y,z,.04,h,ink,n=5)
 col=R.choice(['56807b','41736a','80a994','376061','97b570'])
 cyl(x,y,z+h*.38,h*.27,.55*h,col,1.22,7)
 cyl(x,y,z+h*.93,h*.33,h*.49,col,.51,7)
def land(x,y,w,d,r):
 for z,b,h,c in [(0,.36,.16,ink),(.16,.22,.08,dim),(.24,.16,.1,ink),(.34,.14,.08,white),(.42,0,.04,base)]:
  box(x,y,z,w+b,d+b,h,c,r+b*.5)
 for i in [-1,1]:
  box(x+i*(w/2-.39),y,.46,.45,d-.9,.024,dim,.16)
  box(x,y+i*(d/2-.39),.46,w-.9,.45,.023,dim,.15)
  for j in range(int((d-1)*3)):box(x+i*(w/2-.39),y-d/2+.56+j/3,.485,.023,.15,.006,white)
  for j in range(int((w-1)*3)):box(x-w/2+.56+j/3,y+i*(d/2-.39),.485,.15,.023,.006,white)
  for a in range(12):
   u=R.uniform(-w*.38,w*.38);v=R.uniform(-d*.38,d*.38)
   if abs(u)>.65:tree(x+u,y+i*(d/2-.76))
   if abs(v)>.65:tree(x+i*(w/2-.78),y+v)
def bridge(x,y,l,t=0):
 for h,w,c in [(.27,.76,white),(.39,.68,dim),(.44,.034,white)]:box(x,y,h,l,w,.04,c,t=t)
 for side in [-1,1]:
  box(x-side*.35*sin(t),y+side*.35*cos(t),.4,l,.035,.14,white,t=t)
 for i in range(int(l)):
  s=i-l/2+.5;cyl(x+s*cos(t),y+s*sin(t),0,.15,.34,dim)
for x,y,w,d,r in [(0,0,5.7,6.5,1.1),(-6,0,5.5,6.1,1.3),(6,0,5.2,5.8,1.1),(-6,7,5.3,5.8,.95),(0,7,5.5,5.5,1.4),(6,7,4.8,5.1,.7),(-6,-7,5.1,5.4,.6),(0,-7,5,5.3,.55),(6,-7,5.4,6.2,1.3)]:land(x,y,w,d,r)
for x in (-3,3):
 for y in (-7,0,7):bridge(x,y,2.5)
for y in (-3.5,3.5):
 for x in (-6,0,6):bridge(x,y,2.45,pi/2)
bridge(-6,10.3,1.8,pi/2)
cyl(-6,11.6,0,.82,.4,dim);cyl(-6,11.6,.4,.85,.08,white)
for i in range(6):cyl(-6,11.6,.48+i*.36,.33-i*.026,.36,white if i%2 else red,.93)
cyl(-6,11.6,2.64,.36,.07,white);cyl(-6,11.6,2.71,.2,.25,gold)
cyl(-6,11.6,2.96,.3,.25,red,.02)
for x,y,t in [(10,-3,.2),(-10,3,2.4),(-11,1.5,2.4),(-8,-11,-1.4)]:
 for i,(w,h,c) in enumerate([(1.65,.46,white),(1.22,.39,ink),(.93,.35,white),(.54,.29,glass),(.53,.28,white)]):
  box(x,y,.108*i,w,h,.11,c,.13,t)
for x,y in [(-6,-3.5),(6,3.5),(3,0),(-3,7)]:
 box(x,y,.46,.13,.26,.15,orange,.03)

def terrace(x,y,z,w,d,n,h,c,r=.2,t=0):
 box(x,y,z,w,d,n*h,glass,r,t)
 for i in range(n):
  box(x,y,z+(i+1)*h-.055,w+.13,d+.13,.06,c if i%5==4 else white,r+.06,t)
 return z+n*h
def machines(x,y,z,n):
 for i in range(n):
  a=x+R.uniform(-.42,.42);b=y+R.uniform(-.25,.25)
  box(a,b,z,.23,.21,.12,base);cyl(a,b,z+.12,.077,.02,dim,n=10)
# hotel: split butterfly towers, sky bridge
terrace(0,.2,.46,3.9,3.4,3,.24,white,.46)
for s in [-1,1]:
 for i in range(22):
  x=.94*s+.16*sin(i*.27);y=.48*s+.34*sin(i*.18)
  z=1.18+i*.232
  t=s*.34+i*.014
  box(x,y,z,1.53,.87,.232,glass,.36,t)
  box(x,y,z+.18,1.67,.98,.054,gold if i in [9,20] else white,.43,t)
  for side in [-1,1]:
   box(x+.54*side*cos(t),y+.54*side*sin(t),z,.08,1,.243,white,.03,t)
 machines(x,y,z+.24,4)
 cyl(x,y,z+.23,.026,.62,ink);cyl(x,y,z+.84,.039,.08,red)
box(0,0,5.15,2.2,.56,.3,white,t=.39)
box(0,0,5.46,1.9,.4,.025,teal,t=.39)
for i in range(7):box(0,-1.35-i*.11,.47,2.3,.115,.5-i*.07,white)
cyl(0,-2.38,.46,.44,.08,white);cyl(0,-2.38,.55,.365,.04,teal)
# casino: gold elliptical crown
terrace(-6,0,.46,3.8,3.45,3,.26,gold,.65)
for i in range(8):
 cyl(-6,0,1.24+i*.25,1.23+i*.046,.21,glass,1.03,48)
 cyl(-6,0,1.44+i*.25,1.32+i*.046,.065,gold,n=48)
for i in range(40):
 a=i*pi/20
 box(-6+1.47*cos(a),1.47*sin(a),1.22,.07,.09,2.15,gold,t=a)
cyl(-6,0,3.27,1.66,.13,gold,n=48);cyl(-6,0,3.4,1.43,.04,white,n=48)
cyl(-6,0,3.44,1.29,.06,ink,n=48);cyl(-6,0,3.5,1.07,.07,gold,.43,48)
for i in range(16):
 a=pi*i/8;box(-6+1.19*cos(a),1.19*sin(a),3.51,.15,.12,.03,white,t=a)
# VIP, spa patios
for j in [-1,1]:
 z=terrace(-6+j,7.5,.46,1.33,2.4,5+j,.27,white,.29,-j*.22)
 machines(-6+j,7.5,z,5)
box(-6,5.75,.46,2.63,.93,.04,white,.27);box(-6,5.75,.51,2.38,.78,.03,teal,.21)
# bar, round glass rotunda and terraces
for i in range(11):
 cyl(0,7,.46+i*.29,1.27-.038*i,.285,glass,n=36)
 cyl(0,7,.7+i*.29,1.42-.038*i,.06,white,n=36)
cyl(0,7,3.65,1.28,.32,glass,1.24,36);cyl(0,7,3.97,1.68,.1,white,n=48);cyl(0,7,4.07,1.45,.055,teal,n=48)
cyl(0,7,4.125,.51,.24,white,.78)
# marina ticket hall
terrace(6,0,.46,3.37,2.93,4,.29,white,.29)
for j in range(6):
 box(6,1.24-j*.48,1.64,3.46,.42,.3,white,k=.72,off=(.12,0))
for i in range(3):
 y=(i-1)*1.62;box(9.75,y,.12,2.6,.15,.09,white)
 for j in range(4):
  x=9.04+j*.52;c=y+R.choice([-1,1])*.48
  box(x,c,0,.32,.78,.28,white,.15,k=.84);box(x,c,.28,.21,.42,.08,glass,.09)
def crane(x,y,t):
 for dx in [-.095,.095]:
  for dy in [-.095,.095]:box(x+dx,y+dy,.45,.045,.045,2.75,gold)
 for i in range(12):box(x,y,.5+i*.24,.23,.23,.056,gold)
 box(x,y,2.84,.44,.42,.35,gold);box(x,y,3.2,.33,.33,.22,glass)
 for z in [3.36,3.57]:box(x+.66*cos(t),y+.66*sin(t),z,3.1,.165,.064,gold,t=t)
 for i in range(15):
  l=i*.21-.84; box(x+l*cos(t),y+l*sin(t),3.4,.048,.14,.2,gold,t=t)
 box(x-.72*cos(t),y-.72*sin(t),3.05,.36,.3,.3,dim,t=t)
 cyl(x+2*cos(t),y+2*sin(t),2,.019,1.4,ink)
for x,y in [(6,7),(-6,-7),(0,-7),(6,-7)]:
 box(x,y,.46,3.5,3.28,.1,dim)
 for i in [-1,1]:
  for j in range(12):
   box(x-1.59+j*.29,y+i*1.69,.48,.27,.083,.21,ink if j%2 else gold)
 if x==6 and y<0:
  for w,c in [(3.68,base),(3.35,'ae6443'),(2.91,'708273')]:box(x,y,.57+w*-.001,w-1.26,w,.03,c,(w-1.28)/2)
  for i in range(5):box(x-1.3-i*.115,y,.59,.12,2.66,.17+i*.12,white)
 else:
  for j in range(3 if x else 2):
   for a in range(5):
    for b in range(4):
     box(x-1+a*.5,y-.92+b*.58,.57+j*.39,.075,.075,.4,base)
   box(x,y,.94+j*.39,2.36,2.24,.07,base if j!=1 else dim)
  machines(x,y,1.8,6)
  crane(x-1.26,y+1.25,-.72 if x!=6 else .3)
 for i in range(5):box(x+1.46,y-1.2+i*.51,.58,.31,.47,.28,R.choice([gold,white,dim]))
# service plaza
for j in range(8):
 a=j*pi/4
 cyl(6+1.15*cos(a),1.1*sin(a),1.67,.075,.5,glass,n=10)
for i in range(4):
 box(6,0,1.94+.08*i,1.9-i*.35,1.3-i*.23,.085,teal if i%2==0 else white,.2)
for j in range(4):
 box(-6,-.48+j*.31,3.59,.88,.106,.06,ink,t=.36)
for i in [-1,1]:
 box(i*.94,.45*i,6.3,.38,.35,.18,orange)
def build_mesh():
    mesh=bpy.data.meshes.new('Resort');mesh.from_pydata(V,[],F);mesh.update()
    obj=bpy.data.objects.new('Resort',mesh);scene.collection.objects.link(obj)
    for m in mats.values():mesh.materials.append(m)
    bycol={c:i for i,c in enumerate(mats)}
    mesh.polygons.foreach_set('material_index',[bycol[c] for c in C])

if __name__ == '__main__':
    build_mesh()
    bpy.ops.render.render(write_still=True)
