"""Generates every texture, item model, recipe, tag and language file of the mod."""
import json, math, os
import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'common', 'src', 'main', 'resources')
ASSETS, DATA = f'{ROOT}/assets/crimsonmoon', f'{ROOT}/data'
PPU, SIZE = 16, 1024  # texture pixels per model unit, atlas size

def dump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: json.dump(obj, f, separators=(',', ':') if '/models/' in path else None, indent=None if '/models/' in path else 1, ensure_ascii=False)

MATS = {  # name: (bottom colour, top colour, gloss)
    'blade': ((128, 14, 32), (208, 30, 40), .9), 'black': ((30, 28, 38), (48, 45, 58), .55), 'wood': ((30, 14, 18), (52, 24, 30), .25),
    'trim': ((150, 108, 84), (214, 172, 134), .9), 'steel': ((74, 68, 86), (122, 114, 134), .8), 'ruby': ((170, 0, 30), (255, 40, 66), 1.2),
    'moon': ((226, 190, 182), (255, 236, 222), .6), 'silk': ((104, 6, 24), (150, 12, 34), .3), 'glow': ((240, 40, 52), (255, 110, 96), .2),
    'void': ((8, 3, 10), (14, 5, 14), 0),
}

# ---------- curves ----------
def bez(p0, p1, p2, p3, n=60):
    t = np.linspace(0, 1, n)[:, None]
    p0, p1, p2, p3 = map(np.array, (p0, p1, p2, p3))
    return [tuple(v) for v in (1-t)**3*p0 + 3*(1-t)**2*t*p1 + 3*(1-t)*t**2*p2 + t**3*p3]
def circle(cx, cy, r, n=48, ry=None):
    return [(cx + r*math.cos(i*math.tau/n), cy + (ry or r)*math.sin(i*math.tau/n)) for i in range(n)]
