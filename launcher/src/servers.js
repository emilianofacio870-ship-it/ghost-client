const crypto = require("crypto");
const store = require("./store");
const core = require("./serverscore");

const list = () => { const s = store.load(); s.servers ??= []; return s.servers; };
const partners = () => { try { return (require("../app-config.json").partnerServers || []).filter(p => p && p.name && core.parseAddress(p.address)).slice(0, 12); } catch { return []; } };

const handlers = {
  "servers:list": async () => ({ saved: list(), partners: partners() }),
  "servers:save": async (a) => {
    const addr = core.parseAddress(a.address); if (!addr) throw new Error("Dirección no válida. Ejemplo: mc.servidor.com o 1.2.3.4:25566");
    const name = String(a.name || "").trim().slice(0, 40) || addr.address;
    const l = list();
    if (a.id) { const x = l.find(s => s.id === a.id); if (!x) throw new Error("Servidor no encontrado"); x.name = name; x.address = addr.address; }
    else { if (l.length >= 100) throw new Error("Máximo 100 servidores"); l.push({ id: crypto.randomUUID().slice(0, 8), name, address: addr.address }); }
    store.save(); return l;
  },
  "servers:remove": async (a) => { const s = store.load(); s.servers = list().filter(x => x.id !== a.id); store.save(); return s.servers; },
  "servers:ping": async (a) => { const addr = core.parseAddress(a.address); if (!addr) return { online: false, error: "dirección no válida" }; return core.ping(addr.host, addr.port); }
};
module.exports = { handlers };
