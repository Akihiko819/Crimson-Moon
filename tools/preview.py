"""Software render of the generated models, used to check their shape."""
import json, math, sys, numpy as np
from PIL import Image, ImageDraw
import gen_assets as g
BG = (28, 29, 54)
def render(wid, yaw, W, H=760, scale=14.5, ss=2):
    m = json.load(open(f'{g.ASSETS}/models/item/{wid}.json'))
    pages = {'#'+k: np.array(Image.open(f"{g.ASSETS}/textures/item/{v.split('/')[1]}.png").convert('RGBA')) for k, v in m['textures'].items()}
    W, H, scale = W*ss, H*ss, scale*ss
    img = np.zeros((H, W, 3), np.uint8); img[:] = BG
    zb = np.full((H, W), -1e9)
    xs = [v for e in m['elements'] for v in (e['from'][0], e['to'][0])]
    shift = (min(xs) + max(xs)) / 2 - 8
    view = lambda p: np.array(g.rot(g.rot(p, (0, yaw, 0)), (8, 0, 0)))
    for e in m['elements']:
        (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
        faces = {'south': ((x0,y1,z1),(x1,y1,z1),(x0,y0,z1),(0,0,1)), 'north': ((x1,y1,z0),(x0,y1,z0),(x1,y0,z0),(0,0,-1)),
                 'east': ((x1,y1,z1),(x1,y1,z0),(x1,y0,z1),(1,0,0)), 'west': ((x0,y1,z0),(x0,y1,z1),(x0,y0,z0),(-1,0,0)),
                 'up': ((x0,y1,z0),(x1,y1,z0),(x0,y1,z1),(0,1,0)), 'down': ((x0,y0,z1),(x1,y0,z1),(x0,y0,z0),(0,-1,0))}
        r = e.get('rotation')
        def turn(p, origin):
            if not r: return p
            q = g.rot([p[i]-origin[i] for i in range(3)], (0, r['angle'], 0))
            return [q[i]+origin[i] for i in range(3)]
        for name, face in e['faces'].items():
            a, b, c, n = faces[name]
            if view(turn(n, (0, 0, 0)))[2] <= .01: continue
            A, B, C = (view([q[0]-8-shift, q[1]-8, q[2]-8]) for q in (turn(p, r['origin'] if r else None) for p in (a, b, c)))
            sp = lambda p: np.array([W/2 + p[0]*scale, H/2 - p[1]*scale])
            o, u, v = sp(A), sp(B)-sp(A), sp(C)-sp(A)
            det = u[0]*v[1]-u[1]*v[0]
            if abs(det) < 1e-6: continue
            pts = np.array([o, o+u, o+v, o+u+v])
            xa, ya = np.maximum(np.floor(pts.min(0)).astype(int), 0); xb, yb = np.minimum(np.ceil(pts.max(0)).astype(int), (W-1, H-1))
            if xb < xa or yb < ya: continue
            X, Y = np.meshgrid(np.arange(xa, xb+1)+.5, np.arange(ya, yb+1)+.5)
            s = ((X-o[0])*v[1]-(Y-o[1])*v[0])/det; t = ((Y-o[1])*u[0]-(X-o[0])*u[1])/det
            z = A[2] + s*(B-A)[2] + t*(C-A)[2]
            uv = face['uv']; k = g.SIZE/16
            tx = np.clip(((uv[0]+s*(uv[2]-uv[0]))*k).astype(int), 0, g.SIZE-1); ty = np.clip(((uv[1]+t*(uv[3]-uv[1]))*k).astype(int), 0, g.SIZE-1)
            tex = pages[face['texture']]; px = tex[ty*tex.shape[0]//g.SIZE, tx*tex.shape[1]//g.SIZE]
            sub, zs = img[ya:yb+1, xa:xb+1], zb[ya:yb+1, xa:xb+1]
            hit = (s>=0)&(s<=1)&(t>=0)&(t<=1)&(z > zs)&(px[..., 3] > 127)
            sub[hit] = px[..., :3][hit]; zs[hit] = z[hit]
    return Image.fromarray(img).resize((W//ss, H//ss), Image.LANCZOS)
if __name__ == '__main__':
    widths = dict(zip(g.WEAPONS, [260, 240, 280, 470, 420]))
    sheet = Image.new('RGB', (sum(widths.values()), 800), BG); x = 0
    for n, w in widths.items():
        sheet.paste(render(n, 22 if n != 'kaiki_maul' else 28, w), (x, 0))
        ImageDraw.Draw(sheet).text((x + w//2 - 50, 772), g.WEAPONS[n][1].split(',')[0], fill=(235, 200, 200))
        x += w
    sheet.save(sys.argv[1])
    render('shingetsu_scythe', 12, 900, 900, 17.5).save(sys.argv[2])
