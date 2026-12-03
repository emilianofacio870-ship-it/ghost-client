const fs = require("fs");
const path = require("path");
const { app } = require("electron");
const { paths, getJson, download, sha1, log } = require("./util");
const mr = require("./modrinth");

let cfg = {};
try { cfg = require("../app-config.json"); } catch {}

const FABRIC_API = "P7dR8mSH"; // proyecto Fabric API en Modrinth
const bundledDir = () => (app.isPackaged ? path.join(process.resourcesPath, "mod") : path.join(__dirname, "..", "resources", "mod"));

// Qué jar compilado sirve para cada versión de Minecraft (1.21.2 usa el de 1.21.3; 1.21 usa el de 1.21.1)
const JAR_FOR = { "1.21": "1.21.1", "1.21.1": "1.21.1", "1.21.2": "1.21.3", "1.21.3": "1.21.3", "1.21.4": "1.21.4" };

// Busca el jar de Ghost Client para una versión: manifiesto remoto (actualizable) o el incluido en el instalador
async function resolveMod(mc, send) {
  const key = JAR_FOR[mc];
  if (!key) return null;
  if (cfg.manifestUrl) {
    try {
      const m = await getJson(cfg.manifestUrl);
      const e = m.mods && (m.mods[mc] || m.mods[key]);
      if (e) {
        const dest = path.join(paths.base(), "components", `ghostclient-${key}-${e.version}.jar`);
        if (!fs.existsSync(dest)) {
          send(`Actualizando Ghost Client ${e.version}...`);
          await download(e.url, dest, () => {});
          if (e.sha1 && sha1(dest) !== e.sha1) { fs.rmSync(dest, { force: true }); throw new Error("Checksum inválido"); }
        }
        return { file: dest, version: e.version };
      }
    } catch (err) { log("manifest: " + err.message); }
  }
  const b = path.join(bundledDir(), `ghostclient-${key}.jar`);
  return fs.existsSync(b) ? { file: b, version: "incluido" } : null;
}

async function installToProfile(p, send) {
  const mods = path.join(p.dir, "mods");
  fs.mkdirSync(mods, { recursive: true });
  for (const f of fs.readdirSync(mods)) if (/^ghostclient.*\.jar(\.disabled)?$/i.test(f)) fs.rmSync(path.join(mods, f), { force: true });
  if (p.ghostClient === false || p.loader !== "fabric") return;

  const mod = await resolveMod(p.version, send);
  if (!mod) { send(`Ghost Client está disponible para Minecraft 1.21 a 1.21.4; en ${p.version} se inicia sin él (tus mods de Modrinth sí funcionan).`); return; }
  fs.copyFileSync(mod.file, path.join(mods, "ghostclient.jar"));
  const meta = mr.readMeta(p);
  meta["ghostclient.jar"] = { projectId: "ghostclient", title: "Ghost Client", versionNumber: mod.version };
  mr.writeMeta(p, meta);

  if (!Object.values(meta).some(m => m.projectId === FABRIC_API)) {
    send("Instalando Fabric API...");
    let last = -1;
    await mr.install(p, FABRIC_API, (f, pct) => { if (pct % 25 === 0 && pct !== last) { last = pct; send(`${f}: ${pct}%`); } });
  }
}

module.exports = { installToProfile };
