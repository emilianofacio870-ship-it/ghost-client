// Pantalla GHOST BOOST (usa las variables globales de index.html: $, inv, esc, cur, toast, safe)
(() => {
const B = { an: null, vals: {}, key: 'CUSTOM', opts: null, snaps: {}, timer: null };
const CTRL = [
  ['renderDistance', 'Render Distance', 'range', 2, 32, 1], ['simulationDistance', 'Simulation Distance', 'range', 5, 32, 1],
  ['entityDistance', 'Entity Distance', 'range', 0.5, 5, 0.5], ['maxFps', 'FPS máximos (260 = sin límite)', 'range', 10, 260, 10],
  ['mipmap', 'Mipmap Levels', 'range', 0, 4, 1], ['biomeBlend', 'Biome Blend', 'range', 0, 7, 1],
  ['particles', 'Particles', 'sel', [[0, 'Todas'], [1, 'Reducidas'], [2, 'Mínimas']]],
  ['clouds', 'Clouds', 'sel', [['off', 'Desactivadas'], ['fast', 'Rápidas'], ['fancy', 'Detalladas']]],
  ['graphics', 'Graphics Quality', 'sel', [[0, 'Rápida'], [1, 'Detallada'], [2, 'Fabulosa']]],
  ['chunkUpdates', 'Chunk Updates', 'sel', [[0, 'Con hilos (rápido)'], [1, 'Semi-bloqueo'], [2, 'Bloqueo total']]],
  ['ao', 'Smooth Lighting', 'chk'], ['vsync', 'VSync', 'chk'], ['entityShadows', 'Entity Shadows', 'chk']
];
const KEYS = ['MAX_FPS', 'BALANCED', 'VISUAL', 'LOW_END', 'HIGH_END', 'CUSTOM'];

const st = document.createElement('style');
st.textContent = `.bzg{display:grid;grid-template-columns:repeat(auto-fit,minmax(380px,1fr));gap:14px;margin-top:14px}
.bzc{display:grid;grid-template-columns:1fr 1fr;gap:12px}.tiles{display:grid;grid-template-columns:repeat(auto-fill,minmax(128px,1fr));gap:10px}
.tile{background:#07070f;border:1px solid var(--line);border-radius:12px;padding:10px 12px}.tile b{display:block;font-size:20px;margin-top:2px}.tile span{font-size:11px;color:var(--dim)}
#bz-modal{position:fixed;inset:0;background:#000b;z-index:70;display:flex;align-items:center;justify-content:center}#bz-modal .box{width:580px;max-height:82vh;overflow:auto}
.good{color:#4ade80}.bad{color:#f87171}.warn{background:#facc1514;border:1px solid #facc1544;border-radius:10px;padding:8px 12px;margin-bottom:8px;font-size:12px;color:#fde68a}
.mrow{display:flex;align-items:center;gap:10px;padding:8px 0;border-bottom:1px solid var(--line)}.mrow:last-child{border:0}`;
document.head.appendChild(st);

const sec = document.createElement('section');
sec.className = 'page hide'; sec.id = 'pg-boost';
sec.innerHTML = `
<div class="card" style="display:flex;justify-content:space-between;align-items:center;gap:16px;flex-wrap:wrap">
 <div><div style="letter-spacing:4px;color:var(--acc2);font-size:11px">GHOST BOOST</div><h2 class="ht" style="margin:4px 0 0">Rendimiento para tu equipo</h2><div class="dim" id="bz-sub">Analizando tu equipo...</div></div>
 <button class="play" id="bz-now" style="width:auto;margin:0;padding:16px 36px;font-size:18px">OPTIMIZE NOW</button></div>
<div class="chips" id="bz-hw"></div><div id="bz-warn" style="margin-top:12px"></div>
<div class="bzg">
 <div class="card"><div class="lbl" style="margin-top:0">PERFIL DE OPTIMIZACIÓN</div><div class="seg" id="bz-prof" style="flex-wrap:wrap"></div><div class="dim" id="bz-desc" style="margin:8px 0 12px"></div>
  <div class="bzc" id="bz-ctrls"></div>
  <div class="dim" style="margin-top:10px">Texturas y animaciones: en Sodium (Opciones de vídeo) y con packs de recursos ligeros. En versiones antiguas solo se aplican los ajustes que esa versión soporta.</div>
  <div class="row" style="margin-top:12px"><button class="btn" id="bz-apply">Aplicar a este perfil</button><button class="btn g" id="bz-restore">Restaurar anterior</button></div></div>
 <div>
  <div class="card"><div class="lbl" style="margin-top:0">MEMORIA Y JAVA</div>
   <label>RAM asignada: <b id="bz-ramv" style="color:#fff"></b> <span class="dim" id="bz-ramrec"></span><input type="range" id="bz-ram" min="1" max="16"></label>
   <label style="margin-top:10px">Argumentos de Java<input type="text" id="bz-jvm" placeholder="vacío = valores por defecto"></label>
   <div class="dim" id="bz-java" style="margin:10px 0"></div>
   <div class="row"><button class="btn" id="bz-javaapply">Aplicar</button><button class="btn g" id="bz-javarec">Usar recomendados</button></div></div>
  <div class="card"><div class="lbl" style="margin-top:0">MODS DE RENDIMIENTO</div><div class="dim" id="bz-modsnote"></div><div id="bz-mods"></div>
   <div class="row" style="margin-top:10px"><button class="btn" id="bz-modsinst">Instalar seleccionados</button><button class="btn g" id="bz-modsrec">Seleccionar recomendados</button></div></div>
 </div></div>
<div class="card" style="margin-top:14px"><div class="row" style="justify-content:space-between;align-items:center"><div class="lbl" style="margin:0">MONITOR EN TIEMPO REAL</div><div id="bz-state" class="pill2"></div></div>
 <div class="tiles" id="bz-mon" style="margin-top:12px"></div><div class="dim" id="bz-hint" style="margin-top:10px"></div>
 <div class="row" style="margin-top:12px"><button class="btn g" id="bz-before">Guardar como ANTES</button><button class="btn g" id="bz-after">Guardar como DESPUÉS</button><button class="btn g" id="bz-reset">Reiniciar medición</button><button class="btn r hide" id="bz-stop">Cerrar Minecraft</button></div>
 <div id="bz-cmp" style="margin-top:14px"></div></div>`;
$('#pages').appendChild(sec);

const pid = () => ({ profileId: cur().id });
const val = (v) => (v === undefined || v === null ? '—' : v);

window.boostOpen = async () => {
  $('#bz-sub').textContent = 'Analizando tu equipo...';
  await safe(async () => {
    const p = pid();
    B.an = await inv('boost:analyze', p); B.opts = await inv('boost:options', p); B.snaps = await inv('boost:snaps', p);
    B.vals = { ...B.opts.values }; B.key = 'CUSTOM';
    renderAll();
  });
  if (!B.timer) B.timer = setInterval(poll, 2000);
  poll();
};

function renderAll() {
  const a = B.an, h = a.hardware;
  $('#bz-sub').textContent = `Equipo: ${({ LOW_END: 'bajos recursos', BALANCED: 'gama media', HIGH_END: 'alto rendimiento' })[a.tier]} · Recomendado: ${a.profiles[a.recommended === 'MAX_FPS' ? 'MAX_FPS' : a.recommended].name}`;
  $('#bz-hw').innerHTML = [`🧠 ${h.cpu}`, `${h.cores} hilos`, `🧮 ${h.ramGB} GB RAM (${h.freeGB} libres)`, `🎮 ${h.gpu}${h.integrated ? ' (integrada)' : ''}`,
    `☕ Java sistema: ${a.java.system || 'no detectado'} · necesario: ${a.java.need || '?'}`].map(t => `<span class="pill2" style="padding:6px 12px;font-size:12px">${esc(t)}</span>`).join('');
  $('#bz-warn').innerHTML = a.warnings.map(w => `<div class="warn">⚠ ${esc(w)}</div>`).join('');
  renderProf(); renderCtrls();
  $('#bz-ram').max = a.ramMax; $('#bz-ram').value = Math.min(cur().ram, a.ramMax); $('#bz-ramv').textContent = $('#bz-ram').value + ' GB';
  $('#bz-ramrec').textContent = `(recomendado: ${a.ram} GB · máximo seguro: ${a.ramMax} GB)`; $('#bz-jvm').value = cur().jvmArgs || '';
  $('#bz-java').textContent = `Java del sistema: ${a.java.system || 'no detectado'} · Minecraft ${a.profile.version} necesita Java ${a.java.need || '?'} · Runtimes de Ghost Client: ${a.java.installed.join(', ') || 'se descargarán al jugar'}`;
  renderMods(); renderCmp();
}
function renderProf() {
  $('#bz-prof').innerHTML = KEYS.map(k => `<button data-k="${k}" class="${k === B.key ? 'on' : ''}">${k === 'CUSTOM' ? 'CUSTOM' : B.an.profiles[k].name}${k === B.an.recommended ? ' ★' : ''}</button>`).join('');
  $('#bz-desc').textContent = B.key === 'CUSTOM' ? 'Configuración manual: tus valores actuales o los que cambies abajo.' : B.an.profiles[B.key].desc;
}
function renderCtrls() {
  $('#bz-ctrls').innerHTML = CTRL.map(([k, n, t, a, b, c]) => {
    const v = B.vals[k];
    if (t === 'range') return `<label>${n}: <b style="color:#fff">${v}</b><input type="range" data-k="${k}" min="${a}" max="${b}" step="${c}" value="${v}"></label>`;
    if (t === 'sel') return `<label>${n}<select data-k="${k}">${a.map(([ov, ol]) => `<option value="${ov}" ${String(ov) === String(v) ? 'selected' : ''}>${ol}</option>`).join('')}</select></label>`;
    return `<label class="chk"><input type="checkbox" data-k="${k}" ${v ? 'checked' : ''}> ${n}</label>`;
  }).join('');
}
function renderMods() {
  const a = B.an;
  $('#bz-modsnote').textContent = a.modsNote || `Compatibilidad comprobada con Modrinth para ${a.profile.loader} ${a.profile.version}.`;
  $('#bz-mods').innerHTML = a.mods.map(m => `<div class="mrow">
    <input type="checkbox" data-s="${m.slug}" ${m.available && !m.installed ? '' : 'disabled'}><div style="flex:1"><b>${esc(m.name)}</b><div class="dim">${esc(m.desc)}</div></div>
    <span class="pill2 ${m.installed ? 'good' : m.available ? '' : 'bad'}">${m.installed ? 'Instalado' : m.available ? 'Compatible ' + esc(m.version) : 'No disponible'}</span></div>`).join('');
}
function tile(l, v, s) { return `<div class="tile"><span>${l}</span><b>${v}</b>${s ? `<span>${s}</span>` : ''}</div>`; }
function stateOf(p) {
  if (!p || !p.avg) return 'Sin datos del juego';
  return p.avg >= 90 && p.low1 >= 50 ? 'Excelente' : p.avg >= 60 && p.low1 >= 30 ? 'Bueno' : p.avg >= 30 ? 'Aceptable' : 'Bajo';
}
async function poll() {
  if ($('#pg-boost').classList.contains('hide')) { clearInterval(B.timer); B.timer = null; return; }
  try {
    const d = await inv('boost:perf', pid()), p = d.perf && !d.perf.stale ? d.perf : null;
    $('#bz-mon').innerHTML = [
      tile('FPS actuales', val(p && p.fps)), tile('FPS promedio', val(p && p.avg)), tile('FPS mínimos', val(p && p.min)), tile('FPS máximos', val(p && p.max)),
      tile('1% low', val(p && p.low1)), tile('Estabilidad', p ? p.stability + '%' : '—'), tile('Tiempo de render', p ? p.frameMs + ' ms' : '—'),
      tile('Ping', p && p.ping >= 0 ? p.ping + ' ms' : '—'), tile('RAM del juego', d.gameRamMB ? d.gameRamMB + ' MB' : (p ? p.ramUsedMB + ' MB' : '—'), p ? `heap máx ${p.ramMaxMB} MB` : ''),
      tile('CPU del sistema', d.cpu + '%'), tile('RAM libre', d.ramFreeGB + ' GB', `de ${d.ramTotalGB} GB`), tile('GPU', 'No disponible', 'no se puede leer de forma fiable'),
      tile('Carga hasta el menú', p ? p.loadSec + ' s' : '—')].join('');
    $('#bz-state').textContent = stateOf(p); $('#bz-stop').classList.toggle('hide', !d.running);
    $('#bz-hint').textContent = p ? `${p.samples} muestras de FPS en esta sesión.` : (d.running ? 'El juego está abierto pero no envía datos: los FPS reales los mide el mod de Ghost Client (Minecraft 1.21.4 con Fabric).' : 'Abre el juego con Ghost Client (1.21.4 + Fabric) para ver FPS reales. CPU y RAM del sistema sí se muestran siempre.');
  } catch {}
}
function renderCmp() {
  const b = B.snaps.before, a = B.snaps.after;
  if (!b && !a) { $('#bz-cmp').innerHTML = '<div class="dim">Para comparar: juega unos minutos antes de optimizar y pulsa «Guardar como ANTES». Optimiza, juega en la misma zona del mundo y pulsa «DESPUÉS». Los resultados dependen de lo que hagas en cada sesión; no se prometen aumentos.</div>'; return; }
  const rows = [['FPS promedio', 'avg', 1], ['FPS mínimos', 'min', 1], ['FPS máximos', 'max', 1], ['1% low', 'low1', 1], ['Estabilidad %', 'stability', 1], ['RAM usada (MB)', 'ramUsedMB', 0], ['Carga hasta el menú (s)', 'loadSec', 0]];
  $('#bz-cmp').innerHTML = `<table><tr><th></th><th>ANTES</th><th>DESPUÉS</th><th>Diferencia</th></tr>${rows.map(([n, k, hi]) => {
    const x = b && b[k], y = a && a[k]; let d = '—', cl = '';
    if (x !== undefined && y !== undefined) { const df = Math.round((y - x) * 10) / 10; d = (df > 0 ? '+' : '') + df; cl = df === 0 ? '' : ((df > 0) === !!hi ? 'good' : 'bad'); }
    return `<tr><td>${n}</td><td>${val(x)}</td><td>${val(y)}</td><td class="${cl}">${d}</td></tr>`; }).join('')}</table>
    <div class="dim" style="margin-top:6px">${b ? `ANTES: ${b.samples} muestras` : ''} ${a ? ` · DESPUÉS: ${a.samples} muestras` : ''}</div>`;
}

// ---------- eventos ----------
$('#bz-prof').onclick = e => { const b = e.target.closest('button'); if (!b) return; B.key = b.dataset.k; if (B.key !== 'CUSTOM') B.vals = { ...B.an.profiles[B.key].s }; renderProf(); renderCtrls(); };
function onCtrl(e) {
  const k = e.target.dataset.k; if (!k) return; const c = CTRL.find(x => x[0] === k);
  if (c[2] === 'chk') B.vals[k] = e.target.checked;
  else if (c[2] === 'range') { B.vals[k] = +e.target.value; if (e.target.previousElementSibling) e.target.parentElement.querySelector('b').textContent = e.target.value; }
  else { const o = c[3].find(([ov]) => String(ov) === e.target.value); B.vals[k] = o[0]; }
  B.key = 'CUSTOM'; renderProf();
}
$('#bz-ctrls').oninput = onCtrl; $('#bz-ctrls').onchange = onCtrl;
$('#bz-apply').onclick = () => safe(async () => {
  const r = await inv('boost:applySettings', { ...pid(), settings: B.vals });
  toast(`Aplicado: ${r.changed.length} ajuste(s) cambiado(s)${r.backup ? ' · copia de seguridad guardada' : ''}`, 5000); B.opts = await inv('boost:options', pid());
});
$('#bz-restore').onclick = () => safe(async () => { const r = await inv('boost:restore', pid()); toast(r.join(' · '), 5000); await window.boostOpen(); });
$('#bz-ram').oninput = e => $('#bz-ramv').textContent = e.target.value + ' GB';
$('#bz-javarec').onclick = () => { $('#bz-ram').value = B.an.ram; $('#bz-ramv').textContent = B.an.ram + ' GB'; $('#bz-jvm').value = B.an.jvm; };
$('#bz-javaapply').onclick = () => safe(async () => { const r = await inv('boost:applyJava', { ...pid(), ram: $('#bz-ram').value, jvmArgs: $('#bz-jvm').value }); toast(`Guardado: ${r.ram} GB de RAM`, 4000); S.profiles.find(p => p.id === cur().id).ram = r.ram; });
$('#bz-modsrec').onclick = () => { B.an.mods.forEach(m => { const c = document.querySelector(`#bz-mods [data-s="${m.slug}"]`); if (c && !c.disabled) c.checked = m.core; }); };
$('#bz-modsinst').onclick = () => safe(async () => {
  const slugs = [...document.querySelectorAll('#bz-mods input:checked')].map(c => c.dataset.s);
  if (!slugs.length) { toast('Selecciona al menos un mod'); return; }
  toast('Instalando...'); const r = await inv('boost:installMods', { ...pid(), slugs });
  toast(r.map(x => `${x.slug}: ${x.ok ? 'OK' : 'falló'}`).join(' · '), 6000);
  const c = await inv('boost:modsCheck', pid()); B.an.mods = c.mods; renderMods();
});
$('#bz-before').onclick = () => safe(async () => { B.snaps = await inv('boost:snapshot', { ...pid(), label: 'before' }); renderCmp(); toast('Guardado como ANTES'); });
$('#bz-after').onclick = () => safe(async () => { B.snaps = await inv('boost:snapshot', { ...pid(), label: 'after' }); renderCmp(); toast('Guardado como DESPUÉS'); });
$('#bz-reset').onclick = () => safe(async () => { await inv('boost:perfReset', pid()); toast('Medición reiniciada'); });
$('#bz-stop').onclick = () => safe(async () => { if (confirm('¿Cerrar Minecraft? Guarda tu partida antes.')) await inv('game:stop'); });

// ---------- OPTIMIZE NOW ----------
$('#bz-now').onclick = () => safe(async () => {
  const m = document.createElement('div'); m.id = 'bz-modal'; document.body.appendChild(m);
  const box = h => m.innerHTML = `<div class="glass box" style="background:#101020">${h}</div>`, close = () => m.remove();
  box('<h2 class="ht">Analizando tu equipo...</h2><div class="dim">Revisando hardware, Java, mods instalados y compatibilidad.</div>');
  let an, opts;
  try { an = await inv('boost:analyze', pid()); opts = await inv('boost:options', pid()); } catch (e) { close(); throw e; }
  B.an = an; B.opts = opts;
  const rec = an.profiles[an.recommended], diff = Object.keys(rec.s).filter(k => String(opts.values[k]) !== String(rec.s[k])).length;
  const ramChange = cur().ram !== an.ram || (cur().jvmArgs || '') !== an.jvm;
  const mods = an.mods.filter(x => x.core && x.available && !x.installed);
  box(`<h2 class="ht">Plan de optimización</h2>
   <div class="dim" style="margin-bottom:10px">Equipo: ${esc(an.hardware.cpu)} · ${an.hardware.ramGB} GB RAM · ${esc(an.hardware.gpu)}</div>
   ${an.warnings.map(w => `<div class="warn">⚠ ${esc(w)}</div>`).join('')}
   <label class="chk" style="margin:10px 0"><input type="checkbox" id="o-set" ${diff ? 'checked' : 'disabled'}> Perfil gráfico <b>${rec.name}</b> (${diff} ajuste(s) cambian)</label>
   <label class="chk" style="margin:10px 0"><input type="checkbox" id="o-java" ${ramChange ? 'checked' : 'disabled'}> RAM ${an.ram} GB (ahora ${cur().ram}) y argumentos de Java recomendados</label>
   ${mods.length ? `<div class="lbl">MODS COMPATIBLES</div>${mods.map(x => `<label class="chk" style="margin:6px 0"><input type="checkbox" class="o-mod" data-s="${x.slug}" checked> ${esc(x.name)} <span class="dim">${esc(x.version)}</span></label>`).join('')}` : '<div class="dim" style="margin:8px 0">No hay mods de rendimiento nuevos para instalar en este perfil.</div>'}
   <div class="dim" style="margin:12px 0">Solo se cambian opciones de Minecraft, RAM/Java de este perfil y mods que elijas. No se toca el sistema, el antivirus ni overclock. Se guarda copia para restaurar.</div>
   <div class="row"><button class="btn" id="o-go">Aplicar seleccionado</button><button class="btn g" id="o-cancel">Cancelar</button></div>`);
  m.querySelector('#o-cancel').onclick = close;
  m.querySelector('#o-go').onclick = async () => {
    const out = [];
    box('<h2 class="ht">Aplicando...</h2>');
    if (m.querySelector('#o-set') && document.getElementById('o-set').checked) try { const r = await inv('boost:applySettings', { ...pid(), settings: rec.s }); out.push(`✓ Opciones gráficas: ${r.changed.length} cambio(s)`); } catch (e) { out.push('✗ Gráficos: ' + e.message.replace(/^Error invoking remote method '[^']*': Error: /, '')); }
    if (document.getElementById('o-java') && document.getElementById('o-java').checked) try { const r = await inv('boost:applyJava', { ...pid(), ram: an.ram, jvmArgs: an.jvm }); out.push(`✓ RAM ${r.ram} GB y argumentos de Java`); } catch (e) { out.push('✗ Java: ' + e.message.replace(/^Error invoking remote method '[^']*': Error: /, '')); }
    const sl = [...document.querySelectorAll('.o-mod:checked')].map(c => c.dataset.s);
    if (sl.length) try { const r = await inv('boost:installMods', { ...pid(), slugs: sl }); r.forEach(x => out.push(`${x.ok ? '✓' : '✗'} ${x.slug}${x.ok ? '' : ': ' + x.error}`)); } catch (e) { out.push('✗ Mods: ' + e.message); }
    if (!out.length) out.push('No se aplicó ningún cambio.');
    box(`<h2 class="ht">Resumen</h2>${out.map(l => `<div style="padding:4px 0">${esc(l)}</div>`).join('')}<div class="dim" style="margin:12px 0">Puedes deshacer los cambios con «Restaurar anterior». Para medir el efecto, usa «ANTES» y «DESPUÉS».</div><button class="btn" id="o-ok">Cerrar</button>`);
    m.querySelector('#o-ok').onclick = async () => { close(); await window.boostOpen(); };
  };
});
})();
