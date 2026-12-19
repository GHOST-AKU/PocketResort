import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
from model import *
# hotel glow
for s in [-1,1]:
 for i in range(22):
  x=.94*s+.16*sin(i*.27);y=.48*s+.34*sin(i*.18)
  z=1.18+i*.232
  t=s*.34+i*.014
  for side in [-1,1]:
   for j in range(-4,5):
    u=.105*j;v=.435*side
    if R.random()<.46:box(x+u*cos(t)-v*sin(t),y+u*sin(t)+v*cos(t),z+.04,.075,.028,.113,R.choice(['ffaa12','fecc77']),t=t)
for x,y in [(-6,0),(0,7)]:
 for i in range(10):
  for j in range(48):
   a=pi*j/24;rr=1.23+i*.046 if x else 1.27-.038*i
   if R.random()<.45:box(x+rr*cos(a),y+rr*sin(a),1.27+i*.25 if x else .52+i*.29,.075,.075,.15,'ffaa12',t=a)
for x in [-6,0,6]:
 for y in [-7,0,7]:
  for i in range(18):
   for s in [-1,1]:
    cyl(x-2.2+i*.253,y+s*2.64,.5,.019,.07,'fecc77',n=5)
for j in range(70):
 x=R.uniform(32,156); h=R.uniform(.45,3.8)+1.6*sin(x/5); cyl(x,-87,-1,R.uniform(3,12),max(.9,h),"323551",.13,9)
build_mesh()
for col,m in mats.items():
 b=m.node_tree.nodes.get('Principled BSDF')
 if col in ['ffaa12','fecc77',gold,orange]:
  b.inputs['Emission Color'].default_value=(1,.34,.05,1) if col!='fecc77' else (1,.72,.24,1)
  b.inputs['Emission Strength'].default_value=5 if col in ['ffaa12','fecc77'] else .45
 if col==white:b.inputs['Base Color'].default_value=(.38,.42,.45,1)
cam.data.type='PERSP';cam.data.lens=44
cam.location=(-18,18,6.35)
cam.rotation_euler=(Vector((1.35,1.35,3.45))-cam.location).to_track_quat('-Z','Y').to_euler()
sun.rotation_euler=Vector((-1.26,1,-.19)).to_track_quat('-Z','Y').to_euler()
sun.data.energy=4;sun.data.color=(1,.28,.09);sun.data.angle=.12
scene.render.film_transparent=False
scene.render.resolution_y=int(scene.render.resolution_x*.512)
scene.render.image_settings.file_format="WEBP"
scene.render.filepath='sunset.webp'
scene.cycles.samples=24
# sunset sky
S=scene.world.node_tree
def node(t,x):return x.nodes.new('ShaderNode'+t)
def link(T,o,n,i=0,k=0):T.links.new(o.outputs[k],n.inputs[i])
coord=node('TexCoord',S)
dot=node('VectorMath',S);dot.operation='DOT_PRODUCT';dot.inputs[1].default_value=Vector((-.9,.62,-.058)).normalized()
link(S,coord,dot,0,'Normal')
ramp=node('ValToRGB',S);ramp.color_ramp.interpolation='EASE'
def fill(n,items):
 c=n.color_ramp.elements;c.remove(c[1])
 for i,(p,a) in enumerate(items):
  el=c.new(p) if i else c[0];el.position=p;el.color=(*a,1)
fill(ramp,[(0,(.12,.19,.43)),(.9,(.14,.23,.54)),(.965,(.51,.145,.25)),(.996,(2.4,.42,.11)),(.9993,(4,1,.2)),(.9994,(30,14,4))])
link(S,dot,ramp,0,'Value');link(S,ramp,bg)
bg.inputs[1].default_value=.78
bpy.ops.mesh.primitive_plane_add(size=650,location=(0,0,-.03))
m=bpy.data.materials.new('sea');m.use_nodes=True;bpy.context.object.data.materials.append(m)
T=m.node_tree;b=T.nodes.get('Principled BSDF')
b.inputs['Base Color'].default_value=(.012,.035,.055,1);b.inputs['Roughness'].default_value=.21;b.inputs['Metallic'].default_value=.62
noise=node('TexNoise',T);link(T,node('TexCoord',T),noise,0,'Object')
noise.inputs['Scale'].default_value=5;noise.inputs['Detail'].default_value=2
bump=node('Bump',T);bump.inputs['Strength'].default_value=.17;bump.inputs['Distance'].default_value=.075
link(T,noise,bump,'Height');link(T,bump,b,'Normal')
bpy.ops.render.render(write_still=True)
