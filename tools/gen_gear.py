"""3D armour and boss models: one description builds the textures, the Java model code, icons and previews."""
import json, math, os, random, sys
import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', 'common', 'src', 'main')
ASSETS = f'{ROOT}/resources/assets/crimsonmoon'
DATA = f'{ROOT}/resources/data'
JAVA = f'{ROOT}/java/com/crimsonmoon/client/GearModels.java'
RES = 4  # texture pixels per model unit

def dump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: json.dump(obj, f, indent=1)

# ---------------------------------------------------------------- model description
PIVOT = {'head': (0, 0, 0), 'hat': (0, 0, 0), 'body': (0, 0, 0), 'waist': (0, 0, 0),
         'right_arm': (-5, 2, 0), 'left_arm': (5, 2, 0),
         'right_leg': (-1.9, 12, 0), 'left_leg': (1.9, 12, 0), 'right_boot': (-1.9, 12, 0), 'left_boot': (1.9, 12, 0)}
MIRROR = {'right_arm': 'left_arm', 'right_leg': 'left_leg', 'right_boot': 'left_boot'}

class Model:
    def __init__(self, name, bones):
        self.name = name; self.bones = {b: [] for b in bones}

    def box(self, bone, x, y, z, w, h, d, mat, inflate=0.0, rot=(0, 0, 0), at=None, **deco):
        """A cuboid. With rot, (x,y,z) are relative to the point `at` (inside the bone), which it turns around."""
        self.bones[bone].append(dict(o=(x, y, z), s=(w, h, d), mat=mat, inflate=inflate, rot=rot, at=at or (0, 0, 0), deco=deco))

    def both(self, bone, x, y, z, w, h, d, mat, inflate=0.0, rot=(0, 0, 0), at=None, **deco):
        """The same on the other side of the body. `bone` is the right-hand one (or head / body)."""
        self.box(bone, x, y, z, w, h, d, mat, inflate, rot, at, **deco)
        a = at or (0, 0, 0)
        self.box(MIRROR.get(bone, bone), -x - w, y, z, w, h, d, mat, inflate, (rot[0], -rot[1], -rot[2]), (-a[0], a[1], a[2]), **deco)

# ---------------------------------------------------------------- painting
COLOURS = {  # base, rim
    'lacquer': ((38, 32, 44), (206, 160, 92)), 'crimson': ((158, 18, 38), (232, 184, 108)),
    'dark_red': ((88, 8, 24), (170, 40, 52)), 'gold': ((214, 164, 82), (255, 226, 150)),
    'cloth': ((30, 22, 34), (60, 40, 56)), 'red_cloth': ((126, 10, 30), (168, 28, 46)),
    'lace': ((34, 24, 34), (200, 30, 50)), 'steel': ((112, 108, 128), (200, 198, 216)),
    'bone': ((214, 204, 188), (246, 238, 222)), 'leather': ((62, 38, 34), (112, 74, 56)),
    'straw': ((168, 124, 66), (214, 176, 104)), 'void': ((12, 6, 12), (24, 10, 20)),
    'glow': ((255, 62, 70), (255, 190, 180)), 'moon': ((255, 214, 196), (255, 244, 236)),
}
GLOWING = {'glow', 'moon'}

def paint_face(mat, w, h, face, deco, seed):
    rnd = random.Random(seed)
    base, rim = (np.array(c, float) for c in COLOURS[mat])
    W, H = max(1, int(round(w * RES))), max(1, int(round(h * RES)))
    X, Y = np.meshgrid((np.arange(W) + .5) / W, (np.arange(H) + .5) / H)
    px, py = X * w, Y * h
    light = {'up': 1.22, 'front': 1.05, 'back': .86, 'right': .92, 'left': .92, 'down': .62}[face]
    col = base[None, None] * (1.16 - .34 * Y)[..., None] * light
    noise = np.random.default_rng(seed).random((H, W))
    col *= (1 + (noise - .5) * {'cloth': .16, 'red_cloth': .16, 'leather': .2, 'straw': .28, 'bone': .1}.get(mat, .06))[..., None]
    if mat in ('cloth', 'red_cloth'):
        col *= (1 + .2 * np.sin(px * 2.3 + np.sin(py * .7 + seed)))[..., None]
    if mat == 'straw':
        col[((px * 1.7 + py * .35) % 1) < .2] *= .7
    if mat == 'lace':
        band = (py % 2.0) < 1.15
        col[band] = np.array((140, 12, 34)) * light
        col[band & ((px % 1.5) < .3)] *= .6
        col[(py % 2.0) > 1.75] *= .6
    if mat in ('lacquer', 'crimson', 'dark_red', 'steel', 'gold'):
        sheen = np.exp(-((X - Y * .5 - .2) / .13) ** 2)
        col += sheen[..., None] * np.array((70, 60, 70)) * (1 if face in ('front', 'up') else .45)
    if mat not in GLOWING and mat not in ('void', 'cloth', 'straw') and min(w, h) >= 1:
        t = .5
        edge = (px < t) | (py < t) | (px > w - t) | (py > h - t)
        col[edge] = rim * light
        inner = ~edge & ((px < t + .25) | (py < t + .25) | (px > w - t - .25) | (py > h - t - .25))
        col[inner] *= .6
        if deco.get('rivets') and w >= 3 and h >= 3:
            for cx in (1.3, w - 1.3):
                for cy in (1.3, h - 1.3):
                    dot = np.hypot(px - cx, py - cy)
                    col[dot < .45] = rim * light
                    col[dot < .2] = (255, 240, 210)
    if mat in ('cloth', 'red_cloth') and deco.get('hem') and face in ('front', 'back', 'right', 'left'):
        col[py > h - .9] = np.array((214, 164, 82)) * light
        col[(py > h - 1.9) & (py < h - 1.4)] = (150, 20, 40)
    if deco.get('tatter') and face in ('front', 'back', 'right', 'left'):
        depth = 1.0 + 1.6 * np.abs(np.sin(px * 1.9 + seed)) + .8 * np.abs(np.sin(px * 4.7))
        hole = py > h - depth
    else:
        hole = np.zeros((H, W), bool)
    glow = np.zeros((H, W), bool)
    if mat in GLOWING:
        col = base[None, None] + (rim - base)[None, None] * np.clip(1 - np.hypot(X - .5, Y - .5) * 1.6, 0, 1)[..., None]
        glow[:] = True
    if deco.get('emblem') and face == deco.get('emblem_face', 'front'):
        r = deco['emblem']
        cx, cy = w / 2, h / 2
        moon = (np.hypot(px - cx, py - cy) < r) & (np.hypot(px - cx - r * .5, py - cy + r * .25) > r * .82)
        col[moon] = (255, 92, 92)
        glow |= moon
    if deco.get('runes') and face in ('front', 'back'):
        line = (np.abs(px - w / 2) < .2) & (py > 1) & (py < h - 1)
        for k in range(2, int(h) - 1, 3):
            line |= (np.abs(np.abs(px - w / 2) + np.abs(py - k) - 1.2) < .2)
        col[line] = (255, 70, 80)
        glow |= line
    rgba = np.dstack([np.clip(col, 0, 255), np.where(hole, 0, 255)]).astype(np.uint8)
    lit = rgba.copy()
    lit[~(glow & ~hole)] = 0
    return Image.fromarray(rgba), Image.fromarray(lit)

