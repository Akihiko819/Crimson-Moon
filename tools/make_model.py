"""Builds the Vigil in Blender, renders previews, and exports GeckoLib files from the same data.
Run from the project root:  python3 tools/make_model.py   (needs bpy, numpy, pillow)"""
import bpy, json, math, os, random, mathutils
from mathutils import Vector
from PIL import Image, ImageDraw
random.seed(13)
RES = "src/main/resources/assets/vigil"
for d in (RES+"/geo", RES+"/animations", RES+"/textures/entity", RES+"/textures/gui", "art"):
    os.makedirs(d, exist_ok=True)
TW = TH = 512
DENSITY = 4  # texels per model pixel

bones = {}
def bone(name, parent, pivot):
    bones[name] = dict(name=name, parent=parent, pivot=list(pivot), cubes=[])
def cube(b, origin, size, kind="skin", rot=None, pivot=None):
    if rot and pivot is None: pivot = [origin[i]+size[i]/2 for i in range(3)]
    bones[b]["cubes"].append(dict(origin=list(origin), size=list(size), kind=kind, rot=rot, pivot=pivot))
def limb(b, cx, cz, y0, y1, thick):
    """A gaunt limb: knobby ends and a starved middle."""
    h = y1-y0
    for a, z, t in ((0,.22,thick), (.2,.62,thick*.65), (.8,.2,thick*.95)):
        cube(b, (cx-t/2, y0+h*a, cz-t/2), (t, h*z+.1, t))
    cube(b, (cx-thick*.15+.35, y0+h*.1, cz-thick*.55), (.35, h*.8, .35), "sinew")

bone("root", None, (0,0,0))
bone("hips", "root", (0,24,0))
cube("hips", (-3.5,22.5,-1.5), (7,2,3)); cube("hips", (-1.5,21,-1), (3,2,2), "sinew")
for s, n in ((1,"l"), (-1,"r")):
    x = 3*s
    bone("leg_"+n, "hips", (x,23,0)); limb("leg_"+n, x, 0, 12, 23.5, 2.6)
    bone("shin_"+n, "leg_"+n, (x,12,0)); limb("shin_"+n, x, 0, 1, 12.5, 2.3)
    bone("foot_"+n, "shin_"+n, (x,1,0)); cube("foot_"+n, (x-1.5,0,-3), (3,1.2,4))
    for i in (-1.5,-.4,.7):
        cube("foot_"+n, (x+i,.2,-6.5), (.8,.8,3.8)); cube("foot_"+n, (x+i+.15,-.1,-8), (.5,.5,1.8), "claw", rot=[-18,0,0])

bone("torso", "hips", (0,24,0))
for k in range(8): cube("torso", (-1.1,24+k*1.9,.2), (2.2,1.4,2.2), "sinew")
cube("torso", (-2.5,31,-1), (5,8,3), "void")
for i, (y, w) in enumerate(((31,4.5), (32.8,5.5), (34.6,6.2), (36.4,6.2))):
    for s in (1,-1):   # curved ribs: front segment plus a swept-back side
        cube("torso", (.4 if s>0 else -w*.75-.4, y, -2.2), (w*.75,.9,.8), "rib", rot=[0,0,s*9])
        cube("torso", (w*.75-.1 if s>0 else -w*.75-.8, y+.4*i/2, -2), (.9,.9,3.6), "rib", rot=[0,-s*12,0])
cube("torso", (-.6,31,-2.6), (1.2,7.5,.8), "rib")
cube("torso", (-6,37.8,-1), (12,2.2,3.4))
for k, y in enumerate((27,29.5,32,34.5,37,39)):
    cube("torso", (-.5,y,2.2), (1,1,2+k%3), "claw", rot=[-32,0,0])

