// Prueba de extremo a extremo con un servidor de sesión de Mojang simulado.
const http = require("http"), assert = require("assert");
const joined = new Map(); // serverId -> { name, id }
const mock = http.createServer((req, res) => {
  const u = new URL(req.url, "http://x"); const j = joined.get(u.searchParams.get("serverId"));
  if (j && j.name === u.searchParams.get("username")) { res.writeHead(200); res.end(JSON.stringify({ id: j.id, name: j.name })); } else { res.writeHead(204); res.end(); }
});
(async () => {
  await new Promise((r) => mock.listen(9101, r));
  process.env.HAS_JOINED_URL = "http://127.0.0.1:9101/hasJoined"; process.env.RATE_PER_MIN = "60";
  const { server } = require("./index.js");
  await new Promise((r) => server.listen(9102, r));
  const B = "http://127.0.0.1:9102";
  const call = async (m, p, body, tok) => { const r = await fetch(B + p, { method: m, headers: { "Content-Type": "application/json", ...(tok ? { Authorization: "Bearer " + tok } : {}) }, body: body === undefined ? undefined : (typeof body === "string" ? body : JSON.stringify(body)) }); return { s: r.status, j: await r.json().catch(() => ({})) }; };
  const login = async (name, id) => { const { j } = await call("GET", "/auth/challenge"); joined.set(j.serverId, { name, id }); const v = await call("POST", "/auth/verify", { name, serverId: j.serverId }); return { v, sid: j.serverId }; };

  const notch = await login("Notch", "069a79f444e94726a5befca90e38aaf5"); assert.equal(notch.v.s, 200); const TN = notch.v.j.token;
  assert.equal(notch.v.j.uuid, "069a79f4-44e9-4726-a5be-fca90e38aaf5");
  // repetición del mismo serverId: rechazada
  assert.equal((await call("POST", "/auth/verify", { name: "Notch", serverId: notch.sid })).s, 403);
  // suplantación: pedir ser "Jeb" sin haber hecho joinServer
  const ch = (await call("GET", "/auth/challenge")).j.serverId; assert.equal((await call("POST", "/auth/verify", { name: "Jeb_", serverId: ch })).s, 403);
  // nombre/serverId inválidos
  assert.equal((await call("POST", "/auth/verify", { name: "../etc", serverId: ch })).s, 400);
  // sin token
  assert.equal((await call("PUT", "/me", {})).s, 401); assert.equal((await call("POST", "/players", { uuids: [] }, "0".repeat(48))).s, 401);

  // equipamiento con datos maliciosos: se sanea
  assert.equal((await call("PUT", "/me", { cape: { id: "ghost", c1: "#8b5cf6", size: 99, opacity: -5, speed: "x", anim: false }, mask: { id: "../../etc/passwd" }, head: { id: "gold", c1: "javascript:alert(1)" }, evil: { id: "x" } }, TN)).s, 200);
  const jeb = await login("Jeb_", "853c80ef3c3749fdaa49938b674adae6"); const TJ = jeb.v.j.token;
  const got = (await call("POST", "/players", { uuids: ["069a79f4-44e9-4726-a5be-fca90e38aaf5", "no-es-uuid", "00000000-0000-0000-0000-000000000000"] }, TJ)).j.players;
  const eq = got["069a79f4-44e9-4726-a5be-fca90e38aaf5"];
  assert(eq && !eq.mask && !eq.evil && eq.cape.size === 1.7 && eq.cape.opacity === 0.1 && eq.cape.speed === 1 && eq.cape.anim === false && eq.cape.c1 === "#8B5CF6" && eq.head.c1 === "#FFFFFF");
  assert.equal(Object.keys(got).length, 1);                       // el UUID inexistente no aparece
  // cuerpo demasiado grande y JSON roto
  assert.equal((await call("PUT", "/me", "x".repeat(20000), TN)).s, 413); assert.equal((await call("PUT", "/me", "{no json", TJ)).s, 400);
  // límite de peticiones
  let limited = 0; for (let i = 0; i < 80; i++) if ((await call("GET", "/health")).s === 429) limited++; 
  let l2 = 0; for (let i = 0; i < 80; i++) if ((await call("GET", "/auth/challenge")).s === 429) l2++;
  assert(l2 > 0, "debe haber límite de peticiones");
  console.log("OK servidor: autenticación, suplantación, repetición, saneado, límites y tamaño");
  server.close(); mock.close(); process.exit(0);
})().catch((e) => { console.error("FALLO:", e.message, e.cause && e.cause.message, e.stack.split("\n")[1]); process.exit(1); });
