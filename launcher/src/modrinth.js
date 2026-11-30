const fs = require("fs");
const path = require("path");
const { getJson, download, sha1 } = require("./util");

const API = "https://api.modrinth.com/v2";
const enc = (x) => encodeURIComponent(JSON.stringify(x));
const modsDir = (p) => path.join(p.dir, "mods");
const metaFile = (p) => path.join(p.dir, "ghost-mods.json");
const readMeta = (p) => { try { return JSON.parse(fs.readFileSync(metaFile(p), "utf8")); } catch { return {}; } };
const writeMeta = (p, m) => { fs.mkdirSync(p.dir, { recursive: true }); fs.writeFileSync(metaFile(p), JSON.stringify(m, null, 2)); };

function requireLoader(p) {
  if (p.loader === "vanilla") throw new Error("Este perfil es vanilla: elige Fabric, Forge o NeoForge para usar mods");
}

async function search(p, { query, category, offset }) {
  requireLoader(p);
  const facets = [["project_type:mod"], [`versions:${p.version}`], [`categories:${p.loader}`]];
  if (category) facets.push([`categories:${category}`]);
  const r = await getJson(`${API}/search?query=${encodeURIComponent(query || "")}&facets=${enc(facets)}&limit=20&offset=${offset || 0}`);
  return {
    total: r.total_hits,
    hits: r.hits.map(h => ({ id: h.project_id, title: h.title, desc: h.description, icon: h.icon_url, author: h.author, downloads: h.downloads, cats: h.display_categories }))
  };
}

async function install(p, projectId, onProgress, seen = new Set()) {
  requireLoader(p);
  if (seen.has(projectId)) return [];
  seen.add(projectId);
  const versions = await getJson(`${API}/project/${projectId}/version?game_versions=${enc([p.version])}&loaders=${enc([p.loader])}`);
  if (!versions.length) throw new Error(`Sin versión compatible con ${p.loader} ${p.version}`);
  const v = versions[0];
  const f = v.files.find(x => x.primary) || v.files[0];
  const proj = await getJson(`${API}/project/${projectId}`);
  fs.mkdirSync(modsDir(p), { recursive: true });
  await download(f.url, path.join(modsDir(p), f.filename), pct => onProgress(f.filename, pct));
  const meta = readMeta(p);
  meta[f.filename] = { projectId, title: proj.title, versionNumber: v.version_number };
  writeMeta(p, meta);
  const done = [proj.title];
  for (const d of v.dependencies || []) {
    if (d.dependency_type === "required" && d.project_id) {
      try { done.push(...await install(p, d.project_id, onProgress, seen)); } catch {}
    }
  }
  return done;
}

async function compat(p, slug) {
  const versions = await getJson(`${API}/project/${slug}/version?game_versions=${enc([p.version])}&loaders=${enc([p.loader])}`);
  if (!versions.length) return { ok: false };
  return { ok: true, version: versions[0].version_number };
}

function list(p) {
  const meta = readMeta(p);
  if (!fs.existsSync(modsDir(p))) return [];
  return fs.readdirSync(modsDir(p))
    .filter(f => f.endsWith(".jar") || f.endsWith(".jar.disabled"))
    .map(f => {
      const enabled = f.endsWith(".jar");
      const key = enabled ? f : f.slice(0, -9);
      return { file: f, enabled, title: meta[key]?.title || key.replace(/\.jar$/, ""), version: meta[key]?.versionNumber || "", tracked: !!meta[key] };
    });
}

function toggle(p, file) {
  const from = path.join(modsDir(p), file);
  const to = file.endsWith(".disabled") ? from.slice(0, -9) : from + ".disabled";
  fs.renameSync(from, to);
}

function remove(p, file) {
  fs.rmSync(path.join(modsDir(p), file), { force: true });
  const meta = readMeta(p);
  delete meta[file.replace(/\.disabled$/, "")];
  writeMeta(p, meta);
}

function importJar(p, src) {
  fs.mkdirSync(modsDir(p), { recursive: true });
  fs.copyFileSync(src, path.join(modsDir(p), path.basename(src)));
}

// Comprueba actualizaciones por hash SHA1 (API oficial /version_files/update)
async function checkUpdates(p) {
  requireLoader(p);
  const files = list(p).filter(m => m.enabled);
  const hashes = {};
  for (const m of files) hashes[sha1(path.join(modsDir(p), m.file))] = m.file;
  if (!Object.keys(hashes).length) return { updates: [], unknown: [] };
  const res = await getJson(`${API}/version_files/update`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ hashes: Object.keys(hashes), algorithm: "sha1", loaders: [p.loader], game_versions: [p.version] })
  });
  const updates = [];
  for (const [h, file] of Object.entries(hashes)) {
    const v = res[h];
    if (!v) continue;
    const nf = v.files.find(x => x.primary) || v.files[0];
    if (nf.hashes.sha1 !== h) updates.push({ file, newFile: nf.filename, url: nf.url, projectId: v.project_id, versionNumber: v.version_number });
  }
  const unknown = Object.values(hashes).filter(f => !Object.values(res).length || !Object.entries(hashes).some(([h, ff]) => ff === f && res[h]));
  return { updates, unknown };
}

async function applyUpdates(p, updates, onProgress) {
  const meta = readMeta(p);
  for (const u of updates) {
    await download(u.url, path.join(modsDir(p), u.newFile), pct => onProgress(u.newFile, pct));
    if (u.newFile !== u.file) fs.rmSync(path.join(modsDir(p), u.file), { force: true });
    const old = meta[u.file] || {};
    delete meta[u.file];
    meta[u.newFile] = { ...old, projectId: u.projectId, versionNumber: u.versionNumber };
  }
  writeMeta(p, meta);
}

module.exports = { compat, search, install, list, toggle, remove, importJar, checkUpdates, applyUpdates, readMeta, writeMeta };
