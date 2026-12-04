// Informe de diagnóstico de Ghost Client para un perfil (sin dependencias de Electron, para poder probarlo)
const fs = require("fs");
const path = require("path");

const tail = (f, n) => { try { return fs.readFileSync(f, "utf8").split(/\r?\n/).slice(-n); } catch { return []; } };

function report(dir, profile) {
  const modsDir = path.join(dir, "mods");
  const files = fs.existsSync(modsDir) ? fs.readdirSync(modsDir).map(n => ({ name: n, kb: Math.round(fs.statSync(path.join(modsDir, n)).size / 1024) })) : [];
  const log = tail(path.join(dir, "logs", "latest.log"), 3000);
  const interesting = log.filter(l => /ghost|exception|fatal|mixin|crash|\[error|error\]/i.test(l)).slice(-40);
  let crash = null;
  const cd = path.join(dir, "crash-reports");
  if (fs.existsSync(cd)) {
    const all = fs.readdirSync(cd).map(n => ({ n, t: fs.statSync(path.join(cd, n)).mtimeMs })).sort((a, b) => b.t - a.t);
    if (all.length) crash = { name: all[0].n, when: new Date(all[0].t).toLocaleString() };
  }
  return {
    profile, files,
    ghostJar: files.some(f => /^ghostclient.*\.jar$/i.test(f.name)),
    fabricApi: files.some(f => /fabric-api/i.test(f.name)),
    hasLog: log.length > 1,
    loaded: log.some(l => /\[GhostClient\]/.test(l)),
    crash, interesting,
    hasConfig: fs.existsSync(path.join(dir, "config", "ghostclient"))
  };
}
module.exports = { report };
