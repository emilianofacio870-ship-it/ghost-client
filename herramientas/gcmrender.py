# Dibuja los modelos .gcm.json en 3 vistas (frente / espalda / costado) sobre un maniquí, para revisarlos sin Minecraft.
import json, glob, os, math, numpy as np
from PIL import Image, ImageDraw
SRC, ST = '/home/claude/full/cosmetics_src', '/home/claude/full/cosmetics_staging'
S = 8  # px por unidad
VIEW = dict(x=(-24, 24), y=(-3, 42))
W, Hh = (VIEW['x'][1]-VIEW['x'][0])*S, (VIEW['y'][1]-VIEW['y'][0])*S

def R(rx, ry, rz):
    a, b, c = map(math.radians, (rx, ry, rz))
    X = np.array([[1,0,0],[0,math.cos(a),-math.sin(a)],[0,math.sin(a),math.cos(a)]])
    Y = np.array([[math.cos(b),0,math.sin(b)],[0,1,0],[-math.sin(b),0,math.cos(b)]])
    Z = np.array([[math.cos(c),-math.sin(c),0],[math.sin(c),math.cos(c),0],[0,0,1]])
    return Z @ Y @ X          # se aplica X, luego Y, luego Z (igual que Blockbench)
def rot(p, o, r):
    o = np.array(o, float); return R(*r) @ (np.array(p, float)-o) + o

def corners(f, t):
    (x1,y1,z1),(x2,y2,z2) = f, t
    return {'north': [(x2,y2,z1),(x1,y2,z1),(x1,y1,z1),(x2,y1,z1)], 'south': [(x1,y2,z2),(x2,y2,z2),(x2,y1,z2),(x1,y1,z2)],
            'east': [(x2,y2,z2),(x2,y2,z1),(x2,y1,z1),(x2,y1,z2)], 'west': [(x1,y2,z1),(x1,y2,z2),(x1,y1,z2),(x1,y1,z1)],
            'up': [(x1,y2,z1),(x2,y2,z1),(x2,y2,z2),(x1,y2,z2)], 'down': [(x1,y1,z2),(x2,y1,z2),(x2,y1,z1),(x1,y1,z1)]}

def interp(kfs, t):
    kfs = sorted(kfs, key=lambda k: k[0])
    if t <= kfs[0][0]: return np.array(kfs[0][1:], float)
    for a, b in zip(kfs, kfs[1:]):
        if t <= b[0]: f = (t-a[0])/max(1e-9, b[0]-a[0]); return np.array(a[1:], float)*(1-f)+np.array(b[1:], float)*f
    return np.array(kfs[-1][1:], float)
def pose_of(g, t, name=None):
    an = [a for a in g['animations'] if name is None or a['name'] == name]
    if not an: return {}
    a = an[0]; tt = a['len']*t; res = {}
    for n, ch in a['tracks'].items():
        res[n] = (interp(ch['rot'], tt) if ch.get('rot') else np.zeros(3), interp(ch['pos'], tt) if ch.get('pos') else np.zeros(3))
    return res
def collect(groups, chain, out, off, tex, tint, pose=None):
    pose = pose or {}
    for g in groups:
        pr, pp = pose.get(g['name'], (np.zeros(3), np.zeros(3)))
        ch = [(g['pivot'], list(np.array(g['rot'], float)+pr), pp)] + chain
        for c in g['cubes']:
            for face, pts in corners(c['from'], c['to']).items():
                P = [rot(p, c['o'], c['r']) for p in pts]
                for pv, rr, pp in ch: P = [rot(p, pv, rr) + pp for p in P]
                P = [p + np.array(off) for p in P]
                out.append(dict(P=P, uv=c['uv'][face], tex=tex, tint=tint, face=face))
        collect(g['children'], ch, out, off, tex, tint, pose)

