// Packs de recursos (usa globals de index.html: $, inv, esc, safe, toast, cur)
(() => {
const sec = document.createElement('section'); sec.className = 'page hide'; sec.id = 'pg-packs';
sec.innerHTML = `<div class="two">
 <div><div class="card"><div class="lbl" style="margin-top:0">PACKS DETECTADOS EN TU MINECRAFT</div><div class="dim" id="pk-dir"></div><div id="pk-off" style="margin-top:8px"></div>
  <div class="row" style="margin-top:10px"><button class="btn" id="pk-imp">Guardar seleccionados</button><button class="btn g" id="pk-all">Guardar todos</button></div></div>
  <div class="card"><div class="lbl" style="margin-top:0">BIBLIOTECA DE GHOST CLIENT</div><div class="dim">Aquí se conservan tus packs aunque cambies de perfil o borres los de .minecraft.</div><div id="pk-lib" style="margin-top:8px"></div>
  <div class="row" style="margin-top:10px"><button class="btn g" id="pk-open">Abrir carpeta (arrastra aquí otros packs)</button></div></div></div>
 <div class="card"><div class="lbl" style="margin-top:0">ACTIVOS EN EL PERFIL: <span id="pk-prof"></span></div><div class="dim">Marca los que quieres usar. El de más abajo tiene prioridad.</div>
  <div id="pk-act" style="margin-top:8px"></div><div class="row" style="margin-top:12px"><button class="btn" id="pk-apply">Aplicar al perfil</button></div>
  <div class="dim" style="margin-top:8px">Con Minecraft cerrado. Se hace copia de tus opciones antes de cambiarlas.</div></div></div>`;
document.getElementById('pages').appendChild(sec);
let order = [];
const row = (p, k, extra = '') => `<label class="chk" style="padding:4px 0"><input type="checkbox" data-n="${esc(p.name)}" data-k="${k}" ${extra}> ${esc(p.name)} <span class="dim">${p.type}${p.mb ? ' · ' + p.mb + ' MB' : ''}</span></label>`;
window.packsOpen = () => safe(async () => {
  const o = await inv('packs:official'), l = await inv('packs:library'), pr = await inv('packs:profile', { profileId: cur().id });
  document.getElementById('pk-dir').textContent = o.dir;
  document.getElementById('pk-off').innerHTML = o.packs.map(p => row(p, 'o')).join('') || '<div class="dim">No se encontraron packs en tu carpeta de Minecraft.</div>';
  document.getElementById('pk-lib').innerHTML = l.map(p => `<div class="dim" style="padding:3px 0">• ${esc(p.name)} <span>${p.type}${p.mb ? ' · ' + p.mb + ' MB' : ''}</span></div>`).join('') || '<div class="dim">Aún no guardaste ninguno.</div>';
  document.getElementById('pk-prof').textContent = cur().name;
  order = [...pr.enabled, ...l.map(p => p.name).filter(n => !pr.enabled.includes(n))];
  document.getElementById('pk-act').innerHTML = order.map(n => row({ name: n, type: '' }, 'a', pr.enabled.includes(n) ? 'checked' : '')).join('') || '<div class="dim">Guarda packs en la biblioteca para poder activarlos.</div>';
});
const take = (k) => [...document.querySelectorAll(`#pg-packs input[data-k="${k}"]:checked`)].map(i => i.dataset.n);
document.getElementById('pk-imp').onclick = () => safe(async () => { const n = take('o'); if (!n.length) { toast('Marca al menos un pack'); return; } toast(`${await inv('packs:import', { names: n })} pack(s) guardados`); packsOpen(); });
document.getElementById('pk-all').onclick = () => safe(async () => { const o = await inv('packs:official'); toast(`${await inv('packs:import', { names: o.packs.map(p => p.name) })} pack(s) guardados`); packsOpen(); });
document.getElementById('pk-apply').onclick = () => safe(async () => { const on = order.filter(n => take('a').includes(n)); toast(`${await inv('packs:apply', { profileId: cur().id, enabled: on })} pack(s) activos en ${cur().name}`, 5000); });
document.getElementById('pk-open').onclick = () => inv('packs:openDir');
})();