def faces_of(u, v, w, h, d):
    """Where vanilla's box unwrap puts each face, in model units."""
    return {'up': (u + d, v, w, d), 'down': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
            'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}

def pack(model):
    cubes = [c for bone in model.bones.values() for c in bone]
    for size in ((128, 128), (256, 128), (256, 256), (512, 256)):
        x = y = row = 0; ok = True
        for c in sorted(cubes, key=lambda c: -(c['s'][1] + c['s'][2])):
            w, h, d = c['s']
            bw, bh = math.ceil(2 * (w + d)) + 1, math.ceil(h + d) + 1
            if x + bw > size[0]: x, y, row = 0, y + row, 0
            if y + bh > size[1] or bw > size[0]: ok = False; break
            c['uv'] = (x, y); x += bw; row = max(row, bh)
        if ok: return size
    raise SystemExit(f'{model.name}: does not fit a texture')

def textures(model):
    size = pack(model)
    img = Image.new('RGBA', (size[0] * RES, size[1] * RES)); lit = img.copy()
    n = 0
    for bone in model.bones.values():
        for c in bone:
            for face, (fx, fy, fw, fh) in faces_of(*c['uv'], *c['s']).items():
                n += 1
                a, b = paint_face(c['mat'], fw, fh, face, c['deco'], n * 7 + 3)
                img.paste(a, (int(round(fx * RES)), int(round(fy * RES))))
                lit.paste(b, (int(round(fx * RES)), int(round(fy * RES))))
    model.size = size; model.tex = img; model.lit = lit
    return img, lit

# ---------------------------------------------------------------- Java
def java(models):
    out = ['package com.crimsonmoon.client;', '', '// Generated by tools/gen_gear.py - do not edit by hand.',
           'import net.minecraft.client.model.geom.PartPose;', 'import net.minecraft.client.model.geom.builders.*;', '',
           'final class GearModels {', '    private GearModels() {}', '',
           '    private static PartDefinition bone(PartDefinition root, String name, float x, float y, float z) {',
           '        return root.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x, y, z));', '    }', '',
           '    private static void cube(PartDefinition bone, String name, int u, int v, float x, float y, float z,',
           '                             float w, float h, float d, float inflate, float px, float py, float pz, float rx, float ry, float rz) {',
           '        bone.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(inflate)),',
           '                PartPose.offsetAndRotation(px, py, pz, rx, ry, rz));', '    }']
    for m in models:
        out += ['', f'    static LayerDefinition {m.name}() {{', '        MeshDefinition mesh = new MeshDefinition();', '        PartDefinition root = mesh.getRoot();']
        for bone, cubes in m.bones.items():
            px, py, pz = PIVOT[bone]
            out.append(f'        PartDefinition {bone} = bone(root, "{bone}", {px}F, {py}F, {pz}F);')
            for i, c in enumerate(cubes):
                nums = [*c['o'], *c['s'], c['inflate'], *c['at'], *c['rot']]
                out.append(f'        cube({bone}, "c{i}", {c["uv"][0]}, {c["uv"][1]}, ' + ', '.join(f'{round(float(v), 4)}F' for v in nums) + ');')
        out += [f'        return LayerDefinition.create(mesh, {m.size[0]}, {m.size[1]});', '    }']
    out.append('}')
    os.makedirs(os.path.dirname(JAVA), exist_ok=True)
    open(JAVA, 'w').write('\n'.join(out) + '\n')

# ---------------------------------------------------------------- software renderer for previews and icons
def rotm(rx, ry, rz):  # ModelPart order: Z * Y * X
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    X = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); Y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Z = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Z @ Y @ X