def box_faces(f, t, col, off=(0,0,0)):
    shade = {'north': 1.0, 'south': .8, 'east': .72, 'west': .72, 'up': 1.1, 'down': .6}
    out = []
    for face, pts in corners(f, t).items():
        k = shade[face]; c = tuple(min(255, int(v*k)) for v in col)
        out.append(dict(P=[np.array(p, float)+np.array(off) for p in pts], flat=c, face=face))
    return out

def mannequin():
    skin, cloth, dark = (206, 170, 140), (44, 30, 70), (24, 17, 31)
    o = box_faces((-4,24,-4), (4,32,4), skin) + box_faces((-4,12,-2), (4,24,2), cloth) + box_faces((-8,12,-2), (-4,24,2), cloth) + box_faces((4,12,-2), (8,24,2), cloth) \
      + box_faces((-4,0,-2), (0,12,2), dark) + box_faces((0,0,-2), (4,12,2), dark)
    return o

VIEWS = {'frente': (lambda p: (-p[0], p[2]), np.array([0,0,1.])), 'espalda': (lambda p: (p[0], -p[2]), np.array([0,0,-1.])), 'costado': (lambda p: (-p[2], -p[0]), np.array([-1.,0,0]))}

def render(faces, view, tint_default=(255,255,255)):
    proj, vdir = VIEWS[view]
    im = Image.new('RGBA', (W, Hh), (20, 14, 32, 255)); buf = np.array(im, dtype=float)
    vis = []
    for f in faces:
        P = f['P']; n = np.cross(P[3]-P[0], P[1]-P[0])
        if np.dot(n, vdir) > 1e-6: continue                       # cara que mira hacia atrás
        vis.append((np.mean([proj(p)[1] for p in P]), f))
    vis.sort(key=lambda t: -t[0])                                   # lejos -> cerca
    for _, f in vis:
        P = f['P']; sc = np.array([[(proj(p)[0]-VIEW['x'][0])*S, (VIEW['y'][1]-p[1])*S] for p in P])
        e1, e2 = sc[1]-sc[0], sc[3]-sc[0]; det = e1[0]*e2[1]-e1[1]*e2[0]
        if abs(det) < 1e-6: continue
        x0, x1 = int(max(0, math.floor(sc[:,0].min()))), int(min(W-1, math.ceil(sc[:,0].max())))
        y0, y1 = int(max(0, math.floor(sc[:,1].min()))), int(min(Hh-1, math.ceil(sc[:,1].max())))
        if x1 < x0 or y1 < y0: continue
        xs, ys = np.meshgrid(np.arange(x0, x1+1)+.5, np.arange(y0, y1+1)+.5)
        dx, dy = xs-sc[0,0], ys-sc[0,1]
        a = (dx*e2[1]-dy*e2[0])/det; b = (e1[0]*dy-e1[1]*dx)/det
        m = (a >= 0) & (a < 1) & (b >= 0) & (b < 1)
        if not m.any(): continue
        if 'flat' in f: col = np.zeros(xs.shape+(4,)); col[...] = (*f['flat'], 255)
        else:
            u1, v1, u2, v2 = f['uv']; tex = f['tex']
            u = np.clip((u1+a*(u2-u1)).astype(int), 0, tex.shape[1]-1); v = np.clip((v1+b*(v2-v1)).astype(int), 0, tex.shape[0]-1)
            col = tex[v, u].astype(float); col[..., :3] *= np.array(f['tint'])/255.
        al = (col[..., 3:4]/255.)*m[..., None]
        reg = buf[y0:y1+1, x0:x1+1]; reg[..., :3] = reg[..., :3]*(1-al) + col[..., :3]*al
    return Image.fromarray(buf.astype(np.uint8), 'RGBA')

def hexc(h): h = h.lstrip('#'); return tuple(int(h[i:i+2], 16) for i in (0,2,4))

