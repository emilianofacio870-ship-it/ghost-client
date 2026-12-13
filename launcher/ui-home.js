// Inicio estilo Feather (usa globals de index.html: $, inv, esc, safe, toast, cur, S, setPage, play)
(() => {
const hero = $('#hero');
// ---- fondo: imagen propia (guardada en el equipo) o paisaje de bloques generado ----
function defaultBg() {
  const c = document.createElement('canvas'); c.width = 320; c.height = 140; const g = c.getContext('2d');
  const sky = g.createLinearGradient(0, 0, 0, 140); sky.addColorStop(0, '#1a1236'); sky.addColorStop(.6, '#3b2470'); sky.addColorStop(1, '#6d4aa8'); g.fillStyle = sky; g.fillRect(0, 0, 320, 140);
  let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
  g.fillStyle = '#ffffffcc'; for (let i = 0; i < 40; i++) g.fillRect((rnd() * 320) | 0, (rnd() * 70) | 0, 1, 1);
  g.fillStyle = '#f3eeff'; g.fillRect(250, 18, 14, 14);
  [['#2a1d4d', 95, 22], ['#1f1540', 110, 16], ['#150e2e', 122, 10]].forEach(([col, base, amp]) => { g.fillStyle = col; for (let x = 0; x < 320; x += 8) { const h = base - Math.round((Math.sin(x / 37 + amp) * .5 + .5) * amp / 4) * 4; g.fillRect(x, h, 8, 140 - h); } });
  return c.toDataURL();
}
function applyBg() { let u = null; try { u = localStorage.getItem('gc_hero'); } catch {} hero.style.backgroundImage = `url(${u || defaultBg()})`; hero.style.imageRendering = u ? 'auto' : 'pixelated'; }
applyBg();
$('#chBg').onclick = () => $('#heroBgFile').click();
$('#heroBgFile').onchange = (e) => {
  const f = e.target.files[0]; if (!f) return; if (!/^image\//.test(f.type) || f.size > 12e6) { toast('Elige una imagen de menos de 12 MB'); return; }
  const im = new Image(), url = URL.createObjectURL(f);
  im.onload = () => { const k = Math.min(1, 1280 / im.width), c = document.createElement('canvas'); c.width = Math.round(im.width * k); c.height = Math.round(im.height * k);
    c.getContext('2d').drawImage(im, 0, 0, c.width, c.height); URL.revokeObjectURL(url);
    try { localStorage.setItem('gc_hero', c.toDataURL('image/jpeg', .85)); applyBg(); toast('Fondo actualizado (clic derecho en 🖼 para restaurar)'); } catch { toast('No se pudo guardar el fondo'); } };
  im.onerror = () => toast('No se pudo leer la imagen'); im.src = url; e.target.value = '';
};
$('#chBg').oncontextmenu = (e) => { e.preventDefault(); try { localStorage.removeItem('gc_hero'); } catch {} applyBg(); toast('Fondo restaurado'); };

// ---- panel de versión plegable + accesos rápidos ----
$('#vToggle').onclick = () => { const p = $('#vpanel'); p.classList.toggle('hide'); $('#vToggle').textContent = p.classList.contains('hide') ? 'CAMBIAR VERSIÓN ▾' : 'CERRAR ▴'; };
$('#qCon').onclick = () => setPage('console');
$('#qFriends').onclick = () => toast('El sistema de amigos todavía no está disponible');
$('#qComm').onclick = () => { try { window.open('https://github.com/emilianofacio870-ship-it/ghost-client', '_blank'); } catch {} };

// ---- cuenta y textos del encabezado ----
const LN = { fabric: 'Fabric', forge: 'Forge', neoforge: 'NeoForge', vanilla: 'Vanilla' };
window.homeRender = () => {
  const p = cur(); if (!p) return; const act = S.accounts.find(a => a.active);
  $('#hVer').textContent = 'Minecraft ' + p.version; $('#hSub').textContent = (LN[p.loader] || p.loader) + ' · ' + p.name + ' · ' + p.ram + ' GB';
  $('#acctName').textContent = act ? act.name : 'Sin cuenta';
  const av = $('#acctAv'); av.textContent = act ? act.name[0].toUpperCase() : '?';
  if (act) { const im = new Image(); im.src = 'https://mc-heads.net/avatar/' + encodeURIComponent(act.uuid || act.name) + '/34'; im.onload = () => { av.textContent = ''; av.appendChild(im); }; }
  $('#footVer').textContent = 'Ghost Client · Minecraft Java';
};

try { if (cur()) homeRender(); } catch {}   // por si el estado ya estaba cargado antes de este script
// ---- servidores en el inicio ----
async function loadServers() {
  const box = $('#hServers'); if (!box) return;
  let d; try { d = await inv('servers:list'); } catch { return; }
  const all = [...d.partners, ...d.saved].slice(0, 5);
  if (!all.length) { box.innerHTML = '<div class="dim">Aún no tienes servidores. Agrégalos en la pestaña Servers.</div>'; return; }
  box.innerHTML = all.map((s, i) => `<div class="srow" data-addr="${esc(s.address)}"><div class="si">${i < d.partners.length ? '⭐' : '👻'}</div><b>${esc(s.name)}</b><i></i><em></em></div>`).join('');
  box.querySelectorAll('.srow').forEach(async (el) => {
    el.onclick = () => play(el.dataset.addr);
    const r = await inv('servers:ping', { address: el.dataset.addr }).catch(() => ({ online: false }));
    el.querySelector('i').style.background = r.online ? '#22c55e' : '#ef4444'; el.querySelector('em').textContent = r.online ? r.players.online : '';
    if (r.favicon) el.querySelector('.si').innerHTML = `<img src="${r.favicon}">`;
  });
}
loadServers(); setInterval(() => { if (!$('#pg-home').classList.contains('hide')) loadServers(); }, 60000);
const _sp = window.setPage; window.setPage = function (p) { _sp.apply(this, arguments); if (p === 'home') loadServers(); };
})();
