const fs = require("fs");
const path = require("path");
const os = require("os");
const { spawnSync, execFile } = require("child_process");
const { app } = require("electron");
const core = require("./boostcore");
const store = require("./store");
const mr = require("./modrinth");
const launchMod = require("./launch");
const { paths, log } = require("./util");

const prof = (id) => {
  const p = store.load().profiles.find(x => x.id === id);
  if (!p) throw new Error("Perfil no encontrado");
  return p;
};
const bz = (id) => { const s = store.load(); s.boost ??= {}; s.boost[id] ??= {}; return s.boost[id]; };
const optFile = (p) => path.join(p.dir, "options.txt");
const backupsDir = (p) => path.join(p.dir, "ghostboost-backups");
const perfFile = (p) => path.join(p.dir, "config", "ghostclient", "perf.json");

async function hardware() {
  const cpus = os.cpus();
  let gpu = "Desconocida", vendor = "";
  try {
    const info = await app.getGPUInfo("complete");
    const dev = (info.gpuDevice || [])[0] || {};
    vendor = { 0x10de: "NVIDIA", 0x1002: "AMD", 0x1022: "AMD", 0x8086: "Intel" }[dev.vendorId] || "";
    gpu = (info.auxAttributes && info.auxAttributes.glRenderer) || vendor || gpu;
  } catch (e) { log("gpu: " + e.message); }
  const integrated = vendor === "Intel" || (/intel|uhd|iris|radeon\(tm\) graphics|vega/i.test(gpu) && !/rtx|gtx|rx ?\d|arc/i.test(gpu));
  return {
    cpu: ((cpus[0] && cpus[0].model) || "CPU").trim(), cores: cpus.length,
    ramGB: Math.round(os.totalmem() / 1073741824), freeGB: +(os.freemem() / 1073741824).toFixed(1),
    gpu: String(gpu).replace(/^ANGLE \(|\)$/g, ""), vendor, integrated, os: `${process.platform} ${os.arch()}`
  };
}

function javaInfo() {
  let system = null;
  try {
    const r = spawnSync("java", ["-version"], { encoding: "utf8", timeout: 4000 });
    const m = /version "(\d+)(?:\.(\d+))?/.exec((r.stderr || "") + (r.stdout || ""));
    if (m) system = m[1] === "1" ? +m[2] : +m[1];
  } catch {}
  const rt = paths.runtimes();
  const installed = fs.existsSync(rt) ? fs.readdirSync(rt).filter(d => /^\d+$/.test(d)).map(Number) : [];
  return { system, installed };
}

function readOptions(p) {
  try { return core.parseOptions(fs.readFileSync(optFile(p), "utf8")); } catch { return {}; }
}

function backupOptions(p) {
  if (!fs.existsSync(optFile(p))) return null;
  fs.mkdirSync(backupsDir(p), { recursive: true });
  const f = path.join(backupsDir(p), `options-${Date.now()}.txt`);
  fs.copyFileSync(optFile(p), f);
  const all = fs.readdirSync(backupsDir(p)).sort();
  for (const old of all.slice(0, Math.max(0, all.length - 10))) fs.rmSync(path.join(backupsDir(p), old), { force: true });
  return f;
}

function assertClosed() {
  if (launchMod.getCurrent()) throw new Error("Cierra Minecraft antes de aplicar cambios: el juego sobrescribe sus opciones al cerrarse.");
}

function applySettings(p, settings) {
  assertClosed();
  const before = core.fromOptions(readOptions(p));
  const text = fs.existsSync(optFile(p)) ? fs.readFileSync(optFile(p), "utf8") : "";
  const patch = core.toOptions(p.version, settings, core.parseOptions(text));
  const backup = backupOptions(p);
  fs.mkdirSync(p.dir, { recursive: true });
  fs.writeFileSync(optFile(p), core.mergeOptions(text, patch));
  const changed = Object.keys(settings).filter(k => String(before[k]) !== String(settings[k]));
  return { changed, backup: !!backup, keys: Object.keys(patch).length };
}

