// Packs de recursos: detectar los de tu Minecraft, guardarlos en la biblioteca de Ghost y activarlos por perfil.
const fs = require("fs");
const path = require("path");
const os = require("os");

const NAME_RE = /^[^\\\/:*?"<>|\u0000-\u001f]{1,120}$/;
const safeName = (n) => typeof n === "string" && NAME_RE.test(n) && n !== "." && n !== "..";

function officialDir() {
  const h = os.homedir();
  const c = process.platform === "win32" ? [path.join(process.env.APPDATA || path.join(h, "AppData", "Roaming"), ".minecraft")]
    : process.platform === "darwin" ? [path.join(h, "Library", "Application Support", "minecraft")] : [path.join(h, ".minecraft")];
  return c.find(d => fs.existsSync(path.join(d, "resourcepacks"))) || c[0];
}

function listPacks(dir) {
  if (!fs.existsSync(dir)) return [];
  return fs.readdirSync(dir, { withFileTypes: true }).filter(e => safeName(e.name)).map(e => {
    const p = path.join(dir, e.name);
    if (e.isFile() && /\.zip$/i.test(e.name)) return { name: e.name, type: "zip", mb: +(fs.statSync(p).size / 1048576).toFixed(1) };
    if (e.isDirectory() && fs.existsSync(path.join(p, "pack.mcmeta"))) return { name: e.name, type: "folder", mb: null };
    return null;
  }).filter(Boolean).sort((a, b) => a.name.localeCompare(b.name));
}

function copyPack(srcDir, name, dstDir) {
  if (!safeName(name)) throw new Error("Nombre de pack no válido: " + name);
  const src = path.join(srcDir, name);
  if (!fs.existsSync(src)) throw new Error("No existe el pack: " + name);
  fs.mkdirSync(dstDir, { recursive: true });
  const dst = path.join(dstDir, name);
  fs.rmSync(dst, { recursive: true, force: true });
  fs.cpSync(src, dst, { recursive: true });
}

function parseEnabled(text) {
  const m = /^resourcePacks:(.*)$/m.exec(text || "");
  if (!m) return [];
  try { const a = JSON.parse(m[1]); return Array.isArray(a) ? a.filter(x => typeof x === "string") : []; } catch { return []; }
}
// Conserva los packs internos (vanilla, fabric...) y reemplaza los de archivo. El ÚLTIMO de la lista es el que gana.
function setOptions(text, names) {
  const cur = parseEnabled(text), internal = cur.filter(x => !x.startsWith("file/"));
  if (!internal.includes("vanilla")) internal.unshift("vanilla");
  const line = "resourcePacks:" + JSON.stringify([...internal, ...names.filter(safeName).map(n => "file/" + n)]);
  const t = text || "";
  return /^resourcePacks:.*$/m.test(t) ? t.replace(/^resourcePacks:.*$/m, () => line) : t.replace(/\s*$/, "") + (t.trim() ? "\n" : "") + line + "\n";
}
const enabledNames = (text) => parseEnabled(text).filter(x => x.startsWith("file/")).map(x => x.slice(5));

module.exports = { officialDir, listPacks, copyPack, parseEnabled, setOptions, enabledNames, safeName };
