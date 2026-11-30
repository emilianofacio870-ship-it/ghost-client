// Compartir perfiles con un código (usa globals de index.html: $, inv, esc, safe, toast, refresh)
(() => {
const modal = (html) => { let m = document.getElementById('sh-modal'); if (!m) { m = document.createElement('div'); m.id = 'sh-modal'; m.style.cssText = 'position:fixed;inset:0;background:#000b;z-index:80;display:flex;align-items:center;justify-content:center'; document.body.appendChild(m); }
  m.innerHTML = `<div class="glass" style="width:620px;max-height:85vh;overflow:auto;background:#101020">${html}</div>`; return m; };
const close = () => { const m = document.getElementById('sh-modal'); if (m) m.remove(); };
const area = 'width:100%;height:110px;background:#07070f;color:#c4b5fd;border:1px solid var(--line);border-radius:10px;padding:10px;font:12px Consolas,monospace;user-select:text;resize:none';

window.shareExport = (id) => safe(async () => {
  const r = await inv('share:export', { profileId: id });
  const m = modal(`<h2 class="ht">Código del perfil</h2><textarea id="sh-code" readonly style="${area}">${esc(r.code)}</textarea>
   <div class="dim" style="margin:10px 0">Incluye: ajustes del perfil, <b>${r.mods}</b> mod(s) de Modrinth${r.hasConfig ? ' y la configuración del cliente (HUD, módulos, teclas)' : ''}.<br>
   No incluye: argumentos de Java, rutas, tu cuenta${r.manual ? `, ni ${r.manual} mod(s) añadidos a mano (.jar)` : ''}.</div>
   <div class="row"><button class="btn" id="sh-copy">Copiar código</button><button class="btn g" id="sh-close">Cerrar</button></div>`);
  m.querySelector('#sh-copy').onclick = async () => { const t = m.querySelector('#sh-code'); t.select(); try { await navigator.clipboard.writeText(t.value); toast('Código copiado'); } catch { document.execCommand('copy'); toast('Código copiado'); } };
  m.querySelector('#sh-close').onclick = close;
});

function openImport() {
  const m = modal(`<h2 class="ht">Importar código</h2><textarea id="sh-in" placeholder="Pega aquí el código (empieza con GHOST1.)" style="${area}"></textarea>
   <div id="sh-prev" style="margin:12px 0"></div><div class="row"><button class="btn" id="sh-check">Revisar</button><button class="btn g" id="sh-close">Cancelar</button></div>`);
  m.querySelector('#sh-close').onclick = close;
  m.querySelector('#sh-check').onclick = () => safe(async () => {
    const code = m.querySelector('#sh-in').value, p = await inv('share:preview', { code });
    m.querySelector('#sh-prev').innerHTML = `<div class="card"><b>${esc(p.name)}</b><div class="dim">Minecraft ${esc(p.version)} · ${esc(p.loader)} · ${p.ram} GB${p.ghostClient ? ' · Ghost Client' : ''}${p.hasConfig ? ' · con configuración del cliente' : ''}</div>
     ${p.mods.length ? `<div class="lbl">SE INSTALARÁN ${p.mods.length} MOD(S) DESDE MODRINTH</div><div class="dim" style="max-height:140px;overflow:auto">${p.mods.map(x => esc(x.title)).join(' · ')}</div>` : '<div class="dim">Sin mods.</div>'}</div>
     <div class="warn" style="background:#facc1514;border:1px solid #facc1544;border-radius:10px;padding:8px 12px;font-size:12px;color:#fde68a">Revisa la lista. Importa solo códigos de personas en las que confíes.</div>
     <div class="row" style="margin-top:10px"><button class="btn" id="sh-go">Importar ahora</button></div>`;
    m.querySelector('#sh-go').onclick = () => safe(async () => {
      m.querySelector('#sh-go').disabled = true; m.querySelector('#sh-go').textContent = 'Importando...';
      const r = await inv('share:import', { code });
      close(); toast(`${r.name}: ${r.ok}/${r.total} mods instalados${r.failed.length ? ' · fallaron: ' + r.failed.slice(0, 3).join(', ') : ''}`, 8000); await refresh();
    });
  });
}
const b = document.getElementById('pf-code'); if (b) b.onclick = openImport;
})();
