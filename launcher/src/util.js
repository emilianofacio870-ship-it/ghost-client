const { app } = require("electron");
const fs = require("fs");
const path = require("path");
const crypto = require("crypto");

const UA = { "User-Agent": "GhostLauncher/1.1 (github.com/ghost-client)" };
const base = () => app.getPath("userData");
const paths = {
  base,
  root: () => path.join(base(), "minecraft"),
  runtimes: () => path.join(base(), "runtimes"),
  instances: () => path.join(base(), "instances"),
  logs: () => path.join(base(), "logs")
};

function log(msg) {
  try {
    fs.mkdirSync(paths.logs(), { recursive: true });
    fs.appendFileSync(path.join(paths.logs(), "launcher.log"), `[${new Date().toISOString()}] ${msg}\n`);
  } catch {}
}

async function getJson(url, opts = {}) {
  const r = await fetch(url, { ...opts, headers: { ...UA, ...(opts.headers || {}) } });
  if (!r.ok) throw new Error(`HTTP ${r.status} en ${url}`);
  return r.json();
}

async function download(url, dest, onProgress) {
  const r = await fetch(url, { headers: UA });
  if (!r.ok) throw new Error(`HTTP ${r.status} al descargar ${url}`);
  const total = Number(r.headers.get("content-length")) || 0;
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  const tmp = dest + ".part";
  const ws = fs.createWriteStream(tmp);
  let got = 0, last = -1;
  for await (const chunk of r.body) {
    got += chunk.length;
    if (!ws.write(chunk)) await new Promise(res => ws.once("drain", res));
    if (onProgress && total) {
      const pct = Math.round((got / total) * 100);
      if (pct !== last) { last = pct; onProgress(pct); }
    }
  }
  await new Promise(res => ws.end(res));
  fs.renameSync(tmp, dest);
}

const sha1 = (file) => crypto.createHash("sha1").update(fs.readFileSync(file)).digest("hex");

module.exports = { paths, log, getJson, download, sha1, UA };