def particles(g, view):
    e = g['emitter']; out = []; n = min(e['count'], 16); cols = [hexc(c) for c in e['colors']]
    for i in range(n):
        ang = i/n*2*math.pi*2.3; hh = (i*0.618 % 1)*e['height']*16
        r = 6+e['radius']*10 if e['mode'] in ('orbit','ambient') else 3+i%3
        pos = (math.cos(ang)*r, hh if e['mode'] in ('orbit','ambient') else 1+ (i%3), math.sin(ang)*r)
        s = e['size']*1.2
        out += box_faces((-s/2,-s/2,-s/2), (s/2,s/2,s/2), cols[i % len(cols)], pos)
    return out

def build(key, pose=None):
    g = json.load(open(f'{SRC}/models/{key}.gcm.json'))
    sheet = np.array(Image.open(f"{SRC}/textures/{key}.png").convert('RGBA'))
    meta = json.load(open(f'{SRC}/models/{key}.gcm.json'))
    tint = (255,255,255)
    cat = [c for c in CAT if c['model'] == key][0]
    if cat.get('tint'): tint = hexc(cat['c1'])
    faces = mannequin(); cos = []
    off = (13, 14, -3) if g['attach'] == 'pet' else (0, 0, 0)
    collect(g['groups'], [], cos, off, sheet, tint, pose)
    if g.get('emitter'): cos += particles(g, None)
    return g, faces, cos

CAT = json.load(open(ST+'/mod_assets/catalog.json'))
if __name__ == '__main__':
    os.makedirs(SRC+'/previews', exist_ok=True); os.makedirs(ST+'/launcher/thumbs', exist_ok=True)
    keys = [c['model'] for c in CAT]; sheets = {}
    for k in keys:
        g, man, cos = build(k)
        views = [render(man+cos, v) for v in ('frente', 'espalda', 'costado')]
        anim = next((a for a in g['animations'] if a['driver'] == 'open'), g['animations'][0] if g['animations'] else None)
        rows = [views]
        if anim:
            tt = 0.0 if anim['driver'] == 'open' else 0.25
            g2, man2, cos2 = build(k, pose_of(g, tt, anim['name']))
            rows.append([render(man2+cos2, v) for v in ('frente', 'espalda', 'costado')])
        out = Image.new('RGBA', (W*3, (Hh+22)*len(rows)), (20,14,32,255)); d = ImageDraw.Draw(out)
        for ri, vs in enumerate(rows):
            for i, v in enumerate(vs): out.paste(v, (i*W, ri*(Hh+22)+22))
            d.text((6, ri*(Hh+22)+5), f"{k} [{g['attach']}]  " + ("REPOSO" if ri == 0 else f"ANIMACION '{anim['name']}' t={tt:.2f}") + "   frente | espalda | costado", fill=(230,220,255))
        out.convert('RGB').save(f'{SRC}/previews/{k}.png')
        # miniatura del launcher: solo el cosmético (sin maniquí), vista frontal/espalda según dónde se vea mejor
        v = 'espalda' if g['attach'] in ('body',) else 'frente'
        th = render(cos, v); th = th.crop(th.getbbox() if False else (0,0,W,Hh))
        arr = np.array(render(cos, v)); bg = np.array([20,14,32])
        mask = (np.abs(arr[..., :3].astype(int)-bg).sum(-1) > 12)
        if mask.any():
            ys, xs = np.where(mask); box = (xs.min()-6, ys.min()-6, xs.max()+7, ys.max()+7)
            t = Image.fromarray(arr, 'RGBA').crop(box); t.thumbnail((96, 96), Image.NEAREST)
            can = Image.new('RGBA', (96, 96), (0,0,0,0)); can.paste(t, ((96-t.width)//2, (96-t.height)//2)); can.save(f'{ST}/launcher/thumbs/{k}.png')
        sheets.setdefault(g['attach'] if g['attach'] != 'body' else 'cuerpo', []).append((k, views[1] if g['attach'] == 'body' else views[0]))
    print(len(keys), 'modelos dibujados')
