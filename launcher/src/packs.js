const fs = require("fs");
const path = require("path");
const core = require("./packscore");
const store = require("./store");
const launchMod = require("./launch");
const { paths } = require("./util");

const lib = () => path.join(paths.base(), "resourcepacks");
const prof = (id) => { const p = store.load().profiles.find(x => x.id === id); if (!p) throw new Error("Perfil no encontrado"); return p; };
const optFile = (p) => path.join(p.dir, "options.txt");
const readOpt = (p) => { try { return fs.readFileSync(optFile(p), "utf8"); } catch { return ""; } };

const handlers = {
  "packs:official": async () => { const d = core.officialDir(); return { dir: d, packs: core.listPacks(path.join(d, "resourcepacks")) }; },
  "packs:library": async () => core.listPacks(lib()),
  // Guarda en la biblioteca de Ghost los packs elegidos de tu Minecraft (se conservan aunque los borres de .minecraft)
  "packs:import": async (a) => {
    const src = path.join(core.officialDir(), "resourcepacks"); let n = 0;
    for (const name of a.names || []) { core.copyPack(src, name, lib()); n++; }
    return n;
  },
  "packs:profile": async (a) => {
    const p = prof(a.profileId);
    return { installed: core.listPacks(path.join(p.dir, "resourcepacks")).map(x => x.name), enabled: core.enabledNames(readOpt(p)) };
  },
  // Copia a la carpeta del perfil los packs elegidos y los activa (en ese orden; el último tiene prioridad)
  "packs:apply": async (a) => {
    if (launchMod.getCurrent()) throw new Error("Cierra Minecraft antes de cambiar los packs: el juego sobrescribe sus opciones al cerrarse.");
    const p = prof(a.profileId), names = (a.enabled || []).filter(core.safeName), dst = path.join(p.dir, "resourcepacks");
    for (const n of names) if (!fs.existsSync(path.join(dst, n))) core.copyPack(lib(), n, dst);
    fs.mkdirSync(p.dir, { recursive: true });
    const old = readOpt(p);
    if (old) fs.copyFileSync(optFile(p), optFile(p) + ".ghostbak");
    fs.writeFileSync(optFile(p), core.setOptions(old, names));
    return names.length;
  },
  "packs:openDir": async () => { fs.mkdirSync(lib(), { recursive: true }); return require("electron").shell.openPath(lib()); }
};
module.exports = { handlers };
