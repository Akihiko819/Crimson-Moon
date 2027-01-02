"""Builds the Vigil in Blender, renders previews, and exports GeckoLib files from the same data.
Run from the project root:  python3 tools/make_model.py   (needs bpy, numpy, pillow)"""
import bpy, json, math, os, random, mathutils
from mathutils import Vector
from PIL import Image, ImageDraw
random.seed(13)
RES = "src/main/resources/assets/vigil"
for d in (RES+"/geo", RES+"/animations", RES+"/textures/entity", RES+"/textures/gui", "art"):
    os.makedirs(d, exist_ok=True)
TW = TH = 256
DENSITY = 2  # chunky, vanilla-looking pixels

bones = {}
def bone(name, parent, pivot):
    bones[name] = dict(name=name, parent=parent, pivot=list(pivot), cubes=[])
def cube(b, origin, size, kind="cloth", rot=None, pivot=None):
    bones[b]["cubes"].append(dict(origin=list(origin), size=list(size), kind=kind, rot=rot, pivot=pivot))

# The Drenched: a hooded, soaked thing with a curved grin
bone("root", None, (0,0,0))
bone("hips", "root", (0,24,0)); cube("hips", (-4,22,-2), (8,3,4))
for s, n in ((1,"l"), (-1,"r")):
    x = 3*s
    bone("leg_"+n, "hips", (x,23,0)); cube("leg_"+n, (x-2,11,-2), (4,12,4))
    bone("shin_"+n, "leg_"+n, (x,12,0)); cube("shin_"+n, (x-1,1,-1), (2,11,2), "skin")
    cube("shin_"+n, (x-2,6,-2), (4,6,4)); cube("shin_"+n, (x-2,4,-2), (1,2,1), "wet"); cube("shin_"+n, (x+1,3,1), (1,3,1), "wet")
    bone("foot_"+n, "shin_"+n, (x,1,0)); cube("foot_"+n, (x-2,0,-4), (4,2,6), "skin")
bone("torso", "hips", (0,24,0))
cube("torso", (-5,24,-2), (10,10,5))
bone("chest", "torso", (0,31,1)); cube("chest", (-6,33,-3), (12,7,7)); cube("chest", (-4,34,3), (8,5,2))
for x, ln in ((-5,7),(-2,11),(1,5),(4,9)): cube("torso", (x,34-ln,-3), (1,ln,1), "wet")
for s, n in ((1,"l"), (-1,"r")):
    x = 7*s
    bone("arm_"+n, "chest", (x,39,1)); cube("arm_"+n, (x-2,28,-1), (4,13,4))
    bone("fore_"+n, "arm_"+n, (x,28,1)); cube("fore_"+n, (x-1,14,0), (2,14,2), "skin"); cube("fore_"+n, (x-2,23,-1), (4,5,4))
    bone("hand_"+n, "fore_"+n, (x,14,1)); cube("hand_"+n, (x-2,11,0), (4,3,2), "skin")
    for i, k in zip((-2,-.75,.5,1.75), (.85,1,1.1,.9)):
        py, pz = 11.3, 1.0
        for seg, (ln, ang, kind) in enumerate(((4.4,-52,"skin"), (4.0,-10,"skin"), (3.2,42,"skin"), (2.2,92,"claw"))):
            ln *= k; t = (1.05,.95,.85,.6)[seg]; x = x_mid = 7*s + i + .45 + i*.12*seg
            cube("hand_"+n, (x-t/2,py-ln-.15,pz-t/2), (t,ln+.3,t), kind, rot=[ang,0,0], pivot=[x,py,pz])
            py -= ln*math.cos(math.radians(ang)); pz += ln*math.sin(math.radians(ang))
bone("neck", "chest", (0,39,1)); cube("neck", (-2,39,-1), (4,4,3), "skin")

bone("head", "neck", (0,45,1))
bone("jaw", "head", (0,46,3))
cube("head", (-6,45,-4), (12,10,8), "face")
cube("head", (-5,39,-2), (10,6,1), "void")
cube("jaw", (-6,40,-4), (12,5,6), "chin")
# sewn-shut mouth: each stitch is split, so the halves tear apart when the jaw drops
for x, tilt in ((-3.9,12),(-2.4,-8),(-.8,6),(.8,-11),(2.3,9),(3.8,-6)):
    cube("head", (x-.2,45,-4.4), (.45,1.7,.4), "thread", rot=[0,0,tilt], pivot=[x,45,-4.2])
    cube("jaw", (x-.2,43.4,-4.4), (.45,1.6,.4), "thread", rot=[0,0,-tilt], pivot=[x,45,-4.2])
