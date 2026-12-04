const store = require("./store");
const { report } = require("./diagcore");

const handlers = {
  "diag:run": async (a) => {
    const p = store.load().profiles.find(x => x.id === a.profileId);
    if (!p) throw new Error("Perfil no encontrado");
    return report(p.dir, { name: p.name, version: p.version, loader: p.loader, ghostClient: p.ghostClient !== false });
  }
};
module.exports = { handlers };
