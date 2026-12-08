# Generador de cosméticos 3D de Ghost Client: modelos de cubos + UV + texturas pixel art + animaciones.
# Salidas: .gcm.json (runtime del juego/launcher), .bbmodel (Blockbench), PNG de textura.
import json, math, os, uuid, base64, io, hashlib
from PIL import Image
R = '/home/claude/full'
ST = R+'/cosmetics_staging'   # NO toca el mod ni el launcher: todo sale a staging hasta conectar el renderizador
RT, LA, SRC = ST+'/mod_assets', ST+'/launcher', R+'/cosmetics_src'
for d in (RT+'/models', RT+'/textures/cosmetics', LA+'/textures', LA+'/thumbs', SRC+'/blockbench', SRC+'/textures', SRC+'/models'): os.makedirs(d, exist_ok=True)

def H(s): s = s.lstrip('#'); return tuple(int(s[i:i+2], 16) for i in (0, 2, 4))
def hsh(*a): return int(hashlib.md5(repr(a).encode()).hexdigest()[:8], 16) / 0xFFFFFFFF
def mix(a, b, t): t = max(0, min(1, t)); return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))
def put(im, x, y, c):
    if 0 <= x < im.width and 0 <= y < im.height: im.putpixel((x, y), tuple(c) if len(c) == 4 else tuple(c)+(255,))
def sprite(im, x0, y0, art, cmap, scale=1):
    for j, row in enumerate(art):
        for i, ch in enumerate(row):
            if cmap.get(ch) is not None:
                for dy in range(scale):
                    for dx in range(scale): put(im, x0+i*scale+dx, y0+j*scale+dy, cmap[ch])

PURPLE = dict(base=H('2b1560'), dark=H('120828'), light=H('7c4dff'), mid=H('3d1f8a'), glow=H('c4a2ff'), glow2=H('4cc9f0'), acc=H('f3eaff'))
BLACK = dict(base=H('17111f'), dark=H('09060e'), light=H('3d2d5e'), mid=H('241a38'), glow=H('a78bfa'), glow2=H('4cc9f0'), acc=H('e9ddff'))
GOLD = dict(base=H('c9a227'), dark=H('6b5210'), light=H('ffe27a'), mid=H('a8861a'), glow=H('fff3b0'), glow2=H('ff6b6b'), acc=H('ffffff'))
GRAY = dict(base=H('c8c8d0'), dark=H('6a6a78'), light=H('ffffff'), mid=H('a0a0ae'), glow=H('ffffff'), glow2=H('ffffff'), acc=H('ffffff'))   # se tiñe con el color elegido

class Model:
    def __init__(s, id, cat, name, attach, W, H_, frames=1, fps=6, tint=False, rarity='epic', desc='', c1='#FFFFFF', c2='#8B5CF6'):
        s.id, s.cat, s.name, s.attach, s.W, s.H, s.frames, s.fps, s.tint, s.rarity, s.desc, s.c1, s.c2 = id, cat, name, attach, W, H_, frames, fps, tint, rarity, desc, c1, c2
        s.x = s.y = s.rowh = 0; s.jobs = []; s.groups = []; s.anims = []; s.emitter = None
    def alloc(s, w, h):
        w, h = max(1, int(round(w))), max(1, int(round(h)))
        if s.x + w > s.W: s.x, s.y, s.rowh = 0, s.y + s.rowh, 0
        while s.y + h > s.H: s.H *= 2   # el atlas crece solo (potencias de 2) si hace falta
        r = (s.x, s.y, w, h); s.x += w; s.rowh = max(s.rowh, h); return r
    def cube(s, frm, to, paint, pal, rot=(0, 0, 0), origin=None, dens=1.0, ex=None, name='cube'):
        (x1, y1, z1), (x2, y2, z2) = frm, to
        w, h, d = x2-x1, y2-y1, z2-z1; faces = {}
        for f, (fw, fh) in {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h), 'up': (w, d), 'down': (w, d)}.items():
            r = s.alloc(fw*dens, fh*dens); faces[f] = [r[0], r[1], r[0]+r[2], r[1]+r[3]]
            s.jobs.append((r, f, paint, pal, ex or {}))
        o = origin or [(x1+x2)/2, (y1+y2)/2, (z1+z2)/2]
        return {'n': name, 'from': [x1, y1, z1], 'to': [x2, y2, z2], 'o': list(o), 'r': list(rot), 'uv': faces}
    def group(s, name, pivot, cubes=(), children=(), rot=(0, 0, 0), phys=None):
        g = {'name': name, 'pivot': list(pivot), 'rot': list(rot), 'cubes': list(cubes), 'children': list(children)}
        if phys: g['phys'] = phys
        return g
    def anim(s, name, length, driver, tracks, loop=True): s.anims.append({'name': name, 'len': length, 'driver': driver, 'loop': loop, 'tracks': tracks})
    def paint_sheet(s):
        sheet = Image.new('RGBA', (s.W, s.H*s.frames), (0, 0, 0, 0))
        for fr in range(s.frames):
            im = Image.new('RGBA', (s.W, s.H), (0, 0, 0, 0))
            for r, face, fn, pal, ex in s.jobs: fn(im, r, face, fr, pal, ex)
            sheet.paste(im, (0, fr*s.H))
        return sheet

# ------------------------------------------------ pintores de caras (pixel art)
def p_none(im, r, face, fr, pal, ex): pass
def p_solid(im, r, face, fr, pal, ex):
    x0, y0, w, h = r
    for j in range(h):
        for i in range(w):
            c = pal['base']
            if (w > 2 and h > 2) and (j == 0 or i == 0): c = pal['light']
            elif (w > 2 and h > 2) and (j == h-1 or i == w-1): c = pal['dark']
            elif hsh(x0+i, y0+j, ex.get('seed', 0)) < ex.get('speck', 0.14): c = pal['mid']
            put(im, x0+i, y0+j, c)
def p_glow(im, r, face, fr, pal, ex):
    x0, y0, w, h = r; pulse = 0.75 + 0.25*math.sin(2*math.pi*fr/max(1, ex.get('frames', 4)))
    for j in range(h):
        for i in range(w):
            d = math.hypot((i+.5-w/2)/(w/2), (j+.5-h/2)/(h/2)); t = max(0, 1-d)*pulse
            put(im, x0+i, y0+j, mix(pal['base'], pal['glow'], t) if t < .9 else pal['acc'])
def p_feather(im, r, face, fr, pal, ex):
    x0, y0, w, h = r; v = ex.get('variant', 'angel'); flip = ex.get('flip', False)
    for j in range(h):
        for i in range(w):
            u = (w-1-i)/max(1, w-1) if flip else i/max(1, w-1)          # 0 raíz → 1 punta
            vv = j/max(1, h-1); edge = abs(vv-.5)*2
            c = mix(pal['base'], pal['light'], u*.8)
            if edge > .78: c = mix(c, pal['dark'], .5)
            if abs(vv-.5) < .12: c = mix(c, pal['mid'], .6)
            if u > .82: c = mix(c, pal['glow'] if (j+fr) % 2 == 0 else pal['glow2'], (u-.82)*4)
            if v == 'fire': c = mix(c, H('ffcc33') if hsh(i, j, fr) < .3 else H('ff5a1f'), u*.7)
            if v == 'electric' and hsh(i, j, fr) < .06: c = pal['acc']
            if v == 'holo' and j % 2 == 0: c = mix(c, pal['glow2'], .35)
            if edge > .9 and u > .9: continue
            put(im, x0+i, y0+j, c)
