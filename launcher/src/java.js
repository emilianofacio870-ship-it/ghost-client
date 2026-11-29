const fs = require("fs");
const path = require("path");
const { paths, download } = require("./util");

function findJava(dir) {
  const exe = process.platform === "win32" ? "java.exe" : "java";
  const walk = (d, depth) => {
    if (depth > 6) return null;
    let ents;
    try { ents = fs.readdirSync(d, { withFileTypes: true }); } catch { return null; }
    for (const e of ents) if (e.isFile() && e.name === exe && path.basename(d) === "bin") return path.join(d, e.name);
    for (const e of ents) if (e.isDirectory()) { const r = walk(path.join(d, e.name), depth + 1); if (r) return r; }
    return null;
  };
  return walk(dir, 0);
}

// Descarga automáticamente el Java que pide cada versión de Minecraft (Adoptium)
async function ensure(major, send) {
  const dir = path.join(paths.runtimes(), String(major));
  let j = fs.existsSync(dir) && findJava(dir);
  if (j) return j;
  const os = { win32: "windows", darwin: "mac", linux: "linux" }[process.platform];
  const arch = process.arch === "arm64" ? "aarch64" : "x64";
  const url = `https://api.adoptium.net/v3/binary/latest/${major}/ga/${os}/${arch}/jre/hotspot/normal/eclipse`;
  const archive = path.join(paths.runtimes(), `java${major}.${os === "windows" ? "zip" : "tar.gz"}`);
  send(`Descargando Java ${major}...`);
  await download(url, archive, p => send(`Java ${major}: ${p}%`));
  fs.mkdirSync(dir, { recursive: true });
  if (os === "windows") await require("extract-zip")(archive, { dir });
  else await require("tar").x({ file: archive, cwd: dir });
  fs.rmSync(archive, { force: true });
  j = findJava(dir);
  if (!j) throw new Error(`No se encontró java tras extraer Java ${major}`);
  if (os !== "windows") fs.chmodSync(j, 0o755);
  return j;
}

module.exports = { ensure };
