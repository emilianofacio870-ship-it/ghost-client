const fs = require("fs");
const path = require("path");
const os = require("os");
const core = require("./sharecore");
const store = require("./store");
const mr = require("./modrinth");
const { log } = require("./util");

const prof = (id) => { const p = store.load().profiles.find(x => x.id === id); if (!p) throw new Error("Perfil no encontrado"); return p; };
const cfgDir = (p) => path.join(p.dir, "config", "ghostclient");

function readConfig(p) {
  try {
    let act = "default";
    try { act = fs.readFileSync(path.join(cfgDir(p), "active.txt"), "utf8").trim() || "default"; } catch {}
    return JSON.parse(fs.readFileSync(path.join(cfgDir(p), "profiles", act + ".json"), "utf8"));
  } catch { return null; }
}

const handlers = {
  "share:export": async (a) => {
    const p = prof(a.profileId);
    const mods = Object.values(mr.readMeta(p)).filter(m => m.projectId && m.projectId !== "ghostclient").map(m => ({ projectId: m.projectId, title: m.title }));
    const manual = mr.list(p).filter(m => !m.tracked).length;
    const cfg = readConfig(p);
    const code = core.encode({ v: 1, profile: { name: p.name, version: p.version, loader: p.loader, ram: p.ram, ghostClient: p.ghostClient !== false }, mods, config: cfg || undefined });
    return { code, mods: mods.length, manual, hasConfig: !!cfg };
  },
  "share:preview": async (a) => {
    const d = core.decode(a.code);
    return { ...d.profile, mods: d.mods, hasConfig: !!d.config };
  },
  "share:import": async (a, sender) => {
    const d = core.decode(a.code);
    const cap = Math.max(2, Math.min(Math.floor(os.totalmem() / 1073741824) - 2, 16));
    const s = store.load();
    // No se importan argumentos de Java ni rutas: un código ajeno nunca puede ejecutar nada arbitrario
    const p = store.newProfile({ name: d.profile.name, version: d.profile.version, loader: d.profile.loader, ram: Math.min(d.profile.ram, cap), ghostClient: d.profile.ghostClient });
    s.profiles.push(p); s.activeProfile = p.id; store.save();
    if (d.config) {
      fs.mkdirSync(path.join(cfgDir(p), "profiles"), { recursive: true });
      fs.writeFileSync(path.join(cfgDir(p), "profiles", "default.json"), JSON.stringify(d.config, null, 2));
      fs.writeFileSync(path.join(cfgDir(p), "active.txt"), "default");
    }
    let ok = 0; const failed = [];
    for (const m of d.mods) {
      try { await mr.install(p, m.projectId, (f, pct) => sender.send("progress", { file: f, pct })); ok++; }
      catch (e) { failed.push(m.title); log("import code mod " + m.projectId + ": " + e.message); }
    }
    return { name: p.name, ok, total: d.mods.length, failed, config: !!d.config };
  }
};
module.exports = { handlers };