def art_painter(art, cmap, base=p_solid, face_name='north'):
    def f(im, r, face, fr, pal, ex):
        base(im, r, face, fr, pal, ex)
        if face == face_name:
            a = art(fr) if callable(art) else art
            x0, y0, w, h = r; sprite(im, x0 + (w-len(a[0]))//2, y0 + (h-len(a))//2, a, {k: (pal[v] if isinstance(v, str) else v) for k, v in cmap.items()})
    return f

# ------------------------------------------------ CAPAS: 8 segmentos articulados (20x32 px de frente)
GHOSTART = ["...###...", "..#####..", ".#######.", ".#eee#ee.", ".#######.", ".#######.", ".#######.", ".#######.", ".#######.", ".##.#.##.", "..#...#.."]
GHOSTART = ["...###...", "..#####..", ".#######.", ".##e#e##.", ".##e#e##.", ".#######.", ".#######.", ".#######.", ".#######.", ".##.#.##.", "..#...#.."]
def cape_colors(kind, i, j, ph, pal):
    W_, H_ = 20, 32; t = j/(H_-1); tau = 2*math.pi
    if kind == 'ghost':
        c = mix(H('1b0f3d'), H('4b21a8'), t*.8 + (hsh(i, j) < .08)*.1)
        if hsh(i, j, int(ph*8)) < .02: c = H('f3eaff')
        return c
    if kind == 'lightning':
        c = mix(H('0b1030'), H('2a1260'), t)
        for b in range(2):
            x = 10 + 6*math.sin(j*.9 + b*3 + int(ph*8)*1.7)
            if abs(i-x) < .8 and hsh(j, b, int(ph*8)) < .85: c = H('e8fbff') if abs(i-x) < .4 else H('4cc9f0')
        return c
    if kind == 'fire':
        h = (H_*.55)*(.55+.45*math.sin(tau*(ph+i/9.0))*math.sin(i*.9+1)) + 3
        yy = H_-1-j
        if yy < h*.45: return H('ffe27a')
        if yy < h*.75: return H('ff8a1f')
        if yy < h: return H('d42a0e')
        return mix(H('1a0505'), H('4a0e08'), t)
    if kind == 'ice':
        c = mix(H('b9e6ff'), H('2f6fcf'), t)
        if (i+j) % 7 == 0: c = mix(c, H('ffffff'), .5)
        if hsh(i, j, int(ph*4)) < .03: c = H('ffffff')
        return c
    if kind == 'violet':
        c = mix(H('1a0640'), H('4a137f'), t)
        for k in range(4):
            y = H_*(k+.8)/4.6 + 3*math.sin(tau*(ph + i/W_*1.4 + k/4))
            if abs(j-y) < .9: c = H('d9a0ff') if k % 2 else H('8f5bff')
        return c
    if kind == 'cosmic':
        c = mix(H('03041a'), H('1e0a45'), t)
        if math.hypot(i-6, j-9) < 7: c = mix(c, H('7a32c9'), .45)
        if math.hypot(i-14, j-22) < 8: c = mix(c, H('2f64e0'), .4)
        s = hsh(i, j, 5)
        if s < .07: c = H('ffffff') if math.sin(tau*(ph+s*9)) > 0 else H('8a8ab0')
        if abs(math.hypot((i-10)/9, (j-24)/2.6)-1) < .12: c = H('ffcf8a')
        return c
    if kind == 'galaxy':
        c = mix(H('05041a'), H('120a30'), t)
        for arm in range(2):
            for s_ in range(0, 120):
                tt = s_/120; r = tt*11; th = arm*math.pi + tt*5.4 + tau*ph/2
                if abs(i-(10+r*math.cos(th))) < .6 and abs(j-(15+r*.9*math.sin(th))) < .6: c = mix(H('ffe6b0'), H('7a63ff'), tt)
        if math.hypot(i-10, j-15) < 1.8: c = H('fff4d0')
        return c
    if kind == 'dragon':
        c = mix(H('2a0505'), H('5a0d0d'), t)
        if ((j//3) % 2 == 0 and (i+1) % 4 == 0) or ((j//3) % 2 == 1 and (i+3) % 4 == 0) or j % 3 == 2: c = mix(c, H('ff5a2a'), .35)
        if abs(i-10)+abs(j-12)*1.6 < 8: c = H('ffa31f') if math.sin(tau*ph) > -.3 else H('ff7a18')
        if abs(i-10) < 1 and abs(j-12) < 3.4: c = H('120000')
        if hsh(i, j, int(ph*8)) < .02: c = H('ffbf4a')
        return c
    if kind == 'dark':
        c = mix(H('050409'), H('1c1030'), t)
        sm = math.sin(tau*(ph+j/22.0))*math.sin(i*.6)
        if sm > .6: c = mix(c, H('5a3a8a'), .5)
        if abs(math.hypot(i-10, j-14)-6) < .5: c = H('8f6bd8') if math.sin(tau*ph) > 0 else H('5a3a8a')
        return c
    if kind == 'particles':
        c = mix(H('07061a'), H('241342'), t)
        s = hsh(i, 3); y = (32 - ((ph*32*(1+(i%2)) + s*40) % 32))
        if abs(j-y) < .7 and hsh(i, 9) < .5: c = H('d4c0ff') if i % 3 else H('ffffff')
        return c
    if kind == 'holo':
        c = mix(H('0a3a4a'), H('4a0e5a'), t)
        if j % 3 == 0: c = mix(c, H('7ffcff'), .35)
        by = (ph*(H_+10)) % (H_+10) - 5
        if abs(j-by) < 2: c = mix(c, H('d8ffff'), .7)
        if hsh(j, int(ph*8)) < .06 and 4 < i < 16: c = H('ff6be0')
        return c
    if kind == 'symbols':
        c = mix(H('0e0620'), H('2a0f55'), t)
        k = j//5; lit = max(0, math.sin(tau*(ph - k/6.0)))
        if k < 6 and 5 <= i <= 14:
            ii, jj = i-5, j % 5
            if (k % 3 == 0 and (ii in (0, 9) or jj in (0, 4) and 2 < ii < 7)) or (k % 3 == 1 and abs(ii-4.5) <= jj*1.1+.6 and jj == 4) or (k % 3 == 2 and abs(ii-jj*2) < .7):
                c = mix(H('3a1a6a'), H('e0b8ff'), lit)
        return c
    return H('202020')
def cape(id, name, kind, rarity, desc, frames=8):
    m = Model(id, 'cape', name, 'body', 64, 64, frames, 8, False, rarity, desc)
    fr_rect, in_rect = m.alloc(20, 32), m.alloc(20, 32)
    def p_out(im, r, face, fr, pal, ex):
        x0, y0, w, h = r; ph = fr/frames
        for j in range(h):
            for i in range(w):
                c = cape_colors(kind, i, j, ph, pal)
                if i in (0, w-1) or j == h-1: c = mix(c, H('ffffff'), .12) if j == h-1 else mix(c, H('000000'), .35)
                put(im, x0+i, y0+j, c)
    def p_in(im, r, face, fr, pal, ex):
        x0, y0, w, h = r
        for j in range(h):
            for i in range(w): put(im, x0+i, y0+j, mix(H('120a22'), H('1f1236'), (hsh(i, j) < .15)*1.0))
    m.jobs.append((fr_rect, 'south', p_out, PURPLE, {})); m.jobs.append((in_rect, 'north', p_in, PURPLE, {}))
    side = m.alloc(2, 4); m.jobs.append((side, 'e', p_in, PURPLE, {}))
    N = 8; chain = None
    for i in reversed(range(N)):
        yt = 24-2*i
        uv = {'south': [fr_rect[0], fr_rect[1]+4*i, fr_rect[0]+20, fr_rect[1]+4*i+4], 'north': [in_rect[0]+20, in_rect[1]+4*i, in_rect[0], in_rect[1]+4*i+4],
              'east': [side[0], side[1], side[0]+1, side[1]+4], 'west': [side[0], side[1], side[0]+1, side[1]+4], 'up': [side[0], side[1], side[0]+1, side[1]+1], 'down': [side[0], side[1], side[0]+1, side[1]+1]}
        cu = {'n': f'cape{i}', 'from': [-5, yt-2, 2.4], 'to': [5, yt, 3.4], 'o': [0, yt, 2.4], 'r': [0, 0, 0], 'uv': uv}
        chain = m.group(f'cape{i}', [0, yt, 2.4], cubes=[cu], children=[chain] if chain else [], phys={'back': 6, 'side': 3, 'lift': 3, 'wave': 2.2, 'ws': 3.4, 'ph': 0.7*i})
    m.groups.append(chain)
    tr = {f'cape{i}': {'rot': [[0, 0, 0, 0], [0.9, 1.6, 0, 0.6], [1.8, 0, 0, 0], [2.7, -1.6, 0, -0.6], [3.6, 0, 0, 0]]} for i in range(N)}
    m.anim('idle', 3.6, 'time', tr)
    return m

# ------------------------------------------------ MÁSCARAS (attach: head)
FACE_GHOST = ["..#####..", ".#######.", "##ee#ee##", "##ee#ee##", "#########", "####m####", "#.#####.#", "..#.#.#.."]
def mask_ghost():
    m = Model('ghost', 'mask', 'Máscara Fantasma', 'head', 64, 32, 4, 3, False, 'legendary', 'Máscara de fantasma con ojos que parpadean')
    def art(fr):
        a = [row for row in FACE_GHOST]
        if fr == 3: a = [a[0], a[1], "#########", "##ss#ss##", "#########", a[5], a[6], a[7]]
        return a
    pf = art_painter(art, {'#': H('f1ecff'), 'e': H('0c0818'), 's': H('0c0818'), 'm': H('9b6bff'), '.': None}, p_solid)
    front = m.cube([-4.4, 23.6, -4.6], [4.4, 32.4, -4.1], pf, PURPLE, dens=1.5, ex={'face': 'north'}, name='plate')
    pal = dict(PURPLE, base=H('d9ccff'), light=H('f3eaff'), mid=H('b7a3f0'), dark=H('8d77d8'))
    hem = [m.cube([-4.4+i*2.93, 22.2, -4.6], [-4.4+i*2.93+2.6, 23.6, -4.1], p_solid, pal, name=f'hem{i}') for i in range(3)]
    m.groups.append(m.group('mask', [0, 28, 0], cubes=[front]+hem))
    m.anim('float', 2.4, 'time', {'mask': {'pos': [[0, 0, 0, 0], [1.2, 0, 0.25, 0], [2.4, 0, 0, 0]]}})
    return m
def mask_visor():
    m = Model('visor', 'mask', 'Visor Futurista', 'head', 64, 32, 4, 8, False, 'rare', 'Visor con luz de escaneo')
    def pv(im, r, face, fr, pal, ex):
        x0, y0, w, h = r; sx = int((fr/4)*w)
        for j in range(h):
            for i in range(w):
                c = mix(H('0b1230'), H('16306a'), j/max(1, h-1))
                if face == 'north' and abs(i-sx) < 1.2: c = H('e8fbff')
                if j in (0, h-1): c = H('4cc9f0')
                put(im, x0+i, y0+j, c)
    band = m.cube([-4.5, 27, -4.9], [4.5, 30.2, -4.2], pv, BLACK, dens=2, name='glass')
    fr_l = m.cube([-4.7, 26.6, -4.6], [-4.3, 30.6, 0], p_solid, dict(BLACK, base=H('2a2f55')), name='armL')
    fr_r = m.cube([4.3, 26.6, -4.6], [4.7, 30.6, 0], p_solid, dict(BLACK, base=H('2a2f55')), name='armR')
    m.groups.append(m.group('visor', [0, 28, 0], cubes=[band, fr_l, fr_r])); return m
def mask_energy():
    m = Model('energy', 'mask', 'Máscara de Energía', 'head', 64, 32, 4, 5, False, 'epic', 'Placa con líneas de energía')
    EN = ["#.......#", ".#.....#.", "..#.#.#..", ".ee...ee.", "..#...#..", "...###...", "....#....", "........."]
    pf = art_painter(EN, {'#': 'glow', 'e': 'acc'}, lambda *a: p_glow(*a[:5], dict(a[5], frames=4)) if False else p_solid(*a))
    plate = m.cube([-4.4, 24, -4.7], [4.4, 32.2, -4.1], pf, dict(PURPLE, base=H('1a0c3a')), dens=1.5, ex={'face': 'north'}, name='plate')
    orbs = [m.cube([-5.2+10.4*k, 28, -4.3], [-4.4+10.4*k, 29, -3.5], p_glow, PURPLE, ex={'frames': 4}, name=f'orb{k}') for k in range(2)]
    m.groups.append(m.group('mask', [0, 28, 0], cubes=[plate]+orbs)); return m
def mask_demon():
    m = Model('demon', 'mask', 'Máscara Demoníaca', 'head', 64, 32, 4, 6, False, 'epic', 'Máscara de fantasía con ojos de fuego')
    D = ["#.......#", "##.....##", "#########", "#ee###ee#", "#########", "#.#####.#", "..#.#.#.."]
    def art(fr): return [r.replace('e', 'e' if fr % 2 == 0 else 'f') for r in D]
    pf = art_painter(art, {'#': H('4a0b12'), 'e': H('ffb02e'), 'f': H('ff6a1a'), '.': None}, p_solid)
    pal = dict(PURPLE, base=H('4a0b12'), light=H('7a1a22'), dark=H('200508'), mid=H('3a0910'))
    plate = m.cube([-4.4, 23.8, -4.6], [4.4, 32, -4.1], pf, pal, dens=1.5, ex={'face': 'north'}, name='plate')
    horns = []
    for s in (-1, 1):
        a = m.cube([s*3-0.9, 32, -1.5], [s*3+0.9, 34, 0.3], p_solid, pal, rot=[0, 0, -s*18], origin=[s*3, 32, -0.6], name='hornA')
        b = m.cube([s*4.1-0.7, 33.6, -1.4], [s*4.1+0.7, 35.4, 0.2], p_solid, pal, rot=[0, 0, -s*34], origin=[s*4.1, 33.6, -0.6], name='hornB')
        horns += [a, b]
    m.groups.append(m.group('mask', [0, 28, 0], cubes=[plate]+horns)); return m
def mask_holo():
    m = Model('holo', 'mask', 'Máscara Holográfica', 'head', 64, 32, 4, 8, False, 'epic', 'Rejilla holográfica con glitch')
    def ph_(im, r, face, fr, pal, ex):
        x0, y0, w, h = r; by = int(fr/4*h)
        for j in range(h):
            for i in range(w):
                c = (60, 220, 235, 110)
                if j % 3 == 0 or i % 3 == 0: c = (160, 255, 255, 170)
                if abs(j-by) < 1.2: c = (230, 255, 255, 220)
                if fr % 2 and j == (3+fr) % h and i > 1: c = (255, 100, 230, 200)
                put(im, x0+i, y0+j, c)
    plate = m.cube([-4.4, 23.8, -4.6], [4.4, 32.2, -4.2], ph_, BLACK, dens=1.5, name='plate')
    m.groups.append(m.group('mask', [0, 28, 0], cubes=[plate])); return m
def mask_goggles():
    m = Model('goggles', 'mask', 'Gafas Futuristas', 'head', 64, 32, 4, 6, False, 'rare', 'Lentes luminosos')
    def lens(im, r, face, fr, pal, ex):
        x0, y0, w, h = r
        for j in range(h):
            for i in range(w):
                d = math.hypot((i+.5-w/2)/(w/2), (j+.5-h/2)/(h/2)); c = mix(H('1a0a3a'), H('c4a2ff'), max(0, 1-d)*(0.6+0.4*math.sin(2*math.pi*fr/4)))
                if d > .85: c = H('2a2a44')
                put(im, x0+i, y0+j, c)
    strap = m.cube([-4.5, 28.4, -4.4], [4.5, 29.4, 4.5], p_solid, dict(BLACK, base=H('1e1830')), name='strap')
    ls = [m.cube([s*2.2-1.6, 27.4, -5.2], [s*2.2+1.6, 30.6, -4.4], lens, PURPLE, dens=2, name='lens') for s in (-1, 1)]
    m.groups.append(m.group('mask', [0, 28, 0], cubes=[strap]+ls)); return m

# ------------------------------------------------ CABEZA: coronas y accesorios (grises: se tiñen con el color elegido)
def crown(id, name, rarity, desc, c1, fx=None):
    m = Model(id, 'head', name, 'head', 32, 32, 1, 6, True, rarity, desc, c1=c1)
    band = [m.cube([-4.4, 32, -4.4], [4.4, 33.4, -3.6], p_solid, GRAY, name='bandF'), m.cube([-4.4, 32, 3.6], [4.4, 33.4, 4.4], p_solid, GRAY, name='bandB'),
            m.cube([-4.4, 32, -3.6], [-3.6, 33.4, 3.6], p_solid, GRAY, name='bandL'), m.cube([3.6, 32, -3.6], [4.4, 33.4, 3.6], p_solid, GRAY, name='bandR')]
    spikes = []
    pts = [(-4, -4), (0, -4.2), (4, -4), (4.2, 0), (4, 4), (0, 4.2), (-4, 4), (-4.2, 0)]
    for k, (x, z) in enumerate(pts):
        hgt = 3.2 if k % 2 == 0 else 2.2
        spikes.append(m.cube([x-0.7, 33.4, z-0.7], [x+0.7, 33.4+hgt, z+0.7], p_solid, GRAY, name=f'spike{k}'))
    gem = m.cube([-0.8, 32.2, -4.7], [0.8, 33.2, -4.4], p_glow, dict(GRAY, base=H('ffffff')), ex={'frames': 1}, name='gem')
    sp = m.group('spikes', [0, 33, 0], cubes=spikes + [gem])
    m.groups.append(m.group('crown', [0, 32, 0], cubes=band, children=[sp]))
    if fx == 'float':
        m.anim('float', 2.6, 'time', {'crown': {'pos': [[0, 0, 0.5, 0], [1.3, 0, 1.4, 0], [2.6, 0, 0.5, 0]], 'rot': [[0, 0, 0, 0], [2.6, 0, 360, 0]]}})
    elif fx == 'spark':
        m.anim('buzz', 0.6, 'time', {'spikes': {'rot': [[0, 0, 0, 0], [0.15, 0, 2, 0], [0.3, 0, -2, 0], [0.6, 0, 0, 0]]}})
    return m
def halo():
    m = Model('halo', 'head', 'Halo Luminoso', 'head', 32, 16, 1, 6, True, 'rare', 'Un aro de luz sobre la cabeza', c1='#FFF3B0')
    cs = []
    for k in range(8):
        a = k*45; x, z = 5.2*math.sin(math.radians(a)), 5.2*math.cos(math.radians(a))
        cs.append(m.cube([x-2.2, 36, z-0.45], [x+2.2, 36.7, z+0.45], p_glow, GRAY, rot=[0, a, 0], origin=[x, 36, z], ex={'frames': 1}, name=f'seg{k}'))
    m.groups.append(m.group('halo', [0, 36, 0], cubes=cs))
    m.anim('bob', 3, 'time', {'halo': {'pos': [[0, 0, 0, 0], [1.5, 0, 0.8, 0], [3, 0, 0, 0]]}}); return m
def energy_ring():
    m = Model('ring', 'head', 'Aro de Energía', 'head', 32, 16, 1, 6, True, 'epic', 'Anillos de energía que giran', c1='#8B5CF6')
    def ring(y, tilt, name):
        cs = []
        for k in range(8):
            a = k*45; x, z = 5.6*math.sin(math.radians(a)), 5.6*math.cos(math.radians(a))
            cs.append(m.cube([x-2.3, y, z-0.5], [x+2.3, y+0.8, z+0.5], p_glow, GRAY, rot=[0, a, 0], origin=[x, y, z], ex={'frames': 1}, name=f'{name}{k}'))
        return m.group(name, [0, 30, 0], cubes=cs, rot=[tilt, 0, 0])
    r1, r2 = ring(30, 0, 'ringA'), ring(30, 70, 'ringB')
    m.groups += [r1, r2]
    m.anim('spin', 4, 'time', {'ringA': {'rot': [[0, 0, 0, 0], [4, 0, 360, 0]]}, 'ringB': {'rot': [[0, 70, 0, 0], [4, 70, -360, 0]]}}); return m
def horns():
    m = Model('horns', 'head', 'Cuernos', 'head', 32, 16, 1, 6, True, 'rare', 'Cuernos curvos', c1='#E5E5E5')
    gs = []
    for s in (-1, 1):
        cs = [m.cube([s*3.2-1, 32, -0.8], [s*3.2+1, 34.2, 1], p_solid, GRAY, name='h0'), m.cube([s*4.1-0.8, 33.6, -0.7], [s*4.1+0.8, 35.6, 0.9], p_solid, GRAY, rot=[0, 0, -s*22], origin=[s*4.1, 33.6, 0.1], name='h1'),
              m.cube([s*5.4-0.6, 35, -0.6], [s*5.4+0.6, 36.8, 0.6], p_solid, GRAY, rot=[0, 0, -s*45], origin=[s*5.4, 35, 0], name='h2')]
        gs.append(m.group('horn_'+('R' if s > 0 else 'L'), [s*3.2, 32, 0], cubes=cs))
    m.groups += gs; return m
def ears():
    m = Model('ears', 'head', 'Orejas de Gato', 'head', 32, 16, 1, 6, True, 'common', 'Orejas puntiagudas', c1='#222222')
    gs = []
    for s in (-1, 1):
        cs = [m.cube([s*2.8-1.6, 32, -0.6], [s*2.8+1.6, 33.4, 0.6], p_solid, GRAY, name='e0'), m.cube([s*2.8-1, 33.4, -0.6], [s*2.8+1, 34.8, 0.6], p_solid, GRAY, name='e1'), m.cube([s*2.8-0.45, 34.8, -0.6], [s*2.8+0.45, 35.8, 0.6], p_solid, GRAY, name='e2')]
        gs.append(m.group('ear_'+('R' if s > 0 else 'L'), [s*2.8, 32, 0], cubes=cs, rot=[0, 0, -s*8]))
    m.groups += gs; m.anim('twitch', 4, 'time', {'ear_L': {'rot': [[0, 0, 8, 0], [3.7, 0, 8, 0], [3.85, 0, 18, 0], [4, 0, 8, 0]]}}); return m
def antenna():
    m = Model('antenna', 'head', 'Antena', 'head', 32, 16, 1, 6, True, 'rare', 'Antena con luz pulsante', c1='#4CF0A0')
    st = m.cube([1.4, 32, -0.4], [2.2, 37, 0.4], p_solid, GRAY, name='stick'); bulb = m.cube([1, 37, -0.8], [2.6, 38.6, 0.8], p_glow, GRAY, ex={'frames': 1}, name='bulb')
    m.groups.append(m.group('antenna', [1.8, 32, 0], cubes=[st, bulb]))
    m.anim('sway', 2.4, 'time', {'antenna': {'rot': [[0, 0, 0, 3], [1.2, 0, 0, -3], [2.4, 0, 0, 3]]}}); return m
def wizard():
    m = Model('wizard', 'head', 'Sombrero de Mago', 'head', 64, 64, 1, 6, True, 'epic', 'Sombrero cónico con estrellas', c1='#6D28D9')
    def star(im, r, face, fr, pal, ex):
        p_solid(im, r, face, fr, pal, ex); x0, y0, w, h = r
        for j in range(h):
            for i in range(w):
                if hsh(x0+i, y0+j, 4) < .1: put(im, x0+i, y0+j, H('ffffff'))
    cs = [m.cube([-6, 32, -6], [6, 33, 6], star, GRAY, name='brim'), m.cube([-4.2, 33, -4.2], [4.2, 36, 4.2], star, GRAY, name='c1'), m.cube([-3, 36, -3], [3, 39, 3], star, GRAY, name='c2'),
          m.cube([-2, 39, -2], [2, 42, 2], star, GRAY, rot=[0, 0, 6], origin=[0, 39, 0], name='c3'), m.cube([-1, 42, -1], [1, 44.6, 1], star, GRAY, rot=[0, 0, 14], origin=[0, 42, 0], name='c4')]
    m.groups.append(m.group('hat', [0, 32, 0], cubes=cs)); return m

# ------------------------------------------------ ALAS (attach: body): se abren y se cierran
def wings(id, name, pal, rarity, desc, variant):
    m = Model(id, 'wings', name, 'body', 128, 64, 4, 6, False, rarity, desc)
    P = [12, 15, 17, 17, 16, 14, 11]      # plumas largas (de arriba a abajo)
    C = [7, 9, 10, 10, 9, 7]              # cobertoras cortas encima
    tracks_open, tracks_flap = {}, {}
    for s in (1, -1):
        side = 'R' if s > 0 else 'L'; kids = []
        def feather(prefix, i, length, z1, z2, a_rest, a_open, hgt):
            x1, x2 = (2, 2+length) if s > 0 else (-2-length, -2)
            cu = m.cube([x1, 21-hgt/2, z1], [x2, 21+hgt/2, z2], p_feather, pal, origin=[2*s, 21, 2.95], dens=2, ex={'variant': variant, 'flip': s < 0}, name=f'{prefix}{i}')
            g = m.group(f'{prefix}{side}{i}', [2*s, 21, 2.95], cubes=[cu], rot=[0, 0, s*a_open])        # reposo = pose abierta
            tracks_open[g['name']] = {'rot': [[0, 0, 0, s*(a_rest-a_open)], [1, 0, 0, 0]]}               # 'open': de plegada (t=0) a abierta (t=1)
            kids.append(g)
        for i, L in enumerate(P): feather('f', i, L, 2.6, 3.3, (i-3)*5, (i-3)*11, 2.6)
        for i, L in enumerate(C): feather('c', i, L, 3.3, 3.8, (i-2.5)*5, (i-2.5)*11, 2.4)
        m.groups.append(m.group('wing'+side, [2*s, 21, 2.95], children=kids, rot=[0, -s*14, 0]))
        tracks_open['wing'+side] = {'rot': [[0, 0, -s*66, 0], [1, 0, 0, 0]]}
        tracks_flap['wing'+side] = {'rot': [[0, 0, 0, 0], [0.3, 0, -s*5, s*3], [0.6, 0, 0, 0], [0.9, 0, s*5, -s*3], [1.2, 0, 0, 0]]}
    m.anim('open', 1.0, 'open', tracks_open, loop=False); m.anim('flap', 1.2, 'time', tracks_flap)
    return m

# ------------------------------------------------ ESPALDA: mochilas y reactor
def jetpack():
    m = Model('jetpack', 'back', 'Mochila Propulsora', 'body', 64, 64, 1, 6, False, 'rare', 'Mochila con dos propulsores')
    body = m.cube([-3.5, 13, 2.2], [3.5, 24, 5.4], p_solid, dict(PURPLE, base=H('3a3358'), light=H('6a60a0'), dark=H('1c1830')), dens=2, name='body')
    noz = [m.cube([s*1.8-1.2, 10, 2.8], [s*1.8+1.2, 13, 4.8], p_glow, dict(PURPLE, base=H('2a2540')), ex={'frames': 1}, name='nozzle') for s in (-1, 1)]
    strip = m.cube([-2.5, 21, 5.4], [2.5, 22.6, 5.6], p_glow, PURPLE, ex={'frames': 1}, name='light')
    m.groups.append(m.group('pack', [0, 18, 3.8], cubes=[body, strip]+noz)); return m
def future_pack():
    m = Model('future', 'back', 'Mochila Futurista', 'body', 64, 64, 1, 6, False, 'epic', 'Panel con luces de neón')
    def neon(im, r, face, fr, pal, ex):
        p_solid(im, r, face, fr, dict(pal, base=H('120c20')), ex); x0, y0, w, h = r
        for i in range(w): put(im, x0+i, y0+h//2, pal['glow'])
        for j in range(h): put(im, x0+w//2, y0+j, pal['glow2'])
    body = m.cube([-3.6, 12, 2.2], [3.6, 24, 5.6], neon, PURPLE, dens=2, name='body')
    side = [m.cube([s*3.6, 14, 2.6], [s*3.6+(0.9 if s > 0 else -0.9), 22, 5.2], neon, PURPLE, name='side') for s in (-1, 1)]
    for c in side:
        c['from'][0], c['to'][0] = min(c['from'][0], c['to'][0]), max(c['from'][0], c['to'][0])
    m.groups.append(m.group('pack', [0, 18, 3.9], cubes=[body]+side)); return m
def reactor():
    m = Model('reactor', 'back', 'Reactor de Energía', 'body', 64, 32, 4, 6, True, 'legendary', 'Núcleo de energía que late', c1='#8B5CF6')
    core = m.cube([-1.8, 18, 2.4], [1.8, 21.6, 6], p_glow, PURPLE, ex={'frames': 4}, name='core')
    r0 = [m.cube([-3.4, 19, 3.2], [-2.6, 20.6, 5.2], p_solid, GRAY, name='r0'), m.cube([2.6, 19, 3.2], [3.4, 20.6, 5.2], p_solid, GRAY, name='r1'),
          m.cube([-1.8, 22.0, 3.2], [1.8, 22.8, 5.2], p_solid, GRAY, name='r2'), m.cube([-1.8, 17.2, 3.2], [1.8, 18, 5.2], p_solid, GRAY, name='r3')]
    rg = m.group('ring', [0, 19.8, 4.2], cubes=r0)
    m.groups.append(m.group('reactor', [0, 19.8, 4.2], cubes=[core], children=[rg]))
    m.anim('spin', 3, 'time', {'ring': {'rot': [[0, 0, 0, 0], [3, 0, 0, 360]]}}); return m

# ------------------------------------------------ MASCOTAS (attach: pet): flotan junto al jugador
GHOSTPET_FACE = ["#########", "#########", "##ee#ee##", "##ee#ee##", "#########", "#bb###bb#", "####m####"]
def pet_ghost():
    m = Model('ghost', 'pet', 'Mascota Fantasma', 'pet', 64, 32, 4, 5, False, 'legendary', 'Un fantasmita que te sigue')
    def art(fr):
        a = list(GHOSTPET_FACE)
        if fr == 3: a[2] = a[3] = "#########"; a[3] = "##ss#ss##"
        return a
    pf = art_painter(art, {'#': H('ece4ff'), 'e': H('0c0818'), 's': H('0c0818'), 'b': H('ffb0d8'), 'm': H('9b6bff')}, p_solid)
    pal = dict(PURPLE, base=H('ece4ff'), light=H('ffffff'), mid=H('cbbbf5'), dark=H('a894e8'))
    body = m.cube([-3.5, 1.5, -2.5], [3.5, 8.5, 2.5], pf, pal, dens=2, ex={'face': 'north'}, name='body'); top = m.cube([-2.5, 8.5, -2], [2.5, 9.7, 2], p_solid, pal, name='top')
    hem = [m.cube([-3.5+i*2.4, 0, -2.5], [-3.5+i*2.4+2.2, 1.5, 2.5], p_solid, pal, name=f'hem{i}') for i in range(3)]
    arms = [m.cube([s*3.5, 4, -1], [s*3.5+(1.6 if s > 0 else -1.6), 6, 1], p_solid, pal, name='arm') for s in (-1, 1)]
    for c in arms: c['from'][0], c['to'][0] = min(c['from'][0], c['to'][0]), max(c['from'][0], c['to'][0])
    m.groups.append(m.group('pet', [0, 0, 0], cubes=[body, top]+hem+arms))
    m.anim('float', 2.2, 'time', {'pet': {'pos': [[0, 0, 0, 0], [1.1, 0, 1.2, 0], [2.2, 0, 0, 0]], 'rot': [[0, 0, 0, 0], [1.1, 0, 0, 4], [2.2, 0, 0, 0]]}}); return m
def pet_flame():
    m = Model('flame', 'pet', 'Espíritu de Fuego', 'pet', 32, 32, 4, 8, False, 'epic', 'Llama viva flotante')
    def fl(im, r, face, fr, pal, ex):
        x0, y0, w, h = r
        for j in range(h):
            for i in range(w):
                t = j/max(1, h-1); n = hsh(i, j, fr, ex.get('s', 0))
                put(im, x0+i, y0+j, H('ffe27a') if t > .6 and n > .3 else H('ff8a1f') if t > .3 else H('d42a0e'))
    cs = [m.cube([-3, 0, -3], [3, 3, 3], fl, BLACK, dens=2, ex={'s': 1}, name='f0'), m.cube([-2.4, 3, -2.4], [2.4, 6, 2.4], fl, BLACK, dens=2, ex={'s': 2}, name='f1'), m.cube([-1.6, 6, -1.6], [1.6, 9, 1.6], fl, BLACK, dens=2, ex={'s': 3}, name='f2'), m.cube([-0.8, 9, -0.8], [0.8, 11, 0.8], fl, BLACK, dens=2, ex={'s': 4}, name='f3')]
    eyes = [m.cube([s*1.1-0.5, 3.6, -2.5], [s*1.1+0.5, 4.8, -2.3], p_solid, dict(BLACK, base=H('1a0a00'), light=H('1a0a00'), dark=H('1a0a00')), name='eye') for s in (-1, 1)]
    m.groups.append(m.group('pet', [0, 0, 0], cubes=cs+eyes))
    m.anim('float', 1.6, 'time', {'pet': {'pos': [[0, 0, 0, 0], [0.8, 0, 1.4, 0], [1.6, 0, 0, 0]]}}); return m
def pet_star():
    m = Model('star', 'pet', 'Orbe Estelar', 'pet', 32, 32, 4, 6, False, 'epic', 'Estrella que gira a tu lado')
    core = m.cube([-2.2, 2.8, -2.2], [2.2, 7.2, 2.2], p_glow, dict(PURPLE, base=H('2f64e0'), glow=H('bde0ff')), ex={'frames': 4}, name='core')
    sp = [m.cube([-0.7, 7.2, -0.7], [0.7, 10.2, 0.7], p_glow, dict(PURPLE, base=H('2f64e0'), glow=H('ffffff')), ex={'frames': 4}, name='sp'), m.cube([-0.7, -0.2, -0.7], [0.7, 2.8, 0.7], p_glow, PURPLE, ex={'frames': 4}, name='sp'),
          m.cube([2.2, 4, -0.7], [5.2, 6, 0.7], p_glow, PURPLE, ex={'frames': 4}, name='sp'), m.cube([-5.2, 4, -0.7], [-2.2, 6, 0.7], p_glow, PURPLE, ex={'frames': 4}, name='sp')]
    g = m.group('spikes', [0, 5, 0], cubes=sp); m.groups.append(m.group('pet', [0, 0, 0], cubes=[core], children=[g]))
    m.anim('spin', 4, 'time', {'spikes': {'rot': [[0, 0, 0, 0], [4, 0, 360, 0]]}, 'pet': {'pos': [[0, 0, 0, 0], [2, 0, 1.4, 0], [4, 0, 0, 0]]}}); return m

# ------------------------------------------------ AURAS Y PARTÍCULAS: emisores de cubos pixel
def emitter(cat, id, name, rarity, desc, mode, colors, count, size, radius, height, speed, spin=90):
    m = Model(id, cat, name, 'body', 16, 4, 1, 6, False, rarity, desc)
    m.W = max(8, len(colors)); m.H = 1
    m.emitter = {'mode': mode, 'count': count, 'size': size, 'radius': radius, 'height': height, 'speed': speed, 'spin': spin, 'colors': ['#%02X%02X%02X' % H(c) for c in colors]}
    pal_img = lambda: None
    def paint(im, r, face, fr, pal, ex):
        for i, c in enumerate(colors): put(im, i, 0, H(c))
    cu = {'n': 'particle', 'from': [-size/2, 0, -size/2], 'to': [size/2, size, size/2], 'o': [0, size/2, 0], 'r': [0, 0, 0], 'uv': {f: [0, 0, 1, 1] for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    m.jobs.append(((0, 0, len(colors), 1), 'all', paint, PURPLE, {}))
    m.groups.append(m.group('particle', [0, 0, 0], cubes=[cu])); return m

# ------------------------------------------------ exportación (.gcm.json, .bbmodel, PNG)
def uid(): return str(uuid.uuid4())
def norm_anims(m):
    """Unifica al estilo Blockbench: las animaciones SE SUMAN a la rotación de reposo del grupo.
    Si una pista de rotación empieza justo en la rotación de reposo (valores absolutos), se le resta el reposo."""
    rest = {}
    def walk(gs):
        for g in gs: rest[g['name']] = g['rot']; walk(g['children'])
    walk(m.groups)
    for a in m.anims:
        for name, ch in a['tracks'].items():
            r = rest.get(name, [0, 0, 0])
            if any(r) and ch.get('rot') and list(ch['rot'][0][1:]) == list(r):
                ch['rot'] = [[k[0]] + [k[i+1]-r[i] for i in range(3)] for k in ch['rot']]
def finish(m):
    norm_anims(m)
    key = f'{m.cat}_{m.id}'; tex = f'm_{key}'; sheet = m.paint_sheet() if m.jobs else Image.new('RGBA', (m.W, m.H*m.frames))
    for d in (RT+'/textures/cosmetics', LA+'/textures'): sheet.save(f'{d}/{tex}.png')
    sheet.crop((0, 0, m.W, m.H)).save(f'{SRC}/textures/{key}.png')
    gcm = {'format': 'ghost-cosmetic-model', 'version': 1, 'id': key, 'cat': m.cat, 'attach': m.attach, 'texture': {'file': tex, 'w': m.W, 'h': m.H, 'frames': m.frames, 'fps': m.fps}, 'groups': m.groups, 'animations': m.anims}
    if m.emitter: gcm['emitter'] = m.emitter
    js = json.dumps(gcm, separators=(',', ':'))
    open(f'{RT}/models/{key}.json', 'w').write(js); open(f'{LA}/models_{key}.json', 'w').write(js); open(f'{SRC}/models/{key}.gcm.json', 'w').write(json.dumps(gcm, indent=1))
    # --- Blockbench (.bbmodel, formato libre) ---
    elems, ids = [], {}
    def conv(g):
        gid = uid(); ids[g['name']] = gid; kids = []
        for c in g['cubes']:
            cid = uid(); elems.append({'name': c['n'], 'box_uv': False, 'rescale': False, 'locked': False, 'light_emission': 0, 'render_order': 'default', 'allow_mirror_modeling': True,
                'from': c['from'], 'to': c['to'], 'autouv': 0, 'color': 0, 'origin': c['o'], 'rotation': c['r'],
                'faces': {f: {'uv': c['uv'][f], 'texture': 0} for f in ('north', 'east', 'south', 'west', 'up', 'down')}, 'type': 'cube', 'uuid': cid}); kids.append(cid)
        for ch in g['children']: kids.append(conv(ch))
        return {'name': g['name'], 'origin': g['pivot'], 'rotation': g['rot'], 'color': 0, 'uuid': gid, 'export': True, 'isOpen': True, 'locked': False, 'visibility': True, 'autouv': 0, 'children': kids}
    outliner = [conv(g) for g in m.groups]
    anims = []
    for a in m.anims:
        an = {}
        for gname, ch in a['tracks'].items():
            kfs = []
            for chn, key_ in (('rot', 'rotation'), ('pos', 'position')):
                for t, x, y, z in ch.get(chn, []): kfs.append({'channel': key_, 'data_points': [{'x': x, 'y': y, 'z': z}], 'uuid': uid(), 'time': t, 'color': -1, 'interpolation': 'linear'})
            an[ids[gname]] = {'name': gname, 'type': 'bone', 'keyframes': kfs}
        anims.append({'uuid': uid(), 'name': a['name'], 'loop': 'loop' if a['loop'] else 'once', 'override': False, 'length': a['len'], 'snapping': 20, 'selected': False, 'anim_time_update': '', 'blend_weight': '', 'start_delay': '', 'loop_delay': '', 'animators': an})
    buf = io.BytesIO(); sheet.crop((0, 0, m.W, m.H)).save(buf, 'PNG')
    bb = {'meta': {'format_version': '4.10', 'model_format': 'free', 'box_uv': False}, 'name': m.name, 'model_identifier': key, 'visible_box': [1, 1, 0], 'variable_placeholders': '', 'variable_placeholder_buttons': [],
          'resolution': {'width': m.W, 'height': m.H}, 'elements': elems, 'outliner': outliner,
          'textures': [{'path': '', 'name': tex + '.png', 'folder': '', 'namespace': '', 'id': '0', 'particle': False, 'render_mode': 'default', 'render_sides': 'auto', 'frame_time': 1, 'frame_order_type': 'loop', 'frame_order': '', 'frame_interpolate': False, 'visible': True, 'internal': True, 'saved': True, 'uuid': uid(), 'relative_path': '', 'source': 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()}],
          'animations': anims, 'ghost': {'attach': m.attach, 'frames': m.frames, 'fps': m.fps, 'emitter': m.emitter, 'note': 'Hoja de fotogramas completa en textures/ (runtime). Aquí se incluye el fotograma 0.'}}
    open(f'{SRC}/blockbench/{key}.bbmodel', 'w').write(json.dumps(bb))
    return {'id': m.id, 'name': m.name, 'cat': m.cat, 'model': key, 'tex': tex, 'rarity': m.rarity, 'desc': m.desc, 'cols': 1, 'rows': 1, 'fps': m.fps, 'tint': m.tint, 'c1': m.c1, 'c2': m.c2, 'thumb': f'thumbs/{key}.png', 'attach': m.attach}

def build_all():
    items = []
    for id, name, kind, rar, desc in [('ghost', 'Capa Fantasma', 'ghost', 'legendary', 'El fantasma morado de Ghost Client'), ('lightning', 'Tormenta', 'lightning', 'epic', 'Rayos que recorren toda la capa'), ('fire', 'Brasa Viva', 'fire', 'epic', 'Llamas que suben por la tela'),
        ('ice', 'Escarcha', 'ice', 'rare', 'Cristales de hielo brillantes'), ('violet', 'Energía Violeta', 'violet', 'epic', 'Cintas de plasma morado'), ('cosmic', 'Cósmica', 'cosmic', 'legendary', 'Nebulosa con estrellas y un planeta anillado'),
        ('galaxy', 'Galaxia', 'galaxy', 'legendary', 'Una galaxia espiral que gira'), ('dragon', 'Dragón', 'dragon', 'legendary', 'Escamas y un ojo de dragón'), ('dark', 'Oscura', 'dark', 'rare', 'Humo oscuro y una runa tenue'),
        ('particles', 'Polvo de Partículas', 'particles', 'rare', 'Partículas que ascienden'), ('holo', 'Holográfica', 'holo', 'epic', 'Rejilla y líneas de escaneo'), ('symbols', 'Runas Animadas', 'symbols', 'epic', 'Símbolos que se encienden en secuencia')]:
        items.append(finish(cape(id, name, kind, rar, desc)))
    for f in (mask_ghost, mask_visor, mask_energy, mask_demon, mask_holo, mask_goggles): items.append(finish(f()))
    items += [finish(crown('gold', 'Corona Dorada', 'rare', 'Corona clásica de oro', '#FFD54A')), finish(crown('purple', 'Corona Morada', 'epic', 'Corona real morada', '#8B5CF6')),
              finish(crown('electric', 'Corona Eléctrica', 'epic', 'Chispas recorren las puntas', '#4CC9F0', 'spark')), finish(crown('floating', 'Corona Flotante', 'legendary', 'Gira y flota sobre la cabeza', '#F5D0FF', 'float'))]
    for f in (halo, energy_ring, horns, ears, antenna, wizard): items.append(finish(f()))
    for id, name, pal, rar, desc, var in [('angel', 'Alas de Ángel', dict(PURPLE, base=H('d8e4ff'), light=H('ffffff'), mid=H('b8c8f0'), dark=H('7f90c8'), glow=H('ffffff'), glow2=H('a8d8ff')), 'epic', 'Plumas blancas', 'angel'),
        ('dark', 'Alas Oscuras', dict(BLACK, base=H('1c1230'), light=H('4a2a8a'), mid=H('2a1a50'), dark=H('0a0614'), glow=H('b78cff'), glow2=H('4cc9f0')), 'epic', 'Plumas negras con filo morado', 'dark'),
        ('fire', 'Alas de Fuego', dict(PURPLE, base=H('b3220c'), light=H('ffb02e'), mid=H('d94a14'), dark=H('5a0e06'), glow=H('ffe27a'), glow2=H('ff8a1f')), 'legendary', 'Llamas que ondulan', 'fire'),
        ('electric', 'Alas Eléctricas', dict(PURPLE, base=H('1a2a6a'), light=H('6be0ff'), mid=H('2f4fb0'), dark=H('0a1240'), glow=H('e8fbff'), glow2=H('4cc9f0')), 'legendary', 'Arcos eléctricos', 'electric'),
        ('purple', 'Alas Moradas', dict(PURPLE, base=H('4a1fb0'), light=H('c4a2ff'), mid=H('6a3fe0'), dark=H('1e0a50'), glow=H('f0e6ff'), glow2=H('4cc9f0')), 'epic', 'Cristal violeta', 'purple'),
        ('holo', 'Alas Holográficas', dict(PURPLE, base=H('1aa0c0'), light=H('c8ffff'), mid=H('3fd0e8'), dark=H('0a5a70'), glow=H('ffffff'), glow2=H('ff80e8')), 'epic', 'Rejilla translúcida', 'holo'),
        ('ghost', 'Alas Fantasma', dict(PURPLE, base=H('e8e0ff'), light=H('ffffff'), mid=H('c8b8f8'), dark=H('9a86e0'), glow=H('ffffff'), glow2=H('b78cff')), 'legendary', 'Alas etéreas de Ghost Client', 'angel')]:
        items.append(finish(wings(id, name, pal, rar, desc, var)))
    for f in (jetpack, future_pack, reactor, pet_ghost, pet_flame, pet_star): items.append(finish(f()))
    for cat, id, name, rar, desc, mode, cols, cnt, sz, rad, hgt, sp in [
        ('aura', 'electric', 'Aura Eléctrica', 'epic', 'Rayos alrededor del jugador', 'orbit', ['4cc9f0', 'e8fbff', '8f5bff'], 12, 0.9, 0.6, 1.9, 1.0),
        ('aura', 'fire', 'Aura de Fuego', 'epic', 'Llamas que giran', 'orbit', ['ff8a1f', 'ffe27a', 'd42a0e'], 14, 1.0, 0.55, 1.9, 1.2),
        ('aura', 'ice', 'Aura de Hielo', 'rare', 'Copos que orbitan', 'orbit', ['bde8ff', 'ffffff', '5aa8ff'], 12, 0.9, 0.6, 1.9, 0.8),
        ('aura', 'purple', 'Aura Morada', 'rare', 'Orbes de energía morada', 'orbit', ['8b5cf6', 'c4a2ff', '4b21a8'], 12, 1.0, 0.6, 1.9, 1.0),
        ('aura', 'ghost', 'Aura Fantasma', 'legendary', 'Pequeños espíritus que orbitan', 'orbit', ['f1ecff', 'c4a2ff', '8b5cf6'], 10, 1.1, 0.6, 1.9, 0.9),
        ('particles', 'sparks', 'Chispas Flotantes', 'rare', 'Chispas que flotan a tu alrededor', 'ambient', ['ffe29a', 'ffffff', '8b5cf6'], 16, 0.7, 0.9, 2.0, 1.0),
        ('particles', 'trail', 'Estela al Caminar', 'common', 'Humo suave al caminar', 'walk', ['c4b5fd', '8b5cf6', 'e9ddff'], 40, 1.2, 0.2, 0.8, 1.0),
        ('particles', 'burst', 'Impulso', 'epic', 'Chispas al saltar y al aterrizar', 'jump', ['8b5cf6', 'c4a2ff', 'ffffff'], 18, 0.9, 0.2, 1.0, 1.0)]:
        items.append(finish(emitter(cat, id, name, rar, desc, mode, cols, cnt, sz, rad, hgt, sp)))
    json.dump(items, open(RT+'/catalog.json', 'w'), ensure_ascii=False, indent=1)
    models = {it['model']: json.load(open(f"{LA}/models_{it['model']}.json")) for it in items}
    open(LA+'/catalog.js', 'w').write('window.GHOST_CATALOG=' + json.dumps(items, ensure_ascii=False) + ';window.GHOST_MODELS=' + json.dumps(models, separators=(',', ':')) + ';')
    for it in items: os.remove(f"{LA}/models_{it['model']}.json")
    return items
if __name__ == '__main__':
    its = build_all(); print(len(its), 'cosméticos 3D:', {c: sum(1 for i in its if i['cat'] == c) for c in dict.fromkeys(i['cat'] for i in its)})
