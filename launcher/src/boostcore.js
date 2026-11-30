// Lógica pura de Ghost Boost (sin dependencias de Electron, para poder probarla)
const PROFILES = {
  MAX_FPS: { name: "MAX FPS", desc: "Prioriza el rendimiento sobre la calidad visual.",
    s: { renderDistance: 6, simulationDistance: 5, entityDistance: 0.5, particles: 2, clouds: "off", ao: false, vsync: false, mipmap: 0, graphics: 0, entityShadows: false, biomeBlend: 0, maxFps: 260, chunkUpdates: 0 } },
  BALANCED: { name: "BALANCED", desc: "Equilibrio entre gráficos y rendimiento.",
    s: { renderDistance: 10, simulationDistance: 8, entityDistance: 1.0, particles: 1, clouds: "fast", ao: true, vsync: false, mipmap: 2, graphics: 1, entityShadows: false, biomeBlend: 2, maxFps: 144, chunkUpdates: 0 } },
  VISUAL: { name: "VISUAL", desc: "Mejores gráficos manteniendo un rendimiento razonable.",
    s: { renderDistance: 16, simulationDistance: 10, entityDistance: 1.0, particles: 0, clouds: "fancy", ao: true, vsync: false, mipmap: 4, graphics: 1, entityShadows: true, biomeBlend: 5, maxFps: 144, chunkUpdates: 0 } },
  LOW_END: { name: "LOW END PC", desc: "Para equipos de bajos recursos.",
    s: { renderDistance: 4, simulationDistance: 5, entityDistance: 0.5, particles: 2, clouds: "off", ao: false, vsync: false, mipmap: 0, graphics: 0, entityShadows: false, biomeBlend: 0, maxFps: 60, chunkUpdates: 0 } },
  HIGH_END: { name: "HIGH END PC", desc: "Aprovecha equipos potentes.",
    s: { renderDistance: 24, simulationDistance: 12, entityDistance: 1.5, particles: 0, clouds: "fancy", ao: true, vsync: false, mipmap: 4, graphics: 1, entityShadows: true, biomeBlend: 7, maxFps: 260, chunkUpdates: 0 } }
};

const PERF_MODS = [
  { slug: "sodium", name: "Sodium", desc: "Motor de renderizado optimizado", core: true },
  { slug: "lithium", name: "Lithium", desc: "Optimiza la lógica del juego", core: true },
  { slug: "ferrite-core", name: "FerriteCore", desc: "Reduce el uso de RAM", core: true },
  { slug: "immediatelyfast", name: "ImmediatelyFast", desc: "Acelera el dibujado de HUD y texto", core: true },
  { slug: "entityculling", name: "Entity Culling", desc: "No dibuja entidades que no se ven", core: true },
  { slug: "modernfix", name: "ModernFix", desc: "Mejora arranque y memoria", core: true },
  { slug: "moreculling", name: "More Culling", desc: "Más culling de caras ocultas", core: false },
  { slug: "krypton", name: "Krypton", desc: "Optimiza la red del cliente", core: false }
];

const minorOf = (v) => parseInt(String(v).split(".")[1], 10) || 0;

function tier(h) {
  if (h.ramGB <= 6 || h.cores <= 2 || (h.integrated && h.cores <= 4)) return "LOW_END";
  if (h.ramGB >= 16 && h.cores >= 8 && !h.integrated) return "HIGH_END";
  return "BALANCED";
}
function recommendedProfile(h) {
  const t = tier(h);
  return h.integrated && t !== "LOW_END" ? "MAX_FPS" : t;
}
// Nunca más de la mitad de la RAM, dejando siempre >= 4 GB al sistema, máx. 12 GB (más suele empeorar el GC)
function ramRec(h) {
  let r = Math.max(2, Math.min(Math.floor(h.ramGB / 2), 8));
  if (h.ramGB - r < 4) r = Math.max(2, h.ramGB - 4);
  return Math.max(2, Math.min(r, 12));
}
function ramMax(h) { return Math.max(2, Math.min(h.ramGB - 2, 16)); }
// Solo flags conservadores y válidos desde Java 8
function jvmRec() {
  return "-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=16M";
}