async function checkMods(p) {
  if (p.loader === "vanilla") return { mods: [], note: "El perfil es vanilla: elige Fabric, Forge o NeoForge para usar mods de rendimiento." };
  const installed = mr.list(p);
  const metaIds = new Set(Object.values(mr.readMeta(p)).map(m => m.projectId));
  const out = [];
  for (const m of core.PERF_MODS) {
    let c = { ok: false };
    try { c = await mr.compat(p, m.slug); } catch (e) { log("compat " + m.slug + ": " + e.message); }
    const isIn = metaIds.has(m.slug) || installed.some(f => f.file.toLowerCase().includes(m.slug.replace("-", "")) || f.file.toLowerCase().includes(m.slug));
    out.push({ ...m, available: c.ok, version: c.version || "", installed: isIn });
  }
  const conflicts = installed.filter(f => /optifine/i.test(f.file)).map(f => f.file);
  return { mods: out, conflicts };
}

async function analyze(p) {
  const h = await hardware();
  const jv = javaInfo();
  let need = null;
  try { need = (await launchMod.versionMeta(p.version)).javaVersion?.majorVersion || 8; } catch {}
  const cm = await checkMods(p);
  const ram = core.ramRec(h);
  const warnings = [];
  if (p.ram > h.ramGB - 3) warnings.push(`Tienes ${p.ram} GB asignados de ${h.ramGB} GB: puede causar tirones. Recomendado: ${ram} GB.`);
  if (p.ram < 2) warnings.push("Menos de 2 GB de RAM asignada puede provocar cierres.");
  if (h.freeGB < 2) warnings.push(`Solo hay ${h.freeGB} GB de RAM libre ahora: cierra otros programas para jugar mejor.`);
  if (jv.system && need && jv.system < need) warnings.push(`Java del sistema es ${jv.system} y Minecraft ${p.version} necesita ${need}. Ghost Client usa su propio Java, no hay problema.`);
  if (p.loader === "vanilla") warnings.push("Perfil vanilla: sin Fabric no se pueden usar los mods de rendimiento.");
  if (cm.conflicts && cm.conflicts.length) warnings.push(`OptiFine detectado (${cm.conflicts[0]}): puede chocar con Sodium. Usa uno u otro.`);
  if (cm.mods.length && !cm.mods.some(m => m.available)) warnings.push(`No hay mods de rendimiento para ${p.loader} ${p.version}.`);
  return {
    hardware: h, tier: core.tier(h), recommended: core.recommendedProfile(h), ram, ramMax: core.ramMax(h), jvm: core.jvmRec(),
    java: { ...jv, need }, mods: cm.mods, modsNote: cm.note || "", warnings,
    current: { ram: p.ram, jvmArgs: p.jvmArgs }, profiles: core.PROFILES, profile: { version: p.version, loader: p.loader, ram: p.ram }
  };
}

let lastCpu = null;
function cpuLoad() {
  const cur = os.cpus().reduce((a, c) => { for (const k in c.times) a.t += c.times[k]; a.i += c.times.idle; return a; }, { t: 0, i: 0 });
  let pct = 0;
  if (lastCpu) { const dt = cur.t - lastCpu.t, di = cur.i - lastCpu.i; pct = dt > 0 ? Math.round(100 * (1 - di / dt)) : 0; }
  lastCpu = cur;
  return pct;
}
function gameMem(pid) {
  return new Promise(res => {
    if (!pid) return res(null);
    if (process.platform === "win32") {
      execFile("tasklist", ["/FI", `PID eq ${pid}`, "/FO", "CSV", "/NH"], (e, out) => {
        const m = /"([\d.,\s]+) K"\s*$/m.exec(out || "");
        res(m ? Math.round(parseInt(m[1].replace(/[^\d]/g, ""), 10) / 1024) : null);
      });
    } else execFile("ps", ["-o", "rss=", "-p", String(pid)], (e, out) => res(out ? Math.round(parseInt(out, 10) / 1024) : null));
  });
}