def render(model, yaw, W, H, scale, bones=None, centre=(0, 10, 0), pitch=8, bg=(28, 29, 54), mannequin=False, ss=2):
    W, H, scale = W * ss, H * ss, scale * ss
    img = np.zeros((H, W, 4), np.uint8)
    if bg: img[:] = (*bg, 255)
    zb = np.full((H, W), -1e18)
    tex = np.array(model.tex)
    view = rotm(math.radians(pitch), 0, 0) @ rotm(0, math.radians(yaw), 0)
    def project(p):
        q = view @ (p - np.array(centre, float))
        return np.array([W / 2 + q[0] * scale, H / 2 + q[1] * scale]), -q[2]
    def quad(corner, eu, ev, normal, sample):
        if (view @ normal)[2] >= -.001: return
        o, z0 = project(corner); a, za = project(corner + eu); b, zb_ = project(corner + ev)
        u, v = a - o, b - o
        det = u[0] * v[1] - u[1] * v[0]
        if abs(det) < 1e-6: return
        pts = np.array([o, a, b, a + v])
        xa, ya = np.maximum(np.floor(pts.min(0)).astype(int), 0); xb, yb = np.minimum(np.ceil(pts.max(0)).astype(int), (W - 1, H - 1))
        if xb < xa or yb < ya: return
        X, Y = np.meshgrid(np.arange(xa, xb + 1) + .5, np.arange(ya, yb + 1) + .5)
        s = ((X - o[0]) * v[1] - (Y - o[1]) * v[0]) / det; t = ((Y - o[1]) * u[0] - (X - o[0]) * u[1]) / det
        z = z0 + s * (za - z0) + t * (zb_ - z0)
        px = sample(np.clip(s, 0, .999), np.clip(t, 0, .999))
        sub, zs = img[ya:yb + 1, xa:xb + 1], zb[ya:yb + 1, xa:xb + 1]
        hit = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1) & (z > zs) & (px[..., 3] > 127)
        sub[hit] = px[hit]; zs[hit] = z[hit]
    def cuboid(lo, hi, R, origin, uvs):
        x0, y0, z0 = lo; x1, y1, z1 = hi
        P = lambda x, y, z: R @ np.array([x, y, z], float) + origin
        # corner, edge along texture u, edge along texture v, outward normal (y points down)
        faces = {'front': ((x0, y0, z0), (x1 - x0, 0, 0), (0, y1 - y0, 0), (0, 0, -1)),
                 'back': ((x1, y0, z1), (x0 - x1, 0, 0), (0, y1 - y0, 0), (0, 0, 1)),
                 'right': ((x0, y0, z1), (0, 0, z0 - z1), (0, y1 - y0, 0), (-1, 0, 0)),
                 'left': ((x1, y0, z0), (0, 0, z1 - z0), (0, y1 - y0, 0), (1, 0, 0)),
                 'up': ((x0, y0, z1), (x1 - x0, 0, 0), (0, 0, z0 - z1), (0, -1, 0)),
                 'down': ((x0, y1, z1), (x1 - x0, 0, 0), (0, 0, z0 - z1), (0, 1, 0))}
        for name, (c, eu, ev, n) in faces.items():
            quad(P(*c), R @ np.array(eu, float), R @ np.array(ev, float), R @ np.array(n, float), uvs(name))
    if mannequin:
        for bone, lo, size in (('head', (-4, -8, -4), (8, 8, 8)), ('body', (-4, 0, -2), (8, 12, 4)), ('right_arm', (-3, -2, -2), (4, 12, 4)),
                               ('left_arm', (-1, -2, -2), (4, 12, 4)), ('right_leg', (-2, 0, -2), (4, 12, 4)), ('left_leg', (-2, 0, -2), (4, 12, 4))):
            flat = lambda name: (lambda s, t: np.broadcast_to(np.array((126, 100, 92, 255), np.uint8), (*s.shape, 4)))
            cuboid(lo, np.add(lo, size), np.eye(3), np.array(PIVOT[bone], float), flat)
    for bone, cubes in model.bones.items():
        if bones and bone not in bones: continue
        for c in cubes:
            f = c['inflate']
            lo = np.array(c['o'], float) - f; hi = np.array(c['o'], float) + c['s'] + f
            regions = faces_of(*c['uv'], *c['s'])
            def uvs(name, regions=regions):
                fx, fy, fw, fh = regions[name]
                return lambda s, t: tex[((fy + t * fh) * RES).astype(int), ((fx + s * fw) * RES).astype(int)]
            cuboid(lo, hi, rotm(*c['rot']), np.array(PIVOT[bone], float) + c['at'], uvs)
    return Image.fromarray(img).resize((W // ss, H // ss), Image.LANCZOS)

# ================================================================ armour sets
ARMOR_BONES = ['head', 'body', 'right_arm', 'left_arm', 'waist', 'right_leg', 'left_leg', 'right_boot', 'left_boot']

def base_armor(m, plate, trim_mat, leg_mat, sleeve):
    """The close-fitting layer every set shares; each set then adds its own silhouette."""
    m.box('body', -4, 0, -2, 8, 10, 4, plate, .55, rivets=True)
    m.box('body', -3.5, 1, -3.1, 7, 5, 1, plate, .1, emblem=2.0)
    m.both('right_arm', -3, -2, -2, 4, 5, 4, sleeve, .4)
    m.both('right_arm', -3, 5, -2, 4, 4, 4, plate, .5)
    m.both('right_arm', -3, 3.2, -2, 4, 1.6, 4, 'gold', .55)
    m.box('waist', -4, 9.6, -2, 8, 2, 4, trim_mat, .7)
    m.box('waist', -1.5, 9.4, -3.2, 3, 2.6, 1, 'gold', emblem=1.0)
    m.both('right_leg', -2, 0, -2, 4, 6, 4, leg_mat, .3)
    m.both('right_leg', -2.2, 4.6, -3, 4.4, 2.4, 1, 'gold', .0)
    m.both('right_boot', -2, 6, -2, 4, 6, 4, plate, .55)
    m.both('right_boot', -2.2, 10, -3.6, 4.4, 2.4, 1.6, plate, .1)
    m.both('right_boot', -2, 6, -2, 4, 1, 4, 'gold', .75)

def amatsu():
    """Samurai of the heavenly moon: crescent-crested kabuto, broad sode, laced skirt."""
    m = Model('amatsu', ARMOR_BONES)
    base_armor(m, 'lacquer', 'red_cloth', 'lace', 'lace')
    m.box('head', -4, -8, -4, 8, 3, 8, 'lacquer', 1.0, rivets=True)
    m.box('head', -3, -10.6, -3, 6, 2, 6, 'lacquer', .4)
    m.box('head', -1, -11.6, -1, 2, 1, 2, 'gold', .2)
    m.box('head', -5.2, -5.4, -6.2, 10.4, 1, 2.4, 'crimson')                      # peak
    m.box('head', -1.5, -8.6, -6, 3, 3, 1, 'gold', emblem=1.3)
    m.both('head', -5.6, -.8, -.5, 5, 1.2, 1, 'gold', rot=(0, 0, .75), at=(-.6, -8.6, -5.4))  # crescent horns
    m.both('head', -5.5, -.9, -.5, 4, 1, 1, 'gold', rot=(0, 0, 1.3), at=(-4.2, -11.4, -5.4))
    m.both('head', -6.4, -5, -3.6, 1.4, 5.4, 7.6, 'lace', rot=(0, 0, .2))          # neck guard
    m.box('head', -5.4, -5, 4.4, 10.8, 5, 1.2, 'lace', rot=(0, 0, 0))
    m.box('head', -4, -2.6, -5, 8, 2.6, 1, 'crimson', rivets=True)                   # half mask
    for i in range(3):                                                               # layered sode
        m.both('right_arm', -5 - i * .5, -3 + i * 2.6, -3.2, 2.6 + i * .2, 2.6, 6.4, 'crimson', rot=(0, 0, .14 + i * .05))
    m.both('right_arm', -5.6, -4, -3.4, 4.6, 1.2, 6.8, 'gold', rot=(0, 0, .18))
    for x in (-4.6, -1.5, 1.6):                                                      # kusazuri
        m.box('waist', x, 11, -3.4, 3, 6, 1, 'lace', rot=(0, 0, 0))
        m.box('waist', x, 11, 2.4, 3, 6, 1, 'lace')
    m.both('waist', -1, 0, -2.2, 1, 6, 4.4, 'lace', rot=(0, 0, .08), at=(-4.6, 10.8, 0))
    m.box('body', -3, .5, 2.6, 6, 8, 1, 'red_cloth', hem=True, emblem=2.2, emblem_face='back')
    return m

def tsukikage():
    """Moon-shadow assassin: hood, mask, long split scarf and throwing knives."""
    m = Model('tsukikage', ARMOR_BONES)
    base_armor(m, 'leather', 'red_cloth', 'cloth', 'cloth')
    m.box('head', -4, -8, -4, 8, 2.4, 8, 'cloth', .9)
    m.box('head', -4, -6, 1, 8, 6.4, 3, 'cloth', .9)
    m.both('head', -5.2, -6, -4.4, 1.4, 6.4, 6, 'cloth')
    m.box('head', -3.6, -9.8, -.5, 7.2, 1.4, 5.4, 'cloth', rot=(-.2, 0, 0))
    m.box('head', -4.4, -3.2, -5, 8.8, 3.4, 1.2, 'red_cloth')                        # mask
    m.box('head', -3.6, -6.9, -5.1, 7.2, 1, .6, 'steel', emblem=.45)
    m.box('body', -4.6, -.8, -3, 9.2, 2.4, 6, 'red_cloth')                           # scarf wrap
    m.box('body', -3.8, 0, 2.8, 2.6, 14, .8, 'red_cloth', rot=(.32, 0, .08), tatter=True)
    m.box('body', .8, 0, 2.9, 2.2, 11, .8, 'red_cloth', rot=(.5, 0, -.12), tatter=True)
    m.box('body', -1, -.5, -.6, 2, 14, 1, 'leather', rot=(0, 0, .65), at=(0, .5, -2.9))
    for i in range(3):
        m.box('body', -3.6 + i * 2.1, 2.4 + i * 1.7, -4.2, .8, 3.2, .8, 'steel', rot=(0, 0, 0))
        m.box('body', -3.8 + i * 2.1, 1.6 + i * 1.7, -4.3, 1.2, 1, 1, 'dark_red')
    m.both('right_arm', -4.4, -3, -2.8, 4, 2.2, 5.6, 'leather', rot=(0, 0, .18), rivets=True)
    m.both('right_arm', -4.2, 5, -1, 1, 5, 2, 'steel')                               # arm blades
    m.both('waist', -1.2, 0, -2.4, 1.2, 8, 4.8, 'cloth', rot=(0, 0, .1), at=(-4.3, 10.5, 0), tatter=True)
    m.box('waist', -3.5, 11, 2.4, 7, 7, .8, 'cloth', tatter=True)
    m.box('waist', 1, 11, -3.2, 2.4, 6, .8, 'red_cloth', hem=True)
    return m

def gekko():
    """Moonlight dragoon: swept wings, horned pauldrons, a long war cape."""
    m = Model('gekko', ARMOR_BONES)
    base_armor(m, 'steel', 'dark_red', 'lacquer', 'lacquer')
    m.box('head', -4, -8, -4, 8, 4.4, 8, 'steel', .8, rivets=True)
    m.both('head', -4.8, -3.8, -4.4, 2.6, 4, 7.6, 'steel')                           # cheek guards
    m.box('head', -1, -5, -5.6, 2, 4, 1, 'steel')                                    # nose guard
    m.box('head', -1, -10.6, -5, 2, 2, 10, 'crimson', rot=(0, 0, 0))                 # crest
    m.box('head', -1, -11.6, -2, 2, 1.2, 8, 'crimson')
    m.box('head', -.8, -10.4, 5, 1.6, 6, 2, 'red_cloth', tatter=True)
    for i, (length, lift) in enumerate(((8, .35), (7, .6), (5.5, .85))):             # wings
        m.both('head', -.7, -.8 + i * .2, 0, 1, 1.8, length, 'gold' if i == 0 else 'steel', rot=(lift, -.22, 0), at=(-5, -5.6 + i * 1.3, -1))
    for i in range(2):
        m.both('right_arm', -4.8 - i * .6, -3.4 + i * 2.4, -3, 4.6, 2.6, 6, 'steel', rot=(0, 0, .2 + i * .1), rivets=True)
    m.both('right_arm', -1.2, -5, -.7, 1.4, 5, 1.4, 'crimson', rot=(0, 0, -.55), at=(-3.4, -1.6, 0))  # shoulder horn
    m.box('body', -4.6, -.6, 2.4, 9.2, 2, 1.4, 'gold', emblem=.8, emblem_face='back')
    m.box('body', -4.4, .8, 3, 8.8, 21, .8, 'red_cloth', rot=(.16, 0, 0), hem=True, emblem=2.6, emblem_face='back')
    m.both('right_leg', -1.1, 0, -2.6, 1.1, 5.6, 5.2, 'steel', rot=(0, 0, .1), at=(-2.2, -1.4, 0), rivets=True)
    m.both('right_leg', -.1, -.6, -3.5, 2.0, 6.0, .7, 'red_cloth', hem=True)          # split tabard
    m.both('right_boot', -1, -.5, 0, 1, 1.4, 4, 'gold', rot=(.5, 0, 0), at=(-1.8, 8, 2.4))
    return m

def shingetsu():
    """New-moon reaper: deep cowl, bone ribs, ragged mantle."""
    m = Model('shingetsu', ARMOR_BONES)
    base_armor(m, 'lacquer', 'leather', 'cloth', 'cloth')
    m.box('head', -4, -8, -4, 8, 2, 8, 'cloth', 1.1)
    m.box('head', -4, -6.4, 2, 8, 7, 2, 'cloth', 1.1)
    m.both('head', -5.6, -7.4, -5.2, 1.6, 8.4, 8, 'cloth', rot=(0, 0, .04), tatter=True)
    m.box('head', -5.2, -9.6, -5.8, 10.4, 1.8, 5, 'cloth', rot=(.12, 0, 0))          # cowl overhang
    m.box('head', -3, -9.6, 2.4, 6, 2, 4, 'cloth', rot=(-.45, 0, 0))
    m.box('head', -2.6, -7.6, -6.1, 5.2, 1.8, .8, 'bone', emblem=.8)
    m.both('head', -3.2, -3.4, -4.9, 2.2, 1, .6, 'glow')                             # ember eyes
    m.both('head', -1, -4.4, -.6, 1.2, 4.6, 1.2, 'bone', rot=(0, 0, -.7), at=(-4.6, -7.2, -1))
    for i in range(3):                                                               # ribs
        m.both('body', -4.3, 2.2 + i * 2.3, -3.4, 3.6, 1, 1, 'bone', rot=(0, 0, 0))
    m.box('body', -.6, 1.4, -3.6, 1.2, 7.6, 1, 'bone')
    m.box('body', -5.6, -1, -3.4, 11.2, 3, 6.8, 'cloth', tatter=True)                # mantle
    for x, w, length, lean in ((-5, 3, 19, .22), (-1.8, 3.6, 22, .18), (2, 3, 17, .26)):
        m.box('body', x, .6, 3, w, length, .6, 'cloth', rot=(lean, 0, 0), tatter=True)
    m.both('right_arm', -4.2, -3.2, -2.8, 4.4, 2.8, 5.6, 'bone', rot=(0, 0, .16))
    for k in range(3):
        m.both('right_arm', -4.4, -3 + k * .2, -2 + k * 1.8, .9, 2.8, .9, 'bone', rot=(0, 0, .75))
    for k in range(5):                                                               # hanging chain
        m.box('waist', 3.6 - (k % 2) * .4, 10.6 + k * 1.3, -3.6, 1 + (k % 2) * .8, 1.6, .8, 'steel')
    m.both('waist', -4.8, 11, -2.8, 4, 9, .8, 'cloth', tatter=True)
    m.box('waist', -4, 11, 2.4, 8, 10, .8, 'cloth', tatter=True)
    return m

def kaiki():
    """Eclipse juggernaut: horned great helm and a moon core set in heavy plate."""
    m = Model('kaiki', ARMOR_BONES)
    base_armor(m, 'lacquer', 'crimson', 'steel', 'lacquer')
    m.box('head', -4, -8, -4, 8, 8, 1, 'lacquer', 1.0, rivets=True)                  # face plate
    m.box('head', -4, -8, -2, 8, 8, 6, 'lacquer', 1.0)
    m.box('head', -3.8, -5, -5.5, 7.6, 1.1, .6, 'glow')                              # visor slit
    m.box('head', -.6, -4, -5.6, 1.2, 4, .8, 'glow')
    m.box('head', -1.2, -10, -5.6, 2.4, 4.6, 11, 'crimson', rivets=True)
    for side in (0,):
        m.both('head', -4.4, -1.2, -1.2, 4.6, 2.4, 2.4, 'gold', at=(-4.6, -7, 0), rot=(0, 0, .25))
        m.both('head', -1.2, -4.8, -1, 2.2, 4.8, 2, 'bone', at=(-8.8, -8, 0), rot=(0, 0, -.25))
        m.both('head', -.8, -3.4, -.7, 1.4, 3.4, 1.4, 'bone', at=(-9.9, -12.2, 0), rot=(0, 0, .3))
    m.box('body', -5, -.4, -3.6, 10, 7, 2, 'lacquer', rivets=True)
    m.box('body', -2.4, 1, -4.6, 4.8, 4.8, 1, 'gold')
    m.box('body', -1.6, 1.8, -5.0, 3.2, 3.2, .8, 'moon')
    m.box('body', -3.6, 1, 2.8, 7.2, 8, 2, 'steel', runes=True)
    m.both('right_arm', -7, -5, -4, 7, 5, 8, 'lacquer', rot=(0, 0, .12), rivets=True)
    m.both('right_arm', -7.4, -5.8, -4.4, 7.6, 1.4, 8.8, 'gold', rot=(0, 0, .12))
    m.both('right_arm', -6.6, -.4, -3.4, 4, 2.6, 6.8, 'crimson', rot=(0, 0, .2))
    for z in (-2.6, 1):
        m.both('right_arm', -5.6, -9, z, 1.6, 3.4, 1.6, 'bone', rot=(0, 0, -.2))
    m.both('right_arm', -4, 4.6, -3, 5, 6, 6, 'lacquer', .1, rivets=True)            # gauntlets
    m.both('right_leg', -.6, -.8, -3.7, 2.5, 6.2, 1.1, 'crimson', rivets=True)        # split tasset, front
    m.both('right_leg', -2, -.8, 2.3, 3.9, 5.8, 1.0, 'lacquer', rivets=True)          # and back
    m.both('right_leg', -1.4, 0, -2.8, 1.4, 6.4, 5.6, 'lacquer', rot=(0, 0, .1), at=(-2.2, -1.4, 0), rivets=True)
    m.both('right_boot', -2.8, 7.4, -3, 5.4, 4.8, 6, 'lacquer', rivets=True)
    return m

# ================================================================ bosses
BOSS_BONES = ['head', 'hat', 'body', 'right_arm', 'left_arm', 'right_leg', 'left_leg']

def blood_ronin():
    m = Model('blood_ronin', BOSS_BONES)
    m.box('head', -4, -8, -4, 8, 8, 8, 'void')
    m.box('head', -4.2, -3.6, -4.8, 8.4, 3.8, 1, 'crimson', rivets=True)             # fanged mask
    for x in (-3, -1.2, .6, 2.4): m.box('head', x, -1.4, -5.1, .6, 1.4, .4, 'bone')
    m.both('head', -3.2, -5.4, -4.4, 2.2, 1, .5, 'glow')
    m.box('head', -4.4, -8.4, -3.6, 8.8, 2, 8.6, 'cloth')
    for i, (half, h) in enumerate(((11, .8), (8.4, 1), (6, 1), (3.6, 1.2), (1.4, 1.4))):   # straw hat
        y = -8.6 - sum((.8, 1, 1, 1.2, 1.4)[:i + 1]) + .8
        m.box('head', -half, y, -half, half * 2, h, half * 2, 'straw')
    m.box('head', -1.5, -10, -11.2, 3, 2, .4, 'red_cloth', emblem=.9)
    m.box('head', -1, 0, 0, 2, 11, 1, 'red_cloth', at=(0, -7, 5), rot=(.6, 0, .15), tatter=True)  # hair ribbon
    m.box('body', -4, 0, -2, 8, 12, 4, 'cloth')
    m.box('body', -4.4, -.4, -2.6, 3.2, 12.4, 5.2, 'red_cloth', hem=True)            # open haori
    m.box('body', 1.2, -.4, -2.6, 3.2, 12.4, 5.2, 'red_cloth', hem=True)
    m.box('body', -3, 1, -2.8, 6, 5, .5, 'lace')
    m.box('body', -4.6, 9, -2.9, 9.2, 2.6, 5.8, 'lacquer', emblem=1.0)
    m.box('body', -4.6, 11, 2.2, 9.2, 9, .7, 'red_cloth', rot=(.14, 0, 0), hem=True, emblem=2.4, emblem_face='back')
    m.box('body', -.8, -1, -1, 1.6, 18, 1.8, 'lacquer', at=(4.8, 9.6, 1), rot=(1.05, 0, -.12))     # scabbard
    m.box('body', -1, 14, -1.2, 2, 1, 2.2, 'gold', at=(4.8, 9.6, 1), rot=(1.05, 0, -.12))
    for k, (bone, sx) in enumerate((('right_arm', -3), ('left_arm', -1))):
        m.box(bone, sx, -2, -2, 4, 7, 4, 'red_cloth', .45)
        m.box(bone, sx - .4, 2.6, -2.6, 4.8, 5.4, 5.2, 'red_cloth', hem=True)
        m.box(bone, sx + .2, 7, -1.8, 3.6, 3, 3.6, 'lacquer', .2)
        m.box(bone, sx + .5, 10, -1.5, 3, 2, 3, 'bone')
    m.box('right_arm', -4.6, -3.2, -2.8, 4.4, 2.4, 5.6, 'lacquer', rot=(0, 0, .2), rivets=True)    # one shoulder guard
    m.box('right_arm', -5.2, -1, -2.8, 2, 3, 5.6, 'crimson', rot=(0, 0, .2))
    m.both('right_leg', -2.6, 0, -2.8, 5, 9.6, 5.6, 'cloth', hem=True)               # hakama
    m.both('right_leg', -1.8, 9.4, -1.8, 3.6, 2.6, 3.6, 'leather')
    return m

def moon_reaper():
    m = Model('moon_reaper', BOSS_BONES)
    m.box('head', -3.6, -7.6, -3.6, 7.2, 6, 7, 'bone')                               # skull
    m.box('head', -2.6, -1.8, -3.8, 5.2, 1.8, 3.4, 'bone')
    m.both('head', -2.9, -5.4, -4.0, 2.2, 1.8, .5, 'void')
    m.both('head', -2.4, -5, -4.3, 1.1, 1, .4, 'glow')
    m.box('head', -.5, -3.6, -4.0, 1, 1.2, .5, 'void')
    for x in (-2.2, -1, .2, 1.4): m.box('head', x, -1.9, -4.0, .7, 1, .4, 'bone')
    m.box('head', -4.6, -9.4, -4.6, 9.2, 2, 9.6, 'cloth')                            # cowl
    m.box('head', -4.6, -7.6, 3.4, 9.2, 8.4, 1.6, 'cloth')
    m.both('head', -5.4, -7.8, -4.6, 1.6, 9, 8.4, 'cloth', tatter=True)
    m.box('head', -3.2, -11.2, 0, 6.4, 2.2, 5, 'cloth', rot=(-.35, 0, 0))
    for i in range(9):                                                               # crescent halo
        a = math.radians(-160 + i * 17.5 + 0)
        size = 1 + 1.8 * math.sin((i + 1) / 10 * math.pi)
        m.box('head', -size, -size / 2, -.4, size * 2, size, .8, 'glow' if i % 2 == 0 else 'crimson',
              at=(math.cos(a) * 11, -5 + math.sin(a) * 11, 6), rot=(0, 0, a + math.pi / 2))
    m.box('body', -1, 0, -.6, 2, 12, 2, 'bone')                                      # spine and ribs
    for i in range(4):
        m.box('body', -3.8 + i * .2, 1.2 + i * 2.2, -2.2, 7.6 - i * .4, 1, 1, 'bone')
    m.box('body', -4.4, -.8, -2.6, 2.4, 13, 5.2, 'cloth', tatter=True)
    m.box('body', 2, -.8, -2.6, 2.4, 13, 5.2, 'cloth', tatter=True)
    m.box('body', -1.4, 2.6, -2.6, 2.8, 2.8, .8, 'moon')
    m.box('body', -6, -1.4, -3.4, 12, 3.4, 7, 'cloth', tatter=True)
    for x, w, length, lean in ((-6, 4, 23, .2), (-2.2, 4.4, 26, .14), (2.2, 3.8, 21, .24)):
        m.box('body', x, .4, 2.8, w, length, .7, 'cloth', rot=(lean, 0, 0), tatter=True)
    m.box('body', -5, 11, -3, 10, 2, 6, 'leather', emblem=.9)
    for x, w, length in ((-4.8, 3.2, 12), (-1.4, 2.8, 9), (1.6, 3.2, 13)):
        m.box('body', x, 12.4, -2.8, w, length, .7, 'cloth', tatter=True)
    for k, (bone, sx) in enumerate((('right_arm', -3), ('left_arm', -1))):
        m.box(bone, sx + .5, -2, -1.5, 3, 7, 3, 'cloth', .5)
        m.box(bone, sx + 1.3, 4.6, -.7, 1.4, 6, 1.4, 'bone')
        m.box(bone, sx - .2, 2.4, -2.4, 4.4, 4.4, 4.8, 'cloth', tatter=True)
        for f in range(3): m.box(bone, sx + .2 + f * 1.2, 10.4, -1.2, .7, 2.6, .7, 'bone')
    m.box('right_arm', -5.4, -4, -3, 5.4, 3, 6, 'bone', rot=(0, 0, .25))
    m.box('left_arm', 0, -4, -3, 5.4, 3, 6, 'bone', rot=(0, 0, -.25))
    for bone in ('right_leg', 'left_leg'):
        m.box(bone, -2.4, -1, -2.4, 4.8, 11, 4.8, 'cloth', tatter=True)
    return m

def eclipse_colossus():
    m = Model('eclipse_colossus', BOSS_BONES)
    m.box('head', -4, -7, -4, 8, 8, 8, 'lacquer', rivets=True)
    m.box('head', -3.4, -4.4, -4.5, 6.8, 1.2, .6, 'glow')
    m.box('head', -.6, -3.4, -4.6, 1.2, 3, .7, 'glow')
    m.box('head', -1.4, -9, -4.8, 2.8, 3.6, 9, 'crimson', rivets=True)
    m.both('head', -5, -1.4, -1.4, 5, 2.8, 2.8, 'gold', at=(-3.6, -5.6, 0), rot=(0, 0, .3))
    m.both('head', -1.4, -5.6, -1.2, 2.6, 5.6, 2.4, 'bone', at=(-8, -7, 0), rot=(0, 0, -.2))
    m.both('head', -.9, -4, -.8, 1.7, 4, 1.6, 'bone', at=(-9, -12, 0), rot=(0, 0, .35))
    m.box('body', -8, -1, -4.5, 16, 9, 9, 'lacquer', rivets=True)                    # huge chest
    m.box('body', -5.5, 8, -3.2, 11, 4.4, 6.4, 'steel', runes=True)
    m.box('body', -4, .2, -5.6, 8, 7.2, 1.4, 'gold', rivets=True)
    m.box('body', -2.8, 1, -6.2, 5.6, 5.6, 1, 'moon')
    m.box('body', -6.5, 0, 4.4, 13, 8, 2.4, 'crimson', runes=True)
    for x in (-5, -1, 3):
        m.box('body', x, -4, 4.6, 2, 5, 2, 'bone', rot=(0, 0, 0))
    m.box('body', -3.4, 11, -4.4, 6.8, 9, 1.2, 'red_cloth', hem=True, emblem=2.6)
    m.box('body', -6, 11, 3, 12, 11, 1, 'red_cloth', rot=(.12, 0, 0), tatter=True)
    for k, (bone, sx, out) in enumerate((('right_arm', -5, -1), ('left_arm', -1, 1))):
        cx = sx + 3
        m.box(bone, cx - 2.5, -1, -2.5, 5, 8, 5, 'steel')
        m.box(bone, cx - 3.6, 5.4, -3.6, 7.2, 8, 7.2, 'lacquer', rivets=True)        # great gauntlet
        m.box(bone, cx - 3.9, 7, -3.9, 7.8, 1.6, 7.8, 'gold')
        m.box(bone, cx - 3, 13.2, -3, 6, 3, 6, 'steel', rivets=True)
        m.box(bone, cx - 4.4 + out * 1.0, -5.6, -4.6, 8.8, 6, 9.2, 'lacquer', rot=(0, 0, 0), rivets=True)
        m.box(bone, cx - 4.8 + out * 1.0, -6.4, -5, 9.6, 1.4, 10, 'gold')
        for z in (-3, 1.2):
            m.box(bone, cx - 1 + out * 2.6, -10, z, 2, 4, 2, 'bone')
    for bone, sx in (('right_leg', -1), ('left_leg', 1)):
        m.box(bone, -2.6 + sx * .8, 0, -2.6, 5.2, 7, 5.2, 'steel')
        m.box(bone, -3.2 + sx * .8, 5.6, -3.4, 6.4, 6.4, 6.6, 'lacquer', rivets=True)
        m.box(bone, -2 + sx * .8, 3.4, -4, 4, 3, 1.2, 'gold', emblem=1.0)
    return m

SETS = {  # id: (builder, display name, crafting material, bonus text)
    'amatsu': (amatsu, 'Heavenly Moon', 'minecraft:redstone_block', 'Strength I and Speed I'),
    'tsukikage': (tsukikage, 'Moonshadow', 'minecraft:ender_pearl', 'Speed II and Night Vision'),
    'gekko': (gekko, 'Moonlit Dragoon', 'minecraft:amethyst_shard', 'Jump Boost II and no fall damage'),
    'shingetsu': (shingetsu, 'New Moon Reaper', 'minecraft:bone_block', 'Regeneration I and Night Vision'),
    'kaiki': (kaiki, 'Eclipse Juggernaut', 'minecraft:obsidian', 'Resistance II'),
}
PIECES = {  # piece: (bones, label, pattern, icon centre, icon scale)
    'helmet': (['head'], 'Helm', ['XNX', 'X X'], (0, -5.5, 0), 3.0),
    'chestplate': (['body', 'right_arm', 'left_arm'], 'Cuirass', ['X X', 'XNX', 'XXX'], (0, 5, 0), 2.4),
    'leggings': (['waist', 'right_leg', 'left_leg'], 'Greaves', ['XNX', 'X X', 'X X'], (0, 14, 0), 3.0),
    'boots': (['right_boot', 'left_boot'], 'Sabatons', ['X X', 'N N'], (0, 21, 0), 4.6),
}
BOSSES = {'blood_ronin': (blood_ronin, 'Akatsuki, the Blood Ronin'), 'moon_reaper': (moon_reaper, 'Shinigami of the New Moon'),
          'eclipse_colossus': (eclipse_colossus, 'The Eclipse Colossus')}
SIGILS = {'blood_ronin': ('Ronin Sigil', 'minecraft:redstone_block', (214, 30, 52)),
          'moon_reaper': ('Reaper Sigil', 'minecraft:bone_block', (168, 60, 190)),
          'eclipse_colossus': ('Colossus Sigil', 'minecraft:obsidian', (236, 122, 40))}

def sigil_icon(colour, kind):
    n = 64
    X, Y = np.meshgrid(np.arange(n) - 31.5, np.arange(n) - 31.5)
    R = np.hypot(X, Y)
    img = np.zeros((n, n, 4))
    def put(mask, c): img[mask] = (*c, 255)
    put(R < 30, (214, 164, 82)); put(R < 27, (34, 24, 38)); put(R < 22, (70, 10, 26))
    put((R < 19) & (np.hypot(X - 8, Y + 4) > 15), colour)
    if kind == 0: put(np.abs(X + Y) < 2.2, (255, 232, 224)); put((np.abs(X - Y) < 5) & (np.abs(X + Y + 2) < 3) & (Y > 2), (214, 164, 82))
    elif kind == 1: put((np.abs(R - 12) < 2.4) & (Y < 2), (240, 232, 214)); put((np.abs(X - 9) < 2) & (Y > -8) & (Y < 18), (240, 232, 214))
    else: put((np.abs(X) < 11) & (Y > -12) & (Y < -1), (240, 232, 214)); put((np.abs(X) < 2.6) & (Y >= -1) & (Y < 18), (214, 164, 82))
    return Image.fromarray(img.astype(np.uint8))

def main():
    lang_path = f'{ASSETS}/lang/en_us.json'
    lang = json.load(open(lang_path))
    models = []
    tags = {'helmet': 'head_armor', 'chestplate': 'chest_armor', 'leggings': 'leg_armor', 'boots': 'foot_armor'}
    tagged = {v: [] for v in tags.values()}
    for sid, (build, name, material, bonus) in SETS.items():
        m = build(); tex, lit = textures(m); models.append(m)
        os.makedirs(f'{ASSETS}/textures/entity/armor', exist_ok=True)
        tex.save(f'{ASSETS}/textures/entity/armor/{sid}.png', optimize=True)
        lit.save(f'{ASSETS}/textures/entity/armor/{sid}_glow.png', optimize=True)
        for piece, (bones, label, pattern, centre, scale) in PIECES.items():
            iid = f'{sid}_{piece}'
            icon = render(m, 28, 128, 128, scale * 2.0, bones=bones, centre=centre, pitch=12, bg=None)
            box = icon.getbbox(); icon = icon.crop(box); side = max(icon.size)
            square = Image.new('RGBA', (side, side)); square.paste(icon, ((side - icon.width) // 2, (side - icon.height) // 2))
            os.makedirs(f'{ASSETS}/textures/item', exist_ok=True)
            square.resize((64, 64), Image.LANCZOS).save(f'{ASSETS}/textures/item/{iid}.png', optimize=True)
            dump(f'{ASSETS}/models/item/{iid}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'crimsonmoon:item/{iid}'}})
            lang[f'item.crimsonmoon.{iid}'] = f'{name} {label}'
            dump(f'{DATA}/crimsonmoon/recipe/{iid}.json', {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'pattern': pattern,
                 'key': {'X': {'item': material}, 'N': {'item': 'minecraft:netherite_ingot'}}, 'result': {'id': f'crimsonmoon:{iid}', 'count': 1}})
            tagged[tags[piece]].append(f'crimsonmoon:{iid}')
        lang[f'crimsonmoon.set.{sid}'] = f'Full set: {bonus}'
    lang['crimsonmoon.set.weapon'] = 'With its weapon: abilities recharge 30%% faster'
    for tag, values in tagged.items():
        dump(f'{DATA}/minecraft/tags/item/{tag}.json', {'values': values})
    for kind, (bid, (build, name)) in enumerate(BOSSES.items()):
        m = build(); tex, lit = textures(m); models.append(m)
        os.makedirs(f'{ASSETS}/textures/entity/boss', exist_ok=True)
        tex.save(f'{ASSETS}/textures/entity/boss/{bid}.png', optimize=True)
        lit.save(f'{ASSETS}/textures/entity/boss/{bid}_glow.png', optimize=True)
        sname, material, colour = SIGILS[bid]
        sigil = f'{bid}_sigil'
        sigil_icon(colour, kind).save(f'{ASSETS}/textures/item/{sigil}.png', optimize=True)
        dump(f'{ASSETS}/models/item/{sigil}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'crimsonmoon:item/{sigil}'}})
        lang[f'entity.crimsonmoon.{bid}'] = name
        lang[f'item.crimsonmoon.{sigil}'] = sname
        dump(f'{DATA}/crimsonmoon/recipe/{sigil}.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': [' X ', 'XDX', ' X '],
             'key': {'X': {'item': material}, 'D': {'item': 'minecraft:diamond'}}, 'result': {'id': f'crimsonmoon:{sigil}', 'count': 1}})
        weapon = {'blood_ronin': 'amatsu_hizuki', 'moon_reaper': 'shingetsu_scythe', 'eclipse_colossus': 'kaiki_maul'}[bid]
        armor = {'blood_ronin': ['amatsu', 'tsukikage'], 'moon_reaper': ['shingetsu', 'gekko'], 'eclipse_colossus': ['kaiki']}[bid]
        item = lambda n: {'type': 'minecraft:item', 'name': n}
        dump(f'{DATA}/crimsonmoon/loot_table/entities/{bid}.json', {'type': 'minecraft:entity', 'pools': [
            {'rolls': 1, 'entries': [item(f'crimsonmoon:{weapon}')]},
            {'rolls': 2, 'entries': [item(f'crimsonmoon:{s}_{p}') for s in armor for p in PIECES]},
            {'rolls': 3, 'entries': [item('minecraft:netherite_scrap'), item('minecraft:diamond')]}]})
    lang['crimsonmoon.sigil'] = 'Use on the ground to call the boss'
    json.dump(lang, open(lang_path, 'w'), indent=1)
    java(models)
    for m in models:
        print(m.name, sum(len(b) for b in m.bones.values()), 'cubes', m.size)
    return {m.name: m for m in models}

def previews(models, folder):
    sheet = Image.new('RGB', (2000, 1160), (28, 29, 54))
    for i, sid in enumerate(SETS):
        for row, yaw in enumerate((28, 208)):
            sheet.paste(render(models[sid], yaw, 400, 580, 14, centre=(0, 7, 0), mannequin=True).convert('RGB'), (i * 400, row * 580))
    sheet.save(f'{folder}/armor.png')
    sheet = Image.new('RGB', (1900, 1300), (28, 29, 54))
    x = 0
    for bid, w, s in (('blood_ronin', 600, 16), ('moon_reaper', 600, 16), ('eclipse_colossus', 700, 17)):
        for row, yaw in enumerate((25, 160)):
            sheet.paste(render(models[bid], yaw, w, 650, s, centre=(0, 4, 0)).convert('RGB'), (x, row * 650))
        x += w
    sheet.save(f'{folder}/bosses.png')

if __name__ == '__main__':
    built = main()
    if len(sys.argv) > 1: previews(built, sys.argv[1])
