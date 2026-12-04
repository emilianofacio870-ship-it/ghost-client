// Diagnóstico de Ghost Client (usa globals de index.html: $, inv, esc, safe, toast, cur)
(() => {
  const sec = document.getElementById('pg-settings'); if (!sec) return;
  const card = document.createElement('div'); card.className = 'card';
  card.innerHTML = `<div class="lbl" style="margin-top:0">DIAGNÓSTICO DE GHOST CLIENT</div>
   <div class="dim">Comprueba si el mod está instalado y si se cargó en el perfil activo. Si algo falla, copia el informe y envíalo.</div>
   <div class="row" style="margin-top:10px"><button class="btn" id="dg-run">Diagnosticar</button><button class="btn g" id="dg-copy">Copiar informe</button></div>
   <pre id="dg-out" style="user-select:text;white-space:pre-wrap;background:#000;border-radius:10px;padding:10px;margin-top:10px;font:12px Consolas,monospace;color:#c4b5fd;max-height:320px;overflow:auto"></pre>`;
  sec.appendChild(card);
  let text = '';
  document.getElementById('dg-run').onclick = () => safe(async () => {
    const r = await inv('diag:run', { profileId: cur().id }), L = [];
    const ok = (b) => b ? '✓' : '✗';
    L.push(`Perfil: ${r.profile.name} · Minecraft ${r.profile.version} · ${r.profile.loader} · Ghost Client ${r.profile.ghostClient ? 'activado' : 'DESACTIVADO'}`);
    L.push(`${ok(r.ghostJar)} El archivo del mod está en la carpeta mods`);
    L.push(`${ok(r.fabricApi)} Fabric API instalada`);
    L.push(`${ok(r.hasLog)} Hay registro de la última partida (latest.log)`);
    L.push(`${ok(r.loaded)} El mod se cargó en la última partida`);
    L.push(r.crash ? `⚠ Último crash: ${r.crash.name} (${r.crash.when})` : '✓ Sin informes de crash');
    L.push('');
    if (r.profile.loader !== 'fabric') L.push('→ Cambia el perfil a Fabric: el mod solo funciona con Fabric.');
    else if (!r.profile.ghostClient) L.push('→ Activa "Ghost Client (mod)" en Perfiles de juego.');
    else if (!r.ghostJar) L.push('→ Pulsa JUGAR una vez: el launcher copia el mod al iniciar. Funciona en Minecraft 1.21 a 1.21.4.');
    else if (!r.fabricApi) L.push('→ Falta Fabric API: pulsa JUGAR para que el launcher la instale.');
    else if (!r.hasLog) L.push('→ Aún no hay partida registrada: juega una vez y vuelve a diagnosticar.');
    else if (!r.loaded) L.push('→ El mod está instalado pero no aparece cargado. Envía este informe.');
    else L.push('→ El mod está cargado. Menú: Shift DERECHO o Insert dentro de un mundo.');
    L.push('', 'Mods en la carpeta:'); r.files.forEach(f => L.push(`  ${f.name} (${f.kb} KB)`));
    if (r.interesting.length) { L.push('', 'Líneas relevantes del registro:'); r.interesting.forEach(l => L.push('  ' + l.slice(0, 240))); }
    text = L.join('\n'); document.getElementById('dg-out').textContent = text;
  });
  document.getElementById('dg-copy').onclick = async () => { if (!text) { toast('Primero pulsa Diagnosticar'); return; } try { await navigator.clipboard.writeText(text); toast('Informe copiado'); } catch { toast('No se pudo copiar; selecciónalo a mano'); } };
})();
