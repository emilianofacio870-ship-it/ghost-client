const { ipcMain, dialog, shell, app } = require("electron");
const os = require("os");
const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
const store = require("./store");
const auth = require("./auth");
const mr = require("./modrinth");
const { launch } = require("./launch");
const { getJson, log, paths } = require("./util");

const prof = (id) => {
  const p = store.load().profiles.find(x => x.id === id);
  if (!p) throw new Error("Perfil no encontrado");
  return p;
};
const progress = (sender) => (file, pct) => sender.send("progress", { file, pct });

const H = {
  versions: async () => {
    const m = await getJson("https://launchermeta.mojang.com/mc/game/version_manifest_v2.json");
    return m.versions.filter(v => v.type === "release").map(v => v.id);
  },

  "accounts:list": async () => { const s = store.load(); return s.accounts.map(a => ({ id: a.id, name: a.name, active: a.id === s.active })); },
  "accounts:add": async () => auth.add(),
  "accounts:select": async (id) => { store.load().active = id; store.save(); },
  "accounts:remove": async (id) => {
    const s = store.load();
    s.accounts = s.accounts.filter(a => a.id !== id);
    if (s.active === id) s.active = s.accounts[0]?.id || null;
    store.save();
  },

  "profiles:list": async () => { const s = store.load(); return { profiles: s.profiles, active: s.activeProfile }; },
  "profiles:select": async (id) => { store.load().activeProfile = id; store.save(); },
  "profiles:save": async (o) => {
    const s = store.load();
    if (!o.name?.trim()) throw new Error("El perfil necesita un nombre");
    if (!o.version) throw new Error("Elige una versión");
    const clean = { ...o, ram: Math.max(1, Math.min(64, Number(o.ram) || 4)), width: Number(o.width) || 1280, height: Number(o.height) || 720 };
    if (o.id) {
      const i = s.profiles.findIndex(p => p.id === o.id);
      if (i < 0) throw new Error("Perfil no encontrado");
      s.profiles[i] = { ...s.profiles[i], ...clean, dir: s.profiles[i].dir };
    } else {
      const p = store.newProfile(clean);
      s.profiles.push(p);
      s.activeProfile = p.id;
    }
    store.save();
  },
  "profiles:delete": async (id) => {
    const s = store.load();
    if (s.profiles.length <= 1) throw new Error("Debe quedar al menos un perfil");
    s.profiles = s.profiles.filter(p => p.id !== id); // no borra la carpeta: tus mundos están a salvo
    if (s.activeProfile === id) s.activeProfile = s.profiles[0].id;
    store.save();
  },
  "profiles:duplicate": async (id) => {
    const s = store.load();
    const src = prof(id);
    const copy = store.newProfile({ ...src, name: src.name + " (copia)" });
    if (fs.existsSync(path.join(src.dir, "mods"))) fs.cpSync(path.join(src.dir, "mods"), path.join(copy.dir, "mods"), { recursive: true });
    if (fs.existsSync(path.join(src.dir, "ghost-mods.json"))) { fs.mkdirSync(copy.dir, { recursive: true }); fs.copyFileSync(path.join(src.dir, "ghost-mods.json"), path.join(copy.dir, "ghost-mods.json")); }
    s.profiles.push(copy);
    store.save();
  },
  "profiles:export": async (id) => {
    const p = prof(id);
    const r = await dialog.showSaveDialog({ defaultPath: `${p.name}.ghostpack.json`, filters: [{ name: "Ghost pack", extensions: ["json"] }] });
    if (r.canceled) return null;
    const meta = mr.readMeta(p);
    const { id: _i, dir: _d, ...settings } = p;
    const mods = Object.values(meta).map(m => ({ projectId: m.projectId, title: m.title }));
    fs.writeFileSync(r.filePath, JSON.stringify({ format: "ghost-pack", version: 1, settings, mods }, null, 2));
    return r.filePath;
  },
  "profiles:import": async (_a, sender) => {
    const r = await dialog.showOpenDialog({ properties: ["openFile"], filters: [{ name: "Ghost pack", extensions: ["json"] }] });
    if (r.canceled) return null;
    const pack = JSON.parse(fs.readFileSync(r.filePaths[0], "utf8"));
    if (pack.format !== "ghost-pack") throw new Error("Archivo no válido");
    const s = store.load();
    const p = store.newProfile(pack.settings);
    s.profiles.push(p);
    s.activeProfile = p.id;
    store.save();
    let ok = 0;
    for (const m of pack.mods || []) {
      try { await mr.install(p, m.projectId, progress(sender)); ok++; } catch (e) { log("import mod: " + e.message); }
    }
    return `${p.name}: ${ok}/${(pack.mods || []).length} mods instalados`;
  },

  "mods:search": async (a) => mr.search(prof(a.profileId), a),
  "mods:install": async (a, sender) => mr.install(prof(a.profileId), a.projectId, progress(sender)),
  "mods:list": async (a) => mr.list(prof(a.profileId)),
  "mods:toggle": async (a) => mr.toggle(prof(a.profileId), a.file),
  "mods:remove": async (a) => mr.remove(prof(a.profileId), a.file),
  "mods:import": async (a) => {
    const r = await dialog.showOpenDialog({ properties: ["openFile", "multiSelections"], filters: [{ name: "Mods", extensions: ["jar"] }] });
    if (r.canceled) return 0;
    r.filePaths.forEach(f => mr.importJar(prof(a.profileId), f));
    return r.filePaths.length;
  },
  "mods:check": async (a) => mr.checkUpdates(prof(a.profileId)),
  "mods:update": async (a, sender) => mr.applyUpdates(prof(a.profileId), a.updates, progress(sender)),

  "app:state": async () => {
    const gb = os.totalmem() / 1073741824;
    return { onboarded: !!store.load().onboarded, version: app.getVersion(), packaged: app.isPackaged, ramGB: Math.round(gb), recRam: Math.max(2, Math.min(8, Math.floor(gb / 2))) };
  },
  "app:onboarded": async () => { store.load().onboarded = true; store.save(); },
  "app:openData": async () => shell.openPath(paths.base()),

  "skin:get": async (id) => {
    const acc = store.load().accounts.find(x => x.id === id);
    if (!acc) return null;
    try {
      const prof = await getJson(`https://sessionserver.mojang.com/session/minecraft/profile/${acc.id}`);
      const tex = JSON.parse(Buffer.from(prof.properties.find(p => p.name === "textures").value, "base64").toString());
      const skin = tex.textures && tex.textures.SKIN;
      if (!skin) return { name: acc.name, data: null, slim: false };
      const r = await fetch(skin.url);
      const buf = Buffer.from(await r.arrayBuffer());
      return { name: acc.name, data: "data:image/png;base64," + buf.toString("base64"), slim: !!(skin.metadata && skin.metadata.model === "slim") };
    } catch (e) { log("skin: " + e.message); return { name: acc.name, data: null, slim: false }; }
  },
  "news:get": async () => {
    try {
      let repo = "";
      try { repo = require("../app-config.json").repo || ""; } catch {}
      if (!repo) return [];
      const rel = await getJson(`https://api.github.com/repos/${repo}/releases?per_page=3`);
      return rel.map(r => ({ title: r.name || r.tag_name, date: r.published_at, body: (r.body || "").slice(0, 160) }));
    } catch { return []; }
  },
  "app:openLogs": async () => shell.openPath(paths.logs()),

  "cosmetics:set": async (a) => {
    const p = prof(a.profileId);
    const d = path.join(p.dir, "config", "ghostclient");
    fs.mkdirSync(d, { recursive: true });
    const eq = a.equipment && typeof a.equipment === "object" ? a.equipment : {};
    const op = a.options && typeof a.options === "object" ? a.options : {};
    fs.writeFileSync(path.join(d, "cosmetics.json"), JSON.stringify({ equipment: eq, options: { showMine: op.showMine !== false, showOthers: op.showOthers !== false, sync: op.sync !== false } }));
    let server = "";
    try { server = String(require("../app-config.json").cosmeticsServer || "").trim(); } catch {}
    fs.writeFileSync(path.join(d, "server.txt"), /^https?:\/\//.test(server) ? server : "");   // vacío = sin sincronización
    // cosméticos añadidos por el usuario: se copian a la carpeta del juego
    const ext = path.join(paths.base(), "cosmetics"), dst = path.join(d, "cosmetics");
    if (fs.existsSync(ext)) {
      fs.mkdirSync(dst, { recursive: true });
      for (const f of fs.readdirSync(ext)) if (/^[A-Za-z0-9_-]{1,40}\.(json|png)$/.test(f)) fs.copyFileSync(path.join(ext, f), path.join(dst, f));
    }
  },
  "cosmetics:catalog": async () => {
    const dir = path.join(paths.base(), "cosmetics"), out = [], CATS = ["cape", "mask", "head", "wings", "back", "aura", "particles", "pet"];
    if (!fs.existsSync(dir)) return out;
    for (const f of fs.readdirSync(dir)) {
      if (!/^[A-Za-z0-9_-]{1,40}\.json$/.test(f)) continue;
      try {
        const raw = JSON.parse(fs.readFileSync(path.join(dir, f), "utf8"));
        for (const it of Array.isArray(raw) ? raw : [raw]) {
          if (!it || !/^[a-z0-9_-]{1,40}$/.test(it.id) || !CATS.includes(it.cat) || !/^[A-Za-z0-9_-]{1,40}$/.test(it.tex)) continue;
          const png = path.join(dir, it.tex + ".png");
          if (!fs.existsSync(png)) continue;
          out.push({ id: it.id, name: String(it.name || it.id).slice(0, 40), cat: it.cat, tex: it.tex, rarity: ["common", "rare", "epic", "legendary"].includes(it.rarity) ? it.rarity : "common",
            desc: String(it.desc || "").slice(0, 120), cols: Math.max(1, Math.min(8, it.cols | 0 || 1)), rows: Math.max(1, Math.min(8, it.rows | 0 || 1)), fps: Math.max(1, Math.min(30, +it.fps || 8)),
            tint: !!it.tint, shape: it.shape, fx: it.fx, c1: /^#[0-9a-fA-F]{6}$/.test(it.c1) ? it.c1 : "#FFFFFF", c2: /^#[0-9a-fA-F]{6}$/.test(it.c2) ? it.c2 : "#8B5CF6",
            dataUrl: "data:image/png;base64," + fs.readFileSync(png).toString("base64") });
        }
      } catch (e) { log("cosmetics catalog " + f + ": " + e.message); }
    }
    return out;
  },
  "cosmetics:openDir": async () => {
    const dir = path.join(paths.base(), "cosmetics");
    fs.mkdirSync(dir, { recursive: true });
    const readme = path.join(dir, "LEEME.txt");
    if (!fs.existsSync(readme)) fs.writeFileSync(readme, "Para añadir un cosmético nuevo, pon aquí DOS archivos con el mismo nombre base:\r\n  micapa.json  y  micapa.png\r\n\r\nEjemplo de micapa.json:\r\n{\r\n  \"id\": \"micapa\", \"name\": \"Mi Capa\", \"cat\": \"cape\", \"tex\": \"micapa\", \"rarity\": \"epic\",\r\n  \"desc\": \"Mi diseño\", \"cols\": 4, \"rows\": 2, \"fps\": 8, \"tint\": false\r\n}\r\n\r\ncat: cape, mask, head, wings, back, aura, particles, pet\r\nEl PNG es una hoja de fotogramas (cols x rows). Capa: cada fotograma 100x160. Reinicia Ghost Client para verlo.\r\nOtros jugadores solo lo verán si también tienen estos mismos archivos.\r\n");
    return shell.openPath(dir);
  },
  "cosmetics:info": async () => {
    let server = "";
    try { server = String(require("../app-config.json").cosmeticsServer || "").trim(); } catch {}
    return { server: /^https?:\/\//.test(server) ? server : "" };
  },

  launch: async (a, sender) => launch(a.profileId, sender, a.server),
  "history:list": async () => store.load().history
};

Object.assign(H, require("./boost").handlers);
Object.assign(H, require("./share").handlers);
Object.assign(H, require("./diag").handlers);
Object.assign(H, require("./packs").handlers);
Object.assign(H, require("./servers").handlers);

for (const [ch, fn] of Object.entries(H)) {
  ipcMain.handle(ch, async (e, a) => {
    try { return await fn(a, e.sender); }
    catch (err) { log(`${ch}: ${err.stack || err.message}`); throw new Error(err.message); }
  });
}
