// Códigos para compartir perfiles: GHOST1.<datos comprimidos>.<checksum>  (sin servidor)
const zlib = require("zlib");
const crypto = require("crypto");

const PREFIX = "GHOST1.";
const LOADERS = ["vanilla", "fabric", "forge", "neoforge"];
const chk = (s) => crypto.createHash("sha1").update(s).digest("hex").slice(0, 6);
const str = (v, n) => (typeof v === "string" ? v.replace(/[\u0000-\u001f<>]/g, "").slice(0, n) : "");
const intIn = (v, a, b, d) => (Number.isFinite(v) ? Math.max(a, Math.min(b, Math.round(v))) : d);

function encode(obj) {
  const p = zlib.deflateRawSync(Buffer.from(JSON.stringify(obj)), { level: 9 }).toString("base64url");
  return PREFIX + p + "." + chk(p);
}

// Solo se aceptan booleanos y números dentro de la configuración del cliente (nada ejecutable)
function cleanConfig(c) {
  if (!c || typeof c !== "object") return null;
  const out = { theme: intIn(c.theme, 0, 9, 0), modules: {} };
  const mods = c.modules && typeof c.modules === "object" ? c.modules : {};
  for (const name of Object.keys(mods).slice(0, 120)) {
    const m = mods[name];
    if (!m || typeof m !== "object" || name.length > 60) continue;
    const o = { enabled: m.enabled === true, key: intIn(m.key, -1, 400, -1), settings: {} };
    if (Number.isFinite(m.x)) o.x = intIn(m.x, -4000, 8000, 0);
    if (Number.isFinite(m.y)) o.y = intIn(m.y, -4000, 8000, 0);
    const st = m.settings && typeof m.settings === "object" ? m.settings : {};
    for (const k of Object.keys(st).slice(0, 60)) {
      const v = st[k];
      if (k.length <= 60 && (typeof v === "boolean" || (typeof v === "number" && Number.isFinite(v)))) o.settings[k] = v;
    }
    out.modules[name] = o;
  }
  return out;
}

function validate(o) {
  if (!o || o.v !== 1 || typeof o.profile !== "object" || !o.profile) throw new Error("Formato de código no compatible");
  const p = o.profile;
  if (!/^\d{1,2}\.\d{1,2}(\.\d{1,2})?$/.test(String(p.version))) throw new Error("Versión de Minecraft no válida");
  const mods = (Array.isArray(o.mods) ? o.mods : []).slice(0, 200)
    .filter(m => m && /^[A-Za-z0-9_-]{2,64}$/.test(String(m.projectId)))
    .map(m => ({ projectId: String(m.projectId), title: str(m.title, 80) || String(m.projectId) }));
  return {
    profile: { name: str(p.name, 40) || "Perfil importado", version: String(p.version), loader: LOADERS.includes(p.loader) ? p.loader : "vanilla",
      ram: intIn(p.ram, 1, 16, 4), ghostClient: p.ghostClient !== false },
    mods, config: cleanConfig(o.config)
  };
}

function decode(code) {
  code = String(code || "").replace(/\s+/g, "");
  if (code.length > 150000) throw new Error("El código es demasiado largo");
  if (!code.startsWith(PREFIX)) throw new Error("Eso no es un código de Ghost Client");
  const rest = code.slice(PREFIX.length), i = rest.lastIndexOf(".");
  if (i < 0) throw new Error("Código incompleto");
  const p = rest.slice(0, i);
  if (chk(p) !== rest.slice(i + 1)) throw new Error("El código está incompleto o tiene errores de copia");
  let obj;
  try { obj = JSON.parse(zlib.inflateRawSync(Buffer.from(p, "base64url"), { maxOutputLength: 600000 }).toString("utf8")); }
  catch { throw new Error("El código está dañado"); }
  return validate(obj);
}

module.exports = { encode, decode, PREFIX };
