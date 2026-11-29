const fs = require("fs");
const path = require("path");
const { spawn } = require("child_process");
const { paths, getJson, download } = require("./util");
const store = require("./store");

const versionsDir = () => path.join(paths.root(), "versions");
const listVersions = () => (fs.existsSync(versionsDir()) ? fs.readdirSync(versionsDir()) : []);

async function fabric(mc) {
  const loaders = await getJson(`https://meta.fabricmc.net/v2/versions/loader/${mc}`);
  if (!loaders.length) throw new Error(`Fabric no soporta Minecraft ${mc}`);
  const lv = (loaders.find(l => l.loader.stable) || loaders[0]).loader.version;
  const profile = await getJson(`https://meta.fabricmc.net/v2/versions/loader/${mc}/${lv}/profile/json`);
  const dir = path.join(versionsDir(), profile.id);
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(path.join(dir, `${profile.id}.json`), JSON.stringify(profile));
  return profile.id;
}

function runInstaller(java, jar, send) {
  fs.mkdirSync(paths.root(), { recursive: true });
  const lp = path.join(paths.root(), "launcher_profiles.json");
  if (!fs.existsSync(lp)) fs.writeFileSync(lp, JSON.stringify({ profiles: {} }));
  return new Promise((resolve, reject) => {
    const p = spawn(java, ["-jar", jar, "--installClient", paths.root()]);
    p.stdout.on("data", d => send(String(d).trim()));
    p.stderr.on("data", d => send(String(d).trim()));
    p.on("error", reject);
    p.on("close", c => (c === 0 ? resolve() : reject(new Error(`El instalador terminó con código ${c}`))));
  });
}

async function forgeLike(kind, mc, java, send) {
  let url, name;
  if (kind === "forge") {
    const promos = (await getJson("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json")).promos;
    const fv = promos[`${mc}-recommended`] || promos[`${mc}-latest`];
    if (!fv) throw new Error(`Forge no tiene build para ${mc}`);
    name = `forge-${mc}-${fv}-installer.jar`;
    url = `https://maven.minecraftforge.net/net/minecraftforge/forge/${mc}-${fv}/${name}`;
  } else {
    const parts = mc.split(".");
    const prefix = `${parts[1]}.${parts[2] || "0"}.`;
    const all = (await getJson("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge")).versions;
    const match = all.filter(v => v.startsWith(prefix));
    const stable = match.filter(v => !v.includes("beta"));
    const nv = (stable.length ? stable : match).pop();
    if (!nv) throw new Error(`NeoForge no tiene build para ${mc}`);
    name = `neoforge-${nv}-installer.jar`;
    url = `https://maven.neoforged.net/releases/net/neoforged/neoforge/${nv}/${name}`;
  }
  const jar = path.join(paths.base(), "installers", name);
  if (!fs.existsSync(jar)) { send(`Descargando ${name}`); await download(url, jar, p => send(`Instalador: ${p}%`)); }
  const before = new Set(listVersions());
  send("Ejecutando instalador (puede tardar unos minutos)...");
  await runInstaller(java, jar, send);
  const created = listVersions().filter(v => !before.has(v));
  const id = created.find(v => v.toLowerCase().includes(kind) && v.includes(mc.replace(/^1\./, ""))) ||
             created.find(v => v.toLowerCase().includes(kind)) ||
             listVersions().find(v => v.toLowerCase().includes(kind) && v.includes(mc));
  if (!id) throw new Error("No se detectó la versión instalada del loader");
  return id;
}

// Devuelve el id de versión "custom" a usar al lanzar (o undefined para vanilla)
async function ensure(p, java, send) {
  if (p.loader === "vanilla") return undefined;
  const s = store.load();
  const key = `${p.loader}-${p.version}`;
  const cached = s.loaderIds[key];
  if (cached && fs.existsSync(path.join(versionsDir(), cached, `${cached}.json`))) return cached;
  send(`Instalando ${p.loader} para ${p.version}...`);
  const id = p.loader === "fabric" ? await fabric(p.version) : await forgeLike(p.loader, p.version, java, send);
  s.loaderIds[key] = id;
  store.save();
  return id;
}

module.exports = { ensure };