function parseOptions(text) {
  const o = {};
  for (const l of String(text || "").split(/\r?\n/)) { const i = l.indexOf(":"); if (i > 0) o[l.slice(0, i)] = l.slice(i + 1); }
  return o;
}
// Cambia solo las claves indicadas y conserva el resto del archivo tal cual
function mergeOptions(text, patch) {
  const seen = new Set();
  let lines = String(text || "").split(/\r?\n/).map(l => {
    const i = l.indexOf(":");
    if (i > 0) { const k = l.slice(0, i); if (k in patch) { seen.add(k); return `${k}:${patch[k]}`; } }
    return l;
  });
  while (lines.length && lines[lines.length - 1] === "") lines.pop();
  for (const k of Object.keys(patch)) if (!seen.has(k)) lines.push(`${k}:${patch[k]}`);
  return lines.join("\n") + "\n";
}

// Traduce los ajustes de Ghost Boost a las claves de options.txt según la versión
function toOptions(version, s, ex = {}) {
  const m = minorOf(version), o = {};
  o.renderDistance = s.renderDistance; o.particles = s.particles; o.maxFps = s.maxFps;
  o.enableVsync = String(s.vsync); o.mipmapLevels = s.mipmap;
  const aoNum = ex.ao === "0" || ex.ao === "1" || ex.ao === "2" || m < 16;
  o.ao = aoNum ? (s.ao ? "2" : "0") : String(!!s.ao);
  if (m >= 16) o.graphicsMode = String(s.graphics); else o.fancyGraphics = String(s.graphics > 0);
  if (m >= 9) { o.renderClouds = s.clouds === "off" ? "false" : s.clouds === "fast" ? "fast" : "true"; o.entityShadows = String(s.entityShadows); }
  else o.clouds = String(s.clouds !== "off");
  if (m >= 15) o.biomeBlendRadius = s.biomeBlend;
  if (m >= 16) o.entityDistanceScaling = Number(s.entityDistance).toFixed(1);
  if (m >= 18) { o.simulationDistance = s.simulationDistance; o.prioritizeChunkUpdates = s.chunkUpdates; }
  for (const k of Object.keys(o)) o[k] = String(o[k]);
  return o;
}

function fromOptions(o) {
  const num = (k, d) => (o[k] !== undefined && !isNaN(+o[k]) ? +o[k] : d);
  const clouds = o.renderClouds !== undefined ? (o.renderClouds === "false" ? "off" : o.renderClouds === "fast" ? "fast" : "fancy")
    : o.clouds !== undefined ? (o.clouds === "false" ? "off" : "fancy") : "fancy";
  return {
    renderDistance: num("renderDistance", 12), simulationDistance: num("simulationDistance", 12), entityDistance: num("entityDistanceScaling", 1),
    particles: num("particles", 0), clouds, ao: o.ao === undefined ? true : ["true", "1", "2"].includes(o.ao),
    vsync: o.enableVsync === undefined ? true : o.enableVsync === "true", mipmap: num("mipmapLevels", 4),
    graphics: o.graphicsMode !== undefined ? num("graphicsMode", 1) : (o.fancyGraphics === "false" ? 0 : 1),
    entityShadows: o.entityShadows === undefined ? true : o.entityShadows === "true",
    biomeBlend: num("biomeBlendRadius", 2), maxFps: num("maxFps", 120), chunkUpdates: num("prioritizeChunkUpdates", 0)
  };
}

module.exports = { PROFILES, PERF_MODS, tier, recommendedProfile, ramRec, ramMax, jvmRec, parseOptions, mergeOptions, toOptions, fromOptions, minorOf };
