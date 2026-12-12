// Armario de cosméticos Ghost (usa globals de index.html: $, inv, esc, safe, toast, cur, S, ls, players, cosm)
(() => {
const CATS = [['cape', 'Capes'], ['mask', 'Masks'], ['head', 'Head'], ['wings', 'Wings'], ['back', 'Back'], ['aura', 'Auras'], ['particles', 'Particles'], ['pet', 'Pets']];
const RARC = { common: '#9ca3af', rare: '#60a5fa', epic: '#c084fc', legendary: '#fbbf24' };
const DEF = { speed: 1, size: 1, opacity: 1, glow: 1, anim: true };
let ITEMS = [...(window.GHOST_CATALOG || [])], tab = 'cape', serverUrl = '';
let eq = ls('gc_equip', { cape: { id: 'ghost', c1: '#FFFFFF', c2: '#8B5CF6', ...DEF } });
let outfits = ls('gc_outfits', []), opts = ls('gc_copts', { showMine: true, showOthers: true, sync: true });
cosm.cape = 'none'; // el preview propio de este archivo reemplaza al del index

const imgs = {}, tmp = document.createElement('canvas'), tctx = tmp.getContext('2d');
const find = (cat, id) => ITEMS.find(i => i.cat === cat && i.id === id);
const thumbs = {};
const getThumb = (it) => { const k = it.cat + ':' + it.id; if (!thumbs[k]) { const im = new Image(); im.src = 'cosmetics/' + it.thumb; thumbs[k] = im; } return thumbs[k]; };
const getImg = (it) => { const k = it.cat + ':' + it.id; if (!imgs[k]) { const im = new Image(); im.src = it.dataUrl || ('cosmetics/textures/' + it.tex + '.png'); imgs[k] = im; } return imgs[k]; };

// ---------- dibujo de un fotograma (con tinte) ----------
function draw(ctx, it, slot, t, dx, dy, dw, dh) {
  const im = getImg(it); if (!im.complete || !im.naturalWidth) return;
  const n = it.cols * it.rows, f = (slot.anim !== false && n > 1) ? Math.floor(t * it.fps * (slot.speed || 1)) % n : 0;
  const fw = im.naturalWidth / it.cols, fh = im.naturalHeight / it.rows, sx = (f % it.cols) * fw, sy = Math.floor(f / it.cols) * fh;
  ctx.save(); ctx.globalAlpha = slot.opacity ?? 1; ctx.filter = `brightness(${slot.glow ?? 1})`;
  if (it.tint) {
    tmp.width = Math.max(1, Math.round(dw)); tmp.height = Math.max(1, Math.round(dh));
    tctx.globalCompositeOperation = 'source-over'; tctx.clearRect(0, 0, tmp.width, tmp.height);
    tctx.drawImage(im, sx, sy, fw, fh, 0, 0, tmp.width, tmp.height);
    tctx.globalCompositeOperation = 'multiply'; tctx.fillStyle = slot.c1; tctx.fillRect(0, 0, tmp.width, tmp.height);
    tctx.globalCompositeOperation = 'destination-in'; tctx.drawImage(im, sx, sy, fw, fh, 0, 0, tmp.width, tmp.height);
    ctx.drawImage(tmp, dx, dy);
  } else ctx.drawImage(im, sx, sy, fw, fh, dx, dy, dw, dh);
  ctx.restore();
}

// ---------- guardar + enviar al juego ----------
const external = () => Object.entries(eq).map(([c, s]) => find(c, s.id)).filter(i => i && i.external).map(i => i.id);
window.cosmSync = () => S.active ? inv('cosmetics:set', { profileId: S.active, equipment: eq, options: opts, external: external() }).catch(() => {}) : Promise.resolve();
let pushT; const save = () => { localStorage.setItem('gc_equip', JSON.stringify(eq)); localStorage.setItem('gc_copts', JSON.stringify(opts)); clearTimeout(pushT); pushT = setTimeout(window.cosmSync, 250); };

// ---------- personaje 3D: cosméticos equipados ----------
const U = 16; // 1 bloque = 16 unidades del modelo
function face(g, S, wu, hu, tf, it, slot, extra) {
  const cv = document.createElement('canvas'); cv.width = 96; cv.height = Math.max(8, Math.round(96 * hu / wu)); cv.className = 'cxf';
  cv.style.cssText = `position:absolute;left:0;top:0;width:${wu * S}px;height:${hu * S}px;margin:${-hu * S / 2}px 0 0 ${-wu * S / 2}px;transform:${tf};${extra || ''}`;
  g.appendChild(cv); return { cv, ctx: cv.getContext('2d'), it, slot, tf, upd: null };
}
function mount() {
  for (const pl of players) {
    pl.rot.querySelectorAll('.cxg').forEach(e => e.remove()); pl.host.querySelectorAll('.cxov').forEach(e => e.remove());
    pl.cx = []; pl.fx = [];
    const S = pl.host.id === 'pl-home' ? 9 : 11;
    const ov = document.createElement('canvas'); ov.className = 'cxov'; ov.width = 340; ov.height = pl.host.id === 'pl-home' ? 440 : 480;
    ov.style.cssText = 'position:absolute;inset:0;width:100%;height:100%;pointer-events:none'; pl.host.style.position = 'relative'; pl.host.appendChild(ov); pl.ov = ov;
    const g = document.createElement('div'); g.className = 'cxg'; g.style.cssText = 'position:absolute;left:0;top:0;transform-style:preserve-3d'; pl.rot.appendChild(g);
    const add = (f) => { pl.cx.push(f); return f; };
    for (const [cat, slot] of Object.entries(eq)) {
      const it = find(cat, slot.id); if (!it) continue; const sz = slot.size || 1, spd = slot.speed || 1;
      if (cat === 'cape') { const f = add(face(g, S, 10.6 * sz, 16 * sz, '', it, slot)); f.upd = t => { f.cv.style.transform = `translate3d(0,${(-8 + 8 * sz) * S}px,${-2.7 * S}px) rotateY(180deg) rotateX(${6 + 4 * Math.sin(t * 1.6 * spd)}deg)`; }; }
      else if (cat === 'mask') add(face(g, S, 8.2 * sz, 8.2 * sz, `translate3d(0,${-12 * S}px,${4.5 * S}px)`, it, slot));
      else if (cat === 'head') {
        const sh = it.shape || 'spikes', top = -16;
        if (sh === 'spikes') { const h = 4.5 * sz, lift = it.fx === 'float' ? 3 : 0; for (let i = 0; i < 8; i++) { const f = add(face(g, S, 2.8 * sz, h, '', it, slot)); f.upd = t => { const a = (it.fx === 'float' || it.fx === 'spin' ? t * 52 * spd : 0) + i * 45; f.cv.style.transform = `translate3d(0,${(top - h / 2 - lift - (lift ? Math.sin(t * 2.2) : 0))*S}px,0) rotateY(${a}deg) translateZ(${4.5 * sz * S}px)`; }; } }
        else if (sh === 'halo') { const f = add(face(g, S, 11.5 * sz, 11.5 * sz, '', it, slot)); f.upd = t => { f.cv.style.transform = `translate3d(0,${(top - 3.5 + Math.sin(t * 2) * .5) * S}px,0) rotateX(90deg)`; }; }
        else if (sh === 'ring') { const a = add(face(g, S, 14 * sz, 14 * sz, '', it, slot)), b = add(face(g, S, 13 * sz, 13 * sz, '', it, slot));
          a.upd = t => { a.cv.style.transform = `translate3d(0,${(top + 2) * S}px,0) rotateX(90deg) rotateZ(${t * 70 * spd}deg)`; }; b.upd = t => { b.cv.style.transform = `translate3d(0,${(top + 2) * S}px,0) rotateY(${-t * 40 * spd}deg)`; }; }
        else if (sh === 'horns' || sh === 'ears') { const horn = sh === 'horns', h = (horn ? 6.4 : 4.2) * sz, w = (horn ? 3 : 4) * sz;
          for (const side of [-1, 1]) add(face(g, S, w, h, `translate3d(${side * (horn ? 3 : 2.5) * S}px,${(top - h / 2 + 1) * S}px,0) rotateZ(${side * (horn ? 14 : 8)}deg)`, it, slot, side < 0 ? '' : 'scale(-1,1)')); }
        else if (sh === 'antenna') { for (const r of [0, 90]) { const f = add(face(g, S, 1.8, 8 * sz, '', it, slot)); f.upd = t => { f.cv.style.transform = `translate3d(${1.6 * S}px,${(top - 4 * sz) * S}px,0) rotateY(${r}deg) rotateZ(${Math.sin(t * 2) * 4}deg)`; }; } }
        else if (sh === 'cone') { for (let i = 0; i < 4; i++) add(face(g, S, 10.5 * sz, 10.5 * sz, `translate3d(0,${(top - 4.7 * sz) * S}px,0) rotateY(${i * 45}deg)`, it, slot, 'clip-path:polygon(50% 0,100% 100%,0 100%)')); }
      }
      else if (cat === 'wings') { const W = 15 * sz, Hh = 14.4 * sz;
        for (const side of [-1, 1]) { const gg = document.createElement('div'); gg.style.cssText = 'position:absolute;left:0;top:0;transform-style:preserve-3d'; g.appendChild(gg);
          const f = add(face(gg, S, W, Hh, `translate3d(${side * W / 2 * S}px,0,0)`, it, slot, side < 0 ? 'scale(-1,1)' : ''));
          f.upd = t => { const flap = .5 + .5 * Math.sin(t * 2.6 * spd), a = 12 + 52 * (1 - (.3 + .5 * flap)); gg.style.transform = `translate3d(0,${-9.5 * S}px,${-2.6 * S}px) rotateY(${side * a}deg)`; }; } }
      else if (cat === 'back') {
        if (it.shape === 'core') { const f = add(face(g, S, 6 * sz, 6 * sz, '', it, slot)); f.upd = t => { const p = .9 + .1 * Math.sin(t * 3 * spd); f.cv.style.transform = `translate3d(0,${-9 * S}px,${-3.2 * S}px) rotateY(180deg) scale(${p})`; }; }
        else { const w = 5.4 * sz, h = 8.3 * sz, d = 2.9 * sz, z = -(2 + d / 2) * S, y = -8 * S;
          add(face(g, S, w, h, `translate3d(0,${y}px,${z - d / 2 * S}px) rotateY(180deg)`, it, slot)); add(face(g, S, w, h, `translate3d(0,${y}px,${z + d / 2 * S}px)`, it, slot));
          add(face(g, S, d, h, `translate3d(${w / 2 * S}px,${y}px,${z}px) rotateY(90deg)`, it, slot)); add(face(g, S, d, h, `translate3d(${-w / 2 * S}px,${y}px,${z}px) rotateY(-90deg)`, it, slot)); }
      }
      else pl.fx.push({ cat, it, slot });   // auras, partículas y mascota se dibujan en el lienzo superpuesto
    }
  }
}

// ---------- animación ----------
function proj(pl, x, y, z, S) { const a = pl.ang * Math.PI / 180, c = Math.cos(a), s = Math.sin(a), X = x * c + z * s, Z = -x * s + z * c, k = 1 / (1 + Z * 0.004); return [pl.ov.width / 2 + X * S * k * (pl.ov.width / pl.host.clientWidth), pl.ov.height / 2 + y * S * k * (pl.ov.height / pl.host.clientHeight), k, Z]; }
function loop(ms) {
  const t = ms / 1000;
  for (const pl of players) {
    if (!pl.host.offsetParent || !pl.cx) continue;
    for (const f of pl.cx) { if (f.upd) f.upd(t); f.ctx.clearRect(0, 0, f.cv.width, f.cv.height); draw(f.ctx, f.it, f.slot, t, 0, 0, f.cv.width, f.cv.height); }
    const o = pl.ov.getContext('2d'); o.clearRect(0, 0, pl.ov.width, pl.ov.height); const S = pl.host.id === 'pl-home' ? 9 : 11, spd = 1;
    for (const { cat, it, slot } of pl.fx) {
      const sp = slot.speed || 1, sz = slot.size || 1, base = Math.round(30 * sz * S / 9);
      if (cat === 'aura') for (let i = 0; i < 10; i++) { const a = t * 1.4 * sp + i * Math.PI / 5, y = 14 - ((i * .19 + t * .3 * sp) % 1) * 30, [x, yy, k] = proj(pl, Math.cos(a) * 9 * sz, y, Math.sin(a) * 9 * sz, S);
        const c = { ...slot, c1: i % 2 ? slot.c2 : slot.c1, opacity: (slot.opacity ?? 1) * Math.sin(((14 - y) / 30) * Math.PI) }; const s = base * .55 * k;
        o.save(); o.translate(x, yy); o.rotate(t + i); const cv = document.createElement('canvas'); cv.width = cv.height = 48; draw(cv.getContext('2d'), it, c, t + i * .13, 0, 0, 48, 48); o.drawImage(cv, -s / 2, -s / 2, s, s); o.restore(); }
      else if (cat === 'particles') for (let i = 0; i < 14; i++) { const ph = (t * .25 * sp + i * .137) % 1, a = i * 2.399 + t * .2, r = 6 + 9 * ((i * .61) % 1), [x, yy, k] = proj(pl, Math.cos(a) * r, 14 - ph * 30, Math.sin(a) * r, S), s = base * .3 * k * (.6 + .4 * Math.sin(t * 4 + i));
        const c = { ...slot, c1: i % 3 ? slot.c1 : slot.c2, opacity: Math.sin(ph * Math.PI) * (slot.opacity ?? 1) }; const cv = document.createElement('canvas'); cv.width = cv.height = 32; draw(cv.getContext('2d'), it, c, t, 0, 0, 32, 32); o.drawImage(cv, x - s / 2, yy - s / 2, s, s); }
      else if (cat === 'pet') { const [x, yy, k] = proj(pl, 14, -18 + Math.sin(t * 2 * sp) * 1.4, 2, S), s = base * 1.5 * k; const cv = document.createElement('canvas'); cv.width = cv.height = 64; draw(cv.getContext('2d'), it, slot, t, 0, 0, 64, 64); o.drawImage(cv, x - s / 2, yy - s / 2, s, s); }
    }
  }
  requestAnimationFrame(loop);
}

// ---------- interfaz ----------
function build() {
  const right = document.querySelector('#pg-player .two > div:last-child'); if (!right) return;
  right.innerHTML = `<h2 class="ht" id="pName">Jugador</h2><div class="dim" id="pAcc" style="margin-top:-10px;margin-bottom:12px"></div>
   <div class="seg" id="cx-tabs" style="flex-wrap:wrap"></div><div class="cgrid" id="cx-grid" style="margin-top:12px"></div>
   <div class="card" id="cx-params" style="margin-top:14px"></div>
   <div class="card"><div class="lbl" style="margin-top:0">ATUENDOS</div><div class="row"><input type="text" id="cx-oname" placeholder="Nombre del atuendo" style="flex:1"><button class="btn" id="cx-osave">Guardar atuendo</button></div><div id="cx-outfits" style="margin-top:10px"></div></div>
   <div class="card"><div class="lbl" style="margin-top:0">VISIBILIDAD Y SINCRONIZACIÓN</div>
    <label class="chk"><input type="checkbox" id="cx-o1"> Mostrar mis cosméticos</label><label class="chk" style="margin-top:6px"><input type="checkbox" id="cx-o2"> Mostrar los cosméticos de otros usuarios de Ghost Client</label>
    <label class="chk" style="margin-top:6px"><input type="checkbox" id="cx-o3"> Sincronizar con el servidor Ghost (para que otros me vean)</label>
    <div class="dim" id="cx-server" style="margin-top:8px"></div><div class="row" style="margin-top:10px"><button class="btn g" id="cx-dir">Abrir carpeta para añadir cosméticos nuevos</button></div></div>
   <div class="card"><div class="lbl" style="margin-top:0">MODS INSTALADOS <span id="pModsCount" class="dim"></span></div><div id="pMods" style="max-height:280px;overflow:auto"></div></div>`;
  $('#pMods').onclick = e => safe(async () => { const b = e.target.closest('button'); if (!b) return; await inv('mods:toggle', { profileId: S.active, file: b.dataset.f }); loadPlayerMods(); });
  $('#cx-tabs').onclick = e => { const b = e.target.closest('button'); if (b) { tab = b.dataset.t; renderTabs(); renderGrid(); renderParams(); } };
  $('#cx-grid').onclick = e => { const c = e.target.closest('.cxc'); if (!c) return; if (c.dataset.id === '') equip(tab, null); else equip(tab, find(tab, c.dataset.id)); };
  for (const [id, k] of [['cx-o1', 'showMine'], ['cx-o2', 'showOthers'], ['cx-o3', 'sync']]) { $('#' + id).checked = opts[k]; $('#' + id).onchange = e => { opts[k] = e.target.checked; save(); }; }
  $('#cx-dir').onclick = () => inv('cosmetics:openDir');
  $('#cx-osave').onclick = () => { const n = $('#cx-oname').value.trim(); if (!n) { toast('Ponle un nombre al atuendo'); return; } outfits = outfits.filter(o => o.name !== n).concat([{ name: n, eq: JSON.parse(JSON.stringify(eq)) }]); localStorage.setItem('gc_outfits', JSON.stringify(outfits)); $('#cx-oname').value = ''; renderOutfits(); toast('Atuendo guardado'); };
  $('#cx-outfits').onclick = e => { const b = e.target.closest('button'); if (!b) return; const o = outfits[+b.dataset.i]; if (b.dataset.a === 'use') { eq = JSON.parse(JSON.stringify(o.eq)); save(); mount(); renderGrid(); renderParams(); toast('Atuendo aplicado'); } else { outfits.splice(+b.dataset.i, 1); localStorage.setItem('gc_outfits', JSON.stringify(outfits)); renderOutfits(); } };
  renderTabs(); renderGrid(); renderParams(); renderOutfits();
  inv('cosmetics:info').then(i => { serverUrl = i.server; $('#cx-server').textContent = i.server ? 'Servidor: ' + i.server : 'Servidor de cosméticos no configurado: tus cosméticos se ven solo en tu juego. Mira server/README.md.'; }).catch(() => {});
  if (typeof renderHome === 'function') renderHome();
}
function renderTabs() { $('#cx-tabs').innerHTML = CATS.map(([k, n]) => `<button data-t="${k}" class="${k === tab ? 'on' : ''}">${n}${eq[k] ? ' •' : ''}</button>`).join(''); }
function renderGrid() {
  const items = ITEMS.filter(i => i.cat === tab), cur = eq[tab] && eq[tab].id;
  $('#cx-grid').innerHTML = `<div class="cxc cc ${cur ? '' : 'on'}" data-id=""><canvas width="64" height="64" style="width:64px;height:64px"></canvas><b>Ninguno</b><span>Quitar</span></div>` +
    items.map(i => `<div class="cxc cc ${cur === i.id ? 'on' : ''}" data-id="${esc(i.id)}" style="border-color:${cur === i.id ? '' : RARC[i.rarity] + '55'}"><canvas width="64" height="64" data-k="${esc(i.id)}" style="width:64px;height:64px"></canvas><b>${esc(i.name)}</b><span style="color:${RARC[i.rarity]}">${esc(i.rarity)}</span></div>`).join('');
}
function renderParams() {
  const s = eq[tab], box = $('#cx-params'); if (!s) { box.innerHTML = '<div class="dim">Elige un cosmético para personalizarlo.</div>'; return; }
  const it = find(tab, s.id); if (!it) { box.innerHTML = ''; return; }
  const sl = (k, n, lo, hi, st) => `<label>${n}: <b style="color:#fff">${(+s[k]).toFixed(2)}</b><input type="range" data-p="${k}" min="${lo}" max="${hi}" step="${st}" value="${s[k]}"></label>`;
  box.innerHTML = `<div class="row" style="justify-content:space-between"><div><b>${esc(it.name)}</b> <span class="pill2" style="color:${RARC[it.rarity]}">${esc(it.rarity)}</span><div class="dim">${esc(it.desc)}</div></div><button class="btn g" id="cx-reset">Restaurar</button></div>
   <div class="bzc" style="margin-top:10px;display:grid;grid-template-columns:1fr 1fr;gap:10px">${it.tint ? `<label>Color principal<input type="color" data-c="c1" value="${s.c1}" style="height:36px;padding:2px"></label><label>Color secundario<input type="color" data-c="c2" value="${s.c2}" style="height:36px;padding:2px"></label>` : '<div class="dim" style="grid-column:1/3">Este diseño tiene colores propios; ajusta brillo y velocidad.</div>'}
   ${sl('speed', 'Velocidad', .2, 3, .05)}${sl('size', 'Tamaño', .5, 1.7, .05)}${sl('opacity', 'Transparencia (1 = opaco)', .1, 1, .05)}${sl('glow', 'Intensidad luminosa', .3, 1.6, .05)}</div>
   <label class="chk" style="margin-top:10px"><input type="checkbox" id="cx-anim" ${s.anim !== false ? 'checked' : ''}> Animación activada</label>`;
  box.oninput = e => { const p = e.target.dataset.p, c = e.target.dataset.c; if (p) { s[p] = +e.target.value; e.target.parentElement.querySelector('b').textContent = (+e.target.value).toFixed(2); } else if (c) s[c] = e.target.value.toUpperCase(); else return; save(); if (['size'].includes(p)) mount(); };
  box.onchange = e => { if (e.target.id === 'cx-anim') { s.anim = e.target.checked; save(); } };
  $('#cx-reset').onclick = () => { eq[tab] = { id: it.id, c1: it.c1, c2: it.c2, ...DEF }; save(); mount(); renderParams(); };
}
function renderOutfits() { $('#cx-outfits').innerHTML = outfits.map((o, i) => `<div class="row" style="justify-content:space-between;padding:6px 0;border-bottom:1px solid var(--line)"><b>${esc(o.name)}</b><div class="row"><button class="btn g" data-a="use" data-i="${i}">Aplicar</button><button class="btn r" data-a="del" data-i="${i}">Borrar</button></div></div>`).join('') || '<div class="dim">Aún no has guardado atuendos.</div>'; }
function equip(cat, it) { if (!it) delete eq[cat]; else eq[cat] = { id: it.id, c1: it.c1, c2: it.c2, ...DEF }; save(); mount(); renderTabs(); renderGrid(); renderParams(); }
function cardAnim(ms) { document.querySelectorAll('#cx-grid canvas[data-k]').forEach(cv => { if (!cv.offsetParent) return; const it = find(tab, cv.dataset.k); if (!it) return; const c = cv.getContext('2d'); c.clearRect(0, 0, 64, 64);
  if (it.thumb) { const th = getThumb(it); if (th.complete && th.naturalWidth) c.drawImage(th, 0, 0, 64, 64); return; }   // miniatura del modelo 3D
  const r = it.cols * 100 / (it.rows * 160) , aspect = (getImg(it).naturalWidth / it.cols) / (getImg(it).naturalHeight / it.rows || 1) || 1, w = aspect >= 1 ? 64 : 64 * aspect, h = aspect >= 1 ? 64 / aspect : 64;
  draw(c, it, { ...DEF, c1: it.c1, c2: it.c2, ...(eq[tab] && eq[tab].id === it.id ? eq[tab] : {}) }, ms / 1000, (64 - w) / 2, (64 - h) / 2, w, h); });
  const g = document.querySelector('#cx-grid .cxc canvas:not([data-k])'); if (g && g.offsetParent) { const c = g.getContext('2d'); c.clearRect(0, 0, 64, 64); c.strokeStyle = '#6b6b8a'; c.lineWidth = 3; c.beginPath(); c.arc(32, 32, 18, 0, 7); c.moveTo(20, 44); c.lineTo(44, 20); c.stroke(); }
  requestAnimationFrame(cardAnim); }

window.renderCosm = () => {};                                   // reemplaza el selector antiguo del index
const oldRebuild = window.rebuildPlayers;
window.rebuildPlayers = function () { oldRebuild(); mount(); };  // al recargar la skin, se vuelven a montar los cosméticos
window.cosmMount = mount;
inv('cosmetics:catalog').then(ext => { if (ext && ext.length) { ITEMS = ITEMS.concat(ext.map(e => ({ ...e, external: true }))); if ($('#cx-grid')) { renderGrid(); } } }).catch(() => {});
build(); mount(); requestAnimationFrame(loop); requestAnimationFrame(cardAnim); window.cosmSync();
})();