# raised white pupils, big enough to read from across a field
for s in (-1,1): cube("head", (s*2.3-.8,50,-4.5), (1.6,1.6,.6), "eye")
# hood
cube("head", (-8,42,-5), (2,15,10)); cube("head", (6,42,-5), (2,15,10))
cube("head", (-6,55,-5), (12,2,10)); cube("head", (-7,40,4), (14,17,2)); cube("head", (-6,57,-3), (12,1,8), "wet")
for s in (-8,7):
    cube("head", (s,37,-5), (1,5,2), "wet"); cube("head", (s,39,1), (1,3,3))
for x, ln in ((-5,2),(-1,1),(3,3)): cube("head", (x,55-ln,-5), (1,ln,1))

# ---------------- flat pixel textures ----------------
tex = Image.new("RGBA", (TW,TH), (0,0,0,0)); glow = Image.new("RGBA", (TW,TH), (0,0,0,0))
PAL = dict(cloth=(40,40,44), wet=(58,66,80), skin=(112,94,80), gum=(112,16,20), void=(8,0,1),
           tooth=(222,206,160), claw=(22,18,16), eye=(255,248,220), face=(176,170,158), chin=(176,170,158), thread=(20,12,10))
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
def shade(col,k): return tuple(max(0,min(255,int(v*k))) for v in col)+(255,)
for c,f in allf:
    x,y,w,h = c["uv"][f]; kind = c["kind"]
    for i in range(w):
        for j in range(h):
            k = random.choice((.82,.92,1,1,1.08,1.16))
            if kind in ("void","eye"): k = 1
            if kind == "tooth": k = .7 if j in (0,h-1) and h > 2 else random.choice((.95,1,1.04))
            tex.putpixel((x+i,y+j), shade(PAL[kind],k))
            if kind == "eye": glow.putpixel((x+i,y+j), shade(PAL[kind],1))
# paint the face, pixel by pixel (24x20 texels above the mouth, 24x10 below)
def north(kind): return next(c["uv"]["north"] for b in bones.values() for c in b["cubes"] if c["kind"]==kind)
def paint(kind, i, j, col):
    x,y,w,h = north(kind)
    if 0<=i<w and 0<=j<h: tex.putpixel((x+i,y+j), col+(255,))
SHADE, DEEP, BLACK = (118,108,102), (62,48,50), (6,2,3)
for ex, ey, rx, ry in ((6,7,3.4,3.8),(17,8.5,3.0,4.6)):      # two hollows that don't match
    for i in range(24):
        for j in range(20):
            d = ((i-ex)/rx)**2 + ((j-ey)/ry)**2
            if d < 1: paint("face",i,j,BLACK)
            elif d < 1.6: paint("face",i,j,DEEP)
            elif d < 2.3: paint("face",i,j,SHADE)
for x0, y0, n in ((5,11,9),(7,10,5),(17,13,7),(18,12,4)):    # black running down from them
    for j in range(y0, min(20,y0+n)): paint("face", x0 + (1 if j > y0+4 else 0), j, DEEP if j > y0+n-3 else BLACK)
for i in range(4,21):                                        # the closed mouth
    paint("face",i,19,BLACK); paint("chin",i,0,BLACK); paint("chin",i,1,DEEP if i%3 else SHADE)
for i,j in ((3,18),(2,17),(21,18),(22,17),(11,0),(11,1),(12,2),(12,3),(2,12),(3,13),(21,3),(22,4)): paint("face",i,j,SHADE)
tex.save(RES+"/textures/entity/vigil.png"); glow.save(RES+"/textures/entity/vigil_eyes.png")