def rhomb(cx, cy, r, tall=1.0): return [(cx-r, cy), (cx, cy+r*tall), (cx+r, cy), (cx, cy-r*tall)]
def rect(x0, y0, x1, y1): return [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
def stroke(points, widths):
    """Outline of a line with varying width."""
    p = np.array(points); d = np.gradient(p, axis=0); d /= np.linalg.norm(d, axis=1)[:, None] + 1e-9
    n = np.stack([-d[:, 1], d[:, 0]], 1)
    w = np.interp(np.linspace(0, 1, len(p)), np.linspace(0, 1, len(widths)), widths)[:, None] / 2
    return [tuple(v) for v in p + n*w] + [tuple(v) for v in (p - n*w)[::-1]]
def mirror(poly, axis=8): return [(2*axis - x, y) for x, y in poly]
def along(points, X, Y):
    """For every pixel: distance to a polyline and the fraction travelled along it."""
    p = np.array(points); lengths = np.linalg.norm(np.diff(p, axis=0), axis=1); total = lengths.sum(); done = 0
    best = np.full(X.shape, 1e9); pos = np.zeros(X.shape)
    for (ax, ay), (bx, by), ln in zip(p[:-1], p[1:], lengths):
        if ln < 1e-6: continue
        t = np.clip(((X-ax)*(bx-ax) + (Y-ay)*(by-ay)) / ln**2, 0, 1)
        d = np.hypot(X-ax-t*(bx-ax), Y-ay-t*(by-ay))
        hit = d < best; best[hit] = d[hit]; pos[hit] = (done + t[hit]*ln) / total
        done += ln
    return best, pos

# ---------- one weapon = a list of elements + its own painted atlas ----------
class Weapon:
    def __init__(self):
        self.pages = []; self.els = []; self.new_page(); self.seen = {}

    def new_page(self):
        self.pages.append(Image.new('RGBA', (SIZE, SIZE))); self.shelves = []; self.y = 0

    def put(self, rgba):
        img = Image.fromarray(rgba); w, h = img.size
        key = (w, h, img.tobytes())
        if key in self.seen: return list(self.seen[key])
        fits = [sh for sh in self.shelves if h <= sh[1] <= h*1.6 + 8 and sh[2] + w <= SIZE]
        if fits: shelf = min(fits, key=lambda sh: sh[1])
        else:
            if self.y + h > SIZE: self.new_page()
            shelf = [self.y, h, 0]; self.shelves.append(shelf); self.y += h + 2
        x, y = shelf[2], shelf[0]; shelf[2] += w + 2
        self.pages[-1].paste(img, (x, y))
        k = 16 / SIZE
        uv = [x*k, y*k, (x+w)*k, (y+h)*k]; page = len(self.pages) - 1
        self.seen[key] = [round(v, 4) for v in uv] + [page]
        return list(self.seen[key])

    def slab(self, polys, depth, mat, bevel=.45, holes=(), paint=None, layers=5, zc=8, plane='xy', sharp=None, keen=1.0):
        """A smooth silhouette with a rounded cross-section, built from stacked cut-outs."""
        pts = [p for poly in polys for p in poly]
        u0, v0 = min(p[0] for p in pts), min(p[1] for p in pts)
        u1, v1 = max(p[0] for p in pts), max(p[1] for p in pts)
        W, H = max(2, math.ceil((u1-u0)*PPU)), max(2, math.ceil((v1-v0)*PPU))
        u1, v1 = u0 + W/PPU, v0 + H/PPU
        m = Image.new('L', (W, H)); draw = ImageDraw.Draw(m)
        to = lambda poly: [((x-u0)*PPU, (v1-y)*PPU) for x, y in poly]
        for poly in polys: draw.polygon(to(poly), fill=255)
        for poly in holes: draw.polygon(to(poly), fill=0)
        mask = np.array(m) > 0
        dist = ndimage.distance_transform_edt(np.pad(mask, 1))[1:-1, 1:-1] / PPU
        X, Y = np.meshgrid(u0 + (np.arange(W)+.5)/PPU, v1 - (np.arange(H)+.5)/PPU)
        t = np.clip((Y + 16) / 48, 0, 1)[..., None]
        lo, hi, gloss = MATS[mat]
        col = np.array(lo) + (np.array(hi) - np.array(lo))*t
        if paint: col, gloss = paint(col.copy(), X, Y, dist), gloss
        # bake rounded-edge lighting (light from the upper left)
        rise = np.clip(dist / max(bevel, 1e-3), 0, 1)
        height = ndimage.gaussian_filter(np.sqrt(1 - (1-rise)**2) * bevel * .8, 1.2)
        gy, gx = np.gradient(height * PPU)
        n = np.stack([-gx, gy, np.ones_like(gx)], -1); n /= np.linalg.norm(n, axis=-1)[..., None]
        light = np.array([-.45, .55, .7]); light /= np.linalg.norm(light)
        lam = n @ light
        col = col * (.55 + .62*np.clip(lam, 0, 1))[..., None] + (np.clip(lam, 0, 1)**14 * 70 * gloss)[..., None]
        wedge = None
        if sharp:  # a flat facet that thins to a hairline along the cutting edge
            wedge = np.full(X.shape, 1e9)
            for line in sharp: wedge = np.minimum(wedge, along(line, X, Y)[0])
            facet = (wedge < keen)[..., None]
            col = np.where(facet, col*1.1 + 10, col)
            col[np.abs(wedge - keen) < .065] = (255, 196, 196)          # where the grind meets the flat
            col[np.abs(wedge - keen - .13) < .06] *= .55
            col[wedge < .13] = (255, 250, 250)                          # the honed edge
        col = np.clip(col, 0, 255).astype(np.uint8)
        walls = {0, layers//3, layers*2//3} if H > PPU*.4 and layers > 1 else set()
        if sharp: walls = {1, 2, layers//2, layers*3//4}
        for k in range(layers):
            z = depth/2 * (k+1) / layers
            cut = mask & (dist >= bevel * (1 - math.sqrt(1 - (k/layers)**2)))
            if wedge is not None:
                cut &= wedge >= keen * k / (layers-1)
                z = .025 + (depth/2 - .025) * k / (layers-1)
            if not cut.any(): break
            ys, xs = np.nonzero(cut)
            a, b, c, d = xs.min(), ys.min(), xs.max()+1, ys.max()+1
            uv = self.put(np.dstack([col[b:d, a:c], (cut[b:d, a:c]*255).astype(np.uint8)]))
            xa, xb, ya, yb = u0 + a/PPU, u0 + c/PPU, v1 - d/PPU, v1 - b/PPU
            flip = lambda: [uv[2], uv[1], uv[0], uv[3], uv[4]]
            if plane == 'xy':  # cut-outs facing front and back
                self.els.append({'from': [xa, ya, zc - z], 'to': [xb, yb, zc + z], 'faces': {'south': uv, 'north': flip()}})
            else:  # flat plate facing up and down: polygon y is the z axis, zc is the height
                self.els.append({'from': [xa, zc - z, 16 - yb], 'to': [xb, zc + z, 16 - ya], 'faces': {'up': uv, 'down': [uv[0], uv[3], uv[2], uv[1], uv[4]]}})
            if k in walls:
                self.walls(cut, uv, (a, b), (u0, v1), z, zc, plane)

    def walls(self, cut, uv, crop, origin, z, zc, plane, step=2):
        """Thin boxes just inside the outline; their sides reuse the outline's own pixels."""
        a, b = crop; u0, v1 = origin; k = 16 / SIZE
        for row in range(b, cut.shape[0], step):
            solid = cut[row:row+step].all(axis=0)
            edges = np.flatnonzero(np.diff(np.r_[0, solid.astype(np.int8), 0]))
            for c0, c1 in zip(edges[::2], edges[1::2]):
                rows = min(step, cut.shape[0] - row)
                px = lambda c: [round(uv[0] + (c-a)*k, 4), round(uv[1] + (row-b)*k, 4), round(uv[0] + (c-a+1)*k, 4), round(uv[1] + (row-b+rows)*k, 4), uv[4]]
                strip = [round(uv[0] + (c0-a)*k, 4), round(uv[1] + (row-b)*k, 4), round(uv[0] + (c1-a)*k, 4), round(uv[1] + (row-b+1)*k, 4), uv[4]]
                xa, xb, ya, yb = u0 + c0/PPU, u0 + c1/PPU, v1 - (row+rows)/PPU, v1 - row/PPU
                if plane == 'xy':
                    self.els.append({'from': [xa, ya, zc - z], 'to': [xb, yb, zc + z], 'faces': {'west': px(c0), 'east': px(c1-1), 'up': strip, 'down': strip}})
                else:
                    self.els.append({'from': [xa, zc - z, 16 - yb], 'to': [xb, zc + z, 16 - ya], 'faces': {'west': px(c0), 'east': px(c1-1), 'north': strip, 'south': strip}})

    def face(self, w, h, mat, style, y0, light):
        if style in ('metal', 'plain'): y0 = round(y0/6)*6  # lets similar faces share texture space
        W, H = max(2, round(w*PPU)), max(2, round(h*PPU))
        U, V = np.meshgrid((np.arange(W)+.5)/PPU, (np.arange(H)+.5)/PPU)
        Y = y0 + h - V
        lo, hi, gloss = MATS[mat]
        col = np.array(lo) + (np.array(hi) - np.array(lo))*np.clip((Y+16)/48, 0, 1)[..., None]
        across = U / max(w, 1e-3)
        col = col * (light * (.86 + .28*np.sin(math.pi*across)))[..., None]
        if style == 'wrap':  # criss-crossed cord over ray skin
            p = 1.55
            col[:] = np.array((58, 34, 42)) + (((U*PPU).astype(int)*7 + (V*PPU).astype(int)*13) % 5 * 7)[..., None]
            for direction in (1, -1):
                phase = ((Y/p + direction*(across-.5)) % 1) - .5
                on = np.abs(phase) < .23
                shade = (1 - (phase[on]/.23)**2)[:, None]
                col[on] = np.array((62, 2, 12)) + shade*np.array((100, 14, 22))
        if style == 'metal':
            edge = np.minimum(np.minimum(U, w-U), np.minimum(V, h-V))
            col[edge < .14] = np.minimum(255, col[edge < .14]*1.5 + 16)
        if style == 'wood':
            grain = np.sin((across*w*9 + np.sin(Y*.7)*1.6)*2.1) * 7
            col += grain[..., None]
        return self.put(np.dstack([np.clip(col, 0, 255).astype(np.uint8), np.full((H, W), 255, np.uint8)]))

    def box(self, x0, y0, z0, x1, y1, z1, mat, style='metal', rotation=None):
        w, h, d = x1-x0, y1-y0, z1-z0
        faces = {'south': self.face(w, h, mat, style, y0, 1.0), 'north': self.face(w, h, mat, style, y0, .9),
                 'east': self.face(d, h, mat, style, y0, .82), 'west': self.face(d, h, mat, style, y0, .82),
                 'up': self.face(w, d, mat, 'plain', y1, 1.12), 'down': self.face(w, d, mat, 'plain', y0, .6)}
        el = {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': faces}
        if rotation: el['rotation'] = rotation
        self.els.append(el)

    def bar(self, mat, cx, y0, y1, w, d=None, style='metal'):
        d = w if d is None else d
        self.box(cx-w/2, y0, 8-d/2, cx+w/2, y1, 8+d/2, mat, style)

    def round(self, mat, y0, y1, r, style='metal', cx=8):
        """Eight-sided column: two crossed boxes, then the same pair turned 45 degrees."""
        s = r * .4142
        for turn in (None, {'angle': 45, 'axis': 'y', 'origin': [cx, 8, 8]}):
            k = .997 if turn else 1
            self.box(cx-r*k, y0, 8-s*k, cx+r*k, y1, 8+s*k, mat, style, turn)
            self.box(cx-s*k, y0+.003, 8-r*k, cx+s*k, y1-.003, 8+r*k, mat, style, turn)

    def band(self, y, r, h=.55):
        self.round('trim', y, y+.13, r+.1); self.round('black', y+.13, y+h-.13, r); self.round('trim', y+h-.13, y+h, r+.1)

    def jewel(self, cx, cy, r, half):
        self.slab([rhomb(cx, cy, r)], 2*(half+.14), 'trim', .2, layers=3)
        self.slab([rhomb(cx, cy, r*.74)], 2*(half+.24), 'black', .15, layers=2)
        self.slab([rhomb(cx, cy, r*.54)], 2*(half+.42), 'ruby', r*.45, layers=4)

    def tassel(self, cx, top, bottom):
        h = top - bottom; knot, head = top - h*.24, bottom + h*.46
        self.slab([stroke([(cx, top), (cx+.18, (top+knot)/2), (cx, knot)], [.34, .34])], .34, 'silk', .17, layers=3)
        self.slab([circle(cx, knot-.35, .62)], .7, 'silk', .5, layers=4)
        self.slab([rect(cx-.17, head, cx+.17, knot-.8)], .36, 'silk', .17, layers=3)
        def strands(col, X, Y, dist):
            col *= (1 + .28*np.sin((X-cx)*17 + np.sin(Y*2)*.6))[..., None]; return col
        fringe = [(cx-.42, head-.3), (cx+.42, head-.3)] + [(cx+.95 - i*.19, bottom + (i % 2)*.45) for i in range(11)]
        self.slab([fringe], .72, 'silk', .25, paint=strands, layers=4)
        self.slab([rect(cx-.56, head-.55, cx+.56, head)], 1.0, 'trim', .25, layers=4)
        self.slab([rect(cx-.62, head-.37, cx+.62, head-.2)], 1.14, 'ruby', .1, layers=2)

def forged(edge, spine=None, hamon=.34, grooves=(), runes=(), flare=0.0):
    """Paint job for a blade. edge and spine are polylines in model units."""
    def paint(col, X, Y, dist):
        d, pos = along(edge[0], X, Y)
        for other in edge[1:]:
            d2, p2 = along(other, X, Y); hit = d2 < d; d[hit], pos[hit] = d2[hit], p2[hit]
        wave = hamon*(1 + .36*np.sin(pos*41) + .17*np.sin(pos*97))
        soft = np.clip((wave - d) / .12 + .5, 0, 1)[..., None]
        col = col*(1-soft) + np.array((255, 148, 150))*soft
        sharp = np.clip((.17 - d) / .09 + .5, 0, 1)[..., None]
        col = col*(1-sharp) + np.array((255, 236, 236))*sharp
        if spine:
            ds, _ = along(spine, X, Y)
            back = np.clip((.55 - ds) / .1 + .5, 0, 1)[..., None]
            col = col*(1-back) + np.array((76, 4, 20))*back
            line = np.clip((.09 - np.abs(ds-.66)) / .05 + .5, 0, 1)[..., None]
            col = col*(1-line) + np.array((255, 84, 84))*line
        for curve, width in grooves:
            dg, pg = along(curve, X, Y)
            taper = width*np.clip(np.sin(math.pi*pg)*2.2, 0, 1)
            inside = np.clip((taper - dg) / .07 + .5, 0, 1)[..., None] * (taper > .03)[..., None]
            col = col*(1-inside) + np.array((66, 2, 18))*inside
            lip = (np.abs(dg - taper - .08) < .05) & (taper > .03)
            col[lip] = (255, 104, 98)
        for rx, ry, r in runes:  # small crescent inlays
            mark = (np.hypot(X-rx, Y-ry) < r) & (np.hypot(X-rx-r*.45, Y-ry-r*.2) > r*.82)
            col[mark] = (255, 190, 172)
        return col
    return paint

# ---------- the five weapons; each returns (Weapon, grip height) ----------
def katana():
    o = Weapon()
    cx = lambda t: 8 + 5.0*t**2.1
    ts = np.linspace(0, 1, 120)
    half = lambda t: 1.12 - .27*t
    left = [(cx(t)-half(t), 1.9 + 30.1*t) for t in ts if t <= .9]
    right = [(cx(t)+half(t), 1.9 + 30.1*t) for t in ts]
    point = bez(left[-1], (cx(.95)-.8, 30.6), (cx(1)-.2, 31.7), right[-1], 24)
    edge = left + point[1:]
    mid = lambda f, a, b: [(cx(t)+half(t)*f, 1.9+30.1*t) for t in np.linspace(a, b, 60)]
    steel = forged([edge], right, .32, [(mid(.22, .03, .78), .17)], [(cx(t)-half(t)*.22, 1.9+30.1*t, .26) for t in (.12, .22, .32, .42)])
    o.slab([edge + right[::-1]], 1.8, 'blade', .5, paint=steel, layers=9, sharp=[edge], keen=1.05)
    o.slab([stroke([(cx(t)+half(t)*.62, 1.9+30.1*t) for t in np.linspace(0, .94, 70)], [.62, .55, .12])], 2.25, 'blade', .3, paint=steel, layers=5)  # raised spine
    for y0, y1, mat, r in ((-.5, -.2, 'trim', 1.5), (.3, .5, 'trim', 1.42), (1.05, 1.2, 'trim', 1.34)):
        o.bar(mat, 8, y0, y1, r*2, r*1.3)
    o.bar('black', 8, -.2, .3, 2.7, 1.7); o.bar('steel', 8, .5, 1.05, 2.5, 1.5)
    o.bar('black', 8, -1.2, -.45, 2.7, 1.8)  # seats the collar on the guard
    o.slab([[(6.72, 1.2), (9.28, 1.2), (9.22, 1.9), (8, 2.55), (6.78, 1.9)]], 2.45, 'black', .3, layers=4)
    o.jewel(8, .05, .36, .85)
    # winged crescent guard with gilded rim and a ruby at its heart
    wing = bez((8, 1.0), (10.6, .9), (12.4, .2), (13.6, 2.4), 30) + bez((13.6, 2.4), (13.0, -1.6), (10.4, -2.4), (8, -2.1), 30)[1:]
    for side in (wing, mirror(wing)):
        o.slab([side], 1.9, 'black', .4, layers=6)
        o.slab([stroke(bez((8.4, .85), (10.6, .75), (12.3, .25), (13.5, 2.2), 30), [.34, .26, .06])], 2.05, 'trim', .1, layers=3)
        o.slab([stroke(bez((13.4, 1.5), (12.8, -1.4), (10.4, -2.15), (8.4, -1.95), 30), [.06, .26, .34])], 2.05, 'trim', .1, layers=3)
    o.slab([stroke(bez((9.4, -.4), (10.6, -1.3), (12.0, -.6), (11.4, .2), 24), [.22, .16, .05])], 2.2, 'trim', .05, layers=2)
    o.slab([stroke(bez((6.6, -.4), (5.4, -1.3), (4.0, -.6), (4.6, .2), 24), [.22, .16, .05])], 2.2, 'trim', .05, layers=2)
    o.jewel(8, -.7, .95, 1.1)
    # phantom edges drifting beside the spine
    for t0, size in ((.34, 1.0), (.52, 1.25), (.70, .9)):
        x, y = cx(t0) + 2.9, 1.9 + 30.1*t0
        o.slab([[(x-.42*size, y), (x+.35*size, y+1.2*size), (x+1.05*size, y+3.4*size), (x+.45*size, y+.5*size)]], .45, 'blade', .15, layers=2)
        o.slab([stroke([(x-.25*size, y+.15), (x+.9*size, y+3.0*size)], [.12, .04])], .5, 'glow', .02, layers=1)
    o.round('black', -2.8, -2.0, 1.25); o.round('trim', -3.0, -2.8, 1.33)
    o.box(6.98, -11.0, 7.1, 9.02, -3.0, 8.9, 'wood', 'wrap')
    for y, lean in ((-5.5, 1), (-8.6, -1)):
        o.slab([stroke([(7.55, y-.4*lean), (8, y+.1*lean), (8.45, y+.4*lean)], [.1, .55, .1])], 2.16, 'trim', .2, layers=3)
    o.band(-11.45, 1.2, .45); o.round('black', -12.2, -11.45, 1.22); o.round('trim', -12.4, -12.2, 1.1)
    o.jewel(8, -11.8, .42, 1.15)
    o.tassel(8, -12.4, -16)
    return o, -6.5

def tanto():
    o = Weapon()
    edge = bez((6.5, 2), (5.2, 9), (7.4, 15), (12.4, 20.4))
    back = (bez((12.4, 20.4), (11.9, 18), (11.3, 16.6), (10.9, 15.2), 16) + [(12.5, 15.5)]
            + bez((12.5, 15.5), (10.4, 11.5), (9.6, 7), (9.5, 2), 40))
    spine = back[::-1]
    steel = forged([edge], spine, .42, [(bez((8, 3.4), (7.7, 8), (8.8, 12.5), (10.4, 16)), .2)], [(7.4, 5.4, .3), (7.35, 7.5, .28), (7.6, 9.6, .26)])
    o.slab([edge + back], 1.7, 'black', .45, layers=8)
    belly = edge + bez((12.4, 20.4), (9.4, 15), (8.0, 9), (8.3, 2), 50)
    o.slab([belly], 1.84, 'blade', .4, paint=steel, layers=9, sharp=[edge], keen=1.0)
    o.slab([stroke(bez((9.2, 2.3), (9.2, 7), (10.0, 11.5), (11.5, 14.6)), [.3, .22, .04])], 2.0, 'trim', .06, layers=2)
    for y in (4.2, 5.8, 7.4): o.slab([rhomb(8.95, y, .24, 2.2)], 1.96, 'glow', .02, layers=1)
    # crown guard: two upswept points
    for tip, root in (((3.6, 4.6), (6.4, .6)), ((12.4, 4.6), (9.6, .6))):
        horn = bez(root, ((root[0]+tip[0])/2, .2), (tip[0], 1.6), tip, 30)
        o.slab([stroke(horn, [2.0, 1.2, .08])], 1.2, 'black', .45, layers=5)
        o.slab([stroke(horn, [.34, .24, .04])], 1.3, 'trim', .08, layers=2)
    o.slab([[(6.3, -.6), (9.7, -.6), (10.2, 1.2), (9.3, 2.4), (6.7, 2.4), (5.8, 1.2)]], 2.5, 'black', .4, layers=5)
    o.bar('trim', 8, 2.35, 2.6, 2.6, 1.3); o.bar('trim', 8, -.85, -.6, 3.2, 1.9)
    o.jewel(8, .8, 1.0, 1.26)
    o.box(7.1, -7.6, 7.22, 8.9, -.85, 8.78, 'wood', 'wrap')
    o.band(-8.1, 1.05, .5)
    o.slab([circle(8, -10.1, 2.1)], 1.1, 'trim', .45, holes=[circle(8, -10.1, 1.25)], layers=5)
    o.slab([circle(8, -10.1, 1.86)], 1.16, 'black', .06, holes=[circle(8, -10.1, 1.56)], layers=1)
    ribbon = bez((8, -12.1), (10.6, -13), (5.6, -14.2), (8.8, -15.9), 40)
    o.slab([stroke(ribbon, [.7, 1.05, .25])], .3, 'silk', .12, layers=2)
    return o, -4.2

def yari():
    o = Weapon()
    o.round('wood', -15, 16, .64, 'wood')
    for y in (-15.1, -12, -7.8, 4.6, 8.8, 13): o.band(y, .74, .6)
    o.round('silk', -11.1, -8.1, .7, 'wrap'); o.round('silk', -.8, 4.4, .7, 'wrap')
    o.slab([rhomb(8, -15.6, .5, .8)], 1.3, 'ruby', .35, layers=4); o.round('black', -16, -15.2, .8)
    o.band(15.5, .95, .7); o.round('black', 16.2, 19.3, .9)
    left = bez((7.1, 19.6), (3.6, 23.5), (6.6, 27.5), (8, 32)); right = mirror(left)
    steel = forged([left, right], None, .3, [(bez((8, 20.3), (8, 23), (8, 26), (8, 28.8)), .26)], [(8, 21.6, .24), (8, 23.4, .24), (8, 25.2, .24)])
    o.slab([left + right[::-1]], 2.1, 'blade', .3, paint=steel, layers=10, sharp=[left, right], keen=1.0)
    for x in (7.45, 8.55):  # twin midribs either side of the groove
        o.slab([stroke([(x, 20), (x, 25), (8, 30)], [.4, .36, .06])], 2.55, 'blade', .2, paint=steel, layers=4)
    for side in (1, -1):
        outer = bez((6.2, 18.0), (0.2, 19.4), (-.4, 24.6), (2.6, 29.6)); inner = bez((2.6, 29.6), (2.0, 24.6), (3.0, 21.4), (6.2, 19.6))
        rim = bez((6.0, 17.9), (-.1, 19.3), (-.7, 24.6), (2.5, 29.4))
        if side < 0: outer, inner, rim = mirror(outer), mirror(inner), mirror(rim)
        o.slab([outer + inner], 1.4, 'steel', .35, sharp=[outer], keen=.6, layers=7)
        o.slab([stroke(rim, [.2, .24, .06])], .5, 'glow', .03, layers=1)
        for k in range(3):  # feather cuts
            x, y = 3.0 - k*.55, 20.6 + k*1.9
            cut = [(x, y), (x+.9, y+1.5)] if side > 0 else [(16-x, y), (15.1-x, y+1.5)]
            o.slab([stroke(cut, [.26, .06])], 1.5, 'black', .05, layers=2)
    o.slab([[(8, 16.6), (11.6, 18.6), (10.4, 20.0), (8, 20.8), (5.6, 20.0), (4.4, 18.6)]], 2.5, 'black', .45, layers=5)
    for seg in ([(4.5, 18.6), (8, 16.7), (11.5, 18.6)], [(5.6, 19.95), (8, 20.7), (10.4, 19.95)]):
        o.slab([stroke(seg, [.26, .26])], 2.6, 'trim', .06, layers=2)
    o.jewel(8, 18.6, 1.15, 1.34)
    for side in (1, -1):  # war ribbons
        path = bez((8+side*1.0, 17.2), (8+side*5.6, 14.6), (8+side*2.2, 10.4), (8+side*5.2, 5.2), 40)
        o.slab([stroke(path, [1.1, 1.7, .9, .1])], .34, 'silk', .15, layers=2)
        o.slab([stroke(path, [.14, .14, .04])], .4, 'trim', .02, layers=1)
    return o, -1.0

def scythe():
    o = Weapon()
    # curved snath with two hand grips
    snath = bez((10.0, -15.6), (6.2, -7), (7.6, -3), (8.2, 3), 50) + bez((8.2, 3), (9.6, 14), (10.4, 21), (8.2, 28.4), 60)[1:]
    def grain(col, X, Y, dist):
        col *= (1 + .16*np.sin(X*19 + np.sin(Y*.9)*3))[..., None]; return col
    o.slab([stroke(snath, [1.35, 1.45, 1.6])], 1.4, 'wood', .7, paint=grain, layers=7)
    at = lambda y: float(np.interp(y, [p[1] for p in snath], [p[0] for p in snath]))
    def cord(col, X, Y, dist):
        col[((Y*1.9 + X*1.1) % 1) < .28] *= .45; return col
    def segment(y0, y1, width, mat, depth, paint=None, bevel=.5):
        o.slab([stroke([(at(y), y) for y in np.linspace(y0, y1, 24)], [width, width])], depth, mat, bevel, paint=paint, layers=5)
    segment(-4, 2.6, 1.75, 'silk', 1.75, cord, .75); segment(9.5, 13.5, 1.75, 'silk', 1.75, cord, .75)
    for y in (-4.4, 2.6, 9.1, 13.5, 20.5): segment(y, y+.5, 2.0, 'trim', 1.95, bevel=.3)
    for y in (-1.4, 11.4):  # the hand grips that make it a scythe
        base = (at(y), y); tip = (at(y)-4.2, y+1.1)
        o.slab([stroke(bez(base, (base[0]-1.6, y), (tip[0]+1.2, y+.3), tip, 24), [.95, .85])], .95, 'wood', .47, paint=grain, layers=5)
        o.slab([circle(tip[0], tip[1], .72)], 1.3, 'black', .6, layers=5)
        o.slab([circle(tip[0], tip[1], .3)], 1.42, 'ruby', .25, layers=3)
        o.slab([circle(base[0], base[1], 1.0)], 1.7, 'trim', .5, layers=4)
    o.slab([[(at(-16)-.7, -15.4), (at(-16)+.7, -15.4), (at(-16)+.35, -16), (at(-16)-.35, -16)]], 1.5, 'trim', .4, layers=4)
    # the blade: long, slim and hooked, with a thick back rib
    back = bez((9.4, 29.6), (0, 33.0), (-11.5, 30.0), (-15.8, 17.6), 90)
    edge = bez((-15.8, 17.6), (-9.5, 25.2), (-1.5, 26.6), (5.4, 23.8), 90)
    heel = bez((5.4, 23.8), (7.0, 23.2), (7.6, 24.6), (8.0, 25.6), 16)
    rib = back[::-1]
    steel = forged([edge], rib, .46, [(bez((5.6, 28.4), (-1, 30.0), (-8, 28.2), (-12.6, 23.2)), .2)],
                   [(3.6, 27.2, .42), (.2, 27.9, .38), (-3.2, 27.7, .34), (-6.4, 26.7, .3)])
    o.slab([back + edge[1:] + heel[1:] + [(9.6, 26.5)]], 1.6, 'blade', .45, paint=steel, layers=9, sharp=[edge], keen=1.25)
    o.slab([stroke(back, [1.0, .75, .12])], 2.3, 'black', .5, layers=7)
    o.slab([stroke(back, [.2, .16, .04])], 2.42, 'trim', .08, layers=2)
    # tang, ring collar and wedge
    o.slab([[(6.6, 25.2), (9.9, 24.4), (10.3, 29.9), (8.4, 30.5), (6.9, 29.2)]], 2.7, 'black', .5, layers=6)
    for y in (24.2, 25.2): segment(y, y+.6, 2.3, 'trim', 2.2, bevel=.3)
    hook = bez((9.6, 29.8), (12.8, 31.6), (15.6, 29.8), (15.8, 24.6), 30) + bez((15.8, 24.6), (14.0, 27.6), (12.0, 27.8), (9.8, 27.0), 30)[1:]
    o.slab([hook], 1.0, 'steel', .35, layers=5, sharp=[hook[:31]], keen=.4)
    for t in (.30, .46, .62):  # spines along the back of the blade
        i = int(t*89); (x, y), (nx, ny) = back[i], back[i+4]
        dx, dy = nx-x, ny-y; ln = math.hypot(dx, dy); dx, dy = dx/ln, dy/ln
        ux, uy = -dy, dx
        if uy < 0: ux, uy = -ux, -uy
        spine = [(x-dx*.9, y-dy*.9), (x+ux*1.7+dx*1.1, min(31.9, y+uy*1.7+dy*1.1)), (x+dx*.9, y+dy*.9)]
        o.slab([spine], .9, 'steel', .3, layers=4)
    o.jewel(8.4, 27.6, 1.15, 1.36)
    o.tassel(10.9, 24.4, 16.8)
    return o, -.5

def maul():
    o = Weapon()
    o.round('wood', -15, 17, .98, 'wood')
    for y in (-13.4, -3.2, 2.5, 8, 13.6): o.band(y, 1.15, .9)
    o.round('silk', 3.6, 7.8, 1.04, 'wrap'); o.round('silk', 9.1, 13.4, 1.04, 'wrap')
    o.box(6.92, -12.4, 6.92, 9.08, -3.2, 9.08, 'wood', 'wrap')
    o.round('black', -16, -13.4, 1.3); o.band(-14.6, 1.4, .5); o.jewel(8, -15.1, .75, 1.3)
    head = [(8, 31.9), (11.9, 28.2), (13.0, 19.6), (10.6, 15.8), (5.4, 15.8), (3.0, 19.6), (4.1, 28.2)]
    o.slab([head], 5.6, 'black', .55, layers=9)
    for x0, x1 in ((4.1, 8), (8, 11.9)):
        o.slab([stroke([(x0, 28.2), (x1, 31.8)] if x1 == 8 else [(x0, 31.8), (x1, 28.2)], [.34, .34])], 5.8, 'trim', .08, layers=2)
    for x in (4.3, 11.7):
        inner = [(x, 27.8), (x - .8 if x < 8 else x + .8, 19.8), (6.0 if x < 8 else 10.0, 16.4)]
        o.slab([stroke(inner, [.26, .3, .24])], 5.75, 'trim', .06, layers=2)
    for y0, y1 in ((27.2, 30.6), (16.4, 18.0)):
        o.slab([stroke([(8, y0), (8, y1)], [.3, .12])], 5.85, 'glow', .03, layers=1)
    for side in (1, -1):
        outer = bez((3.3, 14.8), (-3.4, 18.4), (-3.4, 27.0), (3.9, 30.2))
        inner = [(3.9, 30.2), (3.8, 26.0), (2.4, 24.4), (3.2, 22.0), (2.0, 20.2), (3.3, 18.8)]
        if side < 0: outer, inner = mirror(outer), mirror(inner)
        o.slab([outer + inner], 3.4, 'blade', .55, sharp=[outer], keen=1.15, paint=forged([outer], inner[::-1], .55), layers=9)
        horn = [(4.4, 28.0), (1.1, 31.9), (5.9, 29.9)]
        if side < 0: horn = mirror(horn)
        o.slab([horn], 2.4, 'steel', .5, layers=6)
    # the eclipse core: gilded ring, black disc and a crimson crescent on both faces
    o.slab([circle(8, 23, 3.5)], 6.3, 'glow', .05, holes=[circle(8, 23, 3.2)], layers=1)
    o.slab([circle(8, 23, 3.1)], 6.7, 'trim', .3, holes=[circle(8, 23, 2.4)], layers=3)
    o.slab([circle(8, 23, 2.45)], 6.1, 'void', .02, layers=1)
    outer_arc = [(8 + 2.0*math.cos(a), 23 + 2.0*math.sin(a)) for a in np.linspace(math.radians(75), math.radians(335), 40)]
    inner_arc = bez(outer_arc[-1], (7.4, 20.8), (6.4, 23.4), outer_arc[0], 30)
    o.slab([outer_arc + inner_arc[1:-1]], 6.5, 'glow', .05, layers=2)
    for k in range(8):
        a = k*math.tau/8 + math.tau/16
        o.slab([rhomb(8+4.0*math.cos(a), 23+4.0*math.sin(a), .34, 1.3)], 6.0, 'ruby', .15, layers=2)
    o.round('black', 14.9, 15.9, 1.7); o.band(15.6, 1.35, .45)
    o.round('black', 15.9, 16.6, 1.5)
    return o, -7.5

WEAPONS = {  # id: (builder, display name, hand scale, recipe key material)
    'amatsu_hizuki': (katana, 'Amatsu-Hizuki, the Heavenly Crimson Moon', .62, ['  N', ' R ', 'S  ']),
    'tsukikage_tanto': (tanto, 'Tsukikage Twin Fangs', .55, ['   ', ' N ', ' SR']),
    'gekko_yari': (yari, 'Gekko Yari', .75, ['  N', ' SR', 'S  ']),
    'shingetsu_scythe': (scythe, 'Shingetsu Scythe', .75, ['NNR', ' S ', 'S  ']),
    'kaiki_maul': (maul, 'Kaiki War Maul', .72, ['NRN', 'NSN', ' S ']),
}
ABILITIES = {
    'amatsu_hizuki': [('moon_severance', 'Crimson Moon Severance'), ('mirage_counter', 'Mirage Counter'), ('phantom_blades', 'Phantom Blades'), ('echo_draw', 'Echo Draw'), ('horizon_cleave', 'Horizon Cleave')],
    'tsukikage_tanto': [('phantom_waltz', 'Phantom Waltz'), ('ricochet_fang', 'Ricochet Fang'), ('lotus_of_knives', 'Lotus of Knives'), ('shadow_anchor', 'Shadow Anchor'), ('execution', 'Night Execution')],
    'gekko_yari': [('spear_rain', 'Spear Rain'), ('moon_javelin', 'Moon Javelin'), ('dragoon_dive', 'Dragoon Dive'), ('spear_cyclone', 'Spear Cyclone'), ('impaling_path', 'Impaling Path')],
    'shingetsu_scythe': [('crimson_requiem', 'Crimson Requiem'), ('reaping_orbit', 'Reaping Orbit'), ('soul_chains', 'Soul Chains'), ('wraith_walk', 'Wraith Walk'), ('guillotine', 'Guillotine')],
    'kaiki_maul': [('total_eclipse', 'Total Eclipse'), ('titan_swing', 'Titan Swing'), ('orbiting_moons', 'Orbiting Moons'), ('gravity_reversal', 'Gravity Reversal'), ('lunar_bastion', 'Lunar Bastion')],
}

# ---------- model + display transforms ----------
def rot(vec, r):  # Minecraft item transforms: X * Y * Z
    x, y, z = vec
    rx, ry, rz = map(math.radians, r)
    x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
    y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    return (x, y, z)
def held(rotation, vanilla_t, vanilla_s, scale, gy):
    """Put our grip where the hand holds a vanilla sword."""
    offset = (0, -6.36 * vanilla_s - scale * (gy - 8), 0)
    t = [round(max(-80, min(80, a + b)), 2) for a, b in zip(vanilla_t, rot(offset, rotation))]
    return {'rotation': rotation, 'translation': t, 'scale': [scale] * 3}
def centred(rotation, scale, cx, cy):
    t = rot((-(cx - 8) * scale, -(cy - 8) * scale, 0), rotation)
    return {'rotation': rotation, 'translation': [round(v, 2) for v in t], 'scale': [scale] * 3}
def model(wid, o, gy, s):
    els = []
    lo = [min(e['from'][i] for e in o.els) for i in range(3)]; hi = [max(e['to'][i] for e in o.els) for i in range(3)]
    assert min(lo) >= -16.1 and max(hi) <= 32.1, (wid, lo, hi)
    for e in o.els:
        el = dict(e, **{k: [round(float(min(32, max(-16, v))), 3) for v in e[k]] for k in ('from', 'to')})
        el['faces'] = {f: {'uv': uv[:4], 'texture': f'#p{uv[4]}'} for f, uv in e['faces'].items()}
        els.append(el)
    cx, cy = (lo[0]+hi[0])/2, (lo[1]+hi[1])/2
    fit = round(min(1.0, 20.5 / (((hi[0]-lo[0]) + (hi[1]-lo[1])) / math.sqrt(2))), 3)
    display = {
        'thirdperson_righthand': held([0, -90, 10], (0, 4, .5), .85, s, gy),
        'thirdperson_lefthand': held([0, 90, -10], (0, 4, .5), .85, s, gy),
        'firstperson_righthand': held([0, -90, -20], (1.13, 3.2, 1.13), .68, round(s * .8, 3), gy),
        'firstperson_lefthand': held([0, 90, 20], (1.13, 3.2, 1.13), .68, round(s * .8, 3), gy),
        'gui': centred([0, 0, -45], fit, cx, cy),
        'ground': centred([0, 0, 0], .4, cx, cy),
        'fixed': centred([0, 180, -45], fit, cx, cy),
    }
    textures = {f'p{i}': f'crimsonmoon:item/{wid}_{i}' for i in range(len(o.pages))}
    textures['particle'] = textures['p0']
    return {'credit': 'Crimson Moon mod', 'gui_light': 'front', 'textures': textures, 'elements': els, 'display': display}

def moon_model(bands=40, radius=8.0):
    """A real sphere: stacked 16-sided bands with a cratered surface wrapped around it."""
    W, H = 512, 256
    rng = np.random.default_rng(11)
    lon, lat = np.meshgrid((np.arange(W)+.5)/W*math.tau, (np.arange(H)+.5)/H*math.pi)
    point = np.stack([np.sin(lat)*np.cos(lon), np.cos(lat), np.sin(lat)*np.sin(lon)], -1)
    tone = ndimage.zoom(rng.standard_normal((16, 32)), 16, order=3, mode='wrap')*.16 + ndimage.zoom(rng.standard_normal((64, 128)), 4, order=3, mode='wrap')*.07
    tone = .55 + tone
    for _ in range(70):
        c = rng.standard_normal(3); c /= np.linalg.norm(c)
        size = .05 + .25*rng.random()**3
        d = np.arccos(np.clip(point @ c, -1, 1)) / size
        tone += np.where(d < 1, -.22*(1 - d**4), 0) + .24*np.exp(-((d - 1.05)/.14)**2)
    tone = np.clip(tone, 0, 1)[..., None]
    colour = np.where(tone < .5, np.array((70, 0, 14)) + (np.array((200, 22, 38)) - np.array((70, 0, 14)))*tone*2,
                      np.array((200, 22, 38)) + (np.array((255, 182, 162)) - np.array((200, 22, 38)))*(tone*2 - 1))
    Image.fromarray(colour.astype(np.uint8)).resize((512, 512)).save(f'{ASSETS}/textures/item/fx_moon.png', optimize=True)
    half = math.radians(11.25); els = []
    for i in range(bands):
        top, bottom = i*math.pi/bands, (i+1)*math.pi/bands
        r = radius*math.sin((top+bottom)/2)
        y1, y0 = 8 + radius*math.cos(top), 8 + radius*math.cos(bottom)
        v0, v1 = round(16*i/bands, 3), round(16*(i+1)/bands, 3)
        a, b = r*math.cos(half), r*math.sin(half)
        for n, angle in enumerate((0, 22.5, 45, -22.5)):
            for m, (hx, hz, sides) in enumerate(((a, b, (('east', 0), ('west', 180))), (b, a, (('south', 90), ('north', 270))))):
                lift = (n*2 + m)*.0015
                faces = {}
                for face, base in sides:
                    u = ((base - angle + 11.25) % 360)/360*16
                    faces[face] = {'uv': [round(u + .5, 3), v0, round(u - .5, 3), v1], 'texture': '#m'}
                u = ((-angle + 90*m + 11.25) % 360)/360*16
                for cap in ('up', 'down'):
                    faces[cap] = {'uv': [round(u - .2, 3), v0, round(u + .2, 3), v1], 'texture': '#m'}
                el = {'from': [round(8-hx, 3), round(y0-lift, 4), round(8-hz, 3)], 'to': [round(8+hx, 3), round(y1+lift, 4), round(8+hz, 3)], 'shade': False, 'faces': faces}
                if angle: el['rotation'] = {'angle': angle, 'axis': 'y', 'origin': [8, 8, 8]}
                el['from'][1] = max(-16, el['from'][1])
                els.append(el)
    tex = 'crimsonmoon:item/fx_moon'
    dump(f'{ASSETS}/models/item/fx_moon.json', {'textures': {'m': tex, 'particle': tex}, 'elements': els})

def sprites():
    """Glowing flat textures used by the ability animations."""
    N = 256
    X, Y = np.meshgrid(np.linspace(-1, 1, N), np.linspace(1, -1, N))
    R = np.hypot(X, Y); A = np.arctan2(Y, X)
    glow = lambda d, w: np.exp(-(d/w)**2)
    def paint(alpha, heat):
        alpha = np.clip(alpha, 0, 1); heat = np.clip(heat, 0, 1)[..., None]
        col = np.array((150, 0, 30)) + (np.array((255, 40, 50)) - np.array((150, 0, 30)))*np.clip(heat*2, 0, 1)
        col = col + (np.array((255, 238, 232)) - col)*np.clip(heat*2 - 1, 0, 1)
        return Image.fromarray(np.dstack([col, alpha*255]).astype(np.uint8))
    out = {}
    # crescent: the gap between two offset circles, pointed at both ends
    outer = R - .95; inner = np.hypot(X, Y + .34) - .93
    body = np.clip(-outer*40, 0, 1) * np.clip(inner*40, 0, 1)
    rim = glow(outer, .05) * np.clip((Y + .1)*3, 0, 1)
    out['fx_crescent'] = paint(np.maximum(body*.92, glow(outer, .06)*np.clip(Y*3, 0, 1)*.6), np.maximum(rim, body*np.clip(1 + outer*4, 0, 1)*.7))
    taper = np.clip(1 - X**2, 0, 1)**1.5
    out['fx_streak'] = paint(glow(Y, .16*taper + 1e-3)*(taper > .001), glow(Y, .05*taper + 1e-3))
    rng = np.random.default_rng(5)
    noise = ndimage.gaussian_filter(rng.standard_normal((N, N)), 7); noise /= np.abs(noise).max()
    disc = np.clip((.72 - R)*60, 0, 1)
    out['fx_moon'] = paint(np.maximum(disc, glow(R - .72, .14)*.6), disc*(.55 + .35*noise + .25*glow(R - .66, .08)) + (1-disc)*.3)
    circle = glow(R - .93, .012) + glow(R - .82, .008) + glow(R - .45, .01) + glow(R - .38, .006)
    circle += glow(np.abs(((A*24/math.tau) % 1) - .5), .07) * ((R > .83) & (R < .92))
    for turn in (0, math.pi/4):
        square = np.maximum(np.abs(X*math.cos(turn) - Y*math.sin(turn)), np.abs(X*math.sin(turn) + Y*math.cos(turn)))
        circle += glow(square - .58, .008)
    for i in range(8):
        cx, cy = .66*math.cos(i*math.tau/8), .66*math.sin(i*math.tau/8)
        circle += ((np.hypot(X-cx, Y-cy) < .07) & (np.hypot(X-cx-.03, Y-cy-.015) > .06)).astype(float)
    out['fx_circle'] = paint(circle, circle*.6)
    out['fx_ring'] = paint(glow(R - .86, .07) + glow(R - .7, .14)*.35, glow(R - .88, .025))
    spikes = np.abs(np.cos(A*6))**18 + .6*np.abs(np.sin(A*6))**40
    burst = glow(R, .22) + spikes*np.clip(1 - R, 0, 1)**1.3
    out['fx_burst'] = paint(burst, glow(R, .2) + spikes*glow(R, .35))
    soft = np.clip(1 - R, 0, 1)**1.6
    out['fx_halo'] = paint(soft*.75, soft*.45)
    del out['fx_moon']
    moon_model()
    for name, img in out.items():
        img.save(f'{ASSETS}/textures/item/{name}.png', optimize=True)
        tex = f'crimsonmoon:item/{name}'
        dump(f'{ASSETS}/models/item/{name}.json', {'textures': {'t': tex, 'particle': tex}, 'elements': [
            {'from': [0, 0, 8], 'to': [16, 16, 8], 'shade': False, 'faces': {'south': {'uv': [0, 0, 16, 16], 'texture': '#t'}, 'north': {'uv': [16, 0, 0, 16], 'texture': '#t'}}}]})

def better_combat():
    for wid, preset in zip(WEAPONS, ('katana', 'dagger', 'spear', 'scythe', 'hammer')):
        dump(f'{DATA}/crimsonmoon/weapon_attributes/{wid}.json', {'parent': f'bettercombat:{preset}'})

def main():
    os.makedirs(f'{ASSETS}/textures/item', exist_ok=True)
    lang = {'itemGroup.crimsonmoon': 'Crimson Moon', 'crimsonmoon.selected': 'Ability: %s',
            'crimsonmoon.cooldown': '%s is ready in %ss', 'crimsonmoon.no_target': 'No target in sight',
            'crimsonmoon.hint': 'Right-click: use | Sneak + right-click: change ability',
            'crimsonmoon.peaceful': 'Bosses cannot be summoned on Peaceful'}
    for wid, (build, name, scale, pattern) in WEAPONS.items():
        o, gy = build()
        for i, page in enumerate(o.pages): page.save(f'{ASSETS}/textures/item/{wid}_{i}.png', optimize=True)
        dump(f'{ASSETS}/models/item/{wid}.json', model(wid, o, gy, scale))
        lang[f'item.crimsonmoon.{wid}'] = name
        for aid, aname in ABILITIES[wid]: lang[f'ability.crimsonmoon.{aid}'] = aname
        keys = {'N': 'minecraft:netherite_ingot', 'R': 'minecraft:redstone_block', 'S': 'minecraft:blaze_rod'}
        dump(f'{DATA}/crimsonmoon/recipe/{wid}.json', {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'pattern': pattern,
             'key': {k: {'item': v} for k, v in keys.items() if any(k in row for row in pattern)}, 'result': {'id': f'crimsonmoon:{wid}', 'count': 1}})
        print(wid, len(o.els), 'elements,', len(o.pages), 'texture pages')
    sprites(); better_combat()
    dump(f'{ASSETS}/lang/en_us.json', lang)
    dump(f'{DATA}/minecraft/tags/item/swords.json', {'values': [f'crimsonmoon:{w}' for w in WEAPONS]})

if __name__ == '__main__':
    main()
    import gen_gear
    gen_gear.main()
