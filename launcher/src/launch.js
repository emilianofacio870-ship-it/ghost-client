const fs = require("fs");
const path = require("path");
const { Client } = require("minecraft-launcher-core");
const { paths, getJson, log } = require("./util");
const store = require("./store");
const auth = require("./auth");
const java = require("./java");
const loaders = require("./loaders");
const components = require("./components");

let manifest;
let current = null;
async function versionMeta(id) {
  manifest ??= await getJson("https://launchermeta.mojang.com/mc/game/version_manifest_v2.json");
  const v = manifest.versions.find(x => x.id === id);
  if (!v) throw new Error(`Versión ${id} no existe`);
  return getJson(v.url);
}

async function launch(profileId, sender, server) {
  const s = store.load();
  const p = s.profiles.find(x => x.id === profileId);
  if (!p) throw new Error("Perfil no encontrado");
  const acc = s.accounts.find(a => a.id === s.active);
  if (!acc) throw new Error("Inicia sesión con tu cuenta Microsoft en la pestaña Cuentas");
  const send = (m) => { sender.send("log", String(m)); sender.send("status", { text: String(m) }); };

  send("Autenticando...");
  const authorization = await auth.getMclc(acc);

  const meta = await versionMeta(p.version);
  const major = meta.javaVersion?.majorVersion || 8;
  const javaPath = p.javaPath || await java.ensure(major, send);
  const custom = await loaders.ensure(p, javaPath, send);
  await components.installToProfile(p, send);

  fs.mkdirSync(p.dir, { recursive: true });
  const opts = {
    authorization,
    root: paths.root(),
    javaPath,
    version: { number: p.version, type: "release", ...(custom ? { custom } : {}) },
    memory: { max: `${p.ram}G`, min: "1G" },
    overrides: { gameDirectory: p.dir },
    window: { width: p.width, height: p.height, fullscreen: p.fullscreen }
  };
  if (p.jvmArgs.trim()) opts.customArgs = p.jvmArgs.trim().split(/\s+/);
  const join = server ? require("./serverscore").joinArgs(p.version, server) : [];
  if (join.length) { opts.customLaunchArgs = join; send("Conectando a " + server + " al iniciar..."); }

  const entry = { profile: p.name, version: p.version, loader: p.loader, account: acc.name, start: Date.now(), end: null, code: null };
  s.history.unshift(entry);
  s.history = s.history.slice(0, 200);
  store.save();

  const l = new Client();
  let dlLast = {}, dlSum = 0, dlT0 = Date.now();
  l.on("download-status", e => {
    const cur = Number(e.current) || 0, prev = dlLast[e.name] || 0; if (cur >= prev) dlSum += cur - prev; dlLast[e.name] = cur;
    const now = Date.now(); if (now - dlT0 >= 1000) { sender.send("speed", { mbs: dlSum / 1048576 / ((now - dlT0) / 1000) }); dlSum = 0; dlT0 = now; }
  });
  l.on("progress", e => sender.send("status", { text: `Descargando ${e.type}`, pct: Math.round((e.task / e.total) * 100) }));
  l.on("debug", m => sender.send("log", String(m)));
  l.on("data", m => sender.send("log", String(m)));
  l.on("close", code => {
    entry.end = Date.now(); entry.code = code; store.save();
    if (code !== 0) {
      log(`Juego cerrado con código ${code} (${p.name})`);
      try { fs.rmSync(path.join(p.dir, ".fabric", "remappedJars"), { recursive: true, force: true }); } catch {}
      send(`⚠ El juego cerró con error (código ${code}). Prueba desactivar mods recientes.`);
    } else send("Listo para jugar");
    sender.send("status", { text: code !== 0 ? "El juego cerró con error" : "Listo para jugar", pct: 0 });
    sender.send("history-changed", null);
  });
  const proc = await l.launch(opts);
  if (!proc) throw new Error("No se pudo iniciar el proceso del juego");
  current = proc;
  proc.on("close", () => { if (current === proc) current = null; });
  sender.send("status", { text: "Minecraft en ejecución", pct: 100 });
  return "Iniciando " + p.name;
}

module.exports = { launch, versionMeta, getCurrent: () => current, stop: () => { if (current) current.kill(); } };