# shrink the head to about a player's (8 px in game, after the renderer's 0.82 scale)
def shrink(p): return [p[0]*.625, 40+(p[1]-40)*.625, p[2]*.625]
for n in ("head","jaw"):
    bones[n]["pivot"] = shrink(bones[n]["pivot"])
    for c in bones[n]["cubes"]:
        c["origin"] = shrink(c["origin"]); c["size"] = [v*.625 for v in c["size"]]
        if c["pivot"]: c["pivot"] = shrink(c["pivot"])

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
def sprint(length=0.56, steps=16):
    """A loping all-out run, sampled from curves so nothing snaps between a few poses."""
    times = [length*i/steps for i in range(steps+1)]
    def track(kind, fn): return kind(*[(t, fn(2*math.pi*t/length)) for t in times])
    sin, cos = math.sin, math.cos
    def leg(w): return (-14-50*cos(w), 0, 0)                                   # forward at w=0, driving back at w=pi
    def knee(w): return (14+95*max(0,-sin(w))**1.3+18*max(0,sin(w)), 0, 0)      # folds up while swinging through
    def foot(w): return (-14*cos(w)+16*max(0,-sin(w)), 0, 0)
    half = math.pi
    tr = {
        "root":  [track(Pn, lambda w: (0, 2.6*abs(sin(w))-1.4, 0))],
        "hips":  [track(R, lambda w: (0, 7*cos(w), 3*sin(w)))],
        "torso": [track(R, lambda w: (28+6*cos(2*w), 5*cos(w), -2*sin(w)))],
        "chest": [track(R, lambda w: (20+7*cos(2*w-1), -16*cos(w), 0))],           # shoulders twist against the hips
        "neck":  [track(R, lambda w: (-24-6*cos(2*w-.6), 5*cos(w), 0))],
        "head":  [track(R, lambda w: (-22-5*cos(2*w-1.2), 5*cos(w), 9*sin(w-.8)))],  # lolls as it runs
        "jaw":   [track(R, lambda w: (24+10*cos(2*w-1.5), 0, 0))],
    }
    for side, off, out in (("l",0,-1), ("r",half,1)):
        tr["leg_"+side]  = [track(R, lambda w, o=off: leg(w+o))]
        tr["shin_"+side] = [track(R, lambda w, o=off: knee(w+o))]
        tr["foot_"+side] = [track(R, lambda w, o=off: foot(w+o))]
        # arms swing opposite the leg on the same side, clawing out in front
        tr["arm_"+side]  = [track(R, lambda w, o=off, s=out: (-52+62*cos(w+o), 0, s*(14+8*sin(w+o))))]
        tr["fore_"+side] = [track(R, lambda w, o=off: (-38-34*max(0,-cos(w+o-.5)), 0, 0))]
        tr["hand_"+side] = [track(R, lambda w, o=off: (-10+30*sin(w+o-1.1), 0, 0))]  # wrists trail behind
    return a(length, True, **tr)
anims["chase"] = sprint()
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
anims["tap"] = a(1.2, False,  # knuckles hit the pane at .15, .45 and .75 seconds
    arm_r=[still(-112,-8,10)],
    fore_r=[R((0,(-62,0,0)),(0.15,(-28,0,0)),(0.3,(-62,0,0)),(0.45,(-28,0,0)),(0.6,(-62,0,0)),(0.75,(-24,0,0)),(1.2,(-40,0,0)))],
    hand_r=[R((0,(-35,0,0)),(0.15,(20,0,0)),(0.3,(-35,0,0)),(0.45,(20,0,0)),(0.6,(-35,0,0)),(0.75,(24,0,0)),(1.2,(-15,0,0)))])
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

# arch the body forward: lean the hips, bend the spine, then lift the head so it still looks at you
HUNCH = {"idle":(14,32,-24,-34), "walk":(10,32,-22,-30), "attack":(10,24,-18,-20), "scream":(6,22,-12,-14)}
for name, (lean, bend, neck, arms) in HUNCH.items():
    tr = anims[name]["tracks"]
    def offset(bone_name, dx):
        old = tr.get(bone_name) or [still(0,0,0)]
        tr[bone_name] = [(c, {t:[v[0]+dx,v[1],v[2]] for t,v in keys.items()}) if c=="rotation" else (c,keys) for c,keys in old]
    offset("torso", lean); offset("neck", neck); offset("arm_l", arms); offset("arm_r", arms)
    tr["chest"] = [still(bend,0,0)]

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
mat = material("vigil", RES+"/textures/entity/vigil.png", RES+"/textures/entity/vigil_eyes.png")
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
pose("scream",.6); look((.5,-3.6,2.7), (0,0,2.6), 70); render("art/face.png", 440, 600)
sheet.paste(Image.open("art/face.png").convert("RGB"), (1320,600))
sheet.save("art/preview_sheet.png")
strip = Image.new("RGB", (1760,500))
for i in range(4):
    pose("chase", .56*i/4); look((-9,-3.5,2.4), (0,-.1,1.6), 62); render("art/run.png", 440, 500)
    strip.paste(Image.open("art/run.png").convert("RGB"), (440*i,0))
strip.save("art/run_cycle.png")
pose("idle",3.0); look((8,-2.5,2.2), (0,-.2,1.8), 62); render("art/side.png", 440, 600)
pose("scream", .6)
bpy.context.view_layer.update()
hp = objs["head"].matrix_world.translation.copy()
look(hp+Vector((0,-2.1,0)), hp+Vector((0,0,.12)), 55)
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
