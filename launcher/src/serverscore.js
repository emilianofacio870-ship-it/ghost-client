// Servidores de Minecraft: validar direcciones y consultar estado (Server List Ping), sin dependencias.
const net = require("net");
const dns = require("dns").promises;

const HOST_RE = /^[A-Za-z0-9]([A-Za-z0-9.-]{0,251}[A-Za-z0-9])?$/;

function parseAddress(input) {
  const s = String(input || "").trim().toLowerCase();
  const m = /^([^:\s]+)(?::(\d{1,5}))?$/.exec(s);
  if (!m || !HOST_RE.test(m[1])) return null;
  const port = m[2] ? Number(m[2]) : 25565;
  if (port < 1 || port > 65535) return null;
  return { host: m[1], port, address: port === 25565 ? m[1] : `${m[1]}:${port}` };
}

const varint = (n) => { const b = []; n >>>= 0; do { let t = n & 0x7f; n >>>= 7; if (n) t |= 0x80; b.push(t); } while (n); return Buffer.from(b); };
function readVarint(buf, off = 0) {
  let r = 0, s = 0, i = off;
  for (;;) { if (i >= buf.length) return null; const b = buf[i++]; r |= (b & 0x7f) << s; if (!(b & 0x80)) break; s += 7; if (s > 28) return null; }
  return { v: r, len: i - off };
}
const packet = (id, data) => { const body = Buffer.concat([varint(id), data]); return Buffer.concat([varint(body.length), body]); };
const flat = (d) => typeof d === "string" ? d : d ? (d.text || "") + (d.extra ? d.extra.map(flat).join("") : "") + (Array.isArray(d) ? d.map(flat).join("") : "") : "";

async function resolveTarget(host, port) {
  if (port === 25565 && !/^\d+\.\d+\.\d+\.\d+$/.test(host)) {
    try { const r = await dns.resolveSrv("_minecraft._tcp." + host); if (r && r.length) return { host: r[0].name, port: r[0].port }; } catch {}
  }
  return { host, port };
}

/** Consulta el estado. Nunca lanza: devuelve { online:false, error } si algo falla. */
function ping(host, port = 25565, timeout = 4000) {
  return new Promise(async (resolve) => {
    let target = { host, port };
    try { target = await resolveTarget(host, port); } catch {}
    const t0 = Date.now(); let buf = Buffer.alloc(0), done = false;
    const sock = net.connect({ host: target.host, port: target.port });
    const fin = (o) => { if (done) return; done = true; clearTimeout(tm); sock.destroy(); resolve(o); };
    const tm = setTimeout(() => fin({ online: false, error: "sin respuesta" }), timeout);
    sock.on("error", (e) => fin({ online: false, error: e.code || "error" }));
    sock.on("connect", () => {
      const h = Buffer.from(host, "utf8"), pb = Buffer.alloc(2); pb.writeUInt16BE(port);
      sock.write(packet(0, Buffer.concat([varint(767), varint(h.length), h, pb, varint(1)])));
      sock.write(packet(0, Buffer.alloc(0)));
    });
    sock.on("data", (d) => {
      buf = Buffer.concat([buf, d]);
      if (buf.length > 2_000_000) return fin({ online: false, error: "respuesta demasiado grande" });
      const L = readVarint(buf); if (!L || buf.length < L.len + L.v) return;
      const body = buf.subarray(L.len, L.len + L.v), id = readVarint(body); if (!id || id.v !== 0) return fin({ online: false, error: "respuesta no válida" });
      const sl = readVarint(body, id.len); if (!sl) return fin({ online: false, error: "respuesta no válida" });
      try {
        const j = JSON.parse(body.subarray(id.len + sl.len, id.len + sl.len + sl.v).toString("utf8"));
        fin({
          online: true, ms: Date.now() - t0, version: String(j.version?.name || "").slice(0, 40),
          players: { online: Number(j.players?.online) || 0, max: Number(j.players?.max) || 0 },
          motd: flat(j.description).replace(/§./g, "").replace(/\s+/g, " ").trim().slice(0, 120),
          favicon: typeof j.favicon === "string" && /^data:image\/png;base64,[A-Za-z0-9+/=]{1,60000}$/.test(j.favicon) ? j.favicon : ""
        });
      } catch { fin({ online: false, error: "respuesta no válida" }); }
    });
  });
}

/** Argumentos para entrar directo a un servidor: 1.20+ usa quickPlay, antes --server/--port. */
function joinArgs(mcVersion, server) {
  const a = parseAddress(server); if (!a) return [];
  const minor = Number((/^1\.(\d+)/.exec(String(mcVersion)) || [])[1] || 0);
  return minor >= 20 ? ["--quickPlayMultiplayer", `${a.host}:${a.port}`] : ["--server", a.host, "--port", String(a.port)];
}

module.exports = { parseAddress, ping, joinArgs, varint, packet };