for s, n in ((1,"l"), (-1,"r")):
    x = 6.5*s
    bone("arm_"+n, "torso", (x,39,1)); cube("arm_"+n, (x-1.7,37.4,-.7), (3.4,3,3.4))
    limb("arm_"+n, x, 1, 25.5, 39, 2.4)
    bone("fore_"+n, "arm_"+n, (x,26,1)); limb("fore_"+n, x, 1, 11, 26.5, 2.2)
    cube("fore_"+n, (x-.4,24.5,2), (.8,.8,3.5), "claw", rot=[35,0,0])
    bone("hand_"+n, "fore_"+n, (x,11,1)); cube("hand_"+n, (x-1.8,9,0), (3.6,2.6,1.6))
    for i, ln in zip((-1.8,-.8,.2,1.2), (6,8,9,7)):
        spread = (i+.3)*4
        cube("hand_"+n, (x+i,9-ln,.3), (.7,ln+.2,.7), rot=[0,0,spread], pivot=[x+i+.35,9,.65])
        cube("hand_"+n, (x+i+.1,9-ln-3.5,.4), (.45,3.8,.45), "claw", rot=[14,0,spread], pivot=[x+i+.35,9,.65])
    cube("hand_"+n, (x-s*2.4,5,-.6), (.8,5,.8), "claw", rot=[-20,0,-s*25])

bone("neck", "torso", (0,39,1))
for k in range(5): cube("neck", (-1+(.35 if k%2 else -.35),39+k*1.3,0), (2,1.5,2), "sinew")
for x in (-1.6,1.2): cube("neck", (x,39,-.3), (.5,6.5,.5), "sinew")

bone("head", "neck", (0,45,1))
bone("jaw", "head", (0,47,3))
COLS = [x+.5 for x in range(-8,8)]
def upper(x): return 45 + 5.5*(abs(x)/7.5)**2.2
def lower(x): return 39.5 + 10*(abs(x)/7.5)**2.6
for c in COLS:
    t = abs(c)/7.5; u, l = upper(c), lower(c)
    top = 60 - 5*t**3; front = -4.6 + 2.2*t**3
    cube("head", (c-.5,u,front), (1,top-u,9-3*t**2), "head")
    cube("head", (c-.5,u-.2,front-.35), (1,.9,.5), "gum")
    cube("head", (c-.5,l,front+2.2), (1,u-l+.2,.6), "void")
    for k, off in enumerate((-.45,.05)):
        ln = min(random.uniform(1.3,3.4), u-l+.6)
        cube("head", (c+off,u-ln,front-.3), (.4,ln,.4), "tooth", rot=[random.uniform(-9,6),0,random.uniform(-7,7)])
    cube("jaw", (c-.5,l-1.8,front+.1), (1,1.8,6.5-2*t), "head")
    cube("jaw", (c-.5,l-.5,front-.2), (1,.8,.5), "gum")
    for off in (-.2,.3):
        ln = min(random.uniform(1,3), u-l+.4)
        cube("jaw", (c+off-.2,l,front), (.38,ln,.38), "tooth", rot=[random.uniform(-6,9),0,random.uniform(-9,9)])
for s in (1,-1):
    cube("jaw", (s*6.5-1,44,0), (2,6,2), "sinew")
    # sunken eyes: black pit, pinprick pupil, heavy brow
    cube("head", (s*3.4-2,51,-4.9), (4,3.6,.5), "void", rot=[0,0,s*10])
    cube("head", (s*3.1-.4,52.4,-5.2), (.8,.8,.4), "eye")
    cube("head", (s*3.6-2.4,54.4,-5.5), (4.8,1.2,1.4), "head", rot=[0,0,-s*17])
    cube("head", (s*3.4-1.8,50.2,-5.1), (3.6,.8,.7), "head", rot=[0,0,-s*8])
cube("head", (-1,50,-5.2), (.6,1.6,.5), "void"); cube("head", (.4,50,-5.2), (.6,1.6,.5), "void")
# thin wet hair
for i in range(46):
    s = random.choice((1,-1)); x = s*random.uniform(2.5,7.8); z = random.uniform(-3.5,4.5)
    if abs(x) < 6.5 and z < 1: z = random.uniform(1.5,4.8)
    top = 59.5 - 5*(abs(x)/7.5)**3; ln = random.uniform(9,21)
    cube("head", (x,top-ln,z), (.28,ln,.28), "hair", rot=[random.uniform(-5,5),0,s*random.uniform(-2,6)], pivot=[x,top,z])

