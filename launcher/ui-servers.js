// Pestaña Servers (usa globals de index.html: $, inv, esc, safe, toast, play)
(() => {
const sec = document.createElement('section'); sec.className = 'page hide'; sec.id = 'pg-servers';
sec.innerHTML = `<div class="card"><div class="lbl" style="margin-top:0">AGREGAR / EDITAR SERVIDOR</div>
 <div class="row" style="gap:8px;flex-wrap:wrap"><input id="sv-name" placeholder="Nombre (opcional)" style="flex:1;min-width:140px"><input id="sv-addr" placeholder="Dirección: mc.servidor.com o ip:puerto" style="flex:2;min-width:200px">
 <button class="btn" id="sv-save">Guardar</button><button class="btn g hide" id="sv-cancel">Cancelar</button></div></div>
 <div id="sv-partner-wrap" class="hide"><div class="lbl">SERVIDORES ASOCIADOS</div><div id="sv-partners"></div></div>
 <div class="row" style="margin-top:14px;justify-content:space-between"><div class="lbl" style="margin:0">MIS SERVIDORES</div><button class="btn g" id="sv-refresh">Actualizar estado</button></div><div id="sv-list" style="margin-top:8px"></div>`;
const st=document.createElement('style');st.textContent='#pg-servers input{background:#12121c;border:1px solid #2a2a3d;color:#e8e8f4;border-radius:8px;padding:9px 11px;font:inherit}#pg-servers input:focus{outline:none;border-color:#8b5cf6}';document.head.appendChild(st);
document.getElementById('pages').appendChild(sec);
let editing = null, data = { saved: [], partners: [] };
const dot = (s) => `<span style="display:inline-block;width:9px;height:9px;border-radius:50%;background:${s === undefined ? '#6b7280' : s.online ? '#22c55e' : '#ef4444'};margin-right:6px"></span>`;
const card = (s, partner) => `<div class="card" style="display:flex;gap:12px;align-items:center;padding:10px 12px;margin-bottom:8px" data-id="${esc(s.id || '')}" data-addr="${esc(s.address)}">
  <div class="sv-ico" style="width:48px;height:48px;border-radius:8px;background:#1a1a2a;display:flex;align-items:center;justify-content:center;font-size:22px;flex:none">👻</div>
  <div style="flex:1;min-width:0"><div style="font-weight:700">${esc(s.name)}</div><div class="dim sv-addr">${esc(s.address)}</div><div class="dim sv-info" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">Comprobando…</div></div>
  <div class="sv-pl dim" style="min-width:70px;text-align:right"></div>
  <div class="row" style="gap:6px;flex:none"><button class="btn sv-join">Conectar</button>${partner ? '' : '<button class="btn g sv-edit">Editar</button><button class="btn g sv-del">Eliminar</button>'}</div></div>`;
async function check(el) {
  const r = await inv('servers:ping', { address: el.dataset.addr }).catch(() => ({ online: false }));
  const info = el.querySelector('.sv-info'), pl = el.querySelector('.sv-pl');
  info.innerHTML = r.online ? `${dot(r)}${esc(r.motd || 'En línea')} · ${esc(r.version)} · ${r.ms} ms` : `${dot(r)}Sin conexión${r.error ? ' (' + esc(r.error) + ')' : ''}`;
  pl.textContent = r.online ? `${r.players.online}/${r.players.max}` : '';
  if (r.favicon) el.querySelector('.sv-ico').innerHTML = `<img src="${r.favicon}" width="48" height="48" style="border-radius:8px;image-rendering:pixelated">`;
}
function render() {
  document.getElementById('sv-list').innerHTML = data.saved.map(s => card(s, false)).join('') || '<div class="dim">Aún no guardaste servidores. Agrega uno arriba.</div>';
  document.getElementById('sv-partners').innerHTML = data.partners.map(s => card(s, true)).join('');
  document.getElementById('sv-partner-wrap').classList.toggle('hide', !data.partners.length);
  document.querySelectorAll('#pg-servers [data-addr]').forEach(check);
}
window.serversOpen = () => safe(async () => { data = await inv('servers:list'); render(); });
sec.addEventListener('click', (e) => safe(async () => {
  const el = e.target.closest('[data-addr]'); if (!el) return;
  if (e.target.closest('.sv-join')) { await play(el.dataset.addr); return; }
  if (e.target.closest('.sv-del')) { data.saved = await inv('servers:remove', { id: el.dataset.id }); render(); toast('Servidor eliminado'); return; }
  if (e.target.closest('.sv-edit')) { const s = data.saved.find(x => x.id === el.dataset.id); editing = s.id; document.getElementById('sv-name').value = s.name; document.getElementById('sv-addr').value = s.address; document.getElementById('sv-cancel').classList.remove('hide'); }
}));
document.getElementById('sv-save').onclick = () => safe(async () => {
  data.saved = await inv('servers:save', { id: editing, name: document.getElementById('sv-name').value, address: document.getElementById('sv-addr').value });
  editing = null; document.getElementById('sv-name').value = ''; document.getElementById('sv-addr').value = ''; document.getElementById('sv-cancel').classList.add('hide'); render(); toast('Servidor guardado');
});
document.getElementById('sv-cancel').onclick = () => { editing = null; document.getElementById('sv-name').value = ''; document.getElementById('sv-addr').value = ''; document.getElementById('sv-cancel').classList.add('hide'); };
document.getElementById('sv-refresh').onclick = () => document.querySelectorAll('#pg-servers [data-addr]').forEach(check);
})();