const handlers = {
  "boost:analyze": async (a) => analyze(prof(a.profileId)),
  "boost:options": async (a) => {
    const p = prof(a.profileId);
    const b = fs.existsSync(backupsDir(p)) ? fs.readdirSync(backupsDir(p)).length : 0;
    return { exists: fs.existsSync(optFile(p)), values: core.fromOptions(readOptions(p)), backups: b };
  },
  "boost:applySettings": async (a) => applySettings(prof(a.profileId), a.settings),
  "boost:applyJava": async (a) => {
    const p = prof(a.profileId), h = await hardware();
    const ram = Math.round(Number(a.ram));
    if (!(ram >= 1)) throw new Error("RAM no válida");
    if (ram > core.ramMax(h)) throw new Error(`Máximo seguro para este equipo: ${core.ramMax(h)} GB (tiene ${h.ramGB} GB en total).`);
    const b = bz(p.id);
    b.prev = { ram: p.ram, jvmArgs: p.jvmArgs };
    p.ram = ram; p.jvmArgs = String(a.jvmArgs || "").trim();
    store.save();
    return { ram: p.ram, jvmArgs: p.jvmArgs };
  },
  "boost:restore": async (a) => {
    const p = prof(a.profileId), done = [];
    assertClosed();
    const d = backupsDir(p);
    if (fs.existsSync(d)) {
      const all = fs.readdirSync(d).sort();
      if (all.length) { fs.copyFileSync(path.join(d, all[all.length - 1]), optFile(p)); fs.rmSync(path.join(d, all[all.length - 1]), { force: true }); done.push("Opciones gráficas restauradas"); }
    }
    const b = bz(p.id);
    if (b.prev) { p.ram = b.prev.ram; p.jvmArgs = b.prev.jvmArgs; delete b.prev; store.save(); done.push("RAM y argumentos de Java restaurados"); }
    if (!done.length) throw new Error("No hay cambios anteriores que restaurar");
    return done;
  },
  "boost:modsCheck": async (a) => checkMods(prof(a.profileId)),
  "boost:installMods": async (a, sender) => {
    const p = prof(a.profileId), res = [];
    for (const slug of a.slugs) {
      try { await mr.install(p, slug, (f, pct) => sender.send("progress", { file: f, pct })); res.push({ slug, ok: true }); }
      catch (e) { res.push({ slug, ok: false, error: e.message }); }
    }
    return res;
  },
  "boost:perf": async (a) => {
    const p = prof(a.profileId);
    let perf = null;
    try { perf = JSON.parse(fs.readFileSync(perfFile(p), "utf8")); if (Date.now() - perf.ts > 8000) perf.stale = true; } catch {}
    const cur = launchMod.getCurrent();
    return { cpu: cpuLoad(), ramFreeGB: +(os.freemem() / 1073741824).toFixed(1), ramTotalGB: Math.round(os.totalmem() / 1073741824),
      gameRamMB: await gameMem(cur && cur.pid), running: !!cur, perf };
  },
  "boost:perfReset": async (a) => {
    const p = prof(a.profileId);
    fs.mkdirSync(path.dirname(perfFile(p)), { recursive: true });
    fs.writeFileSync(path.join(path.dirname(perfFile(p)), "perf.reset"), "1");
    fs.rmSync(perfFile(p), { force: true });
  },
  "boost:snapshot": async (a) => {
    const p = prof(a.profileId);
    let perf;
    try { perf = JSON.parse(fs.readFileSync(perfFile(p), "utf8")); } catch { throw new Error("Aún no hay datos: juega unos minutos con Ghost Client (1.21.4, Fabric) y vuelve a intentarlo."); }
    if (!perf.samples || perf.samples < 10) throw new Error("Muy pocos datos todavía: juega al menos 30 segundos.");
    const b = bz(p.id); b.snaps ??= {};
    b.snaps[a.label] = { avg: perf.avg, min: perf.min, max: perf.max, low1: perf.low1, stability: perf.stability, ramUsedMB: perf.ramUsedMB, loadSec: perf.loadSec, samples: perf.samples, at: Date.now() };
    store.save();
    return b.snaps;
  },
  "boost:snaps": async (a) => bz(a.profileId).snaps || {},
  "game:stop": async () => { launchMod.stop(); }
};

module.exports = { handlers };