# ---------------- texture atlas (per-face UVs, 4 texels per model pixel) ----------------
tex = Image.new("RGBA", (TW,TH), (0,0,0,0)); glow = Image.new("RGBA", (TW,TH), (0,0,0,0))
PAL = dict(skin=(58,54,54), sinew=(66,30,30), rib=(132,118,100), claw=(24,18,16), head=(150,140,132),
           gum=(104,16,20), void=(7,0,1), tooth=(214,200,158), hair=(12,10,11), eye=(255,250,225))
def dims(c, f):
    w,h,d = c["size"]
    return {"north":(w,h),"south":(w,h),"east":(d,h),"west":(d,h),"up":(w,d),"down":(w,d)}[f]
allf = [(c,f) for b in bones.values() for c in b["cubes"] for f in ("north","south","east","west","up","down")]
def texels(cf): return tuple(max(1,round(v*DENSITY)) for v in dims(*cf))
cx = cy = rowh = 0
for c,f in sorted(allf, key=lambda cf: -texels(cf)[1]):
    w,h = texels((c,f))
    if cx+w > TW: cx, cy, rowh = 0, cy+rowh, 0
    c.setdefault("uv",{})[f] = (cx,cy,w,h); cx += w; rowh = max(rowh,h)
assert cy+rowh <= TH, f"atlas full {cy+rowh}"
def clamp(v): return max(0,min(255,int(v)))
def shade(col,k): return tuple(clamp(v*k) for v in col)+(255,)
for c,f in allf:
    x,y,w,h = c["uv"][f]; kind = c["kind"]
    blot = [[random.uniform(.6,1.18) for _ in range(h//6+2)] for _ in range(w//6+2)]
    for i in range(w):
        for j in range(h):
            fi, fj = i/6, j/6; a, b = int(fi), int(fj); u, v = fi-a, fj-b
            k = ((blot[a][b]*(1-u)+blot[a+1][b]*u)*(1-v) + (blot[a][b+1]*(1-u)+blot[a+1][b+1]*u)*v)
            k *= random.uniform(.88,1.1)
            col = PAL[kind]
            if kind == "tooth":
                g = j/max(1,h-1); k = random.uniform(.93,1.05) * (.72 + .28*min(1, 2.2*min(g,1-g)+.4))
            if kind in ("void","eye","hair"): k = random.uniform(.9,1.1)
            tex.putpixel((x+i,y+j), shade(col,k))
    if kind in ("head","skin") and w > 2 and h > 4:   # veins and splits
        for _ in range(max(1, w*h//260)):
            px, py = random.randrange(w), random.randrange(h)
            col = random.choice(((58,30,40),(38,28,28),(86,22,24)))
            for _ in range(random.randint(6,22)):
                tex.putpixel((x+px,y+py), col+(255,))
                px = max(0,min(w-1,px+random.choice((-1,0,1)))); py = max(0,min(h-1,py+random.choice((0,1))))
    for i in range(w):
        for j in range(h):
            if kind == "eye": glow.putpixel((x+i,y+j), tex.getpixel((x+i,y+j)))
            elif kind == "tooth": glow.putpixel((x+i,y+j), shade(tex.getpixel((x+i,y+j))[:3], .22))
# blood and grime bleeding down from the eyes and the gum line
for c,f in allf:
    if f == "north" and c["kind"] == "head" and c["size"][1] > 5:
        x,y,w,h = c["uv"][f]
        for _ in range(random.randint(0,3)):
            px = random.randrange(w); ln = random.randint(6, min(h,26))
            start = random.choice((h-ln, int(h*.45)))
            for j in range(start, min(h,start+ln)): tex.putpixel((x+px,y+j), (52,6,10,255))
        for i in range(w):
            for j in range(max(0,h-5),h):
                r,g,b,_ = tex.getpixel((x+i,y+j)); m = (j-(h-5))/5
                tex.putpixel((x+i,y+j), (clamp(r*(1-m)+90*m), clamp(g*(1-m)+12*m), clamp(b*(1-m)+16*m), 255))
tex.save(RES+"/textures/entity/vigil.png"); glow.save(RES+"/textures/entity/vigil_glowmask.png")

# ---------------- animations (GeckoLib / Bedrock units: degrees, pixels) ----------------
def a(length, loop, **tracks): return dict(length=length, loop=loop, tracks=tracks)
def R(*k): return ("rotation", {t:list(v) for t,v in k})
def Pn(*k): return ("position", {t:list(v) for t,v in k})
def still(*v): return R((0,v))
def sway(length, base, amp):  # smooth loop around a base pose
    return R(*[(length*i/4, [b+m*math.sin(math.pi*i/2) for b,m in zip(base,amp)]) for i in range(5)])
anims = {}
anims["idle"] = a(6, True,
    torso=[sway(6,(9,0,0),(2,0,1))], neck=[still(8,0,0)],
    head=[R((0,(-12,0,4)),(2.2,(-12,0,6)),(2.35,(-10,0,27)),(4.6,(-10,0,27)),(4.75,(-12,0,4)),(6,(-12,0,4)))],
    jaw=[R((0,(0,0,0)),(3.9,(0,0,0)),(4.0,(9,0,0)),(4.08,(0,0,0)),(4.16,(9,0,0)),(4.24,(0,0,0)),(6,(0,0,0)))],
    arm_l=[sway(6,(-4,0,-5),(2,0,1))], arm_r=[sway(6,(-4,0,5),(-2,0,-1))],
    fore_l=[still(-8,0,0)], fore_r=[still(-8,0,0)])
anims["peek"] = a(5, True,
    root=[Pn((0,(0,-15.5,0)))], torso=[sway(5,(30,0,0),(2,0,0))], neck=[still(6,0,0)],
    leg_l=[still(-80,0,-8)], leg_r=[still(-80,0,8)], shin_l=[still(140,0,0)], shin_r=[still(140,0,0)],
    head=[R((0,(-26,0,0)),(1.5,(-26,0,0)),(2.2,(-22,0,34)),(4,(-22,0,34)),(5,(-26,0,0)))],
    jaw=[sway(5,(6,0,0),(5,0,0))],
    arm_r=[still(-112,-8,10)], fore_r=[still(-40,0,0)],
    hand_r=[R((0,(-15,0,0)),(3,(-15,0,0)),(3.15,(12,0,0)),(3.35,(-15,0,0)),(3.5,(12,0,0)),(3.7,(-15,0,0)),(5,(-15,0,0)))],
    arm_l=[still(-8,0,-6)])
def gait(length, lean, leg, arm, bob, extra=0):
    t = [0, length/4, length/2, 3*length/4, length]
    cyc = lambda vals: R(*[(t[i], vals[i%4]) for i in range(5)])
    return a(length, True,
        root=[Pn(*[(t[i], (0, bob if i%2 else 0, 0)) for i in range(5)])],
        torso=[cyc([(lean,6,0),(lean+3,0,0),(lean,-6,0),(lean+3,0,0)])],
        neck=[still(-lean*.3,0,0)], head=[cyc([(-lean*.7,0,5),(-lean*.7,0,0),(-lean*.7,0,-5),(-lean*.7,0,0)])],
        jaw=[cyc([(extra,0,0),(extra+6,0,0),(extra,0,0),(extra+6,0,0)])],
        leg_l=[cyc([(-leg,0,0),(0,0,0),(leg*.8,0,0),(-leg*.4,0,0)])], shin_l=[cyc([(8,0,0),(8,0,0),(25,0,0),(leg*1.5,0,0)])],
        leg_r=[cyc([(leg*.8,0,0),(-leg*.4,0,0),(-leg,0,0),(0,0,0)])], shin_r=[cyc([(25,0,0),(leg*1.5,0,0),(8,0,0),(8,0,0)])],
        arm_l=[cyc([(arm[0]+arm[1],0,-9),(arm[0],0,-9),(arm[0]-arm[1],0,-9),(arm[0],0,-9)])],
        arm_r=[cyc([(arm[0]-arm[1],0,9),(arm[0],0,9),(arm[0]+arm[1],0,9),(arm[0],0,9)])],
        fore_l=[still(-25,0,0)], fore_r=[still(-25,0,0)])
anims["walk"]  = gait(1.6, 14, 24, (-6,16), .8)
anims["chase"] = gait(0.6, 38, 45, (-70,30), 2.5, 24)
anims["crawl"] = a(0.8, True,
    root=[Pn((0,(0,-9,0)))], torso=[R((0,(84,5,0)),(0.4,(84,-5,0)),(0.8,(84,5,0)))],
    neck=[still(-30,0,0)], head=[R((0,(-50,0,10)),(0.4,(-50,0,-10)),(0.8,(-50,0,10)))], jaw=[still(20,0,0)],
    arm_l=[R((0,(-150,0,-28)),(0.4,(-70,0,-28)),(0.8,(-150,0,-28)))], arm_r=[R((0,(-70,0,28)),(0.4,(-150,0,28)),(0.8,(-70,0,28)))],
    fore_l=[still(-15,0,0)], fore_r=[still(-15,0,0)],
    leg_l=[R((0,(-40,0,-22)),(0.4,(-85,0,-22)),(0.8,(-40,0,-22)))], leg_r=[R((0,(-85,0,22)),(0.4,(-40,0,22)),(0.8,(-85,0,22)))],
    shin_l=[still(95,0,0)], shin_r=[still(95,0,0)])
anims["climb"] = a(0.8, True,
    torso=[R((0,(16,8,0)),(0.4,(16,-8,0)),(0.8,(16,8,0)))], neck=[still(-10,0,0)],
    head=[R((0,(-28,0,14)),(0.4,(-28,0,-14)),(0.8,(-28,0,14)))], jaw=[still(16,0,0)],
    arm_l=[R((0,(-170,0,20)),(0.4,(-100,0,26)),(0.8,(-170,0,20)))], arm_r=[R((0,(-100,0,-26)),(0.4,(-170,0,-20)),(0.8,(-100,0,-26)))],
    fore_l=[still(-20,0,0)], fore_r=[still(-20,0,0)],
    leg_l=[R((0,(-20,0,-14)),(0.4,(-80,0,-18)),(0.8,(-20,0,-14)))], leg_r=[R((0,(-80,0,18)),(0.4,(-20,0,14)),(0.8,(-80,0,18)))],
    shin_l=[still(70,0,0)], shin_r=[still(70,0,0)])
anims["attack"] = a(0.6, False,
    torso=[R((0,(12,0,0)),(0.18,(-8,0,0)),(0.3,(42,0,0)),(0.6,(12,0,0)))],
    head=[R((0,(-10,0,0)),(0.3,(-36,0,14)),(0.6,(-10,0,0)))], jaw=[R((0,(0,0,0)),(0.18,(38,0,0)),(0.3,(2,0,0)),(0.6,(0,0,0)))],
    arm_l=[R((0,(-10,0,-8)),(0.18,(-165,0,22)),(0.3,(-50,0,6)),(0.6,(-10,0,-8)))],
    arm_r=[R((0,(-10,0,8)),(0.18,(-165,0,-22)),(0.3,(-50,0,-6)),(0.6,(-10,0,8)))],
    fore_l=[still(-20,0,0)], fore_r=[still(-20,0,0)])
shake = [(i*0.1, (-22 + (6 if i%2 else -6), (10 if i%3 else -10), (14 if i%2 else -14))) for i in range(13)]
anims["scream"] = a(1.2, False,
    torso=[R((0,(5,0,0)),(0.15,(28,0,0)),(1.2,(28,0,0)))], head=[R(*shake)],
    jaw=[R((0,(0,0,0)),(0.12,(46,0,0)),(1.2,(46,0,0)))],
    arm_l=[R((0,(0,0,0)),(0.2,(-20,0,-58)),(1.2,(-20,0,-58)))], arm_r=[R((0,(0,0,0)),(0.2,(-20,0,58)),(1.2,(-20,0,58)))],
    fore_l=[still(-35,0,0)], fore_r=[still(-35,0,0)])

def num(v): return [round(x,3) for x in v]
ga = {}
for name, an in anims.items():
    bd = {}
    for b, trs in an["tracks"].items():
        for chan, keys in trs:
            bd.setdefault(b,{})[chan] = {("%.4f"%t): num(v) for t,v in sorted(keys.items())}
    ga["animation.vigil."+name] = dict(loop=an["loop"], animation_length=an["length"], bones=bd)
json.dump({"format_version":"1.8.0","animations":ga}, open(RES+"/animations/vigil.animation.json","w"), indent=1)
gb = []
for b in bones.values():
    cs = []
    for c in b["cubes"]:
        e = dict(origin=num(c["origin"]), size=num(c["size"]),
                 uv={f: {"uv":[u,v], "uv_size":[w,h]} for f,(u,v,w,h) in c["uv"].items()})
        if c["rot"]: e["rotation"] = num(c["rot"]); e["pivot"] = num(c["pivot"])
        cs.append(e)
    e = dict(name=b["name"], pivot=b["pivot"], cubes=cs)
    if b["parent"]: e["parent"] = b["parent"]
    gb.append(e)
json.dump({"format_version":"1.12.0","minecraft:geometry":[{"description":{"identifier":"geometry.vigil",
    "texture_width":TW,"texture_height":TH,"visible_bounds_width":6,"visible_bounds_height":6,"visible_bounds_offset":[0,2,0]},"bones":gb}]},
    open(RES+"/geo/vigil.geo.json","w"))

# ---------------- Blender scene ----------------
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
def bl(p): return Vector((p[0],p[2],p[1]))/16
def material(name, img, gimg):
    m = bpy.data.materials.new(name); m.use_nodes = True; nt = m.node_tree
    bsdf = nt.nodes["Principled BSDF"]; bsdf.inputs["Roughness"].default_value = .85
    def t(path):
        n = nt.nodes.new("ShaderNodeTexImage"); n.image = bpy.data.images.load(os.path.abspath(path)); n.interpolation = "Closest"; return n
    nt.links.new(t(img).outputs["Color"], bsdf.inputs["Base Color"])
    nt.links.new(t(gimg).outputs["Color"], bsdf.inputs["Emission Color"])
    bsdf.inputs["Emission Strength"].default_value = 1.6
    return m
mat = material("vigil", RES+"/textures/entity/vigil.png", RES+"/textures/entity/vigil_glowmask.png")
objs = {}
for b in bones.values():
    e = bpy.data.objects.new(b["name"], None); sc.collection.objects.link(e); objs[b["name"]] = e
    e.rotation_mode = "XZY"
    if b["parent"]:
        e.parent = objs[b["parent"]]; e.location = bl(b["pivot"]) - bl(bones[b["parent"]]["pivot"])
    else: e.location = bl(b["pivot"])
    for k, c in enumerate(b["cubes"]):
        o,s = c["origin"], c["size"]; x0,y0,z0 = o; x1,y1,z1 = (o[i]+s[i] for i in range(3))
        quads = {"north":[(x0,y1,z0),(x1,y1,z0),(x1,y0,z0),(x0,y0,z0)], "south":[(x1,y1,z1),(x0,y1,z1),(x0,y0,z1),(x1,y0,z1)],
                 "east":[(x0,y1,z1),(x0,y1,z0),(x0,y0,z0),(x0,y0,z1)], "west":[(x1,y1,z0),(x1,y1,z1),(x1,y0,z1),(x1,y0,z0)],
                 "up":[(x0,y1,z1),(x1,y1,z1),(x1,y1,z0),(x0,y1,z0)], "down":[(x0,y0,z0),(x1,y0,z0),(x1,y0,z1),(x0,y0,z1)]}
        verts, fs, uvs = [], [], []
        turn = None
        if c["rot"]:
            r = c["rot"]; turn = mathutils.Euler((math.radians(r[0]), math.radians(r[2]), math.radians(-r[1])), "XZY").to_matrix()
        def place(p):
            v = bl(p)
            if turn: v = turn @ (v - bl(c["pivot"])) + bl(c["pivot"])
            return v - bl(b["pivot"])
        for f,(u,v,w,h) in c["uv"].items():
            n = len(verts); verts += [place(p) for p in quads[f]]; fs.append([n,n+1,n+2,n+3])
            uvs += [(u/TW,1-v/TH), ((u+w)/TW,1-v/TH), ((u+w)/TW,1-(v+h)/TH), (u/TW,1-(v+h)/TH)]
        me = bpy.data.meshes.new(f"{b['name']}_{k}"); me.from_pydata(verts, [], fs)
        layer = me.uv_layers.new()
        for i,uv in enumerate(uvs): layer.data[i].uv = uv
        me.materials.append(mat)
        ob = bpy.data.objects.new(me.name, me); sc.collection.objects.link(ob); ob.parent = e

def pose(name, t):
    for n,e in objs.items():
        b = bones[n]; e.rotation_euler = (0,0,0)
        e.location = bl(b["pivot"]) - (bl(bones[b["parent"]]["pivot"]) if b["parent"] else Vector())
    for n,trs in anims[name]["tracks"].items():
        for chan, keys in trs:
            ks = sorted(keys); lo = max([k for k in ks if k<=t] or [ks[0]]); hi = min([k for k in ks if k>=t] or [ks[-1]])
            f = 0 if hi==lo else (t-lo)/(hi-lo)
            v = [p+(q-p)*f for p,q in zip(keys[lo],keys[hi])]
            if chan=="rotation": objs[n].rotation_euler = (math.radians(v[0]), math.radians(v[2]), math.radians(-v[1]))
            else: objs[n].location += bl(v)

cam = bpy.data.objects.new("cam", bpy.data.cameras.new("cam")); sc.collection.objects.link(cam); sc.camera = cam
def look(pos, target, lens):
    cam.location = pos; cam.data.lens = lens
    cam.rotation_euler = (Vector(target)-Vector(pos)).to_track_quat("-Z","Y").to_euler()
for loc, col, power in (((-3,-4,5),(.72,.8,1),230), ((4,2,4),(.45,.6,1),380), ((1.2,-3,.4),(1,.3,.2),90)):
    l = bpy.data.lights.new("l","AREA"); l.color = col; l.energy = power; l.size = 2
    o = bpy.data.objects.new("l",l); sc.collection.objects.link(o); o.location = loc
    o.rotation_euler = (Vector((0,0,2))-Vector(loc)).to_track_quat("-Z","Y").to_euler()
w = bpy.data.worlds.new("w"); sc.world = w; w.use_nodes = True
bg = w.node_tree.nodes["Background"]; bg.inputs["Color"].default_value = (.025,.032,.05,1)
sc.render.engine = "CYCLES"; sc.cycles.samples = 32; sc.cycles.use_denoising = False
sc.view_settings.view_transform = "Standard"
def render(path, rx, ry, transparent=False):
    sc.render.resolution_x, sc.render.resolution_y = rx, ry; sc.render.film_transparent = transparent
    sc.render.filepath = os.path.abspath(path); bpy.ops.render.render(write_still=True)

for name, t in (("idle",3.0),("peek",2.5),("chase",.15),("crawl",.1),("climb",.1),("attack",.18),("scream",.6)):
    pose(name, t); look((3.4,-8.4,2.7), (0,0,2.05), 60); render(f"art/{name}.png", 440, 600)
sheet = Image.new("RGB", (1760,1200))
for i,n in enumerate(("idle","peek","chase","scream","crawl","climb","attack")):
    sheet.paste(Image.open(f"art/{n}.png").convert("RGB"), (440*(i%4), 600*(i//4)))
pose("scream",.6); look((.6,-4.6,3.0), (0,0,2.95), 70); render("art/face.png", 440, 600)
sheet.paste(Image.open("art/face.png").convert("RGB"), (1320,600))
sheet.save("art/preview_sheet.png")
pose("scream", .6)
bpy.context.view_layer.update()
hp = objs["head"].matrix_world.translation.copy()
look(hp+Vector((0,-3.1,.05)), hp+Vector((0,0,.3)), 55)
render(RES+"/textures/gui/jumpscare.png", 512, 512, True)
pose("idle", 0)
# keyframed actions inside the .blend, one scene marker per animation
frame = 1
sc.render.fps = 20
for name, an in anims.items():
    sc.timeline_markers.new(name, frame=frame)
    n = int(an["length"]*20)
    for f in range(n+1):
        pose(name, f/20)
        for e in objs.values():
            e.keyframe_insert("rotation_euler", frame=frame+f); e.keyframe_insert("location", frame=frame+f)
    frame += n+10
sc.frame_end = frame; sc.frame_set(1)
bpy.ops.file.pack_all()
bpy.ops.wm.save_as_mainfile(filepath=os.path.abspath("art/vigil.blend"))
print("done")
