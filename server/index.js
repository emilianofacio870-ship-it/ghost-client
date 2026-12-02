// Servidor de cosméticos de Ghost Client (sin dependencias, Node 18+).
// Identidad: el cliente prueba su cuenta con el servidor de sesión de Mojang (joinServer) y este servidor lo verifica (hasJoined).
const http = require("http");
const crypto = require("crypto");
const fs = require("fs");

const PORT = Number(process.env.PORT) || 8080;
const HAS_JOINED = process.env.HAS_JOINED_URL || "https://sessionserver.mojang.com/session/minecraft/hasJoined";
const DATA_FILE = process.env.DATA_FILE || "";
const TRUST_PROXY = process.env.TRUST_PROXY === "1";
const RATE = Number(process.env.RATE_PER_MIN) || 120;
const ONLINE_MS = 180000, TOKEN_MS = 24 * 3600 * 1000, CHALLENGE_MS = 60000, MAX_BODY = 16384;

const CATS = ["cape", "mask", "head", "wings", "back", "aura", "particles", "pet"];
const ID_RE = /^[a-z0-9_-]{1,40}$/, HEX_RE = /^#[0-9a-fA-F]{6}$/, UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/, NAME_RE = /^[A-Za-z0-9_]{1,16}$/;

const challenges = new Map();   // serverId -> expira
const sessions = new Map();     // token -> { uuid, name, exp }
const users = new Map();        // uuid -> { name, equipment, seen }
const buckets = new Map();      // ip -> { n, reset }

const clamp = (v, lo, hi, d) => (typeof v === "number" && Number.isFinite(v) ? Math.max(lo, Math.min(hi, v)) : d);
function sanitize(eq) {
  const out = {};
  if (!eq || typeof eq !== "object") return out;
  for (const cat of CATS) {
    const s = eq[cat];
    if (!s || typeof s !== "object" || typeof s.id !== "string" || !ID_RE.test(s.id)) continue;
    out[cat] = { id: s.id, c1: HEX_RE.test(s.c1) ? s.c1.toUpperCase() : "#FFFFFF", c2: HEX_RE.test(s.c2) ? s.c2.toUpperCase() : "#8B5CF6",
      speed: clamp(s.speed, 0.2, 3, 1), size: clamp(s.size, 0.5, 1.7, 1), opacity: clamp(s.opacity, 0.1, 1, 1), glow: clamp(s.glow, 0.3, 1.6, 1), anim: s.anim !== false };
  }
  return out;
}
const dash = (h) => `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;

function limited(req) {
  const ip = (TRUST_PROXY && String(req.headers["x-forwarded-for"] || "").split(",")[0].trim()) || req.socket.remoteAddress || "?";
  const now = Date.now();
  let b = buckets.get(ip);
  if (!b || now > b.reset) { b = { n: 0, reset: now + 60000 }; buckets.set(ip, b); }
  return ++b.n > RATE;
}
function readBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0, failed = false; const chunks = [];
    req.on("data", (c) => {
      size += c.length;
      if (size > MAX_BODY) { if (!failed) { failed = true; reject(Object.assign(new Error("too large"), { code: 413 })); } chunks.length = 0; }   // se descarta el resto sin cortar la conexión
      else if (!failed) chunks.push(c);
    });
    req.on("end", () => { if (failed) return; try { resolve(chunks.length ? JSON.parse(Buffer.concat(chunks).toString("utf8")) : {}); } catch { reject(Object.assign(new Error("bad json"), { code: 400 })); } });
    req.on("error", reject);
  });
}
const send = (res, code, obj) => { const b = JSON.stringify(obj); res.writeHead(code, { "Content-Type": "application/json", "Content-Length": Buffer.byteLength(b), "Cache-Control": "no-store", ...(code === 413 ? { Connection: "close" } : {}) }); res.end(b); };
function authed(req) {
  const m = /^Bearer ([0-9a-f]{48})$/.exec(req.headers.authorization || "");
  const s = m && sessions.get(m[1]);
  if (!s || Date.now() > s.exp) return null;
  return s;
}

const server = http.createServer(async (req, res) => {
  try {
    if (req.url === "/health") return send(res, 200, { ok: true, users: users.size });
    if (limited(req)) return send(res, 429, { error: "rate limit" });
    const path = req.url.split("?")[0];

    if (req.method === "GET" && path === "/auth/challenge") {
      const serverId = crypto.randomBytes(10).toString("hex");
      challenges.set(serverId, Date.now() + CHALLENGE_MS);
      return send(res, 200, { serverId });
    }
    if (req.method === "POST" && path === "/auth/verify") {
      const b = await readBody(req);
      if (typeof b.name !== "string" || !NAME_RE.test(b.name) || typeof b.serverId !== "string" || !/^[0-9a-f]{20}$/.test(b.serverId)) return send(res, 400, { error: "bad request" });
      const exp = challenges.get(b.serverId);
      challenges.delete(b.serverId);                       // un solo uso: evita repeticiones
      if (!exp || Date.now() > exp) return send(res, 403, { error: "challenge expired" });
      const r = await fetch(`${HAS_JOINED}?username=${encodeURIComponent(b.name)}&serverId=${b.serverId}`);
      if (r.status !== 200) return send(res, 403, { error: "not verified" });
      const prof = await r.json();
      if (!prof || typeof prof.id !== "string" || !/^[0-9a-f]{32}$/.test(prof.id)) return send(res, 403, { error: "not verified" });
      const uuid = dash(prof.id), token = crypto.randomBytes(24).toString("hex");
      sessions.set(token, { uuid, name: String(prof.name || b.name).slice(0, 16), exp: Date.now() + TOKEN_MS });
      if (!users.has(uuid)) users.set(uuid, { name: String(prof.name || b.name).slice(0, 16), equipment: {}, seen: Date.now() });
      return send(res, 200, { token, uuid });
    }

    const s = authed(req);
    if (!s) return send(res, 401, { error: "unauthorized" });
    const u = users.get(s.uuid) || { name: s.name, equipment: {}, seen: 0 };
    users.set(s.uuid, u);

    if (req.method === "PUT" && path === "/me") {
      u.equipment = sanitize(await readBody(req)); u.seen = Date.now();
      return send(res, 200, { ok: true });
    }
    if (req.method === "POST" && path === "/players") {
      const b = await readBody(req);
      u.seen = Date.now();
      const out = {};
      for (const id of (Array.isArray(b.uuids) ? b.uuids : []).slice(0, 100)) {
        if (typeof id !== "string" || !UUID_RE.test(id)) continue;
        const o = users.get(id);
        if (o && Date.now() - o.seen < ONLINE_MS) out[id] = o.equipment;   // solo usuarios de Ghost Client conectados
      }
      return send(res, 200, { players: out });
    }
    send(res, 404, { error: "not found" });
  } catch (e) {
    send(res, e.code === 413 ? 413 : e.code === 400 ? 400 : 500, { error: e.code === 413 ? "too large" : e.code === 400 ? "bad json" : "server error" });
  }
});

// limpieza periódica y persistencia opcional
setInterval(() => {
  const now = Date.now();
  for (const [k, v] of challenges) if (now > v) challenges.delete(k);
  for (const [k, v] of sessions) if (now > v.exp) sessions.delete(k);
  for (const [k, v] of buckets) if (now > v.reset) buckets.delete(k);
  if (DATA_FILE) try { fs.writeFileSync(DATA_FILE, JSON.stringify([...users])); } catch {}
}, 30000).unref();
if (DATA_FILE) try { for (const [k, v] of JSON.parse(fs.readFileSync(DATA_FILE, "utf8"))) users.set(k, v); } catch {}

if (require.main === module) server.listen(PORT, () => console.log(`Ghost cosmetics server en el puerto ${PORT}`));
module.exports = { server, sanitize };
